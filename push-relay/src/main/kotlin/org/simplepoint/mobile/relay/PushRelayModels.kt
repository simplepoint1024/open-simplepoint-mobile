package org.simplepoint.mobile.relay

import kotlinx.serialization.Serializable

/**
 * Wire-compatible with SimplePoint backend {@code RelayMobilePushTransport} and
 * {@code contracts/golden/push-relay-v1.json}. Never carries sensitive business bodies.
 */
@Serializable
data class PushDispatchRequest(
    val schemaVersion: String,
    val pushId: String,
    val serverId: String,
    val tenantId: String? = null,
    val platform: String,
    val channel: String,
    val pushToken: String,
    val source: String = "notification",
    val priority: String = "NORMAL",
    val title: String,
    val routePath: String
)

@Serializable
data class PushDispatchResponse(
    val status: String,
    val pushId: String? = null,
    val channel: String? = null,
    val code: String? = null,
    val message: String? = null
)

@Serializable
data class PushRelayHealthResponse(
    val status: String,
    val stateless: Boolean = true,
    val configuredChannels: List<String>
)

sealed interface PushSendOutcome {
    data class Delivered(val providerMessageId: String? = null) : PushSendOutcome
    data class InvalidToken(val reason: String) : PushSendOutcome
    data class RetryableFailure(val reason: String) : PushSendOutcome
    data class PermanentFailure(val reason: String) : PushSendOutcome
}

/** Strict stateless payload sanitizer rejecting external links, path traversal, and oversized titles. */
object PushRelayValidator {

    private const val MAX_TITLE_CODE_POINTS = 120
    private const val MAX_ROUTE_LENGTH = 512
    private val ANDROID_CHANNELS = setOf("FCM", "HMS", "XIAOMI", "OPPO", "VIVO", "HONOR")

    fun validate(request: PushDispatchRequest): String? {
        if (request.schemaVersion != "1") {
            return "Unsupported schemaVersion: ${request.schemaVersion}"
        }
        if (request.pushId.isBlank() || request.pushId.length > 64) {
            return "Invalid pushId"
        }
        if (request.serverId.isBlank() || request.serverId.length > 128) {
            return "Invalid serverId"
        }
        if (request.pushToken.isBlank() || request.pushToken.length > 1024) {
            return "Invalid pushToken"
        }
        val platform = request.platform.trim().uppercase()
        val channel = request.channel.trim().uppercase()
        val channelAllowed = when (platform) {
            "IOS" -> channel == "APNS"
            "ANDROID" -> channel in ANDROID_CHANNELS
            else -> false
        }
        if (!channelAllowed) {
            return "Incompatible platform/channel pair: $platform/$channel"
        }
        val trimmedTitle = request.title.trim()
        if (trimmedTitle.isEmpty() || trimmedTitle.contains('\n') || trimmedTitle.contains('\r')) {
            return "Title must be a single non-empty sanitized line"
        }
        if (trimmedTitle.codePointCount(0, trimmedTitle.length) > MAX_TITLE_CODE_POINTS) {
            return "Title exceeds $MAX_TITLE_CODE_POINTS Unicode code points"
        }
        if (!isSafeInternalRoute(request.routePath)) {
            return "Unsafe routePath rejected"
        }
        return null
    }

    fun isSafeInternalRoute(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || !trimmed.startsWith("/") || trimmed.startsWith("//")) return false
        if (trimmed.length > MAX_ROUTE_LENGTH) return false
        if (trimmed.contains("..") || trimmed.contains('\\')) return false
        return trimmed.none { it.isISOControl() }
    }
}
