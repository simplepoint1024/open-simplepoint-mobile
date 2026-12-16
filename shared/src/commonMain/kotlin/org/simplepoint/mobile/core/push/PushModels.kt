package org.simplepoint.mobile.core.push

import kotlinx.serialization.Serializable

@Serializable
enum class MobilePlatform {
    IOS,
    ANDROID
}

@Serializable
enum class MobilePushChannel {
    APNS,
    FCM,
    HMS,
    XIAOMI,
    OPPO,
    VIVO,
    HONOR,
    SSE
}

/** Matches backend {@code PUT /common/notifications/devices} contract. */
@Serializable
data class RegisterDeviceRequest(
    val deviceId: String,
    val platform: MobilePlatform,
    val pushChannel: MobilePushChannel,
    val pushToken: String,
    val appVersion: String? = null,
    val osVersion: String? = null,
    val locale: String? = null
)

/** Masked device summary returned by {@code GET /common/notifications/devices}. */
@Serializable
data class MobileDeviceView(
    val id: String,
    val deviceId: String,
    val platform: MobilePlatform,
    val pushChannel: MobilePushChannel,
    val tokenPreview: String,
    val appVersion: String? = null,
    val osVersion: String? = null,
    val locale: String? = null,
    val active: Boolean,
    val lastSeenAt: String
)

/** Minimal SSE push wakeup payload emitted by {@code GET /common/notifications/stream}. */
@Serializable
data class NotificationPushEvent(
    val type: String? = null,
    val notificationId: String? = null,
    val occurredAt: String? = null
)

/** Live state of the authenticated real-time SSE notification stream. */
enum class SseConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING
}

/** Honest, diagnostic push device binding status surfaced in Settings. */
enum class PushRegistrationMode {
    UNREGISTERED,
    REGISTERED_VENDOR,
    REGISTERED_SSE,
    LOCAL_STREAM_ONLY,
    PERMISSION_REQUIRED,
    FAILED
}

data class PushDeviceRegistrationStatus(
    val mode: PushRegistrationMode = PushRegistrationMode.UNREGISTERED,
    val channel: MobilePushChannel? = null,
    val deviceId: String? = null,
    val detailMessage: String? = null,
    val lastSyncedEpochMs: Long? = null
)

/** Distinguishes platform system notifications from tenant-scoped personal/workflow messages. */
enum class IncomingNotificationKind {
    SYSTEM,
    PERSONAL_MESSAGE
}

/** Newly arrived unread notification/message ready to be presented as an OS notification. */
data class IncomingNotificationAlert(
    val id: String,
    val kind: IncomingNotificationKind,
    val serverId: String,
    val tenantId: String?,
    val title: String,
    val body: String?,
    val priority: String,
    val routePath: String?,
    val source: String? = null
)

/**
 * Sanitized push wakeup payload routed across servers and tenants when a user taps a notification.
 */
@Serializable
data class PushDeepLinkTarget(
    val serverId: String,
    val tenantId: String? = null,
    val routePath: String? = null,
    val source: String? = null,
    val notificationId: String? = null,
    val notificationKind: String? = null
)
