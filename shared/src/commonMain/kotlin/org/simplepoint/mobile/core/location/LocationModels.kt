package org.simplepoint.mobile.core.location

import kotlinx.serialization.Serializable

/** Coordinate reference system preserved explicitly across domestic (GCJ-02) and WGS-84 sensors. */
@Serializable
enum class CoordinateSystem {
    GCJ02,
    WGS84
}

/** Source classification used by server-side attendance anti-spoofing policies. */
@Serializable
enum class LocationSource {
    GPS,
    NETWORK,
    FUSED,
    WIFI_ASSISTED
}

/**
 * Shared payload aligned with planned low-code {@code field.location@1} and attendance check-in
 * contracts. Device timestamps are advisory only; server time is authoritative.
 */
@Serializable
data class LocationFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val coordinateSystem: CoordinateSystem,
    val address: String? = null,
    val poiName: String? = null,
    val source: LocationSource = LocationSource.FUSED,
    val isMockDetected: Boolean = false,
    val capturedAtEpochMs: Long
)

/** Optional Wi-Fi environment snapshot submitted with attendance check-in for BSSID matching. */
@Serializable
data class WifiEvidence(
    val bssidHash: String? = null,
    val ssid: String? = null
)
