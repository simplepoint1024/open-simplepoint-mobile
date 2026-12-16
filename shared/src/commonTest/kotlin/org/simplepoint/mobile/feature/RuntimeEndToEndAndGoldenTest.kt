package org.simplepoint.mobile.feature

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.json.Json
import org.simplepoint.mobile.SimplePointMobileRuntime
import org.simplepoint.mobile.core.auth.AuthSessionState
import org.simplepoint.mobile.core.auth.AuthSessionTokens
import org.simplepoint.mobile.core.auth.InMemorySecureTokenStore
import org.simplepoint.mobile.core.design.AppearancePreference
import org.simplepoint.mobile.core.design.AppearancePreset
import org.simplepoint.mobile.core.design.ThemeMode
import org.simplepoint.mobile.core.i18n.LocalizedText
import org.simplepoint.mobile.core.push.MobileDestination
import org.simplepoint.mobile.core.push.MobilePlatform
import org.simplepoint.mobile.core.push.MobilePushChannel
import org.simplepoint.mobile.core.push.PushDeepLinkRouter
import org.simplepoint.mobile.core.push.PushDeepLinkTarget
import org.simplepoint.mobile.core.push.RegisterDeviceRequest
import org.simplepoint.mobile.core.server.InMemoryServerProfileStore
import org.simplepoint.mobile.core.server.ServerDiscoveryResult
import org.simplepoint.mobile.feature.analytics.AnalyticsWidgetKind
import org.simplepoint.mobile.feature.workflow.WorkflowListTab
import org.simplepoint.mobile.feature.workspace.MobileRouteFilter
import org.simplepoint.mobile.feature.workspace.MobileTab
import org.simplepoint.mobile.feature.workspace.RouteNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RuntimeEndToEndAndGoldenTest {

    private val fixedClock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_700_000_000_000L)
    }

    private fun discoveryJson(serverId: String, name: String, baseUrl: String): String = """
        {
          "schemaVersion": "1",
          "serverId": "$serverId",
          "serverName": "$name",
          "deploymentMode": "gateway",
          "apiBaseUrl": "$baseUrl",
          "oauth": {
            "issuer": "$baseUrl",
            "authorizationEndpoint": "$baseUrl/oauth2/authorize",
            "tokenEndpoint": "$baseUrl/oauth2/token",
            "revocationEndpoint": "$baseUrl/oauth2/revoke",
            "userInfoEndpoint": "$baseUrl/userinfo",
            "jwksUri": "$baseUrl/oauth2/jwks",
            "clientId": "simplepoint-mobile",
            "redirectUri": "simplepoint://oauth/callback",
            "postLogoutRedirectUri": "simplepoint://oauth/logout",
            "scopes": ["openid", "profile", "roles", "tenant"],
            "pkceRequired": true,
            "pkceCodeChallengeMethod": "S256",
            "refreshTokenRotation": true
          },
          "endpoints": {
            "serviceRoutes": "/common/resources/service-routes",
            "personalOverview": "/common/personal/overview",
            "notificationsInbox": "/common/notifications/inbox",
            "notificationsStream": "/common/notifications/stream",
            "mobileDevices": "/common/notifications/devices",
            "workflowPending": "/workflow/tasks/pending",
            "workflowCompleted": "/workflow/tasks/completed",
            "analytics": "/app/analytics"
          },
          "capabilities": {
            "bearerApi": true,
            "workflow": true,
            "lowcodeForms": true,
            "analytics": true,
            "notifications": true,
            "mobilePush": true,
            "attendance": false
          },
          "minSupportedAppVersion": "1.0.0"
        }
    """.trimIndent()

    @Test
    fun mobileRouteFilterStripsAllPcAdminAndDesignerRoutes() {
        val routes = listOf(
            RouteNode(id = "1", title = "系统管理", path = "/system/users"),
            RouteNode(id = "2", title = "DNA SQL 控制台", path = "/dna/workbench"),
            RouteNode(id = "3", title = "审计日志", path = "/auditing/logs"),
            RouteNode(id = "4", title = "表单设计器", path = "/app/designer/form-1"),
            RouteNode(id = "5", title = "流程定义管理", path = "/workflow/definitions"),
            RouteNode(
                id = "6",
                title = "行政办公",
                path = "",
                children = listOf(
                    RouteNode(id = "6-1", title = "采购申请", path = "/app/runtime/purchase-page"),
                    RouteNode(id = "6-2", title = "差旅报销", path = "/apps/travel-expense")
                )
            )
        )
        val apps = MobileRouteFilter.extractPublishedAppEntries(routes)
        assertEquals(2, apps.size)
        assertEquals(listOf("采购申请", "差旅报销"), apps.map { it.title })
        assertEquals("行政办公", apps.first().groupTitle)
        assertFalse(MobileRouteFilter.isPublishedBusinessAppRoute("/app/designer/1"))
        assertFalse(MobileRouteFilter.isPublishedBusinessAppRoute("/dna/datasources"))
    }

    @Test
    fun mobileRouteFilterPreservesMultiLevelMenuHierarchyAndLocalizedLabels() {
        val routes = listOf(
            RouteNode(
                code = "erp.root",
                name = "ERP 业务",
                label = "ERP 业务",
                title = "menu.erp.root",
                type = "MODULE",
                path = "/app",
                routeKind = "submenu",
                sort = 20,
                children = listOf(
                    RouteNode(
                        code = "erp.supply",
                        name = "采购管理",
                        label = "采购管理",
                        type = "GROUP",
                        routeKind = "group",
                        sort = 20,
                        children = listOf(
                            RouteNode(
                                code = "erp.po",
                                name = "采购订单",
                                label = "采购订单",
                                title = "menu.erp.po",
                                icon = "ShoppingCartOutlined",
                                path = "/app/runtime/app-erp/page-po",
                                sort = 2
                            ),
                            RouteNode(
                                code = "erp.vendor",
                                name = "供应商",
                                nameLocalization = LocalizedText(
                                    defaultValue = "Supplier",
                                    translations = mapOf("zh-CN" to "供应商档案")
                                ),
                                icon = "ShopOutlined",
                                path = "/app/runtime/app-erp/page-vendor",
                                sort = 1
                            ),
                            RouteNode(
                                code = "erp.disabled",
                                name = "已下线表单",
                                path = "/app/runtime/app-erp/page-off",
                                disabled = true
                            )
                        )
                    ),
                    RouteNode(
                        code = "erp.direct",
                        name = "经营快报",
                        label = "经营快报",
                        icon = "BarChartOutlined",
                        path = "/app/runtime/app-erp/page-brief",
                        sort = 10
                    )
                )
            ),
            RouteNode(
                code = "hr.root",
                name = "人事行政",
                label = "人事行政",
                type = "GROUP",
                sort = 10,
                children = listOf(
                    RouteNode(
                        code = "hr.leave",
                        name = "请假申请",
                        icon = "CalendarOutlined",
                        path = "/app/runtime/app-hr/page-leave",
                        sort = 1
                    )
                )
            )
        )

        val entries = MobileRouteFilter.extractPublishedAppEntries(routes)
        assertEquals(4, entries.size)
        // Sorted by server sort order: 人事行政 (10) before ERP 业务 (20), and 供应商档案 (1) before 采购订单 (2)
        assertEquals(listOf("请假申请", "经营快报", "供应商档案", "采购订单"), entries.map { it.title })
        assertEquals(listOf("ERP 业务", "采购管理"), entries[2].menuHierarchy)
        assertEquals("ERP 业务 / 采购管理", entries[2].groupTitle)

        val groups = MobileRouteFilter.groupByMenuHierarchy(entries)
        assertEquals(listOf("人事行政", "ERP 业务"), groups.map { it.title })
        assertEquals(1, groups[0].subGroups.size)
        assertNull(groups[0].subGroups[0].title)
        assertEquals(2, groups[1].subGroups.size)
        // Direct pages under ERP 业务 appear first (title == null), then sub-directory "采购管理"
        assertNull(groups[1].subGroups[0].title)
        assertEquals(listOf("经营快报"), groups[1].subGroups[0].entries.map { it.title })
        assertEquals("采购管理", groups[1].subGroups[1].title)
        assertEquals(listOf("供应商档案", "采购订单"), groups[1].subGroups[1].entries.map { it.title })
    }

    @Test
    fun coldLaunchRestoresLastTenantAndSlidesExpiredAccessToken() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val profileStore = InMemoryServerProfileStore()
        var refreshCalls = 0

        val mockHttp = HttpClient(MockEngine { req ->
            val path = req.url.encodedPath
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (path) {
                "/.well-known/simplepoint-mobile" ->
                    respond(discoveryJson("sp-persist", "Persist Corp", "https://persist.example.com"), HttpStatusCode.OK, jsonHeaders)
                "/oauth2/token" -> {
                    refreshCalls++
                    respond(
                        """{"access_token":"AT_FRESH_2","refresh_token":"RT_FRESH_2","expires_in":7200}""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                }
                "/userinfo" ->
                    respond("""{"sub":"u-1","name":"Alice"}""", HttpStatusCode.OK, jsonHeaders)
                "/common/users/preferences" ->
                    respond("null", HttpStatusCode.OK, jsonHeaders)
                "/common/tenants/current" ->
                    respond(
                        """[
                            {"tenantId":"t-org-b","tenantName":"华南分公司","tenantType":"ORGANIZATION"},
                            {"tenantId":"t-org-a","tenantName":"总部租户","tenantType":"ORGANIZATION"}
                        ]""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                "/common/tenants/current-roles" ->
                    respond("""[{"roleId":"r-1","roleName":"员工"},{"roleId":"r-2","roleName":"经理"}]""", HttpStatusCode.OK, jsonHeaders)
                "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-${req.url.parameters["tenantId"]}\"", HttpStatusCode.OK, jsonHeaders)
                "/common/resources/service-routes" ->
                    respond("""{"routes":[]}""", HttpStatusCode.OK, jsonHeaders)
                "/common/personal/overview" ->
                    respond("""{"activeItems":0,"overdueItems":0,"pendingTodos":0,"unreadMessages":0,"todos":[]}""", HttpStatusCode.OK, jsonHeaders)
                "/common/notifications/unread-count" ->
                    respond("""{"count":0}""", HttpStatusCode.OK, jsonHeaders)
                "/common/notifications/inbox" ->
                    respond("""{"content":[],"totalElements":0}""", HttpStatusCode.OK, jsonHeaders)
                "/common/notifications/devices" ->
                    respond("""[]""", HttpStatusCode.OK, jsonHeaders)
                "/workflow/runtime/permissions" ->
                    respond("""{"canClaim":true,"canComplete":true,"canStartInstances":true}""", HttpStatusCode.OK, jsonHeaders)
                "/workflow/tasks/pending" ->
                    respond("""{"content":[],"totalElements":0}""", HttpStatusCode.OK, jsonHeaders)
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            }
        })

        // First launch: connect server, switch to t-org-a and role r-2
        tokenStore.write(
            AuthSessionTokens(
                serverId = "sp-persist",
                accessToken = "AT_INITIAL",
                refreshToken = "RT_INITIAL",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )
        val firstRuntime = SimplePointMobileRuntime(
            httpClient = mockHttp,
            tokenStore = tokenStore,
            serverProfileStore = profileStore,
            clock = fixedClock
        )
        assertIs<ServerDiscoveryResult.Success>(firstRuntime.connectServer("https://persist.example.com"))
        val targetTenant = firstRuntime.workspace.state.value.tenants.first { it.tenantId == "t-org-a" }
        firstRuntime.switchTenant(targetTenant)
        val targetRole = firstRuntime.workspace.state.value.roles.first { it.resolvedRoleId == "r-2" }
        firstRuntime.switchRole(targetRole)

        // Simulate app restart 10 days later (access token expired, refresh token valid)
        val tenDaysLater = object : Clock {
            override fun now(): Instant = Instant.fromEpochMilliseconds(
                fixedClock.now().toEpochMilliseconds() + 10L * 86_400_000L
            )
        }
        val coldRuntime = SimplePointMobileRuntime(
            httpClient = mockHttp,
            tokenStore = tokenStore,
            serverProfileStore = profileStore,
            clock = tenDaysLater
        )
        assertTrue(coldRuntime.sessionRestoring.value)
        assertTrue(coldRuntime.restoreSessionOnLaunch())
        assertFalse(coldRuntime.sessionRestoring.value)
        assertEquals(1, refreshCalls)
        assertIs<AuthSessionState.Authenticated>(coldRuntime.auth.sessionState.value)
        assertEquals("AT_FRESH_2", tokenStore.read("sp-persist")?.accessToken)
        assertEquals("RT_FRESH_2", tokenStore.read("sp-persist")?.refreshToken)
        assertEquals("t-org-a", coldRuntime.workspace.state.value.activeTenant?.tenantId)
        assertEquals("r-2", coldRuntime.workspace.state.value.activeRole?.resolvedRoleId)
    }

    @Test
    fun pushDeepLinkRouterResolvesValidInternalRoutesAndRejectsUnsafeInputs() {
        val taskDest = PushDeepLinkRouter.resolve(
            PushDeepLinkTarget(
                serverId = "sp-1",
                tenantId = "t-acme",
                routePath = "/my/todos?task=task-001&instance=inst-001",
                source = "workflow"
            )
        )
        val workflowTask = assertIs<MobileDestination.WorkflowTask>(taskDest)
        assertEquals("task-001", workflowTask.taskId)
        assertEquals("inst-001", workflowTask.instanceId)

        val appDest = PushDeepLinkRouter.resolve(
            PushDeepLinkTarget("sp-1", "t-acme", "/app/runtime/page-42/records/rec-9")
        )
        val appRecord = assertIs<MobileDestination.AppRecord>(appDest)
        assertEquals("page-42", appRecord.pageId)
        assertEquals("rec-9", appRecord.recordId)

        val analyticsDest = PushDeepLinkRouter.resolve(
            PushDeepLinkTarget("sp-1", "t-acme", "/app/analytics")
        )
        assertIs<MobileDestination.Analytics>(analyticsDest)

        // Malicious / unsafe routes must safely degrade to PersonalMessages
        listOf(
            "https://evil.example.com/phish",
            "//evil.example.com/path",
            "/my/todos/../../system/users",
            "/my/todos\r\nX-Injected: 1",
            "javascript:alert(1)"
        ).forEach { unsafe ->
            assertFalse(PushDeepLinkRouter.isSafeInternalRoute(unsafe))
            assertIs<MobileDestination.PersonalMessages>(
                PushDeepLinkRouter.resolve(PushDeepLinkTarget("sp-1", "t-acme", unsafe))
            )
        }
    }

    @Test
    fun endToEndRuntimeVerifiesIsolationWorkflowAnalyticsAppearanceAndServerSwitch() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        var failAppearancePut = false
        var completedTaskRequests = 0

        val mockHttp = HttpClient(MockEngine { req ->
            val host = req.url.host
            val path = req.url.encodedPath
            val tenantHeader = req.headers["X-Tenant-Id"]
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

            when {
                path == "/.well-known/simplepoint-mobile" && host == "server-a.example.com" ->
                    respond(discoveryJson("sp-a", "Acme Corp", "https://server-a.example.com"), HttpStatusCode.OK, jsonHeaders)
                path == "/.well-known/simplepoint-mobile" && host == "server-b.example.com" ->
                    respond(discoveryJson("sp-b", "Beta Inc", "https://server-b.example.com"), HttpStatusCode.OK, jsonHeaders)
                path == "/userinfo" ->
                    respond("""{"sub":"u-1","name":"Alice","email":"alice@acme.com"}""", HttpStatusCode.OK, jsonHeaders)
                path == "/common/users/me" ->
                    respond(
                        """{"id":"u-1","name":"Alice","nickname":"Alice","email":"alice@acme.com","picture":"/common/object-storage/images/avatar-alice"}""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                path == "/common/users/preferences" && req.method == HttpMethod.Get ->
                    respond("""{"preset":"google","mode":"dark","size":"middle"}""", HttpStatusCode.OK, jsonHeaders)
                path == "/common/users/preferences" && req.method == HttpMethod.Put -> {
                    if (failAppearancePut) respond("""{"code":"ERR"}""", HttpStatusCode.InternalServerError, jsonHeaders)
                    else respond("", HttpStatusCode.OK)
                }
                path == "/common/tenants/current" ->
                    respond(
                        """[
                            {"tenantId":"t-personal","tenantName":"个人空间","tenantType":"PERSONAL"},
                            {"tenantId":"t-org-b","tenantName":"华南分公司","tenantType":"ORGANIZATION"},
                            {"tenantId":"t-org-a","tenantName":"总部租户","tenantType":"ORGANIZATION"},
                            {"tenantId":"t-platform","tenantName":"平台空间","tenantType":"PLATFORM"}
                        ]""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                path == "/common/tenants/current-roles" ->
                    respond("""[{"roleId":"r-approver","roleName":"审批专员"}]""", HttpStatusCode.OK, jsonHeaders)
                path == "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-${req.url.parameters["tenantId"]}\"", HttpStatusCode.OK, jsonHeaders)
                path == "/common/resources/service-routes" ->
                    respond(
                        """{
                            "routes":[
                                {"id":"admin","title":"系统管理","path":"/system/rbac"},
                                {"id":"app1","title":"请假申请","path":"/app/runtime/leave-page"},
                                {"id":"ana","title":"驾驶舱","path":"/app/analytics"}
                            ],
                            "authorizationContext":{"resources":["workflow.tasks.view","app.analytics.view"]}
                        }""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                path == "/common/personal/overview" ->
                    respond(
                        """{"activeItems":3,"overdueItems":1,"pendingTodos":2,"unreadMessages":1,"todos":[{"id":"td-1","title":"确认月度预算","status":"TODO"}]}""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                path == "/common/notifications/unread-count" ->
                    respond("""{"count":2}""", HttpStatusCode.OK, jsonHeaders)
                path == "/common/notifications/inbox" ->
                    respond(
                        """{"content":[{"id":"n-1","title":"待办提醒","category":"WORKFLOW","priority":"HIGH","read":false}],"totalElements":1}""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                path == "/common/notifications/n-1/read" && req.method == HttpMethod.Put ->
                    respond("", HttpStatusCode.OK)
                path == "/common/notifications/devices" && req.method == HttpMethod.Get ->
                    respond(
                        """[{"id":"d1","deviceId":"dev-pixel","platform":"ANDROID","pushChannel":"HMS","tokenPreview":"abc***xyz","active":true,"lastSeenAt":"2026-04-15T08:00:00Z"}]""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                path == "/common/notifications/devices" && req.method == HttpMethod.Put ->
                    respond(
                        """{"id":"d1","deviceId":"dev-pixel","platform":"ANDROID","pushChannel":"HMS","tokenPreview":"abc***xyz","active":true,"lastSeenAt":"2026-04-15T08:00:00Z"}""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                path == "/workflow/runtime/permissions" ->
                    respond("""{"canClaim":true,"canComplete":true,"canStartInstances":true}""", HttpStatusCode.OK, jsonHeaders)
                path == "/workflow/tasks/pending" -> {
                    val title = if (tenantHeader == "t-org-b") "华南采购单" else "总部报销单"
                    respond(
                        """{"content":[{"id":"task-1","processInstanceId":"inst-1","definitionName":"费用审批","name":"部门经理审批","instanceTitle":"$title","actionable":true,"claimable":false}],"totalElements":1}""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                }
                path == "/workflow/tasks/task-1/form" ->
                    respond(
                        """{"definitionVersion":2,"values":{"amount":"12800.50","secretSalary":"99999"},"protectedVariables":["secretSalary"]}""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                path == "/workflow/instances/inst-1/progress" ->
                    respond(
                        """{"matter":{"id":"inst-1","title":"总部报销单","definitionName":"费用审批","starterName":"Bob","status":"RUNNING","canWithdraw":true}}""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                path == "/workflow/instances/inst-1/actions" ->
                    respond(
                        """{"events":{"content":[{"id":"ev-1","actionType":"SUBMIT","actorName":"Bob","activityName":"发起申请","comment":"差旅报销","occurredAt":"2026-04-15T01:00:00Z"}],"totalElements":1},"recordedFromStart":true}""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                path == "/workflow/tasks/task-1/complete" -> {
                    completedTaskRequests++
                    respond("""{"id":"inst-1","status":"COMPLETED"}""", HttpStatusCode.OK, jsonHeaders)
                }
                path == "/app/analytics/dashboards" ->
                    respond("""[{"id":"dash-1","code":"exec","name":"经营总览","sortOrder":1}]""", HttpStatusCode.OK, jsonHeaders)
                path == "/app/analytics/dashboards/dash-1/evaluate" ->
                    respond(
                        """{
                            "dashboardId":"dash-1",
                            "code":"exec",
                            "name":"经营总览",
                            "evaluatedAt":"2026-04-15T08:30:00Z",
                            "widgets":[
                                {"widgetId":"w-kpi","title":"本月合同总额","kind":"KPI","applicationId":"a1","pageId":"p1","accessible":true,"value":1234567890.1234,"unit":"元","tone":"PRIMARY"},
                                {"widgetId":"w-secret","title":"敏感利润指标","kind":"KPI","applicationId":"a2","pageId":"p2","accessible":false,"errorReason":"无权限查看","value":999999}
                            ]
                        }""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            }
        })

        // Pre-seed valid token for Server A (simulating completed system-browser PKCE login)
        tokenStore.write(
            AuthSessionTokens(
                serverId = "sp-a",
                accessToken = "AT_SERVER_A",
                refreshToken = "RT_SERVER_A",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )

        val runtime = SimplePointMobileRuntime(
            httpClient = mockHttp,
            tokenStore = tokenStore,
            clock = fixedClock
        )

        // 1. Connect Server A -> auto-restores session & bootstraps workspace
        assertIs<ServerDiscoveryResult.Success>(runtime.connectServer("https://server-a.example.com"))
        val ws = runtime.workspace.state.value
        assertEquals("Alice", ws.user?.displayName)
        // Tenants sorted PLATFORM -> ORGANIZATION (alphabetical) -> PERSONAL; prefers ORGANIZATION on bootstrap
        assertEquals(listOf("t-platform", "t-org-b", "t-org-a", "t-personal"), ws.tenants.map { it.tenantId })
        assertEquals("t-org-b", ws.activeTenant?.tenantId)
        assertEquals("/common/object-storage/images/avatar-alice", ws.user?.picture)
        assertEquals(AppearancePreset.GOOGLE, ws.appearance.preset)
        assertEquals(ThemeMode.DARK, ws.appearance.mode)
        assertEquals(listOf(MobileTab.HOME, MobileTab.WORKFLOW, MobileTab.APPS, MobileTab.PROFILE), ws.visibleTabs)
        assertTrue(ws.hasAnalyticsAccess)
        assertEquals(listOf("请假申请"), ws.publishedAppEntries.map { it.title })

        // 2. Verify Personal overview, inbox mark-read, and push device registration
        assertEquals(2L, runtime.personal.state.value.unreadNotifications)
        val discoveryA = runtime.serverProfiles.state.value.activeDiscovery!!
        val ctxA = runtime.workspace.state.value.workspaceContext!!
        runtime.personal.markNotificationRead(discoveryA, ctxA, "n-1")
        assertEquals(1L, runtime.personal.state.value.unreadNotifications)
        assertTrue(runtime.personal.state.value.notifications.first().read)

        val registered = runtime.personal.registerPushDevice(
            discoveryA,
            RegisterDeviceRequest("dev-pixel", MobilePlatform.ANDROID, MobilePushChannel.HMS, "raw-token")
        )
        assertEquals("abc***xyz", registered.tokenPreview)

        // 3. Verify Workflow detail loads form snapshot (with protectedVariables), progress, audit timeline & completes task
        val task = runtime.workflow.state.value.tasks.first()
        assertEquals("华南采购单", task.instanceTitle)
        runtime.workflow.openTaskDetail(discoveryA, ctxA, task)
        val detail = runtime.workflow.state.value.detail
        assertNotNull(detail)
        assertTrue(detail.runtimeForm!!.protectedVariables.contains("secretSalary"))
        assertEquals(1, detail.auditEvents.size)
        assertEquals("SUBMIT", detail.auditEvents.first().actionType)
        assertTrue(detail.progress?.matter?.canWithdraw == true)
        assertTrue(runtime.workflow.completeTask(discoveryA, ctxA, task.id, comment = "同意").isSuccess)
        assertEquals(1, completedTaskRequests)

        // 4. Verify Analytics preserves exact decimal precision & Fail-Closed isolation
        val eval = runtime.analytics.state.value.evaluation
        assertNotNull(eval)
        val kpi = eval.widgets.first { it.widgetId == "w-kpi" }
        assertEquals(AnalyticsWidgetKind.KPI, kpi.kind)
        assertEquals("1234567890.1234 元", kpi.formattedMetricValue)
        val secretWidget = eval.widgets.first { it.widgetId == "w-secret" }
        assertFalse(secretWidget.accessible)
        assertEquals("—", secretWidget.formattedMetricValue, "Fail-Closed widget must never expose raw values")

        // 5. Optimistic appearance edit retained on sync failure
        failAppearancePut = true
        runtime.workspace.updateAppearance(discoveryA, AppearancePreference(AppearancePreset.CLASSIC, ThemeMode.LIGHT))
        assertEquals(AppearancePreset.CLASSIC, runtime.workspace.state.value.appearance.preset)
        assertTrue(runtime.workspace.state.value.appearanceSyncPending)

        // 6. Tenant switch wipes previous workflow/analytics data and reloads target tenant
        val hqTenant = ws.tenants.first { it.tenantId == "t-org-a" }
        runtime.switchTenant(hqTenant)
        assertEquals("t-org-a", runtime.workspace.state.value.activeTenant?.tenantId)
        assertNull(runtime.workflow.state.value.detail)
        assertEquals("总部报销单", runtime.workflow.state.value.tasks.first().instanceTitle)

        // 7. Server switch to unauthenticated Server B immediately clears ALL Server A feature stores
        assertIs<ServerDiscoveryResult.Success>(runtime.connectServer("https://server-b.example.com"))
        assertEquals("sp-b", runtime.serverProfiles.state.value.activeServerId)
        assertNull(runtime.workspace.state.value.user)
        assertNull(runtime.personal.state.value.overview)
        assertTrue(runtime.workflow.state.value.tasks.isEmpty())
        assertNull(runtime.analytics.state.value.evaluation)
    }

    @Test
    fun languageSwitchPersistsPreferenceUpdatesAcceptLanguageAndRelocalizesMenus() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val profileStore = InMemoryServerProfileStore()
        val seenAcceptLanguages = mutableListOf<String>()

        val mockHttp = HttpClient(MockEngine { req ->
            req.headers[HttpHeaders.AcceptLanguage]?.let { seenAcceptLanguages.add(it) }
            val path = req.url.encodedPath
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            when (path) {
                "/.well-known/simplepoint-mobile" ->
                    respond(discoveryJson("sp-i18n", "I18n Corp", "https://i18n.example.com"), HttpStatusCode.OK, jsonHeaders)
                "/userinfo" ->
                    respond("""{"sub":"u-1","name":"Alice"}""", HttpStatusCode.OK, jsonHeaders)
                "/common/users/preferences" ->
                    respond("null", HttpStatusCode.OK, jsonHeaders)
                "/common/tenants/current" ->
                    respond("""[{"tenantId":"t-1","tenantName":"HQ","tenantType":"ORGANIZATION"}]""", HttpStatusCode.OK, jsonHeaders)
                "/common/tenants/current-roles" ->
                    respond("""[{"roleId":"r-1","roleName":"Member"}]""", HttpStatusCode.OK, jsonHeaders)
                "/common/tenants/authorization-context-id" ->
                    respond("\"ctx-1\"", HttpStatusCode.OK, jsonHeaders)
                "/common/resources/service-routes" ->
                    respond(
                        """{
                            "routes": [{
                                "code": "biz.grp",
                                "name": "采购中心",
                                "type": "GROUP",
                                "nameLocalization": {
                                    "defaultValue": "采购中心",
                                    "translations": {"zh-CN": "采购中心", "en-US": "Procurement", "ja-JP": "購買センター"}
                                },
                                "children": [{
                                    "code": "biz.po",
                                    "name": "采购单",
                                    "path": "/app/runtime/app-1/page-1",
                                    "nameLocalization": {
                                        "defaultValue": "采购单",
                                        "translations": {"zh-CN": "采购单", "en-US": "Purchase Order", "ja-JP": "発注書"}
                                    }
                                }]
                            }]
                        }""",
                        HttpStatusCode.OK,
                        jsonHeaders
                    )
                "/common/i18n/messages/mapping" ->
                    respond("""{"custom.hello":"Hello from server"}""", HttpStatusCode.OK, jsonHeaders)
                "/common/personal/overview" ->
                    respond("""{"activeItems":0,"overdueItems":0,"pendingTodos":0,"unreadMessages":0,"todos":[]}""", HttpStatusCode.OK, jsonHeaders)
                "/common/notifications/unread-count" ->
                    respond("""{"count":0}""", HttpStatusCode.OK, jsonHeaders)
                "/common/notifications/inbox" ->
                    respond("""{"content":[],"totalElements":0}""", HttpStatusCode.OK, jsonHeaders)
                "/common/notifications/devices" ->
                    respond("""[]""", HttpStatusCode.OK, jsonHeaders)
                "/workflow/runtime/permissions" ->
                    respond("""{"canClaim":true,"canComplete":true,"canStartInstances":true}""", HttpStatusCode.OK, jsonHeaders)
                "/workflow/tasks/pending" ->
                    respond("""{"content":[],"totalElements":0}""", HttpStatusCode.OK, jsonHeaders)
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            }
        })

        tokenStore.write(
            AuthSessionTokens(
                serverId = "sp-i18n",
                accessToken = "AT_I18N",
                refreshToken = "RT_I18N",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )
        val runtime = SimplePointMobileRuntime(
            httpClient = mockHttp,
            tokenStore = tokenStore,
            serverProfileStore = profileStore,
            systemLocale = "zh-CN",
            clock = fixedClock
        )
        assertIs<ServerDiscoveryResult.Success>(runtime.connectServer("https://i18n.example.com"))
        assertEquals("zh-CN", runtime.activeLocale.value)
        assertEquals("采购单", runtime.workspace.state.value.publishedAppEntries.first().title)
        assertEquals(listOf("采购中心"), runtime.workspace.state.value.publishedAppEntries.first().menuHierarchy)

        // Switch to English -> immediate relocalization + Accept-Language + server message override
        runtime.setLanguagePreference("en-US", systemLocale = "zh-CN")
        assertEquals("en-US", runtime.activeLocale.value)
        assertEquals("en-US", profileStore.getPreferredLanguage())
        assertEquals("Purchase Order", runtime.workspace.state.value.publishedAppEntries.first().title)
        assertEquals(listOf("Procurement"), runtime.workspace.state.value.publishedAppEntries.first().menuHierarchy)
        assertEquals("Hello from server", runtime.messageCatalog.translate("custom.hello"))
        assertTrue(seenAcceptLanguages.contains("en-US"))

        // Switch to Japanese -> immediate relocalization
        runtime.setLanguagePreference("ja-JP", systemLocale = "zh-CN")
        assertEquals("ja-JP", runtime.activeLocale.value)
        assertEquals("発注書", runtime.workspace.state.value.publishedAppEntries.first().title)
        assertEquals(listOf("購買センター"), runtime.workspace.state.value.publishedAppEntries.first().menuHierarchy)
    }
}
