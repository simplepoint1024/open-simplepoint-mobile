package org.simplepoint.mobile.core.qr

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MobileQrRouterTest {

    @Test
    fun parsesSimplePointConnectQrFromWebTopBar() {
        val raw = "simplepoint://connect?server=https%3A%2F%2Fsingle.simplepoint.online%3A8000"
        val action = MobileQrRouter.parse(raw)
        assertEquals(MobileQrAction.ConnectServer("https://single.simplepoint.online:8000"), action)
        assertEquals("https://single.simplepoint.online:8000", MobileQrRouter.extractServerUrl(raw))
    }

    @Test
    fun parsesDirectHttpsServerUrl() {
        val action = MobileQrRouter.parse("https://erp.example.com:8443/dashboard")
        assertEquals(MobileQrAction.ConnectServer("https://erp.example.com:8443"), action)
    }

    @Test
    fun parsesAppPageAndRecordDeepLink() {
        val action = MobileQrRouter.parse("simplepoint://open?route=%2Fapp%2Fruntime%2Fapp-hr%2Fpage-leave%2Frec-42")
        assertEquals(MobileQrAction.OpenAppPage("app-hr", "page-leave", "rec-42"), action)

        val direct = MobileQrRouter.parse("https://erp.example.com/app/runtime/applications/app-1/pages/page-2/records/rec-9")
        assertEquals(MobileQrAction.OpenAppPage("app-1", "page-2", "rec-9"), direct)
    }

    @Test
    fun parsesWorkflowTaskAndInstanceDeepLinks() {
        assertEquals(
            MobileQrAction.OpenWorkflowTask("task-99"),
            MobileQrRouter.parse("simplepoint://open?workflowTaskId=task-99")
        )
        assertEquals(
            MobileQrAction.OpenWorkflowInstance("inst-77"),
            MobileQrRouter.parse("https://erp.example.com/workflow/instances/inst-77")
        )
    }

    @Test
    fun parsesPcWorkbenchAndWorkflowListRoutes() {
        assertEquals(
            MobileQrAction.OpenWorkflowTask("t-88"),
            MobileQrRouter.parseRoutePath("/my/todos?task=t-88")
        )
        assertEquals(
            MobileQrAction.OpenWorkflowInstance("i-55"),
            MobileQrRouter.parseRoutePath("/my/items?instance=i-55")
        )
        assertEquals(
            MobileQrAction.OpenPersonalSection("items", itemId = "item-12"),
            MobileQrRouter.parseRoutePath("/my/items?item=item-12")
        )
        assertEquals(
            MobileQrAction.OpenPersonalSection("todos"),
            MobileQrRouter.parseRoutePath("/my/todos")
        )
        assertEquals(
            MobileQrAction.OpenPersonalSection("messages", itemId = "msg-7"),
            MobileQrRouter.parseRoutePath("/my/messages?id=msg-7")
        )
        assertEquals(
            MobileQrAction.OpenWorkflowTab("COMPLETED"),
            MobileQrRouter.parseRoutePath("/workflow/tasks?view=completed")
        )
        assertEquals(
            MobileQrAction.OpenWorkflowTab("COPIED"),
            MobileQrRouter.parseRoutePath("/workflow/instances?view=copied")
        )
        assertEquals(
            MobileQrAction.OpenPortalView("portal-exec-01"),
            MobileQrRouter.parseRoutePath("/portal/view/portal-exec-01")
        )
        assertEquals(
            MobileQrAction.OpenAnalyticsDashboard("dash-hr-99"),
            MobileQrRouter.parseRoutePath("/app/analytics/view/dash-hr-99")
        )
    }

    @Test
    fun rejectsDisallowedSchemesAndPreservesPlainBarcodes() {
        assertEquals(MobileQrAction.PlainValue("javascript:alert(1)"), MobileQrRouter.parse("javascript:alert(1)"))
        assertNull(MobileQrRouter.extractServerUrl("javascript:alert(1)"))
        assertEquals(MobileQrAction.PlainValue("ASSET-2026-00419"), MobileQrRouter.parse("ASSET-2026-00419"))
    }
}
