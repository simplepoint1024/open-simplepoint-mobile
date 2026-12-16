package org.simplepoint.mobile.feature.attendance

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.crypto.Sha256Pkce
import org.simplepoint.mobile.core.location.CoordinateSystem
import org.simplepoint.mobile.core.location.GeoCoordinateMath
import org.simplepoint.mobile.core.location.LocationFix
import org.simplepoint.mobile.core.location.WifiEvidence
import org.simplepoint.mobile.core.network.SimplePointApiException
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument

@Serializable
enum class PunchType {
    CHECK_IN,
    CHECK_OUT
}

@Serializable
enum class PunchResultStatus {
    NORMAL,
    LATE,
    EARLY_LEAVE,
    OUTSIDE_FIELD,
    SUSPECTED_MOCK
}

@Serializable
data class GeofenceSite(
    val siteId: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
    val coordinateSystem: CoordinateSystem = CoordinateSystem.GCJ02
)

@Serializable
data class WifiWhitelistEntry(
    val ssid: String,
    val bssidHash: String
)

@Serializable
data class AttendanceGroupView(
    val id: String,
    val name: String,
    val timeZone: String = "Asia/Shanghai",
    val shiftStartTime: String = "09:00",
    val shiftEndTime: String = "18:00",
    val graceMinutes: Int = 5,
    val allowFieldWork: Boolean = true,
    val requireFieldWorkPhoto: Boolean = false,
    val rejectMockLocation: Boolean = true,
    val geofences: List<GeofenceSite> = emptyList(),
    val wifiWhitelist: List<WifiWhitelistEntry> = emptyList()
)

@Serializable
data class PunchCommand(
    val idempotencyKey: String,
    val nonce: String,
    val punchType: PunchType,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    val coordinateSystem: CoordinateSystem? = null,
    val address: String? = null,
    val poiName: String? = null,
    val wifiSsid: String? = null,
    val wifiBssidHash: String? = null,
    val isMockDetected: Boolean = false,
    val fieldWork: Boolean = false,
    val fieldWorkReason: String? = null,
    val photoAttachmentId: String? = null,
    val deviceId: String? = null
)

@Serializable
data class PunchRecordView(
    val id: String,
    val workDate: String,
    val punchType: PunchType,
    val status: PunchResultStatus,
    val punchedAt: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    val coordinateSystem: CoordinateSystem? = null,
    val distanceMeters: Double? = null,
    val matchedSiteName: String? = null,
    val matchedWifiSsid: String? = null,
    val address: String? = null,
    val fieldWork: Boolean = false,
    val fieldWorkReason: String? = null,
    val photoAttachmentId: String? = null
)

@Serializable
data class ServerTimeView(
    val serverNow: String,
    val epochMillis: Long,
    val timeZone: String
)

@Serializable
data class TodayAttendanceView(
    val workDate: String,
    val serverNow: String,
    val group: AttendanceGroupView,
    val checkIn: PunchRecordView? = null,
    val checkOut: PunchRecordView? = null,
    val punches: List<PunchRecordView> = emptyList()
)

@Serializable
data class MonthlySummaryView(
    val yearMonth: String,
    val punchedDays: Int = 0,
    val normalCount: Int = 0,
    val lateCount: Int = 0,
    val earlyLeaveCount: Int = 0,
    val fieldWorkCount: Int = 0,
    val punches: List<PunchRecordView> = emptyList()
)

/** Advisory client-side geofence/Wi-Fi readiness summary; server always remains authoritative. */
data class AttendancePreflightResult(
    val insideOfficeRange: Boolean = false,
    val matchedWifiSsid: String? = null,
    val matchedSiteName: String? = null,
    val nearestSiteName: String? = null,
    val nearestDistanceMeters: Double? = null,
    val mockBlocked: Boolean = false,
    val requiresFieldWork: Boolean = false,
    val statusSummary: String = "正在自动检测定位与考勤范围..."
)

