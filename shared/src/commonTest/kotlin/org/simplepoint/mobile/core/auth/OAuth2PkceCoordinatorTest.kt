package org.simplepoint.mobile.core.auth

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.MobileEndpointCatalog
import org.simplepoint.mobile.core.server.MobileOAuthMetadata
import org.simplepoint.mobile.core.server.MobileServerCapabilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OAuth2PkceCoordinatorTest {

    private class FixedClock(private var current: Instant) : Clock {
        override fun now(): Instant = current
        fun advanceSeconds(seconds: Long) {
            current = Instant.fromEpochMilliseconds(current.toEpochMilliseconds() + seconds * 1000L)
        }
    }

    private fun sampleDiscovery(serverId: String = "sp-server-1"): MobileDiscoveryDocument = MobileDiscoveryDocument(
        schemaVersion = "1",
        serverId = serverId,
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
            scopes = listOf("openid", "profile", "roles", "tenant"),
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
    fun buildsPkceAuthorizeUrlValidatesStateAndExchangesCodeIntoVault() = runTest {
        val vaultBacking = mutableMapOf<String, String>()
        val tokenStore = VaultBackedSecureTokenStore(object : SecureStringVault {
            override fun readString(key: String): String? = vaultBacking[key]
            override fun writeString(key: String, value: String) { vaultBacking[key] = value }
            override fun deleteKey(key: String) { vaultBacking.remove(key) }
        })
        var capturedFormBody = ""
        val client = HttpClient(MockEngine { req ->
            capturedFormBody = (req.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
            respond(
                content = """{"access_token":"AT_1","refresh_token":"RT_1","id_token":"ID_1","expires_in":900}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        })
        val clock = FixedClock(Instant.fromEpochMilliseconds(1_700_000_000_000L))
        val coordinator = OAuth2PkceCoordinator(client, tokenStore, clock)
        val discovery = sampleDiscovery()

        val pending = coordinator.createAuthorizationRequest(discovery)
        val parsed = Url(pending.authorizeUrl)
        assertEquals("code", parsed.parameters["response_type"])
        assertEquals("simplepoint-mobile", parsed.parameters["client_id"])
        assertEquals("S256", parsed.parameters["code_challenge_method"])
        assertEquals(pending.pkce.challenge, parsed.parameters["code_challenge"])
        assertEquals(pending.state, parsed.parameters["state"])

        // Mismatched state MUST fail with IllegalStateException and user-friendly message (no developer jargon)
        val badState = coordinator.completeAuthorization(
            discovery,
            pending,
            "simplepoint://oauth/callback?code=abc&state=wrong-state"
        )
        assertTrue(badState.isFailure)
        val badStateError = assertIs<IllegalStateException>(badState.exceptionOrNull())
        assertTrue(badStateError.message.orEmpty().contains("安全校验"))
        assertTrue(!badStateError.message.orEmpty().contains("OAuth state"))

        // Valid callback exchanges code + verifier and persists into vault
        val ok = coordinator.completeAuthorization(
            discovery,
            pending,
            "simplepoint://oauth/callback?code=auth-code-123&state=${pending.state}"
        )
        assertTrue(ok.isSuccess)
        assertTrue(capturedFormBody.contains("grant_type=authorization_code"))
        assertTrue(capturedFormBody.contains("code_verifier=${pending.pkce.verifier}"))
        assertEquals("AT_1", tokenStore.read(discovery.serverId)?.accessToken)
        assertEquals("RT_1", tokenStore.read(discovery.serverId)?.refreshToken)
        assertIs<AuthSessionState.Authenticated>(coordinator.sessionState.value)
    }

    @Test
    fun concurrentForceRefreshRunsSingleFlightAndRotatesRefreshTokenExactlyOnce() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        val clock = FixedClock(Instant.fromEpochMilliseconds(1_700_000_000_000L))
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_EXPIRED",
                refreshToken = "RT_1",
                idToken = null,
                expiresAtEpochMs = clock.now().toEpochMilliseconds() - 5_000L
            )
        )

        var tokenEndpointCalls = 0
        val client = HttpClient(MockEngine { req ->
            tokenEndpointCalls++
            val body = (req.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
            assertTrue(body.contains("grant_type=refresh_token"))
            assertTrue(body.contains("refresh_token=RT_1"))
            delay(20)
            respond(
                content = """{"access_token":"AT_ROTATED_2","refresh_token":"RT_2","expires_in":1800}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        })
        val coordinator = OAuth2PkceCoordinator(client, tokenStore, clock)

        // 10 concurrent coroutines hit 401 with AT_EXPIRED simultaneously
        val results = (1..10).map {
            async { coordinator.forceRefresh(discovery, failedAccessToken = "AT_EXPIRED") }
        }.awaitAll()

        assertEquals(1, tokenEndpointCalls, "Single-use rotating refresh token MUST only be exchanged once")
        results.forEach { res ->
            assertTrue(res.isSuccess)
            assertEquals("AT_ROTATED_2", res.getOrThrow())
        }
        val persisted = tokenStore.read(discovery.serverId)
        assertNotNull(persisted)
        assertEquals("AT_ROTATED_2", persisted.accessToken)
        assertEquals("RT_2", persisted.refreshToken)
    }

    @Test
    fun invalidGrantClearsVaultAndTransitionsToExpired() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_1",
                refreshToken = "RT_REVOKED",
                idToken = null,
                expiresAtEpochMs = 0L
            )
        )
        val client = HttpClient(MockEngine {
            respond(
                content = """{"error":"invalid_grant","error_description":"Refresh token revoked"}""",
                status = HttpStatusCode.BadRequest,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        })
        val coordinator = OAuth2PkceCoordinator(client, tokenStore)

        val result = coordinator.forceRefresh(discovery, failedAccessToken = "AT_1")
        assertTrue(result.isFailure)
        assertNull(tokenStore.read(discovery.serverId))
        assertIs<AuthSessionState.Expired>(coordinator.sessionState.value)
    }

    @Test
    fun logoutRunsDeviceUnregisterHookRevokesTokenAndClearsVault() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_LIVE",
                refreshToken = "RT_LIVE",
                idToken = null,
                expiresAtEpochMs = 9_999_999_999_999L
            )
        )
        var preHookToken: String? = null
        var revokedBody = ""
        var revokeUrl = ""
        val client = HttpClient(MockEngine { req ->
            revokeUrl = req.url.toString()
            revokedBody = (req.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
            respond("", HttpStatusCode.OK)
        })
        val coordinator = OAuth2PkceCoordinator(client, tokenStore)

        coordinator.logout(discovery) { token ->
            preHookToken = token
        }

        assertEquals("AT_LIVE", preHookToken)
        assertEquals("https://auth.example.com/oauth2/revoke", revokeUrl)
        assertTrue(revokedBody.contains("client_id=simplepoint-mobile"))
        assertTrue(revokedBody.contains("token=RT_LIVE"))
        assertNull(tokenStore.read(discovery.serverId))
        assertIs<AuthSessionState.SignedOut>(coordinator.sessionState.value)
    }

    @Test
    fun transientNetworkFailureDuringRefreshPreservesStoredSessionAndDoesNotSignOut() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        val clock = FixedClock(Instant.fromEpochMilliseconds(1_700_000_000_000L))
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_OLD",
                refreshToken = "RT_VALID",
                idToken = null,
                expiresAtEpochMs = clock.now().toEpochMilliseconds() - 10_000L
            )
        )
        val offlineClient = HttpClient(MockEngine {
            throw RuntimeException("Simulated airplane mode / socket timeout")
        })
        val coordinator = OAuth2PkceCoordinator(offlineClient, tokenStore, clock)
        coordinator.restoreSession(discovery.serverId)

        val refreshed = coordinator.refreshIfNeeded(discovery)
        assertEquals(false, refreshed)
        assertNotNull(tokenStore.read(discovery.serverId), "Offline failure must NEVER erase stored refresh token")
        assertEquals("RT_VALID", tokenStore.read(discovery.serverId)?.refreshToken)
        assertIs<AuthSessionState.Authenticated>(coordinator.sessionState.value)
    }

    @Test
    fun refreshIfNeededProactivelySlidesNearExpiryToken() = runTest {
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        val clock = FixedClock(Instant.fromEpochMilliseconds(1_700_000_000_000L))
        // Expires in 2 minutes -> inside default 5-minute proactive leeway
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_NEAR_EXPIRY",
                refreshToken = "RT_SLIDE_1",
                idToken = null,
                expiresAtEpochMs = clock.now().toEpochMilliseconds() + 120_000L
            )
        )
        val client = HttpClient(MockEngine {
            respond(
                content = """{"access_token":"AT_SLIDE_2","refresh_token":"RT_SLIDE_2","expires_in":7200}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        })
        val coordinator = OAuth2PkceCoordinator(client, tokenStore, clock)
        coordinator.restoreSession(discovery.serverId)

        assertTrue(coordinator.refreshIfNeeded(discovery))
        val updated = tokenStore.read(discovery.serverId)
        assertNotNull(updated)
        assertEquals("AT_SLIDE_2", updated.accessToken)
        assertEquals("RT_SLIDE_2", updated.refreshToken)
        assertIs<AuthSessionState.Authenticated>(coordinator.sessionState.value)
    }
}
