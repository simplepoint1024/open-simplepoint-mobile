package org.simplepoint.mobile.core.server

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
import org.simplepoint.mobile.SimplePointMobileRuntime
import org.simplepoint.mobile.core.auth.AuthSessionTokens
import org.simplepoint.mobile.core.auth.InMemorySecureTokenStore
import org.simplepoint.mobile.core.qr.MobileQrAction
import org.simplepoint.mobile.core.qr.MobileQrRouter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BuildVersionUpdateAndSecurityFeatureTest {

    @Test
    fun buildVersionCalculatorIsMonotonicAndWithinAndroidInt32Bounds() {
        val t1 = Instant.parse("2026-12-16T09:30:00Z")
        val t2 = Instant.parse("2026-12-16T09:31:00Z")
        val b1 = BuildVersionCalculator.computeUtcBuildNumber(t1)
        val b2 = BuildVersionCalculator.computeUtcBuildNumber(t2)
        assertEquals(612160930L, b1)
        assertEquals(612160931L, b2)
        assertTrue(b2 > b1)
        assertTrue(b2 <= BuildVersionCalculator.ANDROID_MAX_VERSION_CODE)
        assertEquals("v1.0.0 (612160930)", BuildVersionCalculator.formatDisplayVersion("1.0.0", b1))
    }

    @Test
    fun releaseMetadataDeterminesLatestByBuildNumberEvenWhenMarketingVersionUnchanged() {
        val release = MobileAppReleaseMetadata(
            latestVersion = "1.0.0",
            latestBuildNumber = 612161000L,
            forceUpdate = false,
            downloadUrl = "/common/mobile-releases/rel-1/download"
        )
        assertTrue(release.isNewerThan(612160900L, "1.0.0"))
        assertFalse(release.isNewerThan(612161000L, "1.0.0"))
        assertFalse(release.isNewerThan(612161001L, "1.0.0"))
        assertEquals("/common/mobile-releases/rel-1/download", release.resolveDownloadUrl("android"))

        val legacySemverOnly = MobileAppReleaseMetadata(latestVersion = "1.2.0")
        assertTrue(legacySemverOnly.isNewerThan(612160900L, "1.1.0"))
        assertFalse(legacySemverOnly.isNewerThan(612160900L, "1.2.0"))
    }

    @Test
    fun qrRouterParsesQrLoginTicketsAndRejectsDangerousSchemes() {
        val parsed = MobileQrRouter.parse("simplepoint://qr-login?ticket=tk-abc&server=https%3A%2F%2Ferp.example.com")
        val qrLogin = assertIs<MobileQrAction.QrLogin>(parsed)
        assertEquals("tk-abc", qrLogin.ticket)
        assertEquals("https://erp.example.com", qrLogin.serverUrl)

        val unsafeServer = MobileQrRouter.parse("simplepoint://qr-login?ticket=tk-abc&server=javascript:alert(1)")
        val qrSafe = assertIs<MobileQrAction.QrLogin>(unsafeServer)
        assertNull(qrSafe.serverUrl)
    }

    @Test
    fun runtimeChecksUpdatesViaMobileReleaseEndpointAndSupportsQrLoginAndTwoFactor() = runTest {
        val fixedNow = Instant.parse("2026-12-16T10:00:00Z")
        val fixedClock = object : Clock {
            override fun now(): Instant = fixedNow
        }
        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path == "/.well-known/simplepoint-mobile" -> respond(
                    content = """
                        {
                          "schemaVersion":"1",
                          "serverId":"srv-1",
                          "serverName":"SimplePoint",
                          "deploymentMode":"standalone",
                          "apiBaseUrl":"https://erp.example.com",
                          "oauth":{
                            "issuer":"https://erp.example.com",
                            "authorizationEndpoint":"https://erp.example.com/oauth2/authorize",
                            "tokenEndpoint":"https://erp.example.com/oauth2/token",
                            "revocationEndpoint":"https://erp.example.com/oauth2/revoke",
                            "userInfoEndpoint":"https://erp.example.com/userinfo",
                            "jwksUri":"https://erp.example.com/oauth2/jwks",
                            "clientId":"simplepoint-mobile",
                            "redirectUri":"simplepoint://oauth/callback",
                            "postLogoutRedirectUri":"simplepoint://oauth/logout",
                            "scopes":["openid","profile"],
                            "pkceRequired":true,
                            "pkceCodeChallengeMethod":"S256",
                            "refreshTokenRotation":true
                          },
                          "endpoints":{
                            "serviceRoutes":"/common/resources/service-routes",
                            "personalOverview":"/common/personal/overview",
                            "notificationsInbox":"/common/notifications/inbox",
                            "notificationsStream":"/common/notifications/stream",
                            "mobileDevices":"/common/notifications/devices",
                            "workflowPending":"/workflow/tasks/pending",
                            "workflowCompleted":"/workflow/tasks/completed",
                            "analytics":"/app/analytics"
                          },
                          "capabilities":{
                            "bearerApi":true,"workflow":false,"lowcodeForms":false,"analytics":false,
                            "notifications":false,"mobilePush":false,"attendance":false
                          },
                          "minSupportedAppVersion":"1.0.0"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/common/mobile-releases/check" -> respond(
                    content = """
                        {
                          "hasUpdate":true,
                          "forceUpdate":false,
                          "platform":"ANDROID",
                          "latestReleaseId":"rel-2",
                          "latestVersionName":"1.0.0",
                          "latestBuildNumber":612161030,
                          "releaseNotes":"性能优化与扫码登录支持",
                          "downloadUrl":"/common/mobile-releases/rel-2/download",
                          "fileName":"simplepoint-1.0.0-612161030.apk",
                          "fileSize":12345678
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/common/oidc/account/qr-login/tk-1/scan" -> respond(
                    content = """{"ticket":"tk-1","status":"SCANNED","clientIp":"10.0.0.5","deviceSummary":"Chrome on Linux"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/common/oidc/account/qr-login/tk-1/confirm" -> respond(
                    content = """{"ticket":"tk-1","status":"CONFIRMED"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/common/users/me/2fa/status" -> respond(
                    content = """{"twoFactorEnabled":false,"twoFactorEnforced":true,"twoFactorSetupRequired":true,"pending":false}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/common/users/me/2fa/setup" -> respond(
                    content = """{"secret":"JBSWY3DPEHPK3PXP","otpauthUrl":"otpauth://totp/SimplePoint:alice?secret=JBSWY3DPEHPK3PXP","expiresInSeconds":300}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/common/users/me/2fa/confirm" -> respond(
                    content = """{"twoFactorEnabled":true,"requiresRelogin":true}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/common/users/me/email-verification/send" -> respond(
                    content = """{"maskedEmail":"al***@example.com","expiresInSeconds":300,"cooldownSeconds":60}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/common/users/me/email-verification/confirm" -> respond(
                    content = """{"id":"u-1","email":"alice@example.com","emailVerified":true}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> respond(
                    content = "{}",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
        }

        val tokenStore = InMemorySecureTokenStore()
        tokenStore.write(
            AuthSessionTokens(
                serverId = "srv-1",
                accessToken = "token-1",
                refreshToken = "refresh-1",
                idToken = null,
                tokenType = "Bearer",
                expiresAtEpochMs = fixedNow.toEpochMilliseconds() + 3_600_000L,
                scope = "openid profile"
            )
        )
        val runtime = SimplePointMobileRuntime(
            httpClient = HttpClient(mockEngine),
            tokenStore = tokenStore,
            platformTag = "android",
            appVersion = "1.0.0",
            appBuildNumber = 612160900L,
            clock = fixedClock
        )
        val discoveryRes = runtime.discoveryClient.discover("https://erp.example.com")
        val doc = assertIs<ServerDiscoveryResult.Success>(discoveryRes).document
        runtime.serverProfiles.upsertFromDiscovery(doc, activate = true)
        runtime.auth.restoreSession("srv-1")

        val updateRes = runtime.checkForAppUpdate(manual = true)
        assertTrue(updateRes.isSuccess)
        val update = updateRes.getOrNull()
        assertNotNull(update)
        assertEquals(612161030L, update.latestBuildNumber)
        assertTrue(runtime.showAppUpdatePrompt.value)
        assertEquals(
            "https://erp.example.com/common/mobile-releases/rel-2/download",
            runtime.resolveDownloadUrl(update.resolveDownloadUrl("android")!!)
        )

        // QR Login scan & confirm
        val scanned = runtime.accountSecurity.scanQrLogin(doc, "tk-1").getOrThrow()
        assertEquals("SCANNED", scanned.status)
        assertEquals("Chrome on Linux", scanned.deviceSummary)
        val confirmed = runtime.accountSecurity.confirmQrLogin(doc, "tk-1").getOrThrow()
        assertEquals("CONFIRMED", confirmed.status)
        assertNull(runtime.accountSecurity.state.value.qrLoginPreview)

        // Mandatory 2FA check & inline setup
        val status = runtime.accountSecurity.loadTwoFactorStatus(doc).getOrThrow()
        assertTrue(status.twoFactorSetupRequired)
        assertTrue(runtime.accountSecurity.state.value.twoFactorSetupRequired)
        val challenge = runtime.accountSecurity.startTwoFactorSetup(doc).getOrThrow()
        assertEquals("JBSWY3DPEHPK3PXP", challenge.secret)
        val confirm2fa = runtime.accountSecurity.confirmTwoFactorSetup(doc, "123456").getOrThrow()
        assertTrue(confirm2fa.twoFactorEnabled)
        assertTrue(runtime.accountSecurity.state.value.twoFactorConfirmedRequiresRelogin)

        // Email verification
        val sent = runtime.userProfile.sendEmailVerificationCode(doc).getOrThrow()
        assertEquals("al***@example.com", sent.maskedEmail)
        val verifiedProfile = runtime.userProfile.confirmEmailVerificationCode(doc, "654321").getOrThrow()
        assertEquals(true, verifiedProfile.emailVerified)
    }
}
