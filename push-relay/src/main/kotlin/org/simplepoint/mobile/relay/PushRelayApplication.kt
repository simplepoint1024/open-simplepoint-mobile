package org.simplepoint.mobile.relay

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import java.security.MessageDigest
import kotlinx.serialization.json.Json

data class PushRelayConfig(
    val port: Int = 8095,
    val apiKeys: Set<String> = emptySet(),
    val maxRequestsPerMinutePerServer: Int = 120
) {
    companion object {
        fun fromEnvironment(env: Map<String, String> = System.getenv()): PushRelayConfig {
            val port = env["PUSH_RELAY_PORT"]?.toIntOrNull() ?: 8095
            val keys = env["PUSH_RELAY_API_KEYS"]
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: emptySet()
            val rpm = env["PUSH_RELAY_RATE_LIMIT_RPM"]?.toIntOrNull()?.coerceAtLeast(1) ?: 120
            return PushRelayConfig(port = port, apiKeys = keys, maxRequestsPerMinutePerServer = rpm)
        }
    }
}

/**
 * Stateless Ktor HTTP module implementing SimplePoint's {@code MobilePushMode.RELAY} endpoint.
 * Zero business data is ever persisted; tokens are never logged.
 */
fun Application.pushRelayModule(
    config: PushRelayConfig = PushRelayConfig.fromEnvironment(),
    senders: List<PushChannelSender> = ConfiguredHttpVendorSender.fromEnvironment(),
    rateLimiter: SlidingWindowRateLimiter = SlidingWindowRateLimiter(config.maxRequestsPerMinutePerServer)
) {
    val jsonCodec = Json {
        ignoreUnknownKeys = false
        encodeDefaults = true
    }
    val senderByChannel = senders.associateBy { it.channel.uppercase() }

    install(ContentNegotiation) {
        json(jsonCodec)
    }

    routing {
        get("/healthz") {
            call.respond(
                HttpStatusCode.OK,
                PushRelayHealthResponse(
                    status = "UP",
                    stateless = true,
                    configuredChannels = senders.filter { it.configured }.map { it.channel }
                )
            )
        }

        post("/v1/push/dispatch") {
            // 1. Constant-time API key authentication when configured
            if (config.apiKeys.isNotEmpty()) {
                val authHeader = call.request.headers[HttpHeaders.Authorization].orEmpty()
                val token = authHeader.removePrefix("Bearer ").takeIf { authHeader.startsWith("Bearer ") }.orEmpty()
                if (!matchesAnyKeyConstantTime(token, config.apiKeys)) {
                    call.respond(
                        HttpStatusCode.Unauthorized,
                        PushDispatchResponse(status = "UNAUTHORIZED", code = "UNAUTHORIZED", message = "Invalid relay API key")
                    )
                    return@post
                }
            }

            // 2. Strict JSON decoding (rejects unknown/sensitive extra business fields)
            val request = runCatching {
                jsonCodec.decodeFromString(PushDispatchRequest.serializer(), call.receiveText())
            }.getOrElse {
                call.respond(
                    HttpStatusCode.BadRequest,
                    PushDispatchResponse(status = "INVALID_PAYLOAD", code = "BAD_REQUEST", message = "Malformed or unknown fields in push payload")
                )
                return@post
            }

            // 3. Cross-check optional X-SimplePoint-Server-Id header
            val headerServerId = call.request.headers["X-SimplePoint-Server-Id"]?.trim()
            if (!headerServerId.isNullOrEmpty() && headerServerId != request.serverId) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    PushDispatchResponse(status = "INVALID_PAYLOAD", pushId = request.pushId, code = "SERVER_ID_MISMATCH", message = "Header serverId does not match body")
                )
                return@post
            }

            // 4. Sanitization & schema validation
            val validationError = PushRelayValidator.validate(request)
            if (validationError != null) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    PushDispatchResponse(status = "INVALID_PAYLOAD", pushId = request.pushId, code = "VALIDATION_FAILED", message = validationError)
                )
                return@post
            }

            // 5. Per-serverId sliding-window rate limit (429 -> backend retryable)
            if (!rateLimiter.tryAcquire(request.serverId)) {
                call.respond(
                    HttpStatusCode.TooManyRequests,
                    PushDispatchResponse(status = "RATE_LIMITED", pushId = request.pushId, code = "RATE_LIMITED", message = "Per-server rate limit exceeded")
                )
                return@post
            }

            // 6. Dispatch to target vendor channel
            val channelKey = request.channel.trim().uppercase()
            val sender = senderByChannel[channelKey]
            if (sender == null) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    PushDispatchResponse(status = "UNSUPPORTED_CHANNEL", pushId = request.pushId, channel = channelKey, code = "UNSUPPORTED_CHANNEL", message = "Unsupported push channel")
                )
                return@post
            }

            when (val outcome = sender.dispatch(request)) {
                is PushSendOutcome.Delivered -> call.respond(
                    HttpStatusCode.OK,
                    PushDispatchResponse(status = "DELIVERED", pushId = request.pushId, channel = channelKey)
                )
                is PushSendOutcome.InvalidToken -> call.respond(
                    HttpStatusCode.Gone,
                    PushDispatchResponse(status = "INVALID_TOKEN", pushId = request.pushId, channel = channelKey, code = "INVALID_TOKEN", message = outcome.reason)
                )
                is PushSendOutcome.RetryableFailure -> call.respond(
                    HttpStatusCode.ServiceUnavailable,
                    PushDispatchResponse(status = "RETRYABLE", pushId = request.pushId, channel = channelKey, code = "UPSTREAM_UNAVAILABLE", message = outcome.reason)
                )
                is PushSendOutcome.PermanentFailure -> call.respond(
                    HttpStatusCode.UnprocessableEntity,
                    PushDispatchResponse(status = "FAILED", pushId = request.pushId, channel = channelKey, code = "PERMANENT_FAILURE", message = outcome.reason)
                )
            }
        }
    }
}

private fun matchesAnyKeyConstantTime(candidate: String, allowed: Set<String>): Boolean {
    if (candidate.isEmpty()) return false
    val candidateBytes = candidate.toByteArray(Charsets.UTF_8)
    var matched = false
    for (key in allowed) {
        if (MessageDigest.isEqual(candidateBytes, key.toByteArray(Charsets.UTF_8))) {
            matched = true
        }
    }
    return matched
}

fun main() {
    val config = PushRelayConfig.fromEnvironment()
    embeddedServer(Netty, port = config.port, host = "0.0.0.0") {
        pushRelayModule(config = config)
    }.start(wait = true)
}
