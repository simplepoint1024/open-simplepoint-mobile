# 高精度定位与考勤打卡设计

本文档规划 SimplePoint Mobile 的 **通用地理定位能力** 与 **企业考勤打卡业务闭环**。设计的核心原则是：**把定位能力沉淀为平台可复用的基础设施，而非写死在手机里的孤岛功能；把防作弊裁决权留在服务端，把隐私合规做到满足 App Store 与国内安卓应用商店最严审核标准。**

---

## 一、双层平台化架构（通用定位组件 + 独立考勤模块）

```mermaid
flowchart TB
    subgraph MOBILE["SimplePoint Mobile（原生硬件采集层）"]
        LOC_A["AndroidLocationProvider<br/>高德/腾讯定位 SDK (GCJ-02) · Fused 兜底 (WGS-84)<br/>Location.isMock() 模拟检测 · Wi-Fi BSSID 采集"]
        LOC_I["AppleLocationBridge<br/>高德/腾讯 iOS SDK (GCJ-02) · CoreLocation (WGS-84)<br/>sourceInformation.isSimulatedBySoftware 检测"]
        CAM["防翻拍水印相机<br/>仅实时拍摄禁止选相册 · 叠加服务端时间与地址水印"]
        KMP_ATT["KMP core-location & core-attendance<br/>围栏预检 · 状态机 · 防重放提交"]
    end

    subgraph PLATFORM["SimplePoint 后端复用与新增模块（Phase 3）"]
        FORM_LOC["APP 低代码表单扩展<br/>新增 field.location@1 组件<br/>+ field.attachment@1 仅实时拍照模式<br/>（赋能外勤拜访 / 巡检 / 签收 / 签到）"]
        ATT_MOD["独立 @PlatformModule: attendance<br/>考勤组 · 班次 · GPS 围栏 · Wi-Fi BSSID 白名单<br/>服务端时间裁决 · 迟到/早退/缺卡计算 · 月度汇总"]
        EXISTING["直接复用平台已有底座<br/>工作日历 (节假日/调休) · 组织/部门<br/>Flowable 8 审批流 (请假/补卡/外勤/加班)"]
    end

    LOC_A & LOC_I & CAM --> KMP_ATT
    KMP_ATT --> FORM_LOC
    KMP_ATT --> ATT_MOD
    ATT_MOD --> EXISTING
```

---

## 二、定位技术选型与国内坐标系处理

1. **为什么国内考勤不能仅靠系统 GPS？**
   - 中国大陆地区公开地图与测绘强制使用 **GCJ-02（火星坐标系）**，直接用系统原生 GPS（WGS-84）在国内地图展示与地理围栏判定会产生 **300–500 米系统性偏移**；且高楼写字楼室内纯 GPS 信号弱、定位慢。
2. **原生定位 SDK 抽象策略**
   - **国内正式版**：接入原生 **高德定位 SDK（AMap Location）** 或 **腾讯定位 SDK**，直接输出 **GCJ-02 坐标 + 网络/基站/Wi-Fi 融合室内定位 + 中文反地理编码与 POI 名称**；
   - **海外/私有纯离线兜底**：切换至系统原生 `CoreLocation`（iOS）/ `FusedLocationProviderClient`（Android），显式标记 `coordinateSystem = WGS84`；
   - **坐标字段永不隐式混用**：所有前后端定位结构均强制携带 `coordinateSystem: GCJ02 | WGS84`、`accuracyMeters` 与 `source`，服务端计算与考勤点距离前必须统一归一化到同一坐标系，彻底消除漂移误判。

---

## 三、低代码通用定位组件契约（`field.location@1`，Phase 3 后端+Web+移动端三端对齐）

在 `open-simplepoint-dashboard` 的 `FormComponentRegistry` 新增版本化扩展组件 `field.location@1`（存储类型 `JSON`）：

```json
{
  "latitude": 39.908722,
  "longitude": 116.397499,
  "accuracyMeters": 12.5,
  "coordinateSystem": "GCJ02",
  "address": "北京市东城区示例路 88 号",
  "poiName": "示例大厦 A 座",
  "source": "FUSED",
  "isMockDetected": false
}
```

