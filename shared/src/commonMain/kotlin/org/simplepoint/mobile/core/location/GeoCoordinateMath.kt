package org.simplepoint.mobile.core.location

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import org.simplepoint.mobile.core.crypto.Sha256Pkce
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/** Two-dimensional geographic coordinate pair. */
data class LatLng(
    val latitude: Double,
    val longitude: Double
)

/**
 * Pure Kotlin geodesic utilities matching backend {@code GeoCoordinateNormalizer} bit-for-bit:
 * lossless WGS-84 / GCJ-02 conversion, Haversine distance in meters, SHA-256 Wi-Fi BSSID hashing,
 * and {@code field.location@1} JSON payload serialization/deserialization.
 */
object GeoCoordinateMath {

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val GCJ_A = 6_378_245.0
    private const val GCJ_EE = 0.00669342162296594323
    private const val HEX_DIGITS = "0123456789abcdef"

    /** Normalizes a point from {@code from} into {@code to} coordinate reference system. */
    fun normalize(
        latitude: Double,
        longitude: Double,
        from: CoordinateSystem,
        to: CoordinateSystem
    ): LatLng {
        if (from == to) return LatLng(latitude, longitude)
        return if (from == CoordinateSystem.WGS84 && to == CoordinateSystem.GCJ02) {
            wgs84ToGcj02(latitude, longitude)
        } else {
            gcj02ToWgs84(latitude, longitude)
        }
    }

    /** Computes Haversine surface distance in meters after normalizing into {@code crs2}. */
    fun distanceMeters(
        lat1: Double,
        lng1: Double,
        crs1: CoordinateSystem,
        lat2: Double,
        lng2: Double,
        crs2: CoordinateSystem
    ): Double {
        val p1 = normalize(lat1, lng1, crs1, crs2)
        val dLat = toRadians(lat2 - p1.latitude)
        val dLng = toRadians(lng2 - p1.longitude)
        val sinLat = sin(dLat / 2.0)
        val sinLng = sin(dLng / 2.0)
        val a = sinLat * sinLat +
            cos(toRadians(p1.latitude)) * cos(toRadians(lat2)) * sinLng * sinLng
        val c = 2.0 * atan2(sqrt(a), sqrt(max(0.0, 1.0 - a)))
        return EARTH_RADIUS_METERS * c
    }

    /** Converts WGS-84 to GCJ-02 (pass-through outside Mainland China bounding box). */
    fun wgs84ToGcj02(wgsLat: Double, wgsLng: Double): LatLng {
        if (isOutsideChina(wgsLat, wgsLng)) {
            return LatLng(wgsLat, wgsLng)
        }
        var dLat = transformLat(wgsLng - 105.0, wgsLat - 35.0)
        var dLng = transformLng(wgsLng - 105.0, wgsLat - 35.0)
        val radLat = wgsLat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1.0 - GCJ_EE * magic * magic
        val sqrtMagic = sqrt(magic)
        dLat = (dLat * 180.0) / ((GCJ_A * (1.0 - GCJ_EE)) / (magic * sqrtMagic) * PI)
        dLng = (dLng * 180.0) / (GCJ_A / sqrtMagic * cos(radLat) * PI)
        return LatLng(wgsLat + dLat, wgsLng + dLng)
    }

    /** Converts GCJ-02 back to WGS-84 using 3-step fixed-point refinement (< 0.01m error). */
    fun gcj02ToWgs84(gcjLat: Double, gcjLng: Double): LatLng {
        if (isOutsideChina(gcjLat, gcjLng)) {
            return LatLng(gcjLat, gcjLng)
        }
        var wgsLat = gcjLat
        var wgsLng = gcjLng
        repeat(3) {
            val projected = wgs84ToGcj02(wgsLat, wgsLng)
            wgsLat += gcjLat - projected.latitude
            wgsLng += gcjLng - projected.longitude
        }
        return LatLng(wgsLat, wgsLng)
    }

