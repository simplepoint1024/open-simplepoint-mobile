package org.simplepoint.mobile.android.location

import org.simplepoint.mobile.core.location.LocationFix
import org.simplepoint.mobile.core.location.WifiEvidence

/**
 * Native Android location provider abstraction.
 *
 * <p>Domestic builds wire AMap / Tencent Location SDK (GCJ-02 + indoor/network fusion); fallback
 * builds use Android FusedLocationProviderClient (WGS-84). Implementations must propagate
 * {@code Location.isMock()} into {@link LocationFix#isMockDetected}.
 */
interface AndroidLocationProvider {
    suspend fun captureSingleFix(timeoutMs: Long = 10_000L): Result<LocationFix>
    suspend fun readCurrentWifiEvidence(): WifiEvidence?
}