data class AttendanceUiState(
    val loading: Boolean = false,
    val locating: Boolean = false,
    val submitting: Boolean = false,
    val serverClockOffsetMs: Long = 0L,
    val timeZone: String = "Asia/Shanghai",
    val today: TodayAttendanceView? = null,
    val monthly: MonthlySummaryView? = null,
    val latestFix: LocationFix? = null,
    val latestWifi: WifiEvidence? = null,
    val lastEvidenceUpdatedAtEpochMs: Long? = null,
    val lastTodaySyncedAtEpochMs: Long? = null,
    val preflight: AttendancePreflightResult = AttendancePreflightResult(),
    val lastSubmittedPunch: PunchRecordView? = null,
    val errorMessage: String? = null
)

/** Evaluates geofence distance, Wi-Fi BSSID hash match, and anti-mock advisory status locally. */
object AttendancePreflightEvaluator {

    fun evaluate(
        group: AttendanceGroupView,
        fix: LocationFix?,
        wifi: WifiEvidence?
    ): AttendancePreflightResult {
        if (fix?.isMockDetected == true && group.rejectMockLocation) {
            return AttendancePreflightResult(
                insideOfficeRange = false,
                mockBlocked = true,
                requiresFieldWork = false,
                statusSummary = "检测到虚拟定位，当前考勤组已禁止打卡"
            )
        }

        val wifiHash = wifi?.bssidHash?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val matchedWifi = if (wifiHash != null) {
            group.wifiWhitelist.firstOrNull { it.bssidHash.equals(wifiHash, ignoreCase = true) }
                ?.ssid?.ifBlank { "企业 Wi-Fi" }
        } else {
            null
        }

        var nearestDistance = Double.POSITIVE_INFINITY
        var nearestSite: String? = null
        var matchedDistance = Double.POSITIVE_INFINITY
        var matchedSite: String? = null

        if (fix != null && group.geofences.isNotEmpty()) {
            for (site in group.geofences) {
                val dist = GeoCoordinateMath.distanceMeters(
                    lat1 = fix.latitude,
                    lng1 = fix.longitude,
                    crs1 = fix.coordinateSystem,
                    lat2 = site.latitude,
                    lng2 = site.longitude,
                    crs2 = site.coordinateSystem
                )
                if (dist < nearestDistance) {
                    nearestDistance = dist
                    nearestSite = site.name
                }
                if (dist <= site.radiusMeters && dist < matchedDistance) {
                    matchedDistance = dist
                    matchedSite = site.name
                }
            }
        }

        val openPolicy = group.geofences.isEmpty() && group.wifiWhitelist.isEmpty()
        val inside = matchedWifi != null || matchedSite != null || (openPolicy && fix != null)
        val roundedNearest = if (nearestDistance.isFinite()) {
            GeoCoordinateMath.roundMeters(nearestDistance)
        } else {
            null
        }

        val summary = when {
            matchedWifi != null -> "已连接企业 Wi-Fi：$matchedWifi（可正常打卡）"
            matchedSite != null && roundedNearest != null ->
                "已进入考勤范围：$matchedSite（距中心 ${roundedNearest}m）"
            openPolicy && fix != null -> "已获取有效定位（可正常打卡）"
            fix == null -> "正在等待自动定位，开启定位权限后自动识别考勤范围"
            roundedNearest != null && nearestSite != null ->
                "距离最近办公点「$nearestSite」约 ${roundedNearest}m（超出围栏）"
            else -> "当前位置不在考勤范围内"
        }

        return AttendancePreflightResult(
            insideOfficeRange = inside,
            matchedWifiSsid = matchedWifi,
            matchedSiteName = matchedSite,
            nearestSiteName = nearestSite,
            nearestDistanceMeters = roundedNearest,
            mockBlocked = false,
            requiresFieldWork = !inside && (fix != null || !openPolicy),
            statusSummary = summary
        )
    }
}

/**
 * KMP state store for server-authoritative attendance check-in, server clock calibration,
 * on-demand geofence/Wi-Fi preflight, and monthly statistics.
 */
