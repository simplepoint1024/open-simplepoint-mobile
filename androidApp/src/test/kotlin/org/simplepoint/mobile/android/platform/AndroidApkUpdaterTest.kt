package org.simplepoint.mobile.android.platform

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
}
