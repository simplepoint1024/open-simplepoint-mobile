package org.simplepoint.mobile.feature.analytics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.simplepoint.mobile.core.auth.AuthSessionTokens
import org.simplepoint.mobile.core.auth.InMemorySecureTokenStore
import org.simplepoint.mobile.core.auth.OAuth2PkceCoordinator
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.auth.WorkspaceScopeType
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.MobileEndpointCatalog
import org.simplepoint.mobile.core.server.MobileOAuthMetadata
import org.simplepoint.mobile.core.server.MobileServerCapabilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnalyticsStoreTest {

    private val fixedClock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_700_000_000_000L)
    }

    private fun discovery(): MobileDiscoveryDocument = MobileDiscoveryDocument(
        schemaVersion = "1",
        serverId = "sp-1",
        serverName = "SimplePoint",
        deploymentMode = "gateway",
        apiBaseUrl = "https://erp.example.com",
        oauth = MobileOAuthMetadata(
            issuer = "https://erp.example.com",
            authorizationEndpoint = "https://erp.example.com/oauth2/authorize",
            tokenEndpoint = "https://erp.example.com/oauth2/token",
            revocationEndpoint = "https://erp.example.com/oauth2/revoke",
            userInfoEndpoint = "https://erp.example.com/userinfo",
            jwksUri = "https://erp.example.com/oauth2/jwks",
            clientId = "simplepoint-mobile",
            redirectUri = "simplepoint://oauth/callback",
            postLogoutRedirectUri = "simplepoint://oauth/logout",
            scopes = listOf("openid", "profile"),
            pkceRequired = true,
            pkceCodeChallengeMethod = "S256",
            refreshTokenRotation = true
        ),
        endpoints = MobileEndpointCatalog(
            serviceRoutes = "/common/resources/service-routes",
            personalOverview = "/common/personal/overview",
            notificationsInbox = "/common/notifications/inbox",
            notificationsStream = "/common/notifications/stream",
            mobileDevices = "/common/notifications/devices",
            workflowPending = "/workflow/tasks/pending",
            workflowCompleted = "/workflow/tasks/completed",
            analytics = "/app/analytics"
        ),
        capabilities = MobileServerCapabilities(true, true, true, true, true, true, true),
        minSupportedAppVersion = "1.0.0"
    )

    @Test
    fun evaluatesAllSixWidgetKindsNullableSectionUnknownFallbackAndDateRangePresets() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val disc = discovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = disc.serverId,
                accessToken = "AT_OK",
                refreshToken = "RT_OK",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )

        val seenDateRanges = mutableListOf<String>()
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        val mockHttp = HttpClient(MockEngine { req ->
            when (req.url.encodedPath) {
                "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                "/app/analytics/dashboards" ->
                    respond("""[{"id":"d-exec","code":"exec","name":"经营驾驶舱","sortOrder":1}]""", HttpStatusCode.OK, jsonHeaders)
                "/app/analytics/dashboards/d-exec/evaluate" -> {
                    val bodyText = req.body.toByteArray().decodeToString()
                    val parsed = Json.decodeFromString(JsonObject.serializer(), bodyText)
                    seenDateRanges.add(parsed["dateRange"]?.jsonPrimitive?.content.orEmpty())
                    respond(
                        """{
                            "dashboardId":"d-exec",
                            "code":"exec",
                            "name":"经营驾驶舱",
                            "description":"跨应用核心指标与预警",
                            "evaluatedAt":"2026-12-15T08:00:00Z",
                            "widgets":[
                                {"widgetId":"sec-1","title":"销售与营收","subtitle":"实时统计","kind":"SECTION","applicationId":null,"pageId":null,"span":24,"tone":"PRIMARY","accessible":true},
                                {"widgetId":"kpi-1","title":"合同总额","kind":"KPI","chartType":"SPARKLINE","timeGranularity":"DAY","applicationId":"app-1","pageId":"page-1","applicationName":"CRM","pageName":"合同","span":6,"tone":"PRIMARY","accessible":true,"value":125000.50,"unit":"元","buckets":[{"key":"2026-12-13","label":"12-13","count":2,"value":40000},{"key":"2026-12-14","label":"12-14","count":3,"value":85000.50}]},
                                {"widgetId":"gauge-1","title":"季度目标达成","kind":"GAUGE","chartType":"RING","applicationId":"app-1","pageId":"page-1","span":6,"tone":"SUCCESS","accessible":true,"value":75,"targetValue":100,"unit":"%"},
                                {"widgetId":"gauge-secret","title":"保密利润目标","kind":"GAUGE","chartType":"GAUGE","applicationId":"app-2","pageId":"page-2","span":6,"tone":"DANGER","accessible":false,"errorReason":"无权限","value":999,"targetValue":1000},
                                {"widgetId":"trend-1","title":"月度回款趋势","kind":"TREND","chartType":"AREA","timeGranularity":"MONTH","applicationId":"app-1","pageId":"page-1","span":12,"tone":"PRIMARY","accessible":true,"buckets":[{"key":"2026-10","label":"10月","count":5,"value":30000},{"key":"2026-11","label":"11月","count":7,"value":55000}]},
                                {"widgetId":"brk-1","title":"按部门分布","kind":"BREAKDOWN","chartType":"DONUT","applicationId":"app-1","pageId":"page-1","span":12,"tone":"DEFAULT","accessible":true,"buckets":[{"key":"rd","label":"研发部","count":10,"value":10,"share":0.625},{"key":"ops","label":"运营部","count":6,"value":6,"share":0.375}]},
                                {"widgetId":"alert-1","title":"即将到期合同","kind":"ALERT_LIST","applicationId":"app-1","pageId":"page-1","span":24,"tone":"WARNING","accessible":true,"columns":[{"fieldId":"name","label":"合同名称","type":"STRING"},{"fieldId":"due_date","label":"到期日","type":"DATE"}],"rows":[{"name":"华东年框","due_date":"2026-12-31"}]},
                                {"widgetId":"future-1","title":"未来热力图","kind":"HEATMAP_V9","chartType":"SUPER_HEATMAP","applicationId":"app-1","pageId":"page-1","span":24,"accessible":true}
                            ]
                        }""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                }
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            }
        })

        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth)
        val store = AnalyticsStore(api)
        val ctx = TenantWorkspaceContext("sp-1", "u-1", WorkspaceScopeType.TENANT, "t-1", "r-1")

        store.loadDashboards(disc, ctx)
        val eval = store.state.value.evaluation
        assertNotNull(eval)
        assertEquals(8, eval.widgets.size)
        assertEquals(listOf("ALL"), seenDateRanges)

        val section = eval.widgets[0]
        assertEquals(AnalyticsWidgetKind.SECTION, section.kind)
        assertNull(section.applicationId)
        assertNull(section.pageId)
        assertEquals("实时统计", section.subtitle)

        val kpi = eval.widgets[1]
        assertEquals(AnalyticsChartType.SPARKLINE, kpi.chartType)
        assertEquals("125000.50 元", kpi.formattedMetricValue)
        assertEquals(2, kpi.buckets.size)

        val gauge = eval.widgets[2]
        assertEquals(AnalyticsWidgetKind.GAUGE, gauge.kind)
        assertEquals(AnalyticsChartType.RING, gauge.chartType)
        assertEquals(75, gauge.targetPercentInt)
        assertEquals(0.75f, gauge.targetProgressFraction)
        assertEquals("100 %", gauge.formattedTargetValue)

        // Fail-Closed GAUGE never leaks actual/target figures
        val secretGauge = eval.widgets[3]
        assertFalse(secretGauge.accessible)
        assertEquals("—", secretGauge.formattedMetricValue)
        assertNull(secretGauge.formattedTargetValue)
        assertEquals(0, secretGauge.targetPercentInt)

        val trend = eval.widgets[4]
        assertEquals(AnalyticsWidgetKind.TREND, trend.kind)
        assertEquals(AnalyticsChartType.AREA, trend.chartType)
        assertEquals(AnalyticsTimeGranularity.MONTH, trend.timeGranularity)
        assertEquals(2, trend.buckets.size)

        val breakdown = eval.widgets[5]
        assertEquals(AnalyticsChartType.DONUT, breakdown.chartType)
        assertEquals(0.625f, breakdown.buckets.first().shareFraction)

        val alert = eval.widgets[6]
        assertEquals("2026-12-31", alert.cellText(alert.rows.first(), "due_date", "DATE"))

        // Future unknown widget kinds & chart types degrade cleanly instead of throwing
        val future = eval.widgets[7]
        assertEquals(AnalyticsWidgetKind.UNKNOWN, future.kind)
        assertEquals(AnalyticsChartType.UNKNOWN, future.chartType)

        // Switching DateRangePreset sends exact preset in POST body
        store.selectDateRange(disc, ctx, AnalyticsDateRangePreset.LAST_30_DAYS)
        assertEquals(AnalyticsDateRangePreset.LAST_30_DAYS, store.state.value.activeDateRange)
        assertEquals(listOf("ALL", "LAST_30_DAYS"), seenDateRanges)
    }
}
