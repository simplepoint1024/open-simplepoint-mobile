package org.simplepoint.mobile.android.ui.apps

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.PrecisionManufacturing
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.abs

data class AppTileVisual(
    val icon: ImageVector,
    val tintLight: Color,
    val containerLight: Color,
    val tintDark: Color,
    val containerDark: Color
)

private data class AccentSwatch(
    val tintLight: Color,
    val containerLight: Color,
    val tintDark: Color,
    val containerDark: Color
)

/**
 * Resolves SimplePoint Web Ant Design icon names (from `@simplepoint/shared/types/icon`) and
 * semantic Chinese/English app titles into crisp native Material Icons with harmonious enterprise
 * tile colors matching both Classic Blue and Google Material 3 light/dark themes.
 */
object SimplePointAppIcons {

    private val SWATCHES = listOf(
        // Cobalt Enterprise Blue
        AccentSwatch(Color(0xFF1677FF), Color(0xFFEAF3FF), Color(0xFF69B1FF), Color(0xFF142A45)),
        // Emerald Teal
        AccentSwatch(Color(0xFF0F9D58), Color(0xFFE7F6EE), Color(0xFF5CD693), Color(0xFF133322)),
        // Indigo Violet
        AccentSwatch(Color(0xFF5B5CE6), Color(0xFFEEEEFC), Color(0xFFA2A3FF), Color(0xFF21204A)),
        // Warm Amber
        AccentSwatch(Color(0xFFD97706), Color(0xFFFEF3E2), Color(0xFFFFB74D), Color(0xFF3E290F)),
        // Cyan Sky
        AccentSwatch(Color(0xFF0891B2), Color(0xFFE6F7FB), Color(0xFF4DD0E1), Color(0xFF10303B)),
        // Coral Orange
        AccentSwatch(Color(0xFFEA580C), Color(0xFFFFEFE6), Color(0xFFFF8A65), Color(0xFF402013)),
        // Rose Berry
        AccentSwatch(Color(0xFFE11D48), Color(0xFFFDECEF), Color(0xFFF472B6), Color(0xFF3F1625)),
        // Slate Teal
        AccentSwatch(Color(0xFF3367D6), Color(0xFFE8F0FE), Color(0xFF8AB4F8), Color(0xFF1A2942))
    )

    fun resolve(iconName: String?, title: String, stableKey: String): AppTileVisual {
        val explicit = iconName?.trim()?.takeIf { it.isNotEmpty() }
        val normalizedExplicit = explicit
            ?.removeSuffix("Outlined")
            ?.removeSuffix("Filled")
            ?.removeSuffix("TwoTone")
            ?.lowercase()

        // Default auto-generated FormPageResourceCoordinator icon is "AppstoreOutlined":
        // if an explicit non-default icon was authored, honor it first; otherwise enrich with
        // semantic title cues so pages don't all render identical grid icons.
        val icon: ImageVector = if (normalizedExplicit != null && normalizedExplicit != "appstore") {
            mapAntIconName(normalizedExplicit) ?: inferIconFromTitle(title) ?: Icons.Outlined.GridView
        } else {
            inferIconFromTitle(title) ?: Icons.Outlined.GridView
        }

        val swatch = SWATCHES[abs(stableKey.hashCode()) % SWATCHES.size]
        return AppTileVisual(
            icon = icon,
            tintLight = swatch.tintLight,
            containerLight = swatch.containerLight,
            tintDark = swatch.tintDark,
            containerDark = swatch.containerDark
        )
    }

    private fun mapAntIconName(normalized: String): ImageVector? = when (normalized) {
        "aim" -> Icons.Outlined.MyLocation
        "apartment", "bank" -> Icons.Outlined.Business
        "api" -> Icons.Outlined.Api
        "appstore", "layout" -> Icons.Outlined.GridView
        "audit", "solution" -> Icons.AutoMirrored.Outlined.FactCheck
        "bell", "notification" -> Icons.Outlined.Notifications
        "book", "read" -> Icons.Outlined.Book
        "branches", "fork", "partition", "nodeindex" -> Icons.Outlined.AccountTree
        "bug" -> Icons.Outlined.BugReport
        "bulb" -> Icons.Outlined.Lightbulb
        "calculator" -> Icons.Outlined.Calculate
        "calendar" -> Icons.Outlined.CalendarMonth
        "carryout", "schedule" -> Icons.Outlined.EventAvailable
        "checkcircle", "checksquare", "check" -> Icons.Outlined.CheckCircle
        "clockcircle", "fieldtime" -> Icons.Outlined.Schedule
        "cloud", "cloudserver", "clouddownload", "cloudupload", "cloudsync" -> Icons.Outlined.Cloud
        "cluster", "deploymentunit" -> Icons.Outlined.Hub
        "code" -> Icons.Outlined.Code
        "comment" -> Icons.AutoMirrored.Outlined.Comment
        "compass" -> Icons.Outlined.Explore
        "contacts", "idcard" -> Icons.Outlined.Badge
        "container", "gold", "inbox" -> Icons.Outlined.Inventory2
        "control", "setting" -> Icons.Outlined.Settings
        "creditcard" -> Icons.Outlined.CreditCard
        "dashboard" -> Icons.Outlined.Dashboard
        "database" -> Icons.Outlined.Storage
        "desktop", "monitor" -> Icons.Outlined.DesktopWindows
        "dollar", "moneycollect", "paycircle", "accountbook", "wallet" -> Icons.Outlined.AccountBalanceWallet
        "edit", "form" -> Icons.Outlined.EditNote
        "experiment" -> Icons.Outlined.Science
        "file", "filetext", "filemarkdown", "filesearch", "profile", "snippets" -> Icons.Outlined.Description
        "folder", "folderadd" -> Icons.Outlined.Folder
        "folderopen" -> Icons.Outlined.FolderOpen
        "global" -> Icons.Outlined.Public
        "group", "team", "usergroupadd" -> Icons.Outlined.Groups
        "history" -> Icons.Outlined.History
        "home" -> Icons.Outlined.Home
        "key" -> Icons.Outlined.Key
        "link" -> Icons.Outlined.Link
        "lock" -> Icons.Outlined.Lock
        "mail" -> Icons.Outlined.Email
        "message" -> Icons.Outlined.Forum
        "mobile", "tablet" -> Icons.Outlined.Devices
        "orderedlist", "unorderedlist", "alignleft" -> Icons.AutoMirrored.Outlined.FormatListBulleted
        "paperclip" -> Icons.Outlined.AttachFile
        "phone" -> Icons.Outlined.Phone
        "picture" -> Icons.Outlined.PhotoLibrary
        "piechart" -> Icons.Outlined.PieChart
        "barchart", "linechart", "areachart", "fund" -> Icons.Outlined.BarChart
        "printer" -> Icons.Outlined.Print
        "project" -> Icons.AutoMirrored.Outlined.Assignment
        "robot" -> Icons.Outlined.SmartToy
        "rocket", "thunderbolt" -> Icons.Outlined.RocketLaunch
        "safety", "safetycertificate", "securityscan" -> Icons.Outlined.VerifiedUser
        "search" -> Icons.Outlined.Search
        "send" -> Icons.AutoMirrored.Outlined.Send
        "shop" -> Icons.Outlined.Storefront
        "shopping" -> Icons.Outlined.ShoppingBag
        "shoppingcart" -> Icons.Outlined.ShoppingCart
        "star" -> Icons.Outlined.Star
        "table" -> Icons.Outlined.TableChart
        "tool" -> Icons.Outlined.Build
        "translation" -> Icons.Outlined.Translate
        "user", "useradd", "userswitch" -> Icons.Outlined.Person
        else -> null
    }

