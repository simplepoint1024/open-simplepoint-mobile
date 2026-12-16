package org.simplepoint.mobile.feature.portal

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

class PortalModelsTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun localizedTextResolvesLocalePrefixAndFallback() {
        val text = PortalLocalizedText(
            defaultValue = "高管经营门户",
            defaultLocale = "zh-CN",
            translations = mapOf("zh-CN" to "高管经营门户", "en-US" to "Executive Cockpit Portal")
        )
        assertEquals("Executive Cockpit Portal", text.resolve("en-US"))
        assertEquals("Executive Cockpit Portal", text.resolve("en"))
        assertEquals("高管经营门户", text.resolve("zh-CN"))
        assertEquals("高管经营门户", text.resolve("ja-JP"))
    }

    @Test
    fun safePortalUrlAcceptsInternalAndHttpsAndRejectsUnsafeSchemes() {
        assertTrue(isSafePortalUrl("/app/analytics"))
        assertTrue(isSafePortalUrl("https://docs.nebula.example/handbook"))
        assertFalse(isSafePortalUrl("javascript:alert(1)"))
        assertFalse(isSafePortalUrl("data:text/html,<script>alert(1)</script>"))
        assertFalse(isSafePortalUrl("//evil.example.com"))
    }

    @Test
    fun mobileWidgetsSortByMobileOrderAndFilterInvisibleBlocks() {
        val raw = """
            {
              "activePortal": { "id": "p1", "code": "portal_exec", "name": "高管门户", "priority": 100 },
              "availablePortals": [
                { "id": "p1", "code": "portal_exec", "name": "高管门户", "priority": 100 },
                { "id": "p2", "code": "portal_default", "name": "全员门户", "priority": 10 }
              ],
              "effectiveDocument": {
                "contractVersion": "portal.v1",
                "widgets": [
                  { "instanceId": "w_cal", "widgetType": "platform.local-context", "title": "日历", "mobile": { "visible": false, "order": 1 } },
                  { "instanceId": "w_kpi", "widgetType": "analytics.dashboard", "title": "经营驾驶舱", "mobile": { "visible": true, "order": 2 } },
                  { "instanceId": "w_welcome", "widgetType": "platform.welcome", "title": "欢迎", "locked": true, "mobile": { "visible": true, "order": 0 } }
                ]
              }
            }
        """.trimIndent()
        val bundle = json.decodeFromString(ActivePortalBundle.serializer(), raw)
        val state = PortalUiState(bundle = bundle)
        val ordered = state.orderedMobileWidgets()
        assertEquals(listOf("w_welcome", "w_kpi"), ordered.map { it.instanceId })
    }

    @Test
    fun v2WidgetConfigsParseVisibilityTabsBannersDocsAndMetricAggregation() {
        val raw = """
            {
              "instanceId": "w_tabs_1",
              "widgetType": "layout.tabs",
              "title": "经营视角",
              "refreshIntervalSeconds": 60,
              "visibility": {
                "roleAuthorities": ["ROLE_EXEC"],
                "departmentIds": ["dept-1"],
                "includeSubDepartments": true
              },
              "config": {
                "tabs": [
                  { "tabId": "t_kpi", "title": "合同额", "widgetType": "app.metric-card", "config": { "applicationId": "a1", "pageId": "p1" } },
                  { "tabId": "t_nested", "title": "非法嵌套", "widgetType": "layout.tabs", "config": {} }
                ],
                "slides": [
                  { "slideId": "s1", "title": "Q4 经营冲刺", "linkUrl": "https://portal.example.com/q4" },
                  { "slideId": "s2", "title": "XSS测试", "linkUrl": "javascript:alert(1)" }
                ],
                "items": [
                  { "docId": "d1", "title": "差旅制度", "objectId": "obj-101" },
                  { "docId": "d2", "title": "危险链接", "url": "javascript:void(0)" }
                ]
              }
            }
        """.trimIndent()
        val widget = json.decodeFromString(PortalWidgetInstance.serializer(), raw)
        assertEquals(60, widget.refreshIntervalSeconds)
        assertEquals(listOf("ROLE_EXEC"), widget.visibility?.roleAuthorities)
        val tabs = widget.tabItems("zh-CN")
        assertEquals(1, tabs.size, "nested layout.tabs must be stripped")
        assertEquals("t_kpi", tabs.first().tabId)

        val slides = widget.bannerSlides("zh-CN")
        assertEquals(2, slides.size)
        assertEquals("https://portal.example.com/q4", slides[0].linkUrl)
        assertEquals(null, slides[1].linkUrl, "unsafe slide link must be stripped")

        val docs = widget.featuredDocs("zh-CN")
        assertEquals("/common/storage/objects/obj-101/download", docs[0].url)
        assertEquals(null, docs[1].url, "unsafe doc URL must be stripped")

        val sum = computePortalMetricValue(
            aggregation = "SUM",
            total = 2L,
            records = listOf(
                PortalFormRecordViewDto("r1", kotlinx.serialization.json.buildJsonObject {
                    put("amount", kotlinx.serialization.json.JsonPrimitive(12500))
                }),
                PortalFormRecordViewDto("r2", kotlinx.serialization.json.buildJsonObject {
                    put("amount", kotlinx.serialization.json.JsonPrimitive(7500))
                })
            ),
            metricFieldId = "amount"
        )
        assertEquals(20000.0, sum)
        assertEquals("¥20,000", formatPortalMetricValue(sum, prefix = "¥"))
    }

    @Test
    fun capabilitiesAndSystemScopeSortingMatchPcContract() {
        val sorted = org.simplepoint.mobile.feature.workspace.WorkspaceStore.sortTenants(
            listOf(
                org.simplepoint.mobile.feature.workspace.CurrentTenant("p-1", "个人空间", "PERSONAL"),
                org.simplepoint.mobile.feature.workspace.CurrentTenant("org-1", "示例组织", "ORGANIZATION"),
                org.simplepoint.mobile.feature.workspace.CurrentTenant("__platform__", "平台工作台", "PLATFORM"),
                org.simplepoint.mobile.feature.workspace.CurrentTenant("__system__", "系统工作台", "SYSTEM")
            )
        )
        assertEquals(listOf("SYSTEM", "PLATFORM", "ORGANIZATION", "PERSONAL"), sorted.map { it.tenantType })
        assertEquals(org.simplepoint.mobile.core.auth.WorkspaceScopeType.SYSTEM, sorted.first().toScopeType())

        val bundle = ActivePortalBundle(
            scopeType = "SYSTEM",
            activePortal = PortalSwitchOption(id = "p1", scopeType = "SYSTEM", code = "sys_ops", name = "运维门户"),
            availablePortals = listOf(
                PortalSwitchOption(id = "p1", scopeType = "SYSTEM", code = "sys_ops", name = "运维门户"),
                PortalSwitchOption(id = "p2", scopeType = "SYSTEM", code = "sys_sec", name = "安全门户")
            ),
            canCustomize = true,
            capabilities = PortalCapabilities(
                scopeType = "SYSTEM",
                runtimeSwitch = false,
                runtimeCustomize = true,
                runtimeReset = false
            )
        )
        assertEquals(false, bundle.effectiveCanSwitch)
        assertEquals(true, bundle.effectiveCanCustomize)
        assertEquals(false, bundle.effectiveCanReset)
    }
}
