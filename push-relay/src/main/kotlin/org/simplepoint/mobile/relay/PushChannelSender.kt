package org.simplepoint.mobile.relay

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** Stateless vendor push channel gateway SPI implemented per OEM / OS channel. */
interface PushChannelSender {
    val channel: String
    val configured: Boolean
    suspend fun dispatch(request: PushDispatchRequest): PushSendOutcome
}

/** Shared HTTP helper for official vendor push REST endpoints (credentials injected via env only). */
internal object VendorHttpSupport {
    val client: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build()

    val json: Json = Json { encodeDefaults = true }

    fun postJson(
        endpoint: String,
        body: String,
        headers: Map<String, String> = emptyMap()
    ): HttpResponse<String> {
        val builder = HttpRequest.newBuilder(URI.create(endpoint))
            .timeout(Duration.ofSeconds(8))
            .header("Content-Type", "application/json; charset=utf-8")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
        headers.forEach { (k, v) -> builder.header(k, v) }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString())
    }
}

/**
 * Generic env-configured HTTP vendor sender covering APNs HTTP/2 proxy, FCM HTTP v1, Huawei HMS,
 * Xiaomi MiPush, OPPO HeyTap, vivo Push, and Honor Push while keeping vendor credentials strictly
 * outside source control.
 */
class ConfiguredHttpVendorSender(
    override val channel: String,
    private val endpointUrl: String?,
    private val authHeaderValue: String?,
    private val invalidTokenMarkers: Set<String>,
    private val payloadBuilder: (PushDispatchRequest) -> String = ::defaultSanitizedPayload,
    private val postFn: (url: String, body: String, headers: Map<String, String>) -> Pair<Int, String> = { url, body, hdrs ->
        val res = VendorHttpSupport.postJson(url, body, hdrs)
        res.statusCode() to res.body()
    }
) : PushChannelSender {

    override val configured: Boolean
        get() = !endpointUrl.isNullOrBlank() && !authHeaderValue.isNullOrBlank()

    override suspend fun dispatch(request: PushDispatchRequest): PushSendOutcome {
        if (!configured) {
            return PushSendOutcome.PermanentFailure("Channel $channel is not configured on Push Relay")
        }
        return try {
            val headers = buildMap {
                put("Authorization", authHeaderValue!!)
                put("X-SimplePoint-Push-Id", request.pushId)
            }
            val (status, rawBody) = postFn(endpointUrl!!, payloadBuilder(request), headers)
            classifyVendorResponse(status, rawBody)
        } catch (ex: Exception) {
            PushSendOutcome.RetryableFailure("$channel transport error: ${ex.message}")
        }
    }

    internal fun classifyVendorResponse(status: Int, body: String): PushSendOutcome {
        val bodyHitInvalid = invalidTokenMarkers.any { marker ->
            body.contains(marker, ignoreCase = true)
        }
        return when {
            status == 410 || status == 404 || bodyHitInvalid ->
                PushSendOutcome.InvalidToken("$channel reported invalid or unregistered push token")
            status in 200..299 ->
                PushSendOutcome.Delivered()
            status == 429 || status >= 500 ->
                PushSendOutcome.RetryableFailure("$channel temporary failure (HTTP $status)")
            else ->
                PushSendOutcome.PermanentFailure("$channel rejected payload (HTTP $status)")
        }
    }

    companion object {
        fun defaultSanitizedPayload(request: PushDispatchRequest): String =
            buildJsonObject {
                put("pushId", request.pushId)
                put("token", request.pushToken)
                put("priority", request.priority)
                putJsonObject("notification") {
                    put("title", request.title)
                }
                putJsonObject("data") {
                    put("serverId", request.serverId)
                    request.tenantId?.let { put("tenantId", it) }
                    put("routePath", request.routePath)
                    put("source", request.source)
                }
            }.toString()

        /** Builds all 7 official OS/OEM channel adapters from environment variables (zero hardcoded secrets). */
        fun fromEnvironment(env: Map<String, String> = System.getenv()): List<PushChannelSender> = listOf(
            ConfiguredHttpVendorSender(
                channel = "APNS",
                endpointUrl = env["PUSH_RELAY_APNS_ENDPOINT"],
                authHeaderValue = env["PUSH_RELAY_APNS_BEARER_TOKEN"]?.let { "Bearer $it" },
                invalidTokenMarkers = setOf("Unregistered", "BadDeviceToken", "DeviceTokenNotForTopic")
            ),
            ConfiguredHttpVendorSender(
                channel = "FCM",
                endpointUrl = env["PUSH_RELAY_FCM_ENDPOINT"],
                authHeaderValue = env["PUSH_RELAY_FCM_BEARER_TOKEN"]?.let { "Bearer $it" },
                invalidTokenMarkers = setOf("UNREGISTERED", "NotRegistered", "InvalidRegistration")
            ),
            ConfiguredHttpVendorSender(
                channel = "HMS",
                endpointUrl = env["PUSH_RELAY_HMS_ENDPOINT"],
                authHeaderValue = env["PUSH_RELAY_HMS_BEARER_TOKEN"]?.let { "Bearer $it" },
                invalidTokenMarkers = setOf("80300007", "80100000", "InvalidToken")
            ),
            ConfiguredHttpVendorSender(
                channel = "XIAOMI",
                endpointUrl = env["PUSH_RELAY_XIAOMI_ENDPOINT"],
                authHeaderValue = env["PUSH_RELAY_XIAOMI_APP_SECRET"]?.let { "key=$it" },
                invalidTokenMarkers = setOf("invalid_regid", "20301", "NotRegistered")
            ),
            ConfiguredHttpVendorSender(
                channel = "OPPO",
                endpointUrl = env["PUSH_RELAY_OPPO_ENDPOINT"],
                authHeaderValue = env["PUSH_RELAY_OPPO_AUTH_TOKEN"],
                invalidTokenMarkers = setOf("10000", "InvalidRegistrationId", "INVALID_TOKEN")
            ),
            ConfiguredHttpVendorSender(
                channel = "VIVO",
                endpointUrl = env["PUSH_RELAY_VIVO_ENDPOINT"],
                authHeaderValue = env["PUSH_RELAY_VIVO_AUTH_TOKEN"],
                invalidTokenMarkers = setOf("10302", "10303", "INVALID_TOKEN")
            ),
            ConfiguredHttpVendorSender(
                channel = "HONOR",
                endpointUrl = env["PUSH_RELAY_HONOR_ENDPOINT"],
                authHeaderValue = env["PUSH_RELAY_HONOR_BEARER_TOKEN"]?.let { "Bearer $it" },
                invalidTokenMarkers = setOf("80300007", "InvalidToken")
            )
        )
    }
}
