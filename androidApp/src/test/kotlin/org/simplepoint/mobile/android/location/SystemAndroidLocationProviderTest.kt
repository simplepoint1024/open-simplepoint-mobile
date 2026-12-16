package org.simplepoint.mobile.android.location

import org.simplepoint.mobile.core.location.GeoCoordinateMath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SystemAndroidLocationProviderTest {

    @Test
    fun sanitizerHashesValidBssidAndStripsQuotedSsid() {
        val evidence = WifiEvidenceSanitizer.fromRaw("\"SimplePoint-Corp\"", "AA-BB-CC-DD-EE-FF")
        assertNotNull(evidence)
        assertEquals("SimplePoint-Corp", evidence.ssid)
        assertEquals(GeoCoordinateMath.hashBssid("aa:bb:cc:dd:ee:ff"), evidence.bssidHash)
    }

    @Test
    fun sanitizerDiscardsAndroidRedactedPlaceholders() {
        val empty = WifiEvidenceSanitizer.fromRaw("<unknown ssid>", "02:00:00:00:00:00")
        assertNull(empty)

        val ssidOnly = WifiEvidenceSanitizer.fromRaw("\"Office-5G\"", "00:00:00:00:00:00")
        assertNotNull(ssidOnly)
        assertEquals("Office-5G", ssidOnly.ssid)
        assertNull(ssidOnly.bssidHash)
    }
}
