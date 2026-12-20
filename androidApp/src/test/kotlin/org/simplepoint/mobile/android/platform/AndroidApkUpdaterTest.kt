package org.simplepoint.mobile.android.platform

import androidx.biometric.BiometricPrompt
import org.simplepoint.mobile.android.ui.security.DeviceBiometricHelper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AndroidApkUpdaterTest {

    @Test
    fun detectsDirectApkDownloadUrlsSafely() {
        assertTrue(AndroidApkUpdater.supportsDirectApkDownload("https://erp.example.com/files/app.apk", null))
        assertTrue(
            AndroidApkUpdater.supportsDirectApkDownload(
                "https://erp.example.com/common/mobile-releases/rel-1/download",
                null
            )
        )
        assertTrue(
            AndroidApkUpdater.supportsDirectApkDownload(
                "https://cdn.example.com/download?id=1",
                "simplepoint-1.0.0.apk"
            )
        )
        assertFalse(AndroidApkUpdater.supportsDirectApkDownload("https://play.google.com/store/apps/details?id=x", null))
        assertFalse(AndroidApkUpdater.supportsDirectApkDownload("javascript:alert(1)", "evil.apk"))
    }

    @Test
    fun sanitizesApkFileName() {
        assertEquals("simplepoint-1.0.0.apk", AndroidApkUpdater.sanitizeApkFileName("simplepoint-1.0.0.apk"))
        assertEquals("evil.apk", AndroidApkUpdater.sanitizeApkFileName("../../evil"))
        assertEquals("simplepoint-update.apk", AndroidApkUpdater.sanitizeApkFileName("   "))
    }

    @Test
    fun mapsBiometricErrorCodesToFriendlyChineseGuidance() {
        assertTrue(
            DeviceBiometricHelper.friendlyBiometricError(BiometricPrompt.ERROR_LOCKOUT, "Too many attempts")
                .contains("次数过多")
        )
        assertTrue(
            DeviceBiometricHelper.friendlyBiometricError(BiometricPrompt.ERROR_NO_BIOMETRICS, "No fingerprints")
                .contains("尚未设置")
        )
        assertTrue(
            DeviceBiometricHelper.friendlyBiometricError(BiometricPrompt.ERROR_TIMEOUT, "Timeout")
                .contains("超时")
        )
        val fallback = DeviceBiometricHelper.friendlyBiometricError(
            BiometricPrompt.ERROR_VENDOR,
            "IllegalStateException: BiometricManager failed"
        )
        assertFalse(fallback.contains("IllegalStateException"))
        assertTrue(fallback.contains("身份验证"))
    }
}
