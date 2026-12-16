package org.simplepoint.mobile.core.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerDiscoveryClientTest {

    private val goldenDiscoveryJson = """
        {
          "schemaVersion": "1",
          "serverId": "sp-9f86d081884c7d659a2feaa0",
          "serverName": "SimplePoint",
          "deploymentMode": "gateway",
          "apiBaseUrl": "https://erp.example.com",
          "oauth": {
            "issuer": "https://auth.example.com",
            "authorizationEndpoint": "https://auth.example.com/oauth2/authorize",
            "tokenEndpoint": "https://auth.example.com/oauth2/token",
            "revocationEndpoint": "https://auth.example.com/oauth2/revoke",
            "userInfoEndpoint": "https://erp.example.com/userinfo",
            "jwksUri": "https://auth.example.com/oauth2/jwks",
            "clientId": "simplepoint-mobile",
            "redirectUri": "simplepoint://oauth/callback",
            "postLogoutRedirectUri": "simplepoint://oauth/logout",
            "scopes": ["openid", "profile", "roles", "tenant", "organs", "email", "phone"],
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
    fun urlNormalizationEnforcesHttpsOnProductionHosts() {
        val client = ServerDiscoveryClient(HttpClient(MockEngine { error("unused") }), allowInsecureHttp = false)
        assertEquals("https://erp.example.com", client.normalizeBaseUrl("erp.example.com/").getOrThrow())
        assertEquals(
            "https://single.simplepoint.online:8000",
            client.normalizeBaseUrl("https://single.simplepoint.online:8000/").getOrThrow()
        )
        assertEquals("https://erp.example.com/portal", client.normalizeBaseUrl("https://erp.example.com/portal/?x=1#top").getOrThrow())
        assertEquals("http://localhost:8080", client.normalizeBaseUrl("http://localhost:8080/").getOrThrow())
        assertEquals("http://10.0.2.2:8080", client.normalizeBaseUrl("http://10.0.2.2:8080").getOrThrow())
        assertTrue(client.normalizeBaseUrl("http://erp.example.com").isFailure)
        assertTrue(client.normalizeBaseUrl("https://user:pass@erp.example.com").isFailure)
        assertTrue(client.normalizeBaseUrl("   ").isFailure)
    }

    @Test
    fun discoversGoldenV1ContractAndEnforcesMinAppVersion() = runTest {
        var requestedUrl = ""
        val mockClient = HttpClient(MockEngine { request ->
            requestedUrl = request.url.toString()
            respond(
                content = goldenDiscoveryJson,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        })

        val okClient = ServerDiscoveryClient(mockClient, currentAppVersion = "1.0.0")
        val okResult = okClient.discover("erp.example.com")
        assertEquals("https://erp.example.com/.well-known/simplepoint-mobile", requestedUrl)
        val success = assertIs<ServerDiscoveryResult.Success>(okResult)
        assertEquals("sp-9f86d081884c7d659a2feaa0", success.document.serverId)
        assertEquals("simplepoint-mobile", success.document.oauth.clientId)
        assertTrue(success.document.oauth.pkceRequired)
        assertTrue(success.document.oauth.refreshTokenRotation)

        val outdatedClient = ServerDiscoveryClient(
            HttpClient(MockEngine {
                respond(
                    content = goldenDiscoveryJson.replace("\"1.0.0\"", "\"2.1.0\""),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }),
            currentAppVersion = "1.9.9"
        )
        val upgrade = assertIs<ServerDiscoveryResult.UpgradeRequired>(outdatedClient.discover("https://erp.example.com"))
        assertEquals("2.1.0", upgrade.minSupportedAppVersion)
    }

    @Test
    fun rejectsUnsupportedSchemaOrInsecureServerCapabilities() = runTest {
        val badSchemaClient = ServerDiscoveryClient(HttpClient(MockEngine {
            respond(
                content = goldenDiscoveryJson.replace("\"schemaVersion\": \"1\"", "\"schemaVersion\": \"2\""),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }))
        val schemaFailure = assertIs<ServerDiscoveryResult.Failure>(badSchemaClient.discover("https://erp.example.com"))
        assertEquals("UNSUPPORTED_SCHEMA", schemaFailure.code)

        val noPkceClient = ServerDiscoveryClient(HttpClient(MockEngine {
            respond(
                content = goldenDiscoveryJson.replace("\"pkceRequired\": true", "\"pkceRequired\": false"),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }))
        val securityFailure = assertIs<ServerDiscoveryResult.Failure>(noPkceClient.discover("https://erp.example.com"))
        assertEquals("INCOMPATIBLE_SECURITY", securityFailure.code)
    }

    @Test
    fun preferencesServerProfileStorePersistsAndSwitchesServersCleanly() {
        val map = mutableMapOf<String, String>()
        val prefs = object : PlainStringPreferences {
            override fun getString(key: String): String? = map[key]
            override fun putString(key: String, value: String) { map[key] = value }
            override fun remove(key: String) { map.remove(key) }
        }
        val store = PreferencesServerProfileStore(prefs)
        val repo = ServerProfileRepository(store)
        val docA = ServerDiscoveryClient.DEFAULT_JSON.decodeFromString(MobileDiscoveryDocument.serializer(), goldenDiscoveryJson)
        val docB = docA.copy(serverId = "sp-server-b", serverName = "Staging", apiBaseUrl = "https://stage.example.com")

        repo.upsertFromDiscovery(docA, activate = true)
        repo.upsertFromDiscovery(docB, activate = false)
        assertEquals("sp-9f86d081884c7d659a2feaa0", repo.state.value.activeServerId)
        assertEquals(2, repo.state.value.profiles.size)

        val switched = repo.selectServer("sp-server-b")
        assertEquals("https://stage.example.com", switched?.apiBaseUrl)
        assertEquals("sp-server-b", repo.state.value.activeServerId)

        repo.removeServer("sp-server-b")
        assertNull(repo.getDiscovery("sp-server-b"))
        assertEquals("sp-9f86d081884c7d659a2feaa0", repo.state.value.activeServerId)
    }

    @Test
    fun reportsActionableChineseDiagnosticsForUntrustedTlsCertAndLegacy401Server() = runTest {
        val tlsClient = ServerDiscoveryClient(HttpClient(MockEngine {
            throw RuntimeException("SSLHandshakeException: CertPathValidatorException: Trust anchor for certification path not found")
        }))
        val tlsFail = assertIs<ServerDiscoveryResult.Failure>(tlsClient.discover("https://single.simplepoint.online:8000/"))
        assertEquals("TLS_UNTRUSTED_CERT", tlsFail.code)
        assertTrue(tlsFail.message.contains("CA 证书"))

        val legacyClient = ServerDiscoveryClient(HttpClient(MockEngine {
            respond(content = "", status = HttpStatusCode.Unauthorized)
        }))
        val httpFail = assertIs<ServerDiscoveryResult.Failure>(legacyClient.discover("https://single.simplepoint.online:8000/"))
        assertEquals("HTTP_401", httpFail.code)
        assertTrue(httpFail.message.contains("/.well-known/simplepoint-mobile"))
    }
}
