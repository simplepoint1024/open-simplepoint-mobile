package org.simplepoint.mobile.android.push

import org.simplepoint.mobile.core.push.MobilePushChannel

/**
 * Unified native Android OEM push channel abstraction.
 *
 * <p>Concrete implementations bind directly to official Android AAR SDKs (Huawei HMS Push,
 * Xiaomi MiPush, OPPO HeyTap Push, vivo Push, Honor Push, and Google FCM) without cross-platform
 * bridges. Runtime selection inspects device ROM capabilities and registers exactly one active
 * token per server session via {@code PUT /common/notifications/devices}.
 */
interface VendorPushAdapter {
    val channel: MobilePushChannel
    fun isSupportedOnDevice(): Boolean
    suspend fun requestRegistrationToken(): Result<String>
    suspend fun clearRegistrationToken()
}
