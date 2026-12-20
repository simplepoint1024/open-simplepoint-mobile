package org.simplepoint.mobile.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import org.simplepoint.mobile.core.auth.AuthSessionTokens
import org.simplepoint.mobile.core.auth.InMemorySecureTokenStore
import org.simplepoint.mobile.core.auth.OAuth2PkceCoordinator
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.MobileEndpointCatalog
import org.simplepoint.mobile.core.server.MobileOAuthMetadata
import org.simplepoint.mobile.core.server.MobileServerCapabilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MobileErrorFormatterTest {

    @Serializable
    private data class SimpleResp(val ok: Boolean)

    private val fixedClock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_700_000_000_000L)
    }

    private fun sampleDiscovery(): MobileDiscoveryDocument = MobileDiscoveryDocument(
        schemaVersion = "1",
        serverId = "sp-err",
        serverName = "SimplePoint",
        deploymentMode = "standalone",
        apiBaseUrl = "https://single.simplepoint.online:8000",
        oauth = MobileOAuthMetadata(
            issuer = "https://single.simplepoint.online:8000",
            authorizationEndpoint = "https://single.simplepoint.online:8000/oauth2/authorize",
            tokenEndpoint = "https://single.simplepoint.online:8000/oauth2/token",
            revocationEndpoint = "https://single.simplepoint.online:8000/oauth2/revoke",
            userInfoEndpoint = "https://single.simplepoint.online:8000/userinfo",
            jwksUri = "https://single.simplepoint.online:8000/oauth2/jwks",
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
    fun mapsOfflineDnsTimeoutTlsRefusedResetAndJsonDecodingToFriendlyMessages() {
        val zh = MessageCatalog("zh-CN")

        // When device is offline, DNS UnknownHostException must show crystal-clear offline copy
        val offlineMsg = MobileErrorFormatter.format(
            throwable = RuntimeException("Unable to resolve host \"single.simplepoint.online\": No address associated with hostname"),
            catalog = zh,
            context = MobileErrorContext.LOAD,
            isNetworkOnline = false
        )
        assertEquals("当前网络不可用，请检查 Wi-Fi 或移动数据连接后重试", offlineMsg)

        // When device is online, DNS failure shows DNS guidance
        val dnsMsg = MobileErrorFormatter.format(
            throwable = RuntimeException("Unable to resolve host \"single.simplepoint.online\": No address associated with hostname"),
            catalog = zh,
            context = MobileErrorContext.LOAD,
            isNetworkOnline = true
        )
        assertEquals("无法解析服务器地址，请检查当前网络或服务器域名", dnsMsg)
        assertFalse(dnsMsg.contains("single.simplepoint.online"))

        // Server connect context adds VPN/intranet DNS guidance
        val dnsConnectMsg = MobileErrorFormatter.format(
            throwable = RuntimeException("UnknownHostException: nodename nor servname provided"),
            catalog = zh,
            context = MobileErrorContext.SERVER_CONNECT,
            isNetworkOnline = true
        )
        assertTrue(dnsConnectMsg.contains("VPN"))

        // Timeout
        val timeoutMsg = MobileErrorFormatter.format(
            throwable = RuntimeException("Connect timeout has expired [url=https://single.simplepoint.online:8000/userinfo, connect_timeout=15000 ms]"),
            catalog = zh,
            context = MobileErrorContext.LOAD
        )
        assertEquals("连接服务器超时，请检查网络状况后重试", timeoutMsg)
        assertFalse(timeoutMsg.contains("https://"))

        // Connection refused
        val refusedMsg = MobileErrorFormatter.format(
            throwable = RuntimeException("Failed to connect to single.simplepoint.online/192.168.1.5:8000"),
            catalog = zh,
            context = MobileErrorContext.LOAD
        )
        assertEquals("无法连接到服务器，服务可能正在维护或暂未开放，请稍后重试", refusedMsg)
        assertFalse(refusedMsg.contains("192.168.1.5"))

        // Connection reset
        val resetMsg = MobileErrorFormatter.format(
            throwable = RuntimeException("Software caused connection abort: recv failed"),
            catalog = zh,
            context = MobileErrorContext.LOAD
        )
        assertEquals("与服务器的连接意外中断，请检查网络稳定性后重试", resetMsg)

        // TLS cert error
        val tlsMsg = MobileErrorFormatter.format(
            throwable = RuntimeException("SSLHandshakeException: CertPathValidatorException: Trust anchor not found"),
            catalog = zh,
            context = MobileErrorContext.LOAD
        )
        assertEquals("安全连接证书校验失败，请联系管理员检查服务器证书", tlsMsg)

        // Malformed JSON / HTML gateway response
        val jsonMsg = MobileErrorFormatter.format(
            throwable = RuntimeException("JsonDecodingException: Unexpected JSON token at offset 0: Expected start of the object '{', but had '<' instead"),
            catalog = zh,
            context = MobileErrorContext.LOAD
        )
        assertEquals("服务器返回的数据格式异常，请稍后重试或联系管理员", jsonMsg)

        // iOS Darwin offline raw string
        val iosOffline = MobileErrorFormatter.formatRawText(
            raw = "The Internet connection appears to be offline.",
            catalog = zh,
            context = MobileErrorContext.LOGIN
        )
        assertEquals("当前网络不可用，请检查 Wi-Fi 或移动数据连接后重试", iosOffline)
    }

    @Test
    fun supportsMultiLocaleFriendlyMessagesForEnglishAndJapanese() {
        val en = MessageCatalog("en-US")
        val ja = MessageCatalog("ja-JP")

        assertEquals(
            "No internet connection. Please check Wi-Fi or mobile data and try again.",
            MobileErrorFormatter.format(RuntimeException("Network is unreachable"), en, isNetworkOnline = false)
        )
        assertEquals(
            "インターネットに接続されていません。Wi-Fiまたはモバイルデータ通信を確認してください。",
            MobileErrorFormatter.format(RuntimeException("Network is unreachable"), ja, isNetworkOnline = false)
        )
        assertEquals(
            "Service is starting up or under maintenance. Please try again shortly.",
            MobileErrorFormatter.fromHttpResponse(502, "<html>502 Bad Gateway</html>", en, defaultSimplePointJson).userMessage
        )
        assertEquals(
            "サービスを起動中またはメンテナンス中です。しばらくしてから再試行してください。",
            MobileErrorFormatter.fromHttpResponse(502, "<html>502 Bad Gateway</html>", ja, defaultSimplePointJson).userMessage
        )
    }

    @Test
    fun sanitizesHttpStatusHtmlRawEnglishAndPreservesLocalizedBusinessAndFieldErrors() {
        val zh = MessageCatalog("zh-CN")

        // HTML 502 Bad Gateway never leaks HTML or English
        val badGateway = MobileErrorFormatter.fromHttpResponse(
            statusCode = 502,
            rawBody = "<html><head><title>502 Bad Gateway</title></head><body>nginx</body></html>",
            catalog = zh,
            json = defaultSimplePointJson
        )
        assertEquals("服务正在启动或维护中，请稍后重试", badGateway.userMessage)

        // 413 Payload Too Large
        val tooLarge = MobileErrorFormatter.fromHttpResponse(
            statusCode = 413,
            rawBody = """{"status":413,"error":"Payload Too Large","message":"Maximum upload size exceeded"}""",
            catalog = zh,
            json = defaultSimplePointJson
        )
        assertEquals("上传的内容或文件过大，请压缩或精简后重试", tooLarge.userMessage)

        // Known backend domain messageKey translates cleanly
        val invoiceQuota = MobileErrorFormatter.fromHttpResponse(
            statusCode = 400,
            rawBody = """{"code":"INVOICE_QUOTA_EXCEEDED","messageKey":"invoice.error.quotaExceeded","message":"Requested amount exceeds available balance"}""",
            catalog = zh,
            json = defaultSimplePointJson
        )
        assertEquals("本次分配金额超过发票可用余额，请调小金额", invoiceQuota.userMessage)

        // Unknown messageKey + raw Java exception prose must NOT leak raw prose
        val rawJavaEx = MobileErrorFormatter.fromHttpResponse(
            statusCode = 500,
            rawBody = """{"code":"INTERNAL","messageKey":"custom.unknown.key","message":"java.lang.NullPointerException: Cannot invoke method on null"}""",
            catalog = zh,
            json = defaultSimplePointJson
        )
        assertEquals("服务暂时不可用，请稍后重试", rawJavaEx.userMessage)
        assertFalse(rawJavaEx.userMessage.contains("NullPointer"))

        // Clean Chinese business message from server is preserved
        val chineseBiz = MobileErrorFormatter.fromHttpResponse(
            statusCode = 400,
            rawBody = """{"code":"BUDGET_EXCEEDED","message":"当前部门差旅费年度预算仅剩 500.00 元，请调整申请金额"}""",
            catalog = zh,
            json = defaultSimplePointJson
        )
        assertEquals("当前部门差旅费年度预算仅剩 500.00 元，请调整申请金额", chineseBiz.userMessage)

        // Structured fieldErrors produce concise validation summary
        val fieldErr = MobileErrorFormatter.fromHttpResponse(
            statusCode = 422,
            rawBody = """{"code":"VALIDATION","fieldErrors":[{"field":"amount","message":"报销金额必须大于 0"},{"field":"reason","message":"请填写报销事由"}]}""",
            catalog = zh,
            json = defaultSimplePointJson
        )
        assertTrue(fieldErr.userMessage.contains("报销金额必须大于 0"))
        assertTrue(fieldErr.userMessage.contains("请填写报销事由"))

        // Bare i18n key raw text never leaks key to user
        assertEquals(
            "加载失败，请下拉刷新或稍后重试",
            MobileErrorFormatter.formatRawText("some.unregistered.error.key", zh, MobileErrorContext.LOAD)
        )
        assertEquals(
            "您暂无查看或操作该发票的权限",
            MobileErrorFormatter.formatRawText("invoice.error.accessDenied", zh, MobileErrorContext.LOAD)
        )
    }

    @Test
    fun formatsOAuthErrorsAndPreventsFake401WhenOfflineDuringTokenRefresh() = runTest {
        val zh = MessageCatalog("zh-CN")
        assertEquals(
            "已取消或拒绝登录授权",
            MobileErrorFormatter.formatOAuthError("access_denied", "The user denied access", 400, zh)
        )
        assertEquals(
            "登录授权已过期，请重新登录",
            MobileErrorFormatter.formatOAuthError("invalid_grant", "Refresh token expired", 400, zh)
        )

        // End-to-end check: expired access token + offline network failure during refresh
        // MUST report offline/network error (isNetworkError=true, statusCode=0), NOT fake 401!
        val tokenStore = InMemorySecureTokenStore()
        val discovery = sampleDiscovery()
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_EXPIRED",
                refreshToken = "RT_VALID",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() - 60_000L
            )
        )
        var online = false
        val mockHttp = HttpClient(MockEngine {
            throw RuntimeException("Unable to resolve host \"single.simplepoint.online\": No address associated with hostname")
        })
        val auth = OAuth2PkceCoordinator(
            httpClient = mockHttp,
            tokenStore = tokenStore,
            clock = fixedClock,
            messageCatalog = zh,
            isNetworkOnline = { online }
        )
        val api = SimplePointHttpClient(
            httpClient = mockHttp,
            authCoordinator = auth,
            messageCatalog = zh,
            isNetworkOnline = { online }
        )

        val ex = assertFailsWith<SimplePointApiException> {
            api.get(discovery, "/userinfo", SimpleResp.serializer())
        }
        assertTrue(ex.isNetworkError, "Offline token refresh failure must be classified as network error, not 401")
        assertEquals(0, ex.statusCode)
        assertEquals("当前网络不可用，请检查 Wi-Fi 或移动数据连接后重试", ex.userMessage)
        // Stored refresh token must still be intact
        assertEquals("RT_VALID", tokenStore.read(discovery.serverId)?.refreshToken)

        // Now verify online transport error in direct API call is wrapped cleanly too
        online = true
        tokenStore.write(
            AuthSessionTokens(
                serverId = discovery.serverId,
                accessToken = "AT_FRESH",
                refreshToken = "RT_VALID",
                idToken = null,
                expiresAtEpochMs = fixedClock.now().toEpochMilliseconds() + 3_600_000L
            )
        )
        val dnsEx = assertFailsWith<SimplePointApiException> {
            api.get(discovery, "/userinfo", SimpleResp.serializer())
        }
        assertTrue(dnsEx.isNetworkError)
        assertEquals("无法解析服务器地址，请检查当前网络或服务器域名", dnsEx.userMessage)
    }

    @Test
    fun rethrowsCancellationExceptionWithoutSwallowing() {
        val zh = MessageCatalog("zh-CN")
        assertFailsWith<CancellationException> {
            MobileErrorFormatter.classifyTransportException(CancellationException("scope cancelled"), zh)
        }
    }
}
