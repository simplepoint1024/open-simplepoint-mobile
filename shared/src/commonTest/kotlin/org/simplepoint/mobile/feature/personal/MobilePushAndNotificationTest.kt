package org.simplepoint.mobile.feature.personal

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import org.simplepoint.mobile.SimplePointMobileRuntime
import org.simplepoint.mobile.core.auth.AuthSessionTokens
import org.simplepoint.mobile.core.auth.InMemorySecureTokenStore
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.auth.WorkspaceScopeType
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.push.IncomingNotificationKind
import org.simplepoint.mobile.core.push.MobileDestination
import org.simplepoint.mobile.core.push.MobilePlatform
import org.simplepoint.mobile.core.push.MobilePushChannel
import org.simplepoint.mobile.core.push.NotificationPushEvent
import org.simplepoint.mobile.core.push.PushDeepLinkRouter
import org.simplepoint.mobile.core.push.PushDeepLinkTarget
import org.simplepoint.mobile.core.push.PushRegistrationMode
import org.simplepoint.mobile.core.push.SseConnectionState
import org.simplepoint.mobile.core.qr.MobileQrAction
import org.simplepoint.mobile.core.qr.MobileQrRouter
import org.simplepoint.mobile.core.server.InMemoryServerProfileStore
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.MobileEndpointCatalog
import org.simplepoint.mobile.core.server.MobileOAuthMetadata
import org.simplepoint.mobile.core.server.MobileServerCapabilities
import org.simplepoint.mobile.core.server.ServerProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MobilePushAndNotificationTest {

    private fun testDiscovery(serverId: String = "sp-test"): MobileDiscoveryDocument =
        MobileDiscoveryDocument(
            schemaVersion = "1",
            serverId = serverId,
            serverName = "Test Server",
            deploymentMode = "standalone",
            apiBaseUrl = "https://sp.example.com/api",
            oauth = MobileOAuthMetadata(
                issuer = "https://sp.example.com",
                authorizationEndpoint = "https://sp.example.com/oauth2/authorize",
                tokenEndpoint = "https://sp.example.com/oauth2/token",
                revocationEndpoint = "https://sp.example.com/oauth2/revoke",
                userInfoEndpoint = "https://sp.example.com/userinfo",
                jwksUri = "https://sp.example.com/oauth2/jwks",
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
            capabilities = MobileServerCapabilities(
                bearerApi = true,
                workflow = true,
                lowcodeForms = true,
                analytics = true,
                notifications = true,
                mobilePush = true,
                attendance = true,
                contacts = true
            ),
            minSupportedAppVersion = "1.0.0"
        )

    @Test
    fun notificationLinkParserSeparatesInternalRoutesFromExternalHttpsAndRejectsUnsafeSchemes() {
        val ext = MobileQrRouter.parseNotificationLink("https://docs.example.com/release-notes")
        assertIs<MobileQrAction.OpenExternalUrl>(ext)
        assertEquals("https://docs.example.com/release-notes", ext.url)

        val record = MobileQrRouter.parseNotificationLink("/app/runtime/applications/hr/pages/leave/records/rec-9")
        assertIs<MobileQrAction.OpenAppPage>(record)
        assertEquals("hr", record.applicationId)
        assertEquals("leave", record.pageId)
        assertEquals("rec-9", record.recordId)

        assertIs<MobileQrAction.OpenAnalytics>(MobileQrRouter.parseNotificationLink("/app/analytics"))
        assertIs<MobileQrAction.OpenAttendance>(MobileQrRouter.parseNotificationLink("/attendance"))

        val msg = MobileQrRouter.parseNotificationLink("/my/messages?id=msg-42")
        assertIs<MobileQrAction.OpenPersonalSection>(msg)
        assertEquals("messages", msg.section)
        assertEquals("msg-42", msg.itemId)

        assertNull(MobileQrRouter.parseNotificationLink("javascript:alert(1)"))
        assertNull(MobileQrRouter.parseNotificationLink("file:///etc/passwd"))
    }

    @Test
    fun pushDeepLinkRouterPreservesNotificationDetailMetadataAndAppRecordRoutes() {
        val noRoute = PushDeepLinkRouter.resolve(
            PushDeepLinkTarget(
                serverId = "sp-1",
                tenantId = "t-1",
                routePath = null,
                notificationId = "n-88",
                notificationKind = "SYSTEM"
            )
        )
        assertIs<MobileDestination.PersonalMessages>(noRoute)
        assertEquals("n-88", noRoute.notificationId)
        assertEquals("SYSTEM", noRoute.notificationKind)

        val appRec = PushDeepLinkRouter.resolve(
            PushDeepLinkTarget(
                serverId = "sp-1",
                tenantId = "t-1",
                routePath = "/app/runtime/applications/app-1/pages/page-2/records/rec-3"
            )
        )
        assertIs<MobileDestination.AppRecord>(appRec)
        assertEquals("app-1", appRec.applicationId)
        assertEquals("page-2", appRec.pageId)
        assertEquals("rec-3", appRec.recordId)
    }

    @Test
    fun sseRegistrationPersonalMessagesAndIncomingReconciliationWorkEndToEnd() = runTest {
        var batch2Arrived = false
        var rejectSseRegistration = false
        val registeredChannels = mutableListOf<String>()

        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/common/tenants/authorization-context-id") -> respond(
                    content = "\"ctx-1\"",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path.endsWith("/common/notifications/devices") && request.method == HttpMethod.Put -> {
                    val bodyText = (request.body as? TextContent)?.text.orEmpty()
                    if (rejectSseRegistration && bodyText.contains("\"SSE\"")) {
                        respond(
                            content = """{"code":"INVALID_ARGUMENT","message":"不支持 SSE"}""",
                            status = HttpStatusCode.BadRequest,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                        )
                    } else {
                        registeredChannels.add(bodyText)
                        respond(
                            content = """{"id":"row-1","deviceId":"android-dev-1","platform":"ANDROID","pushChannel":"SSE","tokenPreview":"sse-...-1","appVersion":"1.0.0","osVersion":"Android 15","locale":"zh-CN","active":true,"lastSeenAt":"2026-12-15T08:00:00Z"}""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                        )
                    }
                }
                path.endsWith("/common/notifications/devices") && request.method == HttpMethod.Get -> respond(
                    content = """[{"id":"row-1","deviceId":"android-dev-1","platform":"ANDROID","pushChannel":"SSE","tokenPreview":"sse-...-1","appVersion":"1.0.0","osVersion":"Android 15","locale":"zh-CN","active":true,"lastSeenAt":"2026-12-15T08:00:00Z"}]""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path.endsWith("/common/personal/overview") -> {
                    val extraMsg = if (batch2Arrived) {
                        """,{"id":"msg-2","version":0,"title":"请假申请待审批","content":"张三提交了年假申请","priority":2,"source":"workflow","linkPath":"/my/todos?task=t-2","readAt":null,"archived":false,"createdAt":"2026-12-15T08:10:00Z"}"""
                    } else {
                        ""
                    }
                    val unreadCnt = if (batch2Arrived) 2 else 1
                    respond(
                        content = """{"activeItems":1,"overdueItems":0,"pendingTodos":1,"unreadMessages":$unreadCnt,"items":[],"todos":[],"messages":[{"id":"msg-1","version":1,"title":"历史审批消息","content":"旧消息","priority":1,"source":"workflow","linkPath":"/my/items?instance=i-1","readAt":null,"archived":false,"createdAt":"2026-12-15T07:00:00Z"}$extraMsg]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                path.endsWith("/workflow/overview") -> respond(
                    content = """{"tenantWorkspace":true,"canViewTodos":true,"canViewMatters":true,"pendingTodos":0,"activeMatters":0,"todos":[],"matters":[]}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path.endsWith("/common/notifications/unread-count") -> respond(
                    content = """{"count":1}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path.endsWith("/common/notifications/inbox/sys-1") -> respond(
                    content = """{"id":"sys-1","title":"系统维护公告","content":"今晚 23:00 维护升级，请提前保存数据。","category":"MAINTENANCE","priority":"HIGH","linkUrl":"https://status.example.com","publishAt":"2026-12-15T08:00:00Z","expireAt":"2026-12-20T08:00:00Z","read":false}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path.endsWith("/common/notifications/inbox") -> {
                    val extraSys = if (batch2Arrived) {
                        """,{"id":"sys-2","title":"安全告警","content":"异地登录提醒","category":"SECURITY","priority":"URGENT","linkUrl":null,"publishAt":"2026-12-15T08:11:00Z","read":false}"""
                    } else {
                        ""
                    }
                    respond(
                        content = """{"content":[{"id":"sys-1","title":"系统维护公告","content":"今晚 23:00 维护升级","category":"MAINTENANCE","priority":"HIGH","linkUrl":"https://status.example.com","publishAt":"2026-12-15T08:00:00Z","read":false}$extraSys],"totalElements":1,"totalPages":1,"number":0,"size":20}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                path.endsWith("/common/personal/messages/msg-1/actions") -> respond(
                    content = """{"id":"msg-1","version":2,"title":"历史审批消息","content":"旧消息","priority":1,"source":"workflow","linkPath":"/my/items?instance=i-1","readAt":"2026-12-15T08:12:00Z","archived":false,"createdAt":"2026-12-15T07:00:00Z"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path.endsWith("/common/personal/messages") -> respond(
                    content = """{"content":[{"id":"msg-1","version":1,"title":"历史审批消息","content":"旧消息","priority":1,"source":"workflow","linkPath":"/my/items?instance=i-1","readAt":null,"archived":false,"createdAt":"2026-12-15T07:00:00Z"}],"totalElements":1,"totalPages":1,"number":0,"size":20}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path.endsWith("/common/notifications/stream") -> respond(
                    content = "event: ready\ndata: {\"connectedAt\":\"2026-12-15T08:00:00Z\"}\n\nevent: notification\ndata: {\"type\":\"PUBLISHED\",\"notificationId\":\"msg-2\",\"occurredAt\":\"2026-12-15T08:10:00Z\"}\n\n",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "text/event-stream")
                )
                else -> respond("{}", HttpStatusCode.OK)
            }
        }

        val discovery = testDiscovery()
        val tokenStore = InMemorySecureTokenStore().apply {
            write(
                AuthSessionTokens(
                    serverId = discovery.serverId,
                    accessToken = "tok-1",
                    refreshToken = "ref-1",
                    idToken = null,
                    expiresAtEpochMs = 4_000_000_000_000L
                )
            )
        }
        val profileStore = InMemoryServerProfileStore().apply {
            saveProfile(
                ServerProfile(discovery.serverId, discovery.serverName, discovery.apiBaseUrl, "standalone", 1L),
                discovery
            )
            setActiveServerId(discovery.serverId)
        }
        val httpClient = HttpClient(mockEngine)
        val runtime = SimplePointMobileRuntime(
            httpClient = httpClient,
            tokenStore = tokenStore,
            serverProfileStore = profileStore,
            platformTag = "android",
            streamHttpClient = httpClient
        )
        runtime.auth.restoreSession(discovery.serverId)
        val workspace = TenantWorkspaceContext(
            serverId = discovery.serverId,
            userId = "user-1",
            scopeType = WorkspaceScopeType.TENANT,
            tenantId = "tenant-1",
            roleId = "role-1",
            contextId = "ctx-1"
        )

        // 1. SSE registration succeeds cleanly and updates registration status
        val regResult = runtime.registerActivePushDevice(
            platform = MobilePlatform.ANDROID,
            channel = MobilePushChannel.SSE,
            pushToken = "sse-android-dev-1",
            osVersion = "Android 15"
        )
        assertTrue(regResult.isSuccess)
        assertEquals(PushRegistrationMode.REGISTERED_SSE, runtime.personal.state.value.deviceRegistrationStatus.mode)
        assertEquals(1, registeredChannels.size)

        // 2. Graceful fallback on older server rejecting SSE channel (never spoofs FCM)
        rejectSseRegistration = true
        val legacyResult = runtime.registerActivePushDevice(
            platform = MobilePlatform.ANDROID,
            channel = MobilePushChannel.SSE,
            pushToken = "sse-android-dev-1",
            osVersion = "Android 15"
        )
        assertTrue(legacyResult.isFailure)
        assertEquals(PushRegistrationMode.LOCAL_STREAM_ONLY, runtime.personal.state.value.deviceRegistrationStatus.mode)

        // 3. Initial refresh seeds unified unread count (1 system + 1 personal = 2) and seen IDs
        assertTrue(runtime.personal.refresh(discovery, workspace))
        assertEquals(1L, runtime.personal.state.value.unreadNotifications)
        assertEquals(1L, runtime.personal.state.value.unreadPersonalMessages)
        assertEquals(2L, runtime.personal.state.value.totalUnreadCount)

        // 4. Reconciling returns ONLY newly arrived unread items (sys-2 and msg-2), never re-alerting sys-1 / msg-1
        batch2Arrived = true
        val newAlerts = runtime.personal.reconcileIncomingNotifications(discovery, workspace)
        assertEquals(2, newAlerts.size)
        assertTrue(newAlerts.any { it.id == "sys-2" && it.kind == IncomingNotificationKind.SYSTEM })
        assertTrue(newAlerts.any { it.id == "msg-2" && it.kind == IncomingNotificationKind.PERSONAL_MESSAGE })

        // Second reconcile returns zero duplicate alerts
        assertTrue(runtime.personal.reconcileIncomingNotifications(discovery, workspace).isEmpty())

        // 5. System detail fetch and personal message READ action update counts cleanly
        val sysDetail = runtime.personal.loadNotificationDetail(discovery, workspace, "sys-1").getOrThrow()
        assertEquals("今晚 23:00 维护升级，请提前保存数据。", sysDetail.content)

        runtime.personal.loadPersonalMessages(discovery, workspace, view = "ALL", keyword = "", resetPage = true)
        assertEquals(1, runtime.personal.state.value.personalMessages.size)
        val readMsg = runtime.personal.performPersonalMessageAction(discovery, workspace, "msg-1", 1L, "READ").getOrThrow()
        assertTrue(!readMsg.isUnread)

        // 6. SSE stream parser receives `event: notification` frame and emits NotificationPushEvent
        val received = mutableListOf<NotificationPushEvent>()
        val states = mutableListOf<SseConnectionState>()
        val firstEvent = CompletableDeferred<NotificationPushEvent>()
        val job = launch {
            runtime.api.observeNotificationStream(
                discovery = discovery,
                workspace = workspace,
                onStatusChanged = { states.add(it) }
            ) { ev ->
                received.add(ev)
                firstEvent.complete(ev)
            }
        }
        val arrived = firstEvent.await()
        job.cancelAndJoin()
        assertEquals("PUBLISHED", arrived.type)
        assertEquals("msg-2", arrived.notificationId)
        assertTrue(received.any { it.type == "PUBLISHED" && it.notificationId == "msg-2" })
        assertTrue(states.contains(SseConnectionState.CONNECTED))
    }
}
