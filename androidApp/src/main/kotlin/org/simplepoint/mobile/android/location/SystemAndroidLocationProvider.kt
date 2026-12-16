package org.simplepoint.mobile.android.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.simplepoint.mobile.core.location.CoordinateSystem
import org.simplepoint.mobile.core.location.GeoCoordinateMath
import org.simplepoint.mobile.core.location.LocationFix
import org.simplepoint.mobile.core.location.LocationSource
import org.simplepoint.mobile.core.location.WifiEvidence
import kotlin.coroutines.resume

/**
 * Pure Kotlin sanitizer for Android Wi-Fi SSID/BSSID values ensuring plaintext MAC addresses are
 * immediately hashed via SHA-256 on device and Android redacted placeholders are discarded.
 */
object WifiEvidenceSanitizer {
    private const val REDACTED_BSSID = "02:00:00:00:00:00"
    private const val ZERO_BSSID = "00:00:00:00:00:00"
    private const val UNKNOWN_SSID = "<unknown ssid>"

    fun fromRaw(rawSsid: String?, rawBssid: String?): WifiEvidence? {
        val cleanedSsid = rawSsid
            ?.trim()
            ?.removeSurrounding("\"")
            ?.takeIf { it.isNotEmpty() && !it.equals(UNKNOWN_SSID, ignoreCase = true) }

        val cleanedBssid = rawBssid
            ?.trim()
            ?.lowercase()
            ?.replace('-', ':')
            ?.takeIf {
                it.isNotEmpty() && it != REDACTED_BSSID && it != ZERO_BSSID
            }

        val hashed = cleanedBssid?.let { GeoCoordinateMath.hashBssid(it) }?.takeIf { it.isNotEmpty() }
        if (cleanedSsid == null && hashed == null) return null
        return WifiEvidence(bssidHash = hashed, ssid = cleanedSsid)
    }
}

/**
 * Native Android {@link LocationManager} & on-demand {@link WifiManager} provider requiring zero
 * Google Play Services dependency (compatible with domestic Huawei/Xiaomi/OPPO/vivo devices).
 *
 * <p>Never starts background tracking or Wi-Fi scanning; captures a single foreground fix strictly
 * when invoked by user action and propagates OS mock-location signals into {@link LocationFix}.
 */
class SystemAndroidLocationProvider(
    private val context: Context
) : AndroidLocationProvider {

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    override suspend fun captureSingleFix(timeoutMs: Long): Result<LocationFix> {
        if (!hasLocationPermission()) {
            return Result.failure(SecurityException("尚未授予前台定位权限"))
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return Result.failure(IllegalStateException("设备定位服务不可用"))

        val candidateProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                lm.allProviders.contains(LocationManager.FUSED_PROVIDER)
            ) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) add(LocationManager.GPS_PROVIDER)
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) add(LocationManager.NETWORK_PROVIDER)
        }
        if (candidateProviders.isEmpty()) {
            return Result.failure(IllegalStateException("请先开启系统定位服务（GPS 或网络定位）"))
        }

        val fresh = withTimeoutOrNull(timeoutMs) {
            for (provider in candidateProviders) {
                val loc = requestSingleFromProvider(lm, provider)
                if (loc != null) return@withTimeoutOrNull loc
            }
            null
        } ?: candidateProviders
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }

        if (fresh == null) {
            return Result.failure(IllegalStateException("定位超时，请移步开阔地带或连接企业 Wi-Fi 后重试"))
        }
        return Result.success(toLocationFix(fresh))
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    override suspend fun readCurrentWifiEvidence(): WifiEvidence? {
        if (!hasLocationPermission()) return null
        val wifiStateGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_WIFI_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!wifiStateGranted) return null

        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return null
        val info = runCatching { wm.connectionInfo }.getOrNull() ?: return null
        return WifiEvidenceSanitizer.fromRaw(rawSsid = info.ssid, rawBssid = info.bssid)
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFromProvider(
        lm: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            runCatching {
                lm.getCurrentLocation(provider, signal, context.mainExecutor) { location ->
                    if (cont.isActive) cont.resume(location)
                }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    lm.removeUpdates(this)
                    if (cont.isActive) cont.resume(location)
                }
            }
            cont.invokeOnCancellation { lm.removeUpdates(listener) }
            @Suppress("DEPRECATION")
            runCatching {
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private fun toLocationFix(location: Location): LocationFix {
        val mockDetected = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }
        val source = when (location.provider) {
            LocationManager.GPS_PROVIDER -> LocationSource.GPS
            LocationManager.NETWORK_PROVIDER -> LocationSource.NETWORK
            else -> LocationSource.FUSED
        }
        return LocationFix(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = location.accuracy,
            coordinateSystem = CoordinateSystem.WGS84,
            source = source,
            isMockDetected = mockDetected,
            capturedAtEpochMs = location.time.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }
}
