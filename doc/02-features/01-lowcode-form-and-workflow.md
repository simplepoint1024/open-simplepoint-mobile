# 低代码表单运行态、审批中心与经营驾驶舱设计

本文档定义 SimplePoint Mobile 的四大高频业务模块架构：**个人工作台、Flowable 流程审批中心、APP 低代码 41 组件运行态与跨应用经营分析驾驶舱**，确保与服务端契约 100% 一致的同时提供一流原生触控体验。

---

## 一、客户端信息架构（4 个核心 Tab）

App 底部导航严格控制在 4 个一级入口（根据服务端 `/common/resources/service-routes` 与发现文档 `capabilities` 动态裁剪，无权模块自动隐藏）：

1. **工作台（Home）**：个人概览（`GET /common/personal/overview`）、紧急待办卡片、跨应用经营驾驶舱快捷入口、考勤打卡入口（Phase 3）、租户工作区切换器；
2. **审批（Workflow）**：待我处理（`pending`）、我已处理（`completed`）、我发起的（`started`）、抄送给我（`copied`）、发起新流程；
3. **应用（Apps）**：按受管导航树展示当前租户已授权的低代码应用与已发布业务页面（自动排除无权限与已下线页面）；
4. **我的（Profile）**：服务器实例切换器（多服务器管理）、通知中心与未读角标、个人事项与归档、语言/外观主题、生物识别解锁、设备推送绑定管理与安全退出登录。

---

## 二、流程审批中心（对接 `/workflow/**`）

### 2.1 核心闭环能力
- **待办/已办卡片流**：对接 `/workflow/tasks/pending`、`/workflow/tasks/completed` 与 `/workflow/instances/{started,copied}`，默认分页 `size=20`，支持按关键字与状态快速筛选；
- **原生审批办理页**：
  - 拉取 `/workflow/tasks/{id}/form` 获取节点绑定表单快照与节点可写字段权限；
  - 上半区以移动端原生表单呈现单据与子表明细（严格按节点字段权限控制只读/可编辑/隐藏/脱敏）；
  - 下半区展示审批进度时间线（`/workflow/instances/{id}/progress`），底部吸底原生操作栏承载「签收 / 通过 / 驳回」（支持手写意见与快捷常用语）；
  - 当命中 APP 审批自动化后置等待态（`simplepoint.form-action-completed`）时，正确展示“自动化处理中”状态而非伪装为已完成。
- **撤回与 1:1 重提**：被驳回或已撤回的实例直接拉取 `/workflow/instances/{id}/resubmission-form` 恢复填报并重提。

---

## 三、APP 低代码 41 组件原生运行态（对接 `/app/runtime/{pageId}/**`）

### 3.1 PC 表单与列表的确定性移动端自动降维（首期免建第二套设计器）
为避免要求实施顾问在 PC 端再维护一套“移动端布局设计”，KMP `core-form-engine` 按确定性规则自动将服务端发布的 `ApplicationFormDocument` 映射为移动端原生视图：

| PC 端模型 | 移动端原生自动映射规则 |
| --- | --- |
| **标准列表（`SimpleTable`）** | 映射为 **原生卡片列表**：复用与 Web `recordCards.ts` 一致的字段优先级（`presentation.listFieldOrder` 前 3–5 个可见字段），首个文本字段作卡片主标题、`recordState` 作右上角语义状态徽标，**`HIDDEN`/`MASKED` 字段不暴露且禁止参与搜索过滤** |
| **`layout.grid@1` / `layout.matrix@1`** | 按行列阅读序自动折叠为 **单列流式表单**（仅保留逻辑分组间距与标题），彻底消除手机端横向挤压 |
| **`layout.group@1`** | 渲染为原生分组卡片（带可折叠标题与分割线） |
| **`layout.tabs@1`** | 渲染为顶部横向滚动分段器（Segmented Control / Scrollable TabRow） |
| **`data.detail@1`（主子表）** | 主表内展示**子表汇总区 + 明细摘要卡片列表**；点击「新增/编辑明细行」弹出原生全屏/半屏 Sheet，**共享同一个宿主表单状态注册表与校验引擎**（绝不建立第二套未提交缓冲区），完整保留聚合版本号与服务端约束 |
| **关联选择（`field.reference@1`）** | 弹出原生搜索选择器 Sheet，支持扫码填入编码搜索；选中后按服务端 `FormReferenceMapping` 规则触发实时展示（`LIVE`）或服务端快照带出预览（`POST /records/preview`） |

### 3.2 41 个版本化表单组件分批交付矩阵

#### 第一批（Phase 2A — 覆盖 ~90% 真实业务单据，36 个组件）