- **配置属性（设计器可配）**：
  - `allowManualAdjust`（布尔，默认 `false`；外勤拜访可允许微调，巡检/签到强制禁止手动拖点）；
  - `maxAdjustRadiusMeters`（整数 `0..500`，默认 `0`）；
  - `requireAccuracyMeters`（整数 `10..500`，默认 `100`，精度不达标引导用户移至空旷处重采）；
  - `rejectMockLocation`（布尔，默认 `true`，服务端与客户端双重拦截模拟定位）。
- **协同附件防翻拍**：为 `field.attachment@1` 增补可选声明属性 `captureOnly=true`（仅允许调用实时相机，隐藏相册入口）与 `watermarkPolicy`（叠加服务端校准时间、用户姓名与地点摘要）。

---

## 四、考勤打卡模块（`simplepoint-plugin-attendance`）核心设计

### 4.1 领域模型与复用边界
- **考勤组与排班**：按组织/部门/人员绑定固定班次、弹性班次或排班表；**直接消费平台已有工作日历（`work-calendars`）**识别法定节假日与调休补班，绝不重复维护日历表。
- **多维打卡规则**：
  - GPS 圆形围栏（支持多办公地点，半径 `50m..1000m`）；
  - 企业 Wi-Fi 白名单（校验路由器 BSSID 哈希与 SSID，室内 GPS 飘移时一键秒打）；
  - 外勤打卡（允许围栏外打卡但强制填写外勤事由 + 实时水印拍照，自动触发或关联审批）。
- **审批联动闭环**：缺卡补卡、请假、出差、加班全部复用现有 **Flowable 8 流程中心 + APP 表单执行规则**，审批通过后通过事务性可靠事件自动回写对应日期考勤状态与月度汇总。

### 4.2 服务端主导的防作弊与可信校验
| 风险项 | 客户端采集信号 | 服务端硬校验策略 |
| --- | --- | --- |
| **篡改手机时间** | 仅用于界面倒计时参考 | **打卡时间戳 100% 以服务端数据库/应用时钟为准** |
| **虚拟定位 / Fake GPS** | Android `Location.isMock()` / iOS `CLLocation.sourceInformation.isSimulatedBySoftware` + 精度/速度跳变 | 命中模拟定位直接拒绝或标记 `SUSPECTED_MOCK` 留痕审计，禁止静默放行 |
| **设备代打卡** | 设备唯一标识 `deviceId` + 生物识别本地校验（可选） | 支持租户级配置“常用设备绑定”，异常换机打卡需人脸/水印照或主管复核 |
| **抓包重放请求** | 单次 `nonce` + 请求时间戳 + 幂等键 | 服务端校验短窗口防重放与单次打卡幂等去重 |

---

## 五、App Store 与国内应用商店隐私合规红线

定位与 Wi-Fi 采集是苹果审核（Guideline 5.1.1）与工信部/国内安卓应用商店（隐私合规检测）最高频拒审区，必须从架构层强约束：

1. **严禁冷启动索权**：打开 App 时**绝不弹窗申请定位、相机或 Wi-Fi 权限**；仅当用户主动进入“考勤打卡”或点击表单“获取位置”时，先展示清晰的用途说明再拉起系统授权框；
2. **默认仅申请「使用时定位（When In Use）」**：常规打卡完全不需要后台常驻定位；只有当用户在设置中显式开启“进入公司围栏自动提醒打卡”时，才单独申请后台地理围栏权限（`Always` / `ACCESS_BACKGROUND_LOCATION`）并随时允许一键关闭；
3. **Wi-Fi BSSID 最小化采集**：仅在用户当前所在考勤组配置了 Wi-Fi 打卡且点击打卡时读取当前已连接热点的 BSSID（不后台轮询扫描周边 Wi-Fi 列表），仅上传 BSSID 脱敏哈希用于白名单比对；
4. **隐私清单与 SDK 合规初始化**：高德/腾讯定位 SDK 与厂商推送 SDK 必须在用户同意《隐私政策》之后再执行 `init()`（国内应用商店强检测项），iOS 同步声明完整 `PrivacyInfo.xcprivacy`。
