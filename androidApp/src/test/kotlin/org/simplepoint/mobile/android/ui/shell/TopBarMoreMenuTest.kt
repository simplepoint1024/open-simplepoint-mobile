package org.simplepoint.mobile.android.ui.shell

import org.simplepoint.mobile.android.i18n.MobileStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TopBarMoreMenuTest {

    @Test
    fun topBarMoreMenuIncludesScanAndAttendanceWhenAuthorized() {
        assertEquals(
            listOf(TopBarMoreMenuAction.SCAN_QR, TopBarMoreMenuAction.ATTENDANCE),
            buildTopBarMoreMenuActions(hasAttendanceAccess = true)
        )
    }

    @Test
    fun topBarMoreMenuHidesAttendanceWhenCapabilityDisabled() {
        assertEquals(
            listOf(TopBarMoreMenuAction.SCAN_QR),
            buildTopBarMoreMenuActions(hasAttendanceAccess = false)
        )
    }

    @Test
    fun topBarMoreMenuLabelsExistAcrossAllThreeSupportedLocales() {
        listOf("zh-CN", "en-US", "ja-JP").forEach { locale ->
            val strings = MobileStrings.forLocale(locale)
            assertTrue(strings.moreActions.isNotBlank())
            assertTrue(strings.scanQrAction.isNotBlank())
            assertTrue(strings.attendanceTitle.isNotBlank())
        }
    }
}
