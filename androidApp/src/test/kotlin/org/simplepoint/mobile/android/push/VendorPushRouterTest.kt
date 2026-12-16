package org.simplepoint.mobile.android.push

import kotlinx.coroutines.test.runTest
import org.simplepoint.mobile.core.push.MobilePlatform
import org.simplepoint.mobile.core.push.MobilePushChannel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VendorPushRouterTest {

    @Test
    fun detectsAllFiveDomesticOemChannelsAndFallsBackToFcm() {
        assertEquals(MobilePushChannel.HMS, AndroidOemChannelDetector.detectPreferredChannel("HUAWEI", "HUAWEI"))
        assertEquals(MobilePushChannel.HONOR, AndroidOemChannelDetector.detectPreferredChannel("HONOR", "HONOR"))
        assertEquals(MobilePushChannel.XIAOMI, AndroidOemChannelDetector.detectPreferredChannel("Xiaomi", "Redmi"))
        assertEquals(MobilePushChannel.OPPO, AndroidOemChannelDetector.detectPreferredChannel("OnePlus", "OnePlus"))
        assertEquals(MobilePushChannel.VIVO, AndroidOemChannelDetector.detectPreferredChannel("vivo", "iQOO"))
        assertEquals(MobilePushChannel.FCM, AndroidOemChannelDetector.detectPreferredChannel("Google", "google"))
    }

    @Test
    fun routerSelectsPreferredChannelAndFallsBackGracefullyWhenUnsupported() = runTest {
        val hms = DelegatingVendorPushAdapter(
            channel = MobilePushChannel.HMS,
            supportedCheck = { true },
            tokenFetcher = { Result.success("hms-token-123") }
        )
        val fcm = DelegatingVendorPushAdapter(
            channel = MobilePushChannel.FCM,
            supportedCheck = { true },
            tokenFetcher = { Result.success("fcm-token-456") }
        )

        val huaweiRouter = VendorPushRouter(listOf(fcm, hms)) { MobilePushChannel.HMS }
        val req = huaweiRouter.buildRegistrationRequest(
            deviceId = "dev-1",
            appVersion = "1.0.0",
            osVersion = "Android 15"
        ).getOrThrow()
        assertEquals(MobilePlatform.ANDROID, req.platform)
        assertEquals(MobilePushChannel.HMS, req.pushChannel)
        assertEquals("hms-token-123", req.pushToken)

        // When preferred OEM SDK is not present on device, gracefully falls back to FCM
        val xiaomiMissing = DelegatingVendorPushAdapter(
            channel = MobilePushChannel.XIAOMI,
            supportedCheck = { false },
            tokenFetcher = { Result.failure(IllegalStateException("unavailable")) }
        )
        val fallbackRouter = VendorPushRouter(listOf(xiaomiMissing, fcm)) { MobilePushChannel.XIAOMI }
        val fallbackReq = fallbackRouter.buildRegistrationRequest(
            deviceId = "dev-2",
            appVersion = "1.0.0",
            osVersion = "Android 15"
        )
        assertTrue(fallbackReq.isSuccess)
        assertEquals(MobilePushChannel.FCM, fallbackReq.getOrThrow().pushChannel)

        // Default router without bundled vendor SDKs registers truthfully under SSE (never spoofing FCM)
        val defaultRouter = VendorPushRouter.createDefault(deviceIdProvider = { "android-s24-123" })
        val sseReq = defaultRouter.buildRegistrationRequest(
            deviceId = "android-s24-123",
            appVersion = "1.0.0",
            osVersion = "Android 15"
        ).getOrThrow()
        assertEquals(MobilePushChannel.SSE, sseReq.pushChannel)
        assertEquals("sse-android-s24-123", sseReq.pushToken)
    }
}