| 类别 | 组件标识 | Android (Compose) / iOS (SwiftUI) 原生映射 |
| --- | --- | --- |
| **布局容器 (6)** | `layout.form@1`、`layout.grid@1`、`layout.group@1`、`layout.tabs@1`、`layout.matrix@1`、`layout.cell@1` | 单列流式容器、分组卡片、横向分段页签 |
| **基础输入 (6)** | `field.text@1`、`field.serial-number@1`、`field.textarea@1`、`field.number@1`、`field.switch@1`、`field.select@1` | 原生输入框（支持扫码图标扩展）、只读流水号徽标、无损十进制数值键盘、原生 Switch、底部 BottomSheet 单选 |
| **日期时刻 (3)** | `field.date@1`、`field.time@1`、`field.datetime@1` | 原生系统日期/时间滚轮或日历弹窗（严格区分日历值与带偏移瞬时时间戳） |
| **组织与权控选择 (4)** | `field.organization@1`、`field.tenant@1`、`field.user@1`、`field.role@1` | 原生面包屑树形选择器、带检索成员/角色 BottomSheet（遵守 `directory` 与 `excludeAdminRoles` 契约） |
| **关联与子表 (2)** | `field.reference@1`、`data.detail@1` | 关联搜索 Sheet + 引用映射预览；子表卡片列表 + 二级编辑 Sheet |
| **附件拍照 (1)** | `field.attachment@1` | 系统相机拍照 / 相册 / 文档选择器；走服务端代理上传与 `?w=256|512` 鉴权缩略图预览（严禁依赖预签名 URL） |
| **展示类 (7)** | `display.text@1`、`display.divider@1`、`display.image@1`、`display.alert@1`、`display.progress@1`、`display.icon@1`、`display.markdown@1` | 原生排版、语义提示条、安全受限 Markdown 渲染（禁用原始 HTML 与不安全 URL Scheme） |
| **表单动作 (7)** | `action.save@1`、`action.submit@1`、`action.reset@1`、`action.open-dialog@1`、`action.open-drawer@1`、`action.close@1`、`action.apply@1` | 底部吸底主次动作栏、原生 AlertDialog / ModalBottomSheet 子场景导航 |

#### 第二批（Phase 2B — 扩展与长尾组件，5 个组件）
- `field.rating@1`（原生星级触控组件）
- `field.cascader@1`（原生多级联选 BottomSheet，最多 6 层）
- `field.transfer@1`（原生双列/多选标签选择 Sheet）
- `field.json@1`（格式化只读预览 + 结构化文本编辑弹窗）
- `field.schedule-rule@1`（移动端只读人性化周期摘要 + 简化模式编辑；复杂 Cron 提示前往桌面端精调）
- **安全降级红线**：在第一批尚未适配的组件或未来服务端新增的未知版本组件遇到时，页面绝不崩溃或静默丢字段，统一展示受控只读摘要并明确提示“请在桌面端编辑此字段”。

### 3.3 KMP 共享表单内核与三端防漂移 Golden Tests
`shared/form` 统一承载以下纯逻辑，**彻底杜绝 Android/iOS 各自实现导致的行为分歧**：
1. **条件联动引擎**：完整实现 13 种运算符、6 种效果（`SHOW`/`HIDE`/`ENABLE`/`DISABLE`/`REQUIRE`/`OPTIONAL`）及 `compareFieldId` 字段间动态比较；
2. **写策略与列权限交集**：计算 `FormFieldWritePolicy`（`EDITABLE`/`CREATE_ONLY`/`UNTIL_SUBMITTED`）与服务端 `FieldScope` 交集；
3. **无回溯校验与聚合约束**：Unicode 码点长度计数、RE2 风格正则预检（服务端仍为最终裁决）、8 类跨字段与子表约束（`RANGE`/`AFTER`/`COMPARE`/`DETAIL_COUNT`/`DETAIL_RANGE`/`DETAIL_SUM`/`NO_OVERLAP`/`RELATION_LIMIT`）；
4. **服务端试算联动**：编辑计算字段或关联字段时防抖调用 `POST /app/runtime/{pageId}/records/preview` 获取服务端精确 38 位公式与值映射结果；
5. **Golden Test 门禁**：[`contracts/golden/form-conditions-v1.json`](../../contracts/golden/form-conditions-v1.json) 随表单演进同步扩充，在 CI 中由 KMP `commonTest` 强制验证。

---

## 四、跨应用经营分析驾驶舱（对接 `/app/analytics`）

- **KPI 指标卡**：2 列原生网格布局，自动渲染语义色调（`PRIMARY`/`SUCCESS`/`WARNING`/`DANGER`/`INFO`）与单位后缀；
- **维度分布（`BREAKDOWN`）**：原生水平条形占比图/环形图（Compose Canvas / Swift Charts），展示服务端解析后的人类可读业务标签；
- **预警台账（`ALERT_LIST`）**：高优先级异常卡片流，点击“进入台账”一键钻取至对应已发布低代码运行态页面；
- **Fail-Closed 权限隔离**：若某组件返回 `accessible=false`，移动端与 Web 一致隐藏数值并展示无权占位，绝不阻断其余有权限组件渲染。