class AttendanceStore(
    private val api: SimplePointHttpClient,
    private val clock: Clock = Clock.System
) {
    private val _state = MutableStateFlow(AttendanceUiState())
    val state: StateFlow<AttendanceUiState> = _state.asStateFlow()

    /** Computes current server-calibrated timestamp in epoch milliseconds. */
    fun calibratedNowEpochMs(): Long =
        clock.now().toEpochMilliseconds() + _state.value.serverClockOffsetMs

    /** Fetches authoritative server time and records drift offset against device clock. */
    suspend fun syncServerTime(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ): Result<ServerTimeView> = runCatching {
        val base = discovery.endpoints.attendance.trimEnd('/')
        val time = api.get(
            discovery = discovery,
            path = "$base/server-time",
            deserializer = ServerTimeView.serializer(),
            workspace = workspace
        )
        val offset = time.epochMillis - clock.now().toEpochMilliseconds()
        _state.update {
            it.copy(serverClockOffsetMs = offset, timeZone = time.timeZone, errorMessage = null)
        }
        time
    }

    /** Loads today's shift policy, existing punches, and calibrates server clock offset. */
    suspend fun loadToday(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ): Result<TodayAttendanceView> = loadToday(discovery, workspace, silent = false)

    /** Loads today's shift policy, existing punches, and calibrates server clock offset. */
    suspend fun loadToday(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        silent: Boolean
    ): Result<TodayAttendanceView> {
        if (!silent) {
            _state.update { it.copy(loading = true, errorMessage = null) }
        }
        return runCatching {
            val base = discovery.endpoints.attendance.trimEnd('/')
            val today = api.get(
                discovery = discovery,
                path = "$base/today",
                deserializer = TodayAttendanceView.serializer(),
                workspace = workspace
            )
            val nowMs = clock.now().toEpochMilliseconds()
            val parsedServerEpoch = runCatching { Instant.parse(today.serverNow).toEpochMilliseconds() }
                .getOrNull()
            val offset = if (parsedServerEpoch != null) {
                parsedServerEpoch - nowMs
            } else {
                _state.value.serverClockOffsetMs
            }
            _state.update { current ->
                current.copy(
                    loading = false,
                    serverClockOffsetMs = offset,
                    timeZone = today.group.timeZone,
                    today = today,
                    lastTodaySyncedAtEpochMs = nowMs,
                    preflight = AttendancePreflightEvaluator.evaluate(
                        group = today.group,
                        fix = current.latestFix,
                        wifi = current.latestWifi
                    ),
                    errorMessage = null
                )
            }
            today
        }.onFailure { ex ->
            _state.update { current ->
                current.copy(
                    loading = false,
                    errorMessage = if (silent && current.today != null) {
                        current.errorMessage
                    } else {
                        (ex as? SimplePointApiException)?.userMessage ?: ex.message
                    }
                )
            }
        }
    }

    /** Loads monthly summary for {@code yyyy-MM} (defaults to current server month when null). */
    suspend fun loadMonthly(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        yearMonth: String? = null
    ): Result<MonthlySummaryView> {
        return runCatching {
            val base = discovery.endpoints.attendance.trimEnd('/')
            val summary = api.get(
                discovery = discovery,
                path = "$base/monthly",
                deserializer = MonthlySummaryView.serializer(),
                workspace = workspace,
                queryParams = if (yearMonth.isNullOrBlank()) emptyMap() else mapOf("month" to yearMonth)
            )
            _state.update { it.copy(monthly = summary, errorMessage = null) }
            summary
        }.onFailure { ex ->
            _state.update {
                it.copy(errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message)
            }
        }
    }

    /** Updates foreground location & hashed Wi-Fi evidence and recomputes preflight status. */
    fun updateLiveEvidence(fix: LocationFix?, wifi: WifiEvidence?) =
        updateLiveEvidence(fix, wifi, preservePreviousFixOnNull = false)

    /** Updates foreground location & hashed Wi-Fi evidence and recomputes preflight status. */
    fun updateLiveEvidence(
        fix: LocationFix?,
        wifi: WifiEvidence?,
        preservePreviousFixOnNull: Boolean
    ) {
        val nowMs = clock.now().toEpochMilliseconds()
        _state.update { current ->
            val effectiveFix = fix ?: if (preservePreviousFixOnNull) current.latestFix else null
            val effectiveWifi = wifi ?: if (preservePreviousFixOnNull && fix == null) current.latestWifi else wifi
            val group = current.today?.group
            val preflight = if (group != null) {
                AttendancePreflightEvaluator.evaluate(group, effectiveFix, effectiveWifi)
            } else {
                AttendancePreflightResult(
                    statusSummary = if (effectiveFix != null) "已获取当前定位，等待同步考勤组策略" else "正在自动定位中..."
                )
            }
            current.copy(
                locating = false,
                latestFix = effectiveFix,
                latestWifi = effectiveWifi,
                lastEvidenceUpdatedAtEpochMs = if (fix != null || wifi != null) {
                    nowMs
                } else {
                    current.lastEvidenceUpdatedAtEpochMs
                },
                preflight = preflight,
                errorMessage = if (fix != null || wifi != null) null else current.errorMessage
            )
        }
    }

    fun setLocating(locating: Boolean, errorMessage: String? = null, clearError: Boolean = false) {
        _state.update {
            it.copy(
                locating = locating,
                errorMessage = when {
                    errorMessage != null -> errorMessage
                    clearError -> null
                    else -> it.errorMessage
                }
            )
        }
    }

    /** Submits an idempotent, nonce-protected attendance punch and refreshes today's timeline. */
    suspend fun submitPunch(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        punchType: PunchType,
        fix: LocationFix? = _state.value.latestFix,
        wifi: WifiEvidence? = _state.value.latestWifi,
        fieldWork: Boolean = false,
        fieldWorkReason: String? = null,
        photoAttachmentId: String? = null,
        deviceId: String? = null,
        idempotencyKey: String = "punch-${Sha256Pkce.randomUrlSafeToken(18)}",
        nonce: String = "nonce-${Sha256Pkce.randomUrlSafeToken(18)}"
    ): Result<PunchRecordView> {
        _state.update { it.copy(submitting = true, errorMessage = null) }
        val command = PunchCommand(
            idempotencyKey = idempotencyKey,
            nonce = nonce,
            punchType = punchType,
            latitude = fix?.latitude,
            longitude = fix?.longitude,
            accuracyMeters = fix?.accuracyMeters?.toDouble(),
            coordinateSystem = fix?.coordinateSystem,
            address = fix?.address,
            poiName = fix?.poiName,
            wifiSsid = wifi?.ssid,
            wifiBssidHash = wifi?.bssidHash,
            isMockDetected = fix?.isMockDetected ?: false,
            fieldWork = fieldWork,
            fieldWorkReason = fieldWorkReason?.trim()?.takeIf { it.isNotEmpty() },
            photoAttachmentId = photoAttachmentId?.trim()?.takeIf { it.isNotEmpty() },
            deviceId = deviceId
        )
        return runCatching {
            val base = discovery.endpoints.attendance.trimEnd('/')
            val record = api.post(
                discovery = discovery,
                path = "$base/punch",
                body = command,
                serializer = PunchCommand.serializer(),
                deserializer = PunchRecordView.serializer(),
                workspace = workspace,
                idempotent = true
            )
            _state.update { it.copy(submitting = false, lastSubmittedPunch = record, errorMessage = null) }
            loadToday(discovery, workspace)
            record
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    submitting = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    /** Clears all tenant-scoped attendance data and clock calibration immediately on scope switch. */
    fun clearForScopeChange() {
        _state.value = AttendanceUiState()
    }

    companion object {
        const val FAST_AUTO_REFRESH_INTERVAL_MS: Long = 8_000L
        const val STEADY_AUTO_REFRESH_INTERVAL_MS: Long = 20_000L
        const val COMPLETED_AUTO_REFRESH_INTERVAL_MS: Long = 30_000L

        /**
         * Adaptive foreground polling interval so users walking toward the office geofence get
         * rapid automatic readiness updates while stationary or already-punched sessions save battery.
         */
        fun recommendedAutoRefreshIntervalMs(state: AttendanceUiState): Long {
            val today = state.today
            return when {
                today?.checkIn != null && today.checkOut != null -> COMPLETED_AUTO_REFRESH_INTERVAL_MS
                state.preflight.insideOfficeRange -> STEADY_AUTO_REFRESH_INTERVAL_MS
                else -> FAST_AUTO_REFRESH_INTERVAL_MS
            }
        }
    }
}
