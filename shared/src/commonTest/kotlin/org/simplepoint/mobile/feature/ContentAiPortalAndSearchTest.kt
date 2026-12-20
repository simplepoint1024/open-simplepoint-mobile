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
import org.simplepoint.mobile.core.auth.AuthSessionTokens
import org.simplepoint.mobile.core.auth.InMemorySecureTokenStore
import org.simplepoint.mobile.core.auth.OAuth2PkceCoordinator
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.auth.WorkspaceScopeType
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.push.MobileDestination
import org.simplepoint.mobile.core.push.PushDeepLinkRouter
import org.simplepoint.mobile.core.push.PushDeepLinkTarget
import org.simplepoint.mobile.core.qr.MobileQrAction
import org.simplepoint.mobile.core.qr.MobileQrRouter
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.MobileEndpointCatalog
import org.simplepoint.mobile.core.server.MobileOAuthMetadata
import org.simplepoint.mobile.core.server.MobileServerCapabilities
import org.simplepoint.mobile.feature.ai.AiAssistantStore
import org.simplepoint.mobile.feature.ai.AiChatAttachmentPayload
import org.simplepoint.mobile.feature.content.ContentKind
import org.simplepoint.mobile.feature.content.ContentStore
import org.simplepoint.mobile.feature.portal.PortalStore
import org.simplepoint.mobile.feature.search.GlobalSearchEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContentAiPortalAndSearchTest {

    private val discovery = MobileDiscoveryDocument(
        schemaVersion = "1",
        serverId = "srv-sync",
        serverName = "SimplePoint",
        deploymentMode = "gateway",
        apiBaseUrl = "https://home.simplepoint.online:8000",
        oauth = MobileOAuthMetadata(
            issuer = "https://auth.simplepoint.online:8000",
            authorizationEndpoint = "https://auth.simplepoint.online:8000/oauth2/authorize",
            tokenEndpoint = "https://auth.simplepoint.online:8000/oauth2/token",
            revocationEndpoint = "https://auth.simplepoint.online:8000/oauth2/revoke",
            userInfoEndpoint = "https://home.simplepoint.online:8000/userinfo",
            jwksUri = "https://auth.simplepoint.online:8000/oauth2/jwks",
            clientId = "simplepoint-mobile",
            redirectUri = "simplepoint://oauth/callback",
            postLogoutRedirectUri = "simplepoint://oauth/logout",
            scopes = listOf("openid", "profile", "tenant"),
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
            attendance = "/common/attendance",
            contacts = "/common/contacts",
            portal = "/common/portal",
            content = "/common/content",
            globalSearch = "/common/search",
            workflowPending = "/workflow/tasks/pending",
            workflowCompleted = "/workflow/tasks/completed",
            analytics = "/app/analytics",
            aiAssistant = "/ai/assistant",
            infra = "/auditing/infra"
        ),
        capabilities = MobileServerCapabilities(
            bearerApi = true,
            workflow = true,
            lowcodeForms = true,
            analytics = true,
            notifications = true,
            mobilePush = true,
            attendance = true,
            contacts = true,
            portal = true,
            content = true,
            aiAssistant = true,
            globalSearch = true,
            infra = true
        ),
        minSupportedAppVersion = "1.0.0"
    )

    private val workspace = TenantWorkspaceContext(
        serverId = "srv-sync",
        userId = "u-admin",
        scopeType = WorkspaceScopeType.TENANT,
        tenantId = "t-nebula",
        contextId = "ctx-nebula"
    )

    private suspend fun buildApi(engine: MockEngine): SimplePointHttpClient {
        val http = HttpClient(engine)
        val tokens = InMemorySecureTokenStore()
        tokens.write(
            AuthSessionTokens(
                serverId = "srv-sync",
                accessToken = "tok-sync",
                refreshToken = "ref-sync",
                idToken = null,
                tokenType = "Bearer",
                expiresAtEpochMs = Long.MAX_VALUE / 2,
                scope = "openid profile"
            )
        )
        val auth = OAuth2PkceCoordinator(http, tokens)
        auth.restoreSession("srv-sync")
        return SimplePointHttpClient(http, auth)
    }

    @Test
    fun contentStoreLoadsListsDetailAckLikeAndCommentsAndClearsOnScopeChange() = runTest {
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path == "/common/content/announcements" -> respond(
                    content = """{"content":[{"id":"ann-1","code":"ANN-01","title":"年终评优通知","category":"HR","priority":"URGENT","pinned":true,"requireAck":true,"currentUserAcknowledged":false}],"totalElements":1,"totalPages":1,"number":0,"size":20}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/content/announcements/ann-1" -> respond(
                    content = """{"id":"ann-1","code":"ANN-01","title":"年终评优通知","contentMarkdown":"# 评优细则\n请及时签收","requireAck":true,"currentUserAcknowledged":false}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                request.method == HttpMethod.Post && path == "/common/content/announcements/ann-1/ack" -> respond(
                    content = """{"id":"ann-1","code":"ANN-01","title":"年终评优通知","contentMarkdown":"# 评优细则\n请及时签收","requireAck":true,"currentUserAcknowledged":true,"currentUserAcknowledgedAt":"2026-12-20T10:00:00Z"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/content/news" -> respond(
                    content = """{"content":[{"id":"news-1","title":"星云科技发布 V3","channel":"PRODUCT","headline":true,"allowComments":true,"likeCount":3,"commentCount":1,"currentUserLiked":false}],"totalElements":1,"totalPages":1,"number":0,"size":20}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/content/news/news-1" -> respond(
                    content = """{"id":"news-1","title":"星云科技发布 V3","contentMarkdown":"全新体验","channel":"PRODUCT","allowComments":true,"likeCount":3,"commentCount":1,"currentUserLiked":false}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                request.method == HttpMethod.Get && path == "/common/content/news/news-1/comments" -> respond(
                    content = """[{"id":"c-1","newsId":"news-1","userName":"林舟","body":"恭喜发布！"}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                request.method == HttpMethod.Post && path == "/common/content/news/news-1/like" -> respond(
                    content = """{"id":"news-1","title":"星云科技发布 V3","contentMarkdown":"全新体验","channel":"PRODUCT","allowComments":true,"likeCount":4,"commentCount":1,"currentUserLiked":true}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                request.method == HttpMethod.Post && path == "/common/content/news/news-1/comments" -> respond(
                    content = """{"id":"c-2","newsId":"news-1","userName":"管理员","body":"棒！"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                else -> respond(content = "{}", status = HttpStatusCode.NotFound, headers = jsonHeaders)
            }
        }
        val store = ContentStore(buildApi(engine))
        store.loadList(discovery, workspace, ContentKind.ANNOUNCEMENT)
        assertEquals(1, store.state.value.announcements.size)
        assertEquals("年终评优通知", store.state.value.announcements.first().title)

        val detailRes = store.loadDetail(discovery, workspace, ContentKind.ANNOUNCEMENT, "ann-1")
        assertTrue(detailRes.isSuccess)
        assertFalse(store.state.value.selectedItem!!.acknowledged)

        val ackRes = store.acknowledge(discovery, workspace, ContentKind.ANNOUNCEMENT, "ann-1", "已阅")
        assertTrue(ackRes.isSuccess)
        assertTrue(store.state.value.selectedItem!!.acknowledged)

        store.loadList(discovery, workspace, ContentKind.NEWS)
        store.loadDetail(discovery, workspace, ContentKind.NEWS, "news-1")
        assertEquals(1, store.state.value.selectedComments.size)
        val likeRes = store.toggleNewsLike(discovery, workspace, "news-1")
        assertTrue(likeRes.isSuccess)
        assertTrue(store.state.value.selectedItem!!.currentUserLiked)
        assertEquals(4L, store.state.value.selectedItem!!.likeCount)

        val commentRes = store.postNewsComment(discovery, workspace, "news-1", "棒！")
        assertTrue(commentRes.isSuccess)
        assertEquals(2, store.state.value.selectedComments.size)

        store.clearForScopeChange()
        assertTrue(store.state.value.announcements.isEmpty())
        assertNull(store.state.value.selectedItem)
    }

    @Test
    fun aiAssistantStoreSupportsAttachmentsChatHitlAndConversationLifecycle() = runTest {
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path == "/ai/assistant/agents" -> respond(
                    content = """[{"id":"ag-1","code":"global-copilot","name":"企业全局助手","description":"检索制度与数据","enabled":true,"publishToGlobalCopilot":true,"allowUserModelSwitch":true,"allowUserThinkingSwitch":true,"defaultModelId":"m-1","defaultThinkingEffort":"MEDIUM","availableModels":[{"id":"m-1","name":"mimo-v2.6-flash","modelKey":"mimo-v2.6-flash"}]}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/ai/assistant/models" -> respond(
                    content = """[{"id":"m-1","name":"mimo-v2.6-flash","modelKey":"mimo-v2.6-flash"}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                request.method == HttpMethod.Get && path == "/ai/assistant/conversations" -> respond(
                    content = """{"content":[],"totalElements":0}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                request.method == HttpMethod.Post && path == "/ai/assistant/chat" -> respond(
                    content = """{"conversation":{"id":"conv-1","agentCode":"global-copilot","agentName":"企业全局助手","title":"分析附件","modelId":"m-1","thinkingEffort":"HIGH","messageCount":2},"assistantMessage":{"id":"msg-2","conversationId":"conv-1","role":"ASSISTANT","content":"已分析完成，需要确认写入操作。","reasoningContent":"检查附件内容","thinkingEffort":"HIGH","toolTraces":[{"toolCode":"app.create","toolName":"提交单据","status":"WAITING_CONFIRMATION"}],"citations":[{"sourceType":"POLICY","title":"报销制度","linkUrl":"/content/policies/p-1"}],"pendingAction":{"id":"act-1","toolCode":"app.create","toolName":"提交单据","argumentsJson":"{\"amount\":500}","status":"PENDING"}}}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                request.method == HttpMethod.Post && path == "/ai/assistant/actions/act-1/decision" -> respond(
                    content = """{"conversation":{"id":"conv-1","agentCode":"global-copilot","agentName":"企业全局助手","title":"分析附件","messageCount":3},"assistantMessage":{"id":"msg-3","conversationId":"conv-1","role":"ASSISTANT","content":"单据已提交成功！"}}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                request.method == HttpMethod.Delete && path == "/ai/assistant/conversations/conv-1" -> respond(
                    content = "",
                    status = HttpStatusCode.NoContent
                )
                else -> respond(content = "{}", status = HttpStatusCode.NotFound, headers = jsonHeaders)
            }
        }
        val store = AiAssistantStore(buildApi(engine))
        store.loadBootstrap(discovery, workspace)
        assertEquals(1, store.state.value.agents.size)
        assertEquals("global-copilot", store.state.value.activeAgentCode)
        assertEquals("m-1", store.state.value.selectedModelId)

        // Attachment validation: reject > 5 MiB
        val tooLarge = store.addDraftAttachment(
            AiChatAttachmentPayload(fileName = "huge.pdf", mimeType = "application/pdf", base64Data = "AA==", size = 6L * 1024 * 1024)
        )
        assertNotNull(tooLarge)
        assertNull(
            store.addDraftAttachment(
                AiChatAttachmentPayload(fileName = "spec.txt", mimeType = "text/plain", base64Data = "SGVsbG8=", size = 5L, kind = "DOCUMENT")
            )
        )
        assertEquals(1, store.state.value.draftAttachments.size)

        store.selectThinkingEffort("HIGH")
        val turnRes = store.sendMessage(discovery, workspace, "帮我分析这份单据")
        assertTrue(turnRes.isSuccess)
        assertEquals("conv-1", store.state.value.activeConversationId)
        assertEquals(2, store.state.value.messages.size)
        assertEquals("PENDING", store.state.value.messages.last().pendingAction?.status)
        assertTrue(store.state.value.draftAttachments.isEmpty())

        val decisionRes = store.decidePendingAction(discovery, workspace, "act-1", approve = true)
        assertTrue(decisionRes.isSuccess)
        assertEquals(3, store.state.value.messages.size)
        assertEquals("APPROVED", store.state.value.messages[1].pendingAction?.status)

        val delRes = store.deleteConversation(discovery, workspace, "conv-1")
        assertTrue(delRes.isSuccess)
        assertNull(store.state.value.activeConversationId)
        assertTrue(store.state.value.messages.isEmpty())
    }

    @Test
    fun portalStoreHydratesContentBannersAiAgentsAndInfraSnapshot() = runTest {
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when (path) {
                "/common/portal/runtime/active" -> respond(
                    content = """{
                      "scopeType": "SYSTEM",
                      "activePortal": {"id": "p-sys", "scopeType": "SYSTEM", "code": "portal_system_ops", "name": "系统运维门户"},
                      "availablePortals": [{"id": "p-sys", "scopeType": "SYSTEM", "code": "portal_system_ops", "name": "系统运维门户"}],
                      "effectiveDocument": {
                        "contractVersion": "portal.v1",
                        "widgets": [
                          {"instanceId": "w-banner", "widgetType": "content.banner-carousel", "title": "轮播", "mobile": {"visible": true, "order": 0}, "config": {"sourceMode": "CONTENT_NEWS", "maxDynamicItems": 3}},
                          {"instanceId": "w-ann", "widgetType": "content.announcements", "title": "公告", "mobile": {"visible": true, "order": 1}, "config": {"limit": 5}},
                          {"instanceId": "w-pol", "widgetType": "content.policies", "title": "制度", "mobile": {"visible": true, "order": 2}, "config": {"limit": 5}},
                          {"instanceId": "w-news", "widgetType": "content.news-feed", "title": "新闻", "mobile": {"visible": true, "order": 3}, "config": {"limit": 5}},
                          {"instanceId": "w-ai", "widgetType": "ai.agent-chat", "title": "AI助手", "mobile": {"visible": true, "order": 4}, "config": {"agentCode": "global-copilot", "quickPrompts": ["查制度", "查路由"]}},
                          {"instanceId": "w-svc", "widgetType": "infra.service-health", "title": "服务健康", "mobile": {"visible": true, "order": 5}, "config": {}}
                        ]
                      }
                    }""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                "/common/content/portal-feed/banners" -> respond(
                    content = """[{"id":"b-1","sourceType":"NEWS","title":"头条轮播","linkUrl":"/content/news/news-1"}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                "/common/content/portal-feed/announcements" -> respond(
                    content = """[{"id":"ann-1","title":"停机维护通知","requireAck":true}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                "/common/content/portal-feed/policies" -> respond(
                    content = """[{"id":"pol-1","title":"信息安全制度","versionLabel":"v1.2"}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                "/common/content/portal-feed/news" -> respond(
                    content = """[{"id":"news-1","title":"季度复盘","channel":"COMPANY"}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                "/ai/assistant/agents" -> respond(
                    content = """[{"id":"ag-1","code":"global-copilot","name":"企业全局助手","enabled":true,"publishToGlobalCopilot":true}]""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                "/auditing/infra/snapshot" -> respond(
                    content = """{"totalServices":8,"healthyServices":8,"totalInstances":8,"healthyInstances":8,"rpcRouteCount":14,"httpRouteCount":22,"gatewayRouteCount":9,"rpcTotalCalls":1200,"rpcFailedCalls":0,"recentConfigChangeCount":3,"brokerOverview":{"providerType":"RABBITMQ","status":"UP","queueCount":12,"messagesReady":0},"eventLedger":{"tablesAvailable":true,"outboxPending":0,"outboxDead":0,"inboxDead":0},"services":[{"serviceId":"common","healthStatus":"UP","healthyInstances":1,"totalInstances":1}]}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                else -> respond(content = "[]", status = HttpStatusCode.OK, headers = jsonHeaders)
            }
        }
        val portal = PortalStore(buildApi(engine))
        assertTrue(portal.loadActivePortal(discovery, workspace))
        val state = portal.state.value
        assertEquals(6, state.orderedMobileWidgets().size)
        assertEquals(1, state.embeddedBanners["w-banner"]?.size)
        assertEquals(1, state.embeddedContentFeeds["w-ann"]?.items?.size)
        assertEquals(1, state.embeddedContentFeeds["w-pol"]?.items?.size)
        assertEquals(1, state.embeddedContentFeeds["w-news"]?.items?.size)
        assertEquals(1, state.embeddedAiAgents.size)
        assertEquals(8, state.infraSnapshot?.healthyServices)
        assertEquals("UP", state.infraSnapshot?.brokerOverview?.status)
    }

    @Test
    fun globalSearchUsesUnifiedEndpointAndRoutesContentAndAiDeepLinks() = runTest {
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        val engine = MockEngine { request ->
            if (request.url.encodedPath == "/common/search") {
                respond(
                    content = """{"query":"差旅","limit":6,"totalHits":2,"searchedTypes":["POLICY","ANNOUNCEMENT"],"degradedTypes":[],"categories":[{"key":"policy","type":"POLICY","count":1,"items":[{"id":"pol-1","type":"POLICY","category":"FINANCE","title":"差旅报销制度","url":"/content/policies/pol-1","badge":"v2.0"}]},{"key":"announcement","type":"ANNOUNCEMENT","count":1,"items":[{"id":"ann-1","type":"ANNOUNCEMENT","category":"FINANCE","title":"差旅标准调整通知","url":"/content/announcements/ann-1","badge":"URGENT"}]}]}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
            } else {
                respond(content = "{}", status = HttpStatusCode.NotFound, headers = jsonHeaders)
            }
        }
        val search = GlobalSearchEngine(buildApi(engine))
        search.search("差旅", discovery, workspace, emptyList(), emptyList())
        assertTrue(search.state.value.usedUnifiedEndpoint)
        assertEquals(2, search.state.value.serverCategories.size)
        assertEquals(2, search.state.value.totalHitCount)

        // Deep link & QR routing for Content & AI
        val contentDest = PushDeepLinkRouter.resolve(
            PushDeepLinkTarget(serverId = "srv-sync", tenantId = "t-nebula", routePath = "/content/policies/pol-1")
        )
        assertTrue(contentDest is MobileDestination.ContentItem)
        assertEquals("POLICY", contentDest.kind)
        assertEquals("pol-1", contentDest.itemId)

        val aiDest = PushDeepLinkRouter.resolve(
            PushDeepLinkTarget(serverId = "srv-sync", tenantId = "t-nebula", routePath = "/ai/assistant?agent=global-copilot&q=hello")
        )
        assertTrue(aiDest is MobileDestination.AiAssistant)
        assertEquals("global-copilot", aiDest.agentCode)
        assertEquals("hello", aiDest.initialPrompt)

        val qrContent = MobileQrRouter.parseNotificationLink("/content/news/news-99")
        assertEquals(MobileQrAction.OpenContent("NEWS", "news-99"), qrContent)

        val qrAi = MobileQrRouter.parseNotificationLink("/ai/assistant?agent=hr-bot&q=请假政策")
        assertEquals(MobileQrAction.OpenAiAssistant("hr-bot", "请假政策"), qrAi)
    }
}
