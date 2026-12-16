package org.simplepoint.mobile.relay

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PushRelayApplicationTest {

    private fun goldenPushPayload(): String {
        val candidates = listOf(
            File("../contracts/golden/push-relay-v1.json"),
            File("contracts/golden/push-relay-v1.json")
        )
        return candidates.first { it.isFile }.readText()
    }

    @Test
    fun dispatchesGoldenPayloadVerifiesAuthSanitizationRateLimitAndInvalidToken() = testApplication {
        var fakeOutcome: PushSendOutcome = PushSendOutcome.Delivered("msg-1")
        val fakeHmsSender = object : PushChannelSender {
            override val channel = "HMS"
            override val configured = true
            override suspend fun dispatch(request: PushDispatchRequest): PushSendOutcome = fakeOutcome
        }
        application {
            pushRelayModule(
                config = PushRelayConfig(apiKeys = setOf("secret-relay-key"), maxRequestsPerMinutePerServer = 2),
                senders = listOf(fakeHmsSender),
                rateLimiter = SlidingWindowRateLimiter(maxRequestsPerWindow = 2)
            )
        }

        // 1. Health check exposes stateless status and configured channels only (never secrets)
        val health = client.get("/healthz")
        assertEquals(HttpStatusCode.OK, health.status)
        assertTrue(health.bodyAsText().contains("\"stateless\":true"))
        assertTrue(health.bodyAsText().contains("\"HMS\""))

        // 2. Missing / wrong API key returns 401
        val unauth = client.post("/v1/push/dispatch") {
            contentType(ContentType.Application.Json)
            setBody(goldenPushPayload())
        }
        assertEquals(HttpStatusCode.Unauthorized, unauth.status)

        // 3. Valid golden contract payload delivers with 200
        val ok = client.post("/v1/push/dispatch") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer secret-relay-key")
            header("X-SimplePoint-Server-Id", "sp-9f86d081884c7d659a2feaa0")
            setBody(goldenPushPayload())
        }
        assertEquals(HttpStatusCode.OK, ok.status)
        assertTrue(ok.bodyAsText().contains("\"DELIVERED\""))

        // 4. Invalid token from upstream maps to HTTP 410 + INVALID_TOKEN so SimplePoint deactivates device
        fakeOutcome = PushSendOutcome.InvalidToken("HMS 80300007")
        val gone = client.post("/v1/push/dispatch") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer secret-relay-key")
            setBody(goldenPushPayload())
        }
        assertEquals(HttpStatusCode.Gone, gone.status)
        assertTrue(gone.bodyAsText().contains("\"INVALID_TOKEN\""))

        // 5. Third request within window hits per-server rate limit (429 -> backend retryable)
        val limited = client.post("/v1/push/dispatch") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer secret-relay-key")
            setBody(goldenPushPayload())
        }
        assertEquals(HttpStatusCode.TooManyRequests, limited.status)
    }

    @Test
    fun rejectsExtraSensitiveBusinessFieldsAndUnsafeRoutes() = testApplication {
        application {
            pushRelayModule(
                config = PushRelayConfig(apiKeys = emptySet()),
                senders = emptyList()
            )
        }

        // Strict JSON rejects extra undeclared sensitive business fields
        val withBodyField = goldenPushPayload().replace(
            "\"routePath\":",
            "\"salary\":\"100000\",\"routePath\":"
        )
        val extraRejected = client.post("/v1/push/dispatch") {
            contentType(ContentType.Application.Json)
            setBody(withBodyField)
        }
        assertEquals(HttpStatusCode.BadRequest, extraRejected.status)

        // Unsafe external URL routePath rejected
        val unsafeRoute = goldenPushPayload().replace(
            "/my/todos?task=task-001&instance=inst-001",
            "https://evil.example.com/phish"
        )
        val routeRejected = client.post("/v1/push/dispatch") {
            contentType(ContentType.Application.Json)
            setBody(unsafeRoute)
        }
        assertEquals(HttpStatusCode.BadRequest, routeRejected.status)
    }

    @Test
    fun vendorResponseClassifierMapsInvalidTokenAndRetryableErrorsAccurately() {
        val sender = ConfiguredHttpVendorSender(
            channel = "HMS",
            endpointUrl = "https://push-api.cloud.huawei.com/v1/demo/messages:send",
            authHeaderValue = "Bearer demo",
            invalidTokenMarkers = setOf("80300007")
        )
        assertTrue(sender.classifyVendorResponse(200, """{"code":"80000000"}""") is PushSendOutcome.Delivered)
        assertTrue(sender.classifyVendorResponse(200, """{"code":"80300007"}""") is PushSendOutcome.InvalidToken)
        assertTrue(sender.classifyVendorResponse(410, "") is PushSendOutcome.InvalidToken)
        assertTrue(sender.classifyVendorResponse(429, "") is PushSendOutcome.RetryableFailure)
        assertTrue(sender.classifyVendorResponse(503, "") is PushSendOutcome.RetryableFailure)
        assertTrue(sender.classifyVendorResponse(400, """{"code":"80100003"}""") is PushSendOutcome.PermanentFailure)
    }
}