    /**
     * Computes lowercase SHA-256 hex digest of a Wi-Fi router BSSID so plaintext MAC addresses are
     * never transmitted or stored off-device.
     */
    fun hashBssid(rawBssid: String?): String {
        val canonical = rawBssid?.trim()?.lowercase()?.replace('-', ':').orEmpty()
        if (canonical.isEmpty()) return ""
        val digest = Sha256Pkce.sha256(canonical.encodeToByteArray())
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xff
            sb.append(HEX_DIGITS[v ushr 4])
            sb.append(HEX_DIGITS[v and 0x0f])
        }
        return sb.toString()
    }

    private val locationJson = Json { ignoreUnknownKeys = true }

    /** Builds the structured {@code field.location@1} JSON object. */
    fun toFieldLocationJsonObject(fix: LocationFix): JsonObject = buildJsonObject {
        put("latitude", fix.latitude)
        put("longitude", fix.longitude)
        put("accuracyMeters", fix.accuracyMeters.toDouble())
        put("coordinateSystem", fix.coordinateSystem.name)
        fix.address?.takeIf { it.isNotBlank() }?.let { put("address", it) }
        fix.poiName?.takeIf { it.isNotBlank() }?.let { put("poiName", it) }
        put("source", fix.source.name)
        put("isMockDetected", fix.isMockDetected)
        put("capturedAtEpochMs", fix.capturedAtEpochMs)
    }

    /**
     * Serializes a {@link LocationFix} as a lossless JSON text primitive matching backend
     * {@code FormFieldType.JSON} validation ({@code FormRecordPayloadCompiler}).
     */
    fun toFieldLocationJson(fix: LocationFix): JsonPrimitive =
        JsonPrimitive(toFieldLocationJsonObject(fix).toString())

    /**
     * Parses a {@code field.location@1} payload (either canonical JSON string primitive or legacy
     * structured {@link JsonObject}) into a typed {@link LocationFix}.
     */
    fun parseFieldLocationJson(raw: JsonElement?): LocationFix? {
        val obj: JsonObject = when (raw) {
            is JsonObject -> raw
            is JsonPrimitive -> {
                val text = raw.contentOrNull?.trim().orEmpty()
                if (!text.startsWith("{")) return null
                runCatching { locationJson.parseToJsonElement(text) as? JsonObject }.getOrNull()
                    ?: return null
            }
            else -> return null
        }
        val lat = (obj["latitude"] as? JsonPrimitive)?.doubleOrNull ?: return null
        val lng = (obj["longitude"] as? JsonPrimitive)?.doubleOrNull ?: return null
        val acc = (obj["accuracyMeters"] as? JsonPrimitive)?.doubleOrNull?.toFloat() ?: 0f
        val crsRaw = (obj["coordinateSystem"] as? JsonPrimitive)?.contentOrNull?.uppercase() ?: "GCJ02"
        val crs = runCatching { CoordinateSystem.valueOf(crsRaw) }.getOrDefault(CoordinateSystem.GCJ02)
        val sourceRaw = (obj["source"] as? JsonPrimitive)?.contentOrNull?.uppercase() ?: "FUSED"
        val source = runCatching { LocationSource.valueOf(sourceRaw) }.getOrDefault(LocationSource.FUSED)
        val address = (obj["address"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        val poiName = (obj["poiName"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        val mock = (obj["isMockDetected"] as? JsonPrimitive)?.booleanOrNull ?: false
        val capturedAt = (obj["capturedAtEpochMs"] as? JsonPrimitive)?.longOrNull ?: 0L
        return LocationFix(
            latitude = lat,
            longitude = lng,
            accuracyMeters = acc,
            coordinateSystem = crs,
            address = address,
            poiName = poiName,
            source = source,
            isMockDetected = mock,
            capturedAtEpochMs = capturedAt
        )
    }

    /** Rounds a meter distance to 1 decimal place for consistent client/server UI presentation. */
    fun roundMeters(meters: Double): Double = round(meters * 10.0) / 10.0

    private fun isOutsideChina(lat: Double, lng: Double): Boolean =
        lng < 72.004 || lng > 137.8347 || lat < 0.8293 || lat > 55.8271

    private fun toRadians(deg: Double): Double = deg * PI / 180.0

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * PI) + 320.0 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLng(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}
