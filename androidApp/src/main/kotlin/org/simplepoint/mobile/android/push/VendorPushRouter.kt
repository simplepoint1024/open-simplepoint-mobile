package org.simplepoint.mobile.android.push

import android.os.Build
import org.simplepoint.mobile.core.push.MobilePlatform
import org.simplepoint.mobile.core.push.MobilePushChannel
import org.simplepoint.mobile.core.push.RegisterDeviceRequest

/**
 * Deterministic Android OEM ROM detector mapping device manufacturer/brand to the optimal
 * system-level vendor push channel (`HMS`, `XIAOMI`, `OPPO`, `VIVO`, `HONOR`, fallback `FCM`).
 */
object AndroidOemChannelDetector {

    fun detectPreferredChannel(
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        brand: String = Build.BRAND.orEmpty()
    ): MobilePushChannel {
        val m = manufacturer.trim().lowercase()
        val b = brand.trim().lowercase()
        return when {
            m.contains("honor") || b.contains("honor") -> MobilePushChannel.HONOR
            m.contains("huawei") || b.contains("huawei") -> MobilePushChannel.HMS
            m.contains("xiaomi") || b.contains("xiaomi") || b.contains("redmi") || b.contains("poco") ->
                MobilePushChannel.XIAOMI
            m.contains("oppo") || b.contains("oppo") || b.contains("oneplus") || b.contains("realme") ->
                MobilePushChannel.OPPO
            m.contains("vivo") || b.contains("vivo") || b.contains("iqoo") ->
                MobilePushChannel.VIVO
            else -> MobilePushChannel.FCM
        }
    }
}

/**
 * Base adapter skeleton for official vendor AAR push SDKs (Huawei HMS, Xiaomi MiPush, OPPO HeyTap,
 * vivo Push, Honor Push, Google FCM). Concrete flavor builds inject real SDK token callbacks via
 * [tokenFetcher] without ever committing vendor credentials or config files into source control.
 */
class DelegatingVendorPushAdapter(
    override val channel: MobilePushChannel,
    private val supportedCheck: () -> Boolean,
    private val tokenFetcher: suspend () -> Result<String>,
    private val tokenClearer: suspend () -> Unit = {}
) : VendorPushAdapter {
    override fun isSupportedOnDevice(): Boolean = supportedCheck()
    override suspend fun requestRegistrationToken(): Result<String> = tokenFetcher()
    override suspend fun clearRegistrationToken() = tokenClearer()
}

/**
 * Built-in real-time SSE fallback adapter used when no OEM/FCM vendor push SDK is bundled on the
 * device. Registers truthfully under {@link MobilePushChannel#SSE} instead of spoofing FCM/OEM tokens.
 */
class SseRealtimePushAdapter(
    private val deviceIdProvider: () -> String
) : VendorPushAdapter {
    override val channel: MobilePushChannel = MobilePushChannel.SSE
    override fun isSupportedOnDevice(): Boolean = true
    override suspend fun requestRegistrationToken(): Result<String> {
        val cleanId = deviceIdProvider().trim().ifEmpty { "android-device" }
        return Result.success("sse-$cleanId")
    }
    override suspend fun clearRegistrationToken() = Unit
}

/**
 * Selects exactly one active OEM/FCM/SSE push adapter for the current device and builds the sanitized
 * {@link RegisterDeviceRequest} submitted to {@code PUT /common/notifications/devices}.
 */
class VendorPushRouter(
    private val adapters: List<VendorPushAdapter>,
    private val preferredChannelProvider: () -> MobilePushChannel = { AndroidOemChannelDetector.detectPreferredChannel() }
) {
    fun selectActiveAdapter(): VendorPushAdapter? {
        val preferred = preferredChannelProvider()
        val byChannel = adapters.associateBy { it.channel }
        byChannel[preferred]?.takeIf { it.isSupportedOnDevice() }?.let { return it }
        byChannel[MobilePushChannel.FCM]?.takeIf { it.isSupportedOnDevice() }?.let { return it }
        byChannel[MobilePushChannel.SSE]?.takeIf { it.isSupportedOnDevice() }?.let { return it }
        return adapters.firstOrNull { it.isSupportedOnDevice() }
    }

    suspend fun buildRegistrationRequest(
        deviceId: String,
        appVersion: String,
        osVersion: String = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}",
        locale: String = "zh-CN"
    ): Result<RegisterDeviceRequest> {
        val adapter = selectActiveAdapter()
            ?: return Result.failure(IllegalStateException("当前设备未启用任何可用的原生推送通道"))
        val tokenResult = adapter.requestRegistrationToken()
        return tokenResult.map { token ->
            RegisterDeviceRequest(
                deviceId = deviceId,
                platform = MobilePlatform.ANDROID,
                pushChannel = adapter.channel,
                pushToken = token,
                appVersion = appVersion,
                osVersion = osVersion,
                locale = locale
            )
        }
    }

    suspend fun clearAllTokens() {
        adapters.forEach { adapter -> runCatching { adapter.clearRegistrationToken() } }
    }

    companion object {
        /** Creates the default Android router with any bundled vendor adapters plus built-in SSE fallback. */
        fun createDefault(
            deviceIdProvider: () -> String,
            vendorAdapters: List<VendorPushAdapter> = emptyList()
        ): VendorPushRouter = VendorPushRouter(
            adapters = vendorAdapters + SseRealtimePushAdapter(deviceIdProvider)
        )
    }
}
