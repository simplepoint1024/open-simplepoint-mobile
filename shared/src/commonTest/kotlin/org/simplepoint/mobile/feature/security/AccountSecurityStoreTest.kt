package org.simplepoint.mobile.feature.security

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
import org.simplepoint.mobile.core.network.ApiScopeRules
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.MobileEndpointCatalog
import org.simplepoint.mobile.core.server.MobileOAuthMetadata
import org.simplepoint.mobile.core.server.MobileServerCapabilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountSecurityStoreTest {

    private val discovery = MobileDiscoveryDocument(
        schemaVersion = "1",
        serverId = "srv-sec",
        serverName = "Acme",
        deploymentMode = "standalone",
        apiBaseUrl = "https://acme.example.test",
        oauth = MobileOAuthMetadata(
            issuer = "https://auth.acme.example.test",
            authorizationEndpoint = "https://auth.acme.example.test/oauth2/authorize",
            tokenEndpoint = "https://auth.acme.example.test/oauth2/token",
            revocationEndpoint = "https://auth.acme.example.test/oauth2/revoke",
            userInfoEndpoint = "https://auth.acme.example.test/userinfo",
            jwksUri = "https://auth.acme.example.test/oauth2/jwks",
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
            attendance = "/common/attendance",
            contacts = "/common/contacts",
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
            contacts = true,
            accountSecurity = true
        ),
        minSupportedAppVersion = "1.0.0"
    )

    @Test
    fun accountSecurityRoutesAreGlobalAndNeverRequireTenantContext() {
        assertFalse(ApiScopeRules.requiresTenantContext("/common/oidc/account/sessions"))
        assertFalse(ApiScopeRules.requiresTenantContext("/common/oidc/account/sessions/others"))
        assertFalse(ApiScopeRules.requiresTenantContext("/common/oidc/account/sessions/oauth%3A1"))
        assertFalse(ApiScopeRules.requiresTenantContext("/common/oidc/account/external-identities"))
        assertFalse(ApiScopeRules.requiresTenantContext("/common/oidc/account/external-identities/github/link-ticket"))
    }

    @Test
    fun listsRevokesSessionsAndManagesExternalIdentityConnections() = runTest {
        var seenDeviceHeader: String? = null
        var revokedPath: String? = null
        var unlinkedProvider: String? = null

        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            seenDeviceHeader = request.headers["X-SimplePoint-Device-Name"]
            assertNull(request.headers["X-Tenant-Id"], "Account security endpoints must not send X-Tenant-Id")

            when {
                path == "/common/oidc/account/sessions" && request.method == HttpMethod.Get -> respond(
                    content = """
                        [
                          {
                            "id": "oauth:mob-1",
                            "sessionType": "OAUTH2",
                            "clientType": "ANDROID",
                            "deviceName": "Samsung SM-S9260",
                            "osName": "Android",
                            "appVersion": "1.0.0",
                            "ipAddress": "10.0.0.12",
                            "createdAt": "2026-12-14T10:00:00Z",
                            "lastActiveAt": "2026-12-14T11:00:00Z",
                            "current": true
                          },
                          {
                            "id": "browser:web-9",
                            "sessionType": "BROWSER",
                            "clientType": "WEB",
                            "deviceName": "Chrome on macOS",
                            "osName": "macOS",
                            "ipAddress": "10.0.0.88",
                            "createdAt": "2026-12-14T08:00:00Z",
                            "lastActiveAt": "2026-12-14T10:30:00Z",
                            "current": false
                          }
                        ]
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )

                (path == "/common/oidc/account/sessions/browser:web-9" ||
                    path == "/common/oidc/account/sessions/browser%3Aweb-9") &&
                    request.method == HttpMethod.Delete -> {
                    revokedPath = path
                    respond(content = "", status = HttpStatusCode.OK, headers = jsonHeaders)
                }

                path == "/common/oidc/account/sessions/others" && request.method == HttpMethod.Delete -> respond(
                    content = """{"revokedCount":1}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )

                path == "/common/oidc/account/external-identities" && request.method == HttpMethod.Get -> respond(
                    content = """
                        [
                          {
                            "registrationId": "github",
                            "displayName": "GitHub",
                            "preset": "GITHUB",
                            "enabled": true,
                            "linked": true,
                            "email": "dev@example.com",
                            "linkedAt": "2026-11-01T00:00:00Z"
                          },
                          {
                            "registrationId": "google",
                            "displayName": "Google",
                            "preset": "GOOGLE",
                            "enabled": true,
                            "linked": false
                          }
                        ]
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )

                path == "/common/oidc/account/external-identities/github" && request.method == HttpMethod.Delete -> {
                    unlinkedProvider = "github"
                    respond(content = "", status = HttpStatusCode.OK, headers = jsonHeaders)
                }

                path == "/common/oidc/account/external-identities/google/link-ticket" && request.method == HttpMethod.Post -> respond(
                    content = """{"registrationId":"google","ticket":"t-123","linkPath":"/account/external-identities/handoff?ticket=t-123","expiresInSeconds":120}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )

                else -> respond(content = """{"code":"NOT_FOUND"}""", status = HttpStatusCode.NotFound, headers = jsonHeaders)
            }
        }

        val tokenStore = InMemorySecureTokenStore().apply {
            write(
                AuthSessionTokens(
                    serverId = discovery.serverId,
                    accessToken = "tok-abc",
                    refreshToken = "ref-abc",
                    idToken = null,
                    expiresAtEpochMs = Long.MAX_VALUE / 2
                )
            )
        }
        val http = HttpClient(engine)
        val auth = OAuth2PkceCoordinator(
            httpClient = http,
            tokenStore = tokenStore,
            platformTag = "android",
            appVersion = "1.0.0",
            deviceName = "Samsung SM-S9260"
        )
        val api = SimplePointHttpClient(
            httpClient = http,
            authCoordinator = auth,
            platformTag = "android",
            appVersion = "1.0.0",
            deviceName = "Samsung SM-S9260"
        )
        val store = AccountSecurityStore(api)

        store.loadAll(discovery)
        assertEquals("Samsung SM-S9260", seenDeviceHeader)
        assertEquals(2, store.state.value.sessions.size)
        assertEquals(1, store.state.value.otherSessionCount)
        assertEquals(2, store.state.value.externalIdentities.size)

        val wasCurrent = store.revokeSession(discovery, "browser:web-9").getOrThrow()
        assertFalse(wasCurrent)
        assertTrue(
            revokedPath == "/common/oidc/account/sessions/browser:web-9" ||
                revokedPath == "/common/oidc/account/sessions/browser%3Aweb-9"
        )
        assertEquals(1, store.state.value.sessions.size)
        assertTrue(store.state.value.sessions.single().current)

        val revokedOthers = store.revokeOtherSessions(discovery).getOrThrow()
        assertEquals(1, revokedOthers)

        store.unlinkExternalIdentity(discovery, "github").getOrThrow()
        assertEquals("github", unlinkedProvider)
        assertFalse(store.state.value.externalIdentities.first { it.registrationId == "github" }.linked)

        val linkUrl = store.requestExternalLinkUrl(discovery, "google").getOrThrow()
        assertEquals("https://auth.acme.example.test/account/external-identities/handoff?ticket=t-123", linkUrl)
    }

    @Test
    fun nativeTwoFactorLifecycleStatusSetupConfirmAndDisable() = runTest {
        var enabledOnServer = false
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            assertNull(request.headers["X-Tenant-Id"], "2FA endpoints must not require X-Tenant-Id")
            when {
                path == "/common/users/me/2fa/status" && request.method == HttpMethod.Get -> respond(
                    content = """{"twoFactorEnabled":$enabledOnServer,"twoFactorEnforced":false,"twoFactorSetupRequired":false,"pending":false}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/users/me/2fa/setup" && request.method == HttpMethod.Post -> respond(
                    content = """{"secret":"JBSWY3DPEHPK3PXP","otpauthUrl":"otpauth://totp/SimplePoint:alice?secret=JBSWY3DPEHPK3PXP&issuer=SimplePoint","expiresInSeconds":300}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )
                path == "/common/users/me/2fa/confirm" && request.method == HttpMethod.Post -> {
                    enabledOnServer = true
                    respond(
                        content = """{"twoFactorEnabled":true,"requiresRelogin":false}""",
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders
                    )
                }
                path == "/common/users/me/2fa/disable" && request.method == HttpMethod.Post -> {
                    enabledOnServer = false
                    respond(
                        content = """{"twoFactorEnabled":false,"twoFactorEnforced":false,"twoFactorSetupRequired":false,"pending":false}""",
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders
                    )
                }
                else -> respond(content = """{"code":"NOT_FOUND"}""", status = HttpStatusCode.NotFound, headers = jsonHeaders)
            }
        }
        val tokenStore = InMemorySecureTokenStore().apply {
            write(
                AuthSessionTokens(
                    serverId = discovery.serverId,
                    accessToken = "tok-2fa",
                    refreshToken = "ref-2fa",
                    idToken = null,
                    expiresAtEpochMs = Long.MAX_VALUE / 2
                )
            )
        }
        val http = HttpClient(engine)
        val auth = OAuth2PkceCoordinator(httpClient = http, tokenStore = tokenStore)
        val api = SimplePointHttpClient(httpClient = http, authCoordinator = auth)
        val store = AccountSecurityStore(api)

        val initial = store.loadTwoFactorStatus(discovery).getOrThrow()
        assertFalse(initial.twoFactorEnabled)
        assertFalse(store.state.value.twoFactorEnabled)

        val challenge = store.startTwoFactorSetup(discovery).getOrThrow()
        assertEquals("JBSWY3DPEHPK3PXP", challenge.secret)
        assertTrue(store.state.value.twoFactorPending)

        assertTrue(store.confirmTwoFactorSetup(discovery, "12").isFailure)
        val confirmed = store.confirmTwoFactorSetup(discovery, "123456").getOrThrow()
        assertTrue(confirmed.twoFactorEnabled)
        assertTrue(store.state.value.twoFactorEnabled)
        assertNull(store.state.value.twoFactorSetupChallenge)

        assertTrue(store.disableTwoFactor(discovery, "", "123456").isFailure)
        assertTrue(store.disableTwoFactor(discovery, "pass", "12").isFailure)
        val disabled = store.disableTwoFactor(discovery, "my-password", "654321").getOrThrow()
        assertFalse(disabled.twoFactorEnabled)
        assertFalse(store.state.value.twoFactorEnabled)
        assertEquals("two_factor_disabled", store.state.value.statusMessage)
    }
}