    private fun inferIconFromTitle(title: String): ImageVector? {
        val t = title.lowercase()
        return when {
            t.containsAny("采购", "订单", "下单", "订购", "商城", "purchase", "order") -> Icons.Outlined.ShoppingCart
            t.containsAny("商品", "产品", "物料", "sku", "product", "goods") -> Icons.Outlined.ShoppingBag
            t.containsAny("仓库", "库存", "入库", "出库", "物资", "盘点", "inventory", "warehouse") -> Icons.Outlined.Inventory2
            t.containsAny("物流", "发货", "运输", "配送", "快递", "shipping", "delivery") -> Icons.Outlined.LocalShipping
            t.containsAny("客户", "线索", "商机", "crm", "联系人", "拜访", "customer", "client") -> Icons.Outlined.Contacts
            t.containsAny("供应商", "门店", "店铺", "渠道", "经销商", "vendor", "store") -> Icons.Outlined.Storefront
            t.containsAny("财务", "报销", "费用", "付款", "收款", "预算", "资金", "薪资", "工资", "finance", "expense") -> Icons.Outlined.AccountBalanceWallet
            t.containsAny("发票", "账单", "结算", "对账", "凭证", "invoice", "billing") -> Icons.AutoMirrored.Outlined.ReceiptLong
            t.containsAny("银行", "账户", "税务", "税务", "bank", "tax") -> Icons.Outlined.AccountBalance
            t.containsAny("支付", "打款", "payment") -> Icons.Outlined.Payments
            t.containsAny("合同", "协议", "用印", "法务", "contract", "legal") -> Icons.Outlined.Description
            t.containsAny("员工", "人事", "入职", "离职", "花名册", "人力", "组织", "部门", "hr", "employee") -> Icons.Outlined.Groups
            t.containsAny("考勤", "打卡", "请假", "加班", "休假", "排班", "外勤", "出差", "attendance", "leave") -> Icons.Outlined.EventAvailable
            t.containsAny("日程", "会议", "日历", "预约", "calendar", "meeting") -> Icons.Outlined.CalendarMonth
            t.containsAny("审批", "审核", "流程", "申请", "approval", "workflow") -> Icons.AutoMirrored.Outlined.FactCheck
            t.containsAny("项目", "任务", "工单", "计划", "里程碑", "project", "task", "ticket") -> Icons.AutoMirrored.Outlined.Assignment
            t.containsAny("报表", "统计", "分析", "指标", "看板", "驾驶舱", "report", "analytics", "bi") -> Icons.Outlined.Assessment
            t.containsAny("资产", "设备", "巡检", "维保", "报修", "生产", "制造", "asset", "device") -> Icons.Outlined.PrecisionManufacturing
            t.containsAny("公告", "通知", "新闻", "活动", "宣传", "notice", "announcement") -> Icons.Outlined.Campaign
            t.containsAny("档案", "文档", "知识", "资料", "文件", "doc", "wiki") -> Icons.Outlined.FolderOpen
            t.containsAny("办公", "行政", "用车", "物品", "领用", "office", "admin") -> Icons.Outlined.Work
            t.containsAny("定位", "地图", "签到", "位置", "location", "map") -> Icons.Outlined.MyLocation
            t.containsAny("质量", "质检", "验收", "完成", "qa", "quality") -> Icons.Outlined.TaskAlt
            t.containsAny("台账", "明细", "清单", "汇总", "ledger", "table") -> Icons.Outlined.TableChart
            t.containsAny("填报", "表单", "登记", "记录", "form") -> Icons.Outlined.EditNote
            else -> null
        }
    }

    private fun String.containsAny(vararg keywords: String): Boolean =
        keywords.any { this.contains(it) }
}
