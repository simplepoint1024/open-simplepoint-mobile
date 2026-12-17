package org.simplepoint.mobile.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import org.simplepoint.mobile.core.auth.AuthSessionTokens
import org.simplepoint.mobile.core.auth.InMemorySecureTokenStore
import org.simplepoint.mobile.core.auth.OAuth2PkceCoordinator
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.auth.WorkspaceScopeType
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.MobileEndpointCatalog
import org.simplepoint.mobile.core.server.MobileOAuthMetadata
import org.simplepoint.mobile.core.server.MobileServerCapabilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SimplePointHttpClientTest {

    @Serializable
    private data class PingPayload(val ok: Boolean)

    private val fixedClock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_700_000_000_000L)
    }

    private fun sampleDiscovery(): MobileDiscoveryDocument = MobileDiscoveryDocument(
        schemaVersion = "1",
        serverId = "sp-main",
        serverName = "SimplePoint",
        deploymentMode = "gateway",
        apiBaseUrl = "https://erp.example.com",
        oauth = MobileOAuthMetadata(
            issuer = "https://auth.example.com",
            authorizationEndpoint = "https://auth.example.com/oauth2/authorize",
            tokenEndpoint = "https://auth.example.com/oauth2/token",
            revocationEndpoint = "https://auth.example.com/oauth2/revoke",
            userInfoEndpoint = "https://erp.example.com/userinfo",
            jwksUri = "https://auth.example.com/oauth2/jwks",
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
            attendance = false
        ),
        minSupportedAppVersion = "1.0.0"
    )

    @Test
    fun scopeRulesSeparateGlobalAndTenantRoutesAccurately() {
        assertFalse(ApiScopeRules.requiresTenantContext("/userinfo"))
        assertFalse(ApiScopeRules.requiresTenantContext("/common/users/preferences?key=appearance.v1"))
        assertFalse(ApiScopeRules.requiresTenantContext("/common/notifications/devices"))
        assertFalse(ApiScopeRules.requiresTenantContext("/common/notifications/devices/dev-1"))
        assertFalse(ApiScopeRules.requiresTenantContext("/common/tenants/current"))
        assertFalse(ApiScopeRules.requiresTenantContext("/common/tenants/current-roles?tenantId=t1"))
        assertFalse(ApiScopeRules.requiresTenantContext("/common/tenants/authorization-context-id"))

        assertTrue(ApiScopeRules.requiresTenantContext("/common/resources/service-routes"))
        assertTrue(ApiScopeRules.requiresTenantContext("/common/personal/overview"))
        assertTrue(ApiScopeRules.requiresTenantContext("/workflow/tasks/pending"))
        assertTrue(ApiScopeRules.requiresTenantContext("/app/analytics/dashboards"))
    }

    @Test
    fun autoFetchesAndCachesContextIdAndClearsCacheOnScopeSwitch() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_VALID",
                refreshToken = "RT_1",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )

        var contextIdFetchCount = 0
        var lastTenantHeader: String? = null
        var lastRoleHeader: String? = null
        var lastContextHeader: String? = null
        var lastClientHeader: String? = null

        val mockHttp = HttpClient(MockEngine { req ->
            when {
                req.url.encodedPath == ApiScopeRules.CONTEXT_ID_PATH -> {
                    contextIdFetchCount++
                    assertNull(req.headers["X-Tenant-Id"], "Context-ID fetch itself must be global")
                    respond(
                        content = "\"ctx-generated-$contextIdFetchCount\"",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                else -> {
                    lastTenantHeader = req.headers["X-Tenant-Id"]
                    lastRoleHeader = req.headers["X-Role-Id"]
                    lastContextHeader = req.headers["X-Context-Id"]
                    lastClientHeader = req.headers["X-SimplePoint-Client"]
                    respond(
                        content = """{"ok":true}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
            }
        })

        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth, MessageCatalog("zh-CN"), platformTag = "android", appVersion = "1.0.0")
        val workspace = TenantWorkspaceContext(
            serverId = discovery.serverId,
            userId = "u-1",
            scopeType = WorkspaceScopeType.TENANT,
            tenantId = "tenant-a",
            roleId = "role-approver"
        )

        api.get(discovery, "/workflow/tasks/pending", PingPayload.serializer(), workspace)
        api.get(discovery, "/workflow/tasks/completed", PingPayload.serializer(), workspace)

        assertEquals(1, contextIdFetchCount, "X-Context-Id should be cached per (server, tenant, role)")
        assertEquals("tenant-a", lastTenantHeader)
        assertEquals("role-approver", lastRoleHeader)
        assertEquals("ctx-generated-1", lastContextHeader)
        assertEquals("mobile/android/1.0.0", lastClientHeader)

        api.clearScopedCaches()
        api.get(discovery, "/workflow/tasks/pending", PingPayload.serializer(), workspace)
        assertEquals(2, contextIdFetchCount)
        assertEquals("ctx-generated-2", lastContextHeader)
    }

    @Test
    fun translatesDomainErrorEnvelopeByMessageKeyAndRespects401IdempotencyPolicy() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_STALE",
                refreshToken = "RT_1",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )

        var getAttempts = 0
        var nonIdempotentPostAttempts = 0

        val mockHttp = HttpClient(MockEngine { req ->
            when {
                req.url.encodedPath == "/oauth2/token" -> {
                    respond(
                        content = """{"access_token":"AT_FRESH","refresh_token":"RT_2","expires_in":1800}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                req.url.encodedPath == "/userinfo" -> {
                    getAttempts++
                    if (req.headers[HttpHeaders.Authorization] == "Bearer AT_STALE") {
                        respond("{}", HttpStatusCode.Unauthorized)
                    } else {
                        respond(
                            """{"ok":true}""",
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                        )
                    }
                }
                req.url.encodedPath == "/common/users/preferences" && req.method.value == "POST" -> {
                    nonIdempotentPostAttempts++
                    respond(
                        content = """{"code":"AUTH_401","messageKey":"error.unauthorized","message":"Raw English text"}""",
                        status = HttpStatusCode.Unauthorized,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                req.url.encodedPath == "/common/i18n/messages/mapping" -> {
                    respond(
                        content = """{"code":"OPTIMISTIC_LOCK","messageKey":"error.conflict","message":"Row version mismatch","requestId":"req-99"}""",
                        status = HttpStatusCode.Conflict,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                else -> respond("{}", HttpStatusCode.OK)
            }
        })

        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth, MessageCatalog("zh-CN"))

        // Non-idempotent POST must NOT blindly retry on 401
        val postEx = assertFailsWith<SimplePointApiException> {
            api.post(
                discovery = discovery,
                path = "/common/users/preferences",
                body = PingPayload(true),
                serializer = PingPayload.serializer(),
                deserializer = PingPayload.serializer(),
                idempotent = false
            )
        }
        assertEquals(1, nonIdempotentPostAttempts)
        assertEquals("登录状态已失效，请重新登录", postEx.userMessage)

        // GET retries once after single-flight refresh and succeeds
        val res = api.get(discovery, "/userinfo", PingPayload.serializer())
        assertTrue(res.ok)
        assertEquals(2, getAttempts)

        // Error envelope translates strictly by messageKey while preserving diagnostic code & requestId
        val conflictEx = assertFailsWith<SimplePointApiException> {
            api.get(discovery, "/common/i18n/messages/mapping", PingPayload.serializer())
        }
        assertEquals(409, conflictEx.statusCode)
        assertEquals("OPTIMISTIC_LOCK", conflictEx.code)
        assertEquals("req-99", conflictEx.requestId)
        assertEquals("数据已被他人修改，请刷新后重试", conflictEx.userMessage)
    }

    @Test
    fun proxyImageUrlSnapsToPlatformApprovedWidthsWithoutPresignedUrls() {
        val discovery = sampleDiscovery()
        val mockHttp = HttpClient(MockEngine { error("unused") })
        val api = SimplePointHttpClient(mockHttp, OAuth2PkceCoordinator(mockHttp, InMemorySecureTokenStore()))

        assertEquals("https://erp.example.com/common/object-storage/images/img-1?w=64", api.proxyImageUrl(discovery, "img-1", 40))
        assertEquals("https://erp.example.com/common/object-storage/images/img-1?w=128", api.proxyImageUrl(discovery, "img-1", 100))
        assertEquals("https://erp.example.com/common/object-storage/images/img-1?w=256", api.proxyImageUrl(discovery, "img-1", 200))
        assertEquals("https://erp.example.com/common/object-storage/images/img-1?w=512", api.proxyImageUrl(discovery, "img-1", 1024))
    }

    @Test
    fun resolveAuthenticatedImageUrlAvoidsDoubleApiPrefixAndAppendsWidth() {
        val apiBaseDiscovery = sampleDiscovery().copy(apiBaseUrl = "https://erp.example.com/api")
        val mockHttp = HttpClient(MockEngine { error("unused") })
        val api = SimplePointHttpClient(mockHttp, OAuth2PkceCoordinator(mockHttp, InMemorySecureTokenStore()))

        // Must strip duplicate /api prefix when apiBaseUrl already ends with /api
        assertEquals(
            "https://erp.example.com/api/common/object-storage/images/av-1?w=128",
            api.resolveAuthenticatedImageUrl(apiBaseDiscovery, "/api/common/object-storage/images/av-1", 128)
        )
        assertEquals(
            "https://erp.example.com/api/common/object-storage/images/av-2?w=128",
            api.resolveAuthenticatedImageUrl(apiBaseDiscovery, "/common/object-storage/images/av-2", 128)
        )
        assertEquals(
            "https://erp.example.com/api/common/object-storage/images/av-3?w=64",
            api.resolveAuthenticatedImageUrl(apiBaseDiscovery, "/common/object-storage/images/av-3?w=64", 128)
        )
        assertEquals(
            "https://cdn.example.com/avatar.png",
            api.resolveAuthenticatedImageUrl(apiBaseDiscovery, "https://cdn.example.com/avatar.png", 128)
        )
    }

    @Test
    fun authenticatedImageHeadersIncludeTenantRoleContextAndRefreshOnDemand() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_OLD",
                refreshToken = "RT_1",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        val mockHttp = HttpClient(MockEngine { req ->
            when (req.url.encodedPath) {
                "/common/tenants/authorization-context-id" -> respond("\"ctx-img-1\"", HttpStatusCode.OK, jsonHeaders)
                "/oauth2/token" -> respond(
                    """{"access_token":"AT_NEW","refresh_token":"RT_2","expires_in":3600,"token_type":"Bearer"}""",
                    HttpStatusCode.OK,
                    jsonHeaders
                )
                else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            }
        })
        val auth = OAuth2PkceCoordinator(mockHttp, tokenStore, fixedClock)
        val api = SimplePointHttpClient(mockHttp, auth)
        val workspace = TenantWorkspaceContext("sp-main", "u-1", WorkspaceScopeType.TENANT, "t-1", "r-1")

        val initial = api.authenticatedImageHeaders(discovery, workspace, forceRefresh = false)
        assertEquals("Bearer AT_OLD", initial[HttpHeaders.Authorization])
        assertEquals("t-1", initial["X-Tenant-Id"])
        assertEquals("r-1", initial["X-Role-Id"])
        assertEquals("ctx-img-1", initial["X-Context-Id"])
        assertEquals("image/*, */*", initial[HttpHeaders.Accept])

        val refreshed = api.authenticatedImageHeaders(discovery, workspace, forceRefresh = true)
        assertEquals("Bearer AT_NEW", refreshed[HttpHeaders.Authorization])
    }
}
