package org.simplepoint.mobile.feature.analytics

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.temporal.TemporalFormatter

private abstract class LenientEnumSerializer<T : Enum<T>>(
    serialName: String,
    private val entries: List<T>,
    private val fallback: T
) : KSerializer<T> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor(serialName, PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: T) {
        encoder.encodeString(value.name)
    }

    override fun deserialize(decoder: Decoder): T {
        val raw = runCatching { decoder.decodeString() }.getOrNull()?.trim().orEmpty()
        return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
    }
}

private object AnalyticsWidgetKindSerializer : LenientEnumSerializer<AnalyticsWidgetKind>(
    "org.simplepoint.mobile.feature.analytics.AnalyticsWidgetKind",
    AnalyticsWidgetKind.entries,
    AnalyticsWidgetKind.UNKNOWN
)

@Serializable(with = AnalyticsWidgetKindSerializer::class)
enum class AnalyticsWidgetKind {
    KPI,
    BREAKDOWN,
    TREND,
    GAUGE,
    ALERT_LIST,
    SECTION,
    UNKNOWN
}

private object AnalyticsChartTypeSerializer : LenientEnumSerializer<AnalyticsChartType>(
    "org.simplepoint.mobile.feature.analytics.AnalyticsChartType",
    AnalyticsChartType.entries,
    AnalyticsChartType.UNKNOWN
)

@Serializable(with = AnalyticsChartTypeSerializer::class)
enum class AnalyticsChartType {
    NUMBER,
    SPARKLINE,
    PROGRESS,
    BAR,
    HORIZONTAL_BAR,
    PIE,
    DONUT,
    FUNNEL,
    RADAR,
    TREEMAP,
    LINE,
    AREA,
    GAUGE,
    RING,
    UNKNOWN
}

private object AnalyticsTimeGranularitySerializer : LenientEnumSerializer<AnalyticsTimeGranularity>(
    "org.simplepoint.mobile.feature.analytics.AnalyticsTimeGranularity",
    AnalyticsTimeGranularity.entries,
    AnalyticsTimeGranularity.UNKNOWN
)

@Serializable(with = AnalyticsTimeGranularitySerializer::class)
enum class AnalyticsTimeGranularity {
    DAY,
    WEEK,
    MONTH,
    QUARTER,
    YEAR,
    UNKNOWN
}

private object AnalyticsDateRangePresetSerializer : LenientEnumSerializer<AnalyticsDateRangePreset>(
    "org.simplepoint.mobile.feature.analytics.AnalyticsDateRangePreset",
    AnalyticsDateRangePreset.entries,
    AnalyticsDateRangePreset.ALL
)

@Serializable(with = AnalyticsDateRangePresetSerializer::class)
enum class AnalyticsDateRangePreset {
    ALL,
    LAST_7_DAYS,
    LAST_30_DAYS,
    THIS_MONTH,
    THIS_QUARTER,
    THIS_YEAR
}

private object AnalyticsToneSerializer : LenientEnumSerializer<AnalyticsTone>(
    "org.simplepoint.mobile.feature.analytics.AnalyticsTone",
    AnalyticsTone.entries,
    AnalyticsTone.DEFAULT
)

@Serializable(with = AnalyticsToneSerializer::class)
enum class AnalyticsTone {
    DEFAULT,
    PRIMARY,
    SUCCESS,
    WARNING,
    DANGER;

    fun toSemanticTone(): SemanticStatusTone = when (this) {
        DEFAULT -> SemanticStatusTone.DEFAULT
        PRIMARY -> SemanticStatusTone.PRIMARY
        SUCCESS -> SemanticStatusTone.SUCCESS
        WARNING -> SemanticStatusTone.WARNING
        DANGER -> SemanticStatusTone.DANGER
    }
}

@Serializable
data class EvaluateAnalyticsDashboardRequest(
    val dateRange: AnalyticsDateRangePreset = AnalyticsDateRangePreset.ALL
)

@Serializable
data class AnalyticsDashboardSummary(
    val id: String,
    val code: String,
    val name: String,
    val description: String? = null,
    val sortOrder: Int = 0,
    val version: Long = 0
)

@Serializable
data class AnalyticsBreakdownBucket(
    val key: String? = null,
    val label: String = "",
    val count: Long = 0,
    val value: JsonPrimitive? = null,
    val share: JsonPrimitive? = null
) {
    val shareFraction: Float
        get() = share?.contentOrNull?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0f

    val numericValue: Double
        get() = value?.contentOrNull?.toDoubleOrNull() ?: count.toDouble()

    val formattedValue: String
        get() = value?.contentOrNull?.takeIf { it.isNotBlank() } ?: count.toString()

    val displayLabel: String
        get() = label.ifBlank { key.orEmpty() }
}

@Serializable
data class AnalyticsColumnMeta(
    val fieldId: String,
    val label: String,
    val type: String? = null
)

@Serializable
data class AnalyticsWidgetResult(
    val widgetId: String,
    val title: String,
    val kind: AnalyticsWidgetKind,
    val applicationId: String? = null,
    val pageId: String? = null,
    val applicationName: String? = null,
    val pageName: String? = null,
    val aggregation: String? = null,
    val unit: String? = null,
    val tone: AnalyticsTone = AnalyticsTone.DEFAULT,
    val span: Int = 12,
    val accessible: Boolean = false,
    val errorReason: String? = null,
    val recordCount: Long = 0,
    val truncated: Boolean = false,
    val value: JsonPrimitive? = null,
    val buckets: List<AnalyticsBreakdownBucket> = emptyList(),
    val columns: List<AnalyticsColumnMeta> = emptyList(),
    val rows: List<JsonObject> = emptyList(),
    val chartType: AnalyticsChartType? = null,
    val timeGranularity: AnalyticsTimeGranularity? = null,
    val targetValue: JsonPrimitive? = null,
    val subtitle: String? = null
) {
    /** Formatted display metric preserving exact server decimal precision (never float-rounded). */
    val formattedMetricValue: String
        get() {
            if (!accessible) return "—"
            val raw = value?.contentOrNull?.takeIf { it.isNotBlank() } ?: recordCount.toString()
            return if (unit.isNullOrBlank()) raw else "$raw $unit"
        }

    /** Formatted gauge/KPI target preserving exact server decimal precision. */
    val formattedTargetValue: String?
        get() {
            if (!accessible) return null
            val raw = targetValue?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
            return if (unit.isNullOrBlank()) raw else "$raw $unit"
        }

    val numericValue: Double
        get() = value?.contentOrNull?.toDoubleOrNull() ?: recordCount.toDouble()

    val numericTargetValue: Double?
        get() = targetValue?.contentOrNull?.toDoubleOrNull()?.takeIf { it > 0.0 }

    val targetProgressFraction: Float
        get() {
            if (!accessible) return 0f
            val target = numericTargetValue ?: return 0f
            return (numericValue / target).toFloat().coerceIn(0f, 1f)
        }

    val targetPercentInt: Int
        get() {
            if (!accessible) return 0
            val target = numericTargetValue ?: return 0
            return ((numericValue / target) * 100.0).toInt().coerceAtLeast(0)
        }

    val sourceLabel: String?
        get() = listOfNotNull(
            applicationName?.takeIf { it.isNotBlank() },
            pageName?.takeIf { it.isNotBlank() }
        ).joinToString(" / ").takeIf { it.isNotBlank() }

    /** Formats a single alert row cell safely without leaking missing/null keys, applying temporal formatting when typed. */
    fun cellText(row: JsonObject, fieldId: String, columnType: String? = null): String {
        val el: JsonElement = row[fieldId] ?: return "—"
        if (el is JsonNull) return "—"
        val raw = if (el is JsonPrimitive) {
            el.contentOrNull?.takeIf { it.isNotBlank() } ?: return "—"
        } else {
            return el.toString()
        }
        return when (columnType?.uppercase()) {
            "DATE" -> TemporalFormatter.formatCalendarDate(raw)
            "TIME" -> TemporalFormatter.formatCivilTime(raw)
            "DATETIME" -> TemporalFormatter.formatInstant(raw)
            else -> raw
        }
    }
}

@Serializable
data class AnalyticsDashboardEvaluation(
    val dashboardId: String,
    val code: String,
    val name: String,
    val description: String? = null,
    val evaluatedAt: String? = null,
    val widgets: List<AnalyticsWidgetResult> = emptyList()
)

data class AnalyticsUiState(
    val loading: Boolean = false,
    val dashboards: List<AnalyticsDashboardSummary> = emptyList(),
    val activeDashboardId: String? = null,
    val activeDateRange: AnalyticsDateRangePreset = AnalyticsDateRangePreset.ALL,
    val evaluation: AnalyticsDashboardEvaluation? = null,
    val errorMessage: String? = null
)

/**
 * Loads and evaluates cross-application analytics dashboards while enforcing Fail-Closed widget
 * isolation (`accessible == false` never leaks underlying figures or row data).
 */
class AnalyticsStore(
    private val api: SimplePointHttpClient
) {
    private val _state = MutableStateFlow(AnalyticsUiState())
    val state: StateFlow<AnalyticsUiState> = _state.asStateFlow()
    private var evalSeq: Long = 0L

    fun clearForScopeChange() {
        evalSeq += 1
        _state.value = AnalyticsUiState()
    }

    suspend fun loadDashboards(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        val reqSeq = ++evalSeq
        _state.value = _state.value.copy(loading = true, errorMessage = null)
        try {
            val dashboards = api.get(
                discovery = discovery,
                path = "${discovery.endpoints.analytics}/dashboards",
                deserializer = ListSerializer(AnalyticsDashboardSummary.serializer()),
                workspace = workspace
            ).sortedBy { it.sortOrder }

            if (reqSeq != evalSeq) return

            val targetId = _state.value.activeDashboardId
                ?.takeIf { id -> dashboards.any { it.id == id } }
                ?: dashboards.firstOrNull()?.id

            _state.value = _state.value.copy(
                dashboards = dashboards,
                activeDashboardId = targetId
            )

            if (targetId != null) {
                evaluateDashboard(discovery, workspace, targetId, _state.value.activeDateRange)
            } else {
                _state.value = _state.value.copy(loading = false, evaluation = null)
            }
        } catch (ex: Exception) {
            if (reqSeq != evalSeq) return
            _state.value = _state.value.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    suspend fun selectDateRange(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        dateRange: AnalyticsDateRangePreset
    ) {
        _state.value = _state.value.copy(activeDateRange = dateRange)
        val targetId = _state.value.activeDashboardId
        if (targetId != null) {
            evaluateDashboard(discovery, workspace, targetId, dateRange)
        }
    }

    suspend fun evaluateDashboard(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        dashboardId: String
    ) = evaluateDashboard(discovery, workspace, dashboardId, _state.value.activeDateRange)

    suspend fun evaluateDashboard(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        dashboardId: String,
        dateRange: AnalyticsDateRangePreset
    ) {
        val reqSeq = ++evalSeq
        _state.value = _state.value.copy(
            loading = true,
            activeDashboardId = dashboardId,
            activeDateRange = dateRange,
            errorMessage = null
        )
        try {
            val evaluated = api.post(
                discovery = discovery,
                path = "${discovery.endpoints.analytics}/dashboards/$dashboardId/evaluate",
                body = EvaluateAnalyticsDashboardRequest(dateRange = dateRange),
                serializer = EvaluateAnalyticsDashboardRequest.serializer(),
                deserializer = AnalyticsDashboardEvaluation.serializer(),
                workspace = workspace,
                idempotent = true
            )
            val sanitized = evaluated.copy(
                widgets = evaluated.widgets.map { widget ->
                    if (!widget.accessible && !widget.errorReason.isNullOrBlank()) {
                        widget.copy(errorReason = api.formatRawError(widget.errorReason, MobileErrorContext.LOAD))
                    } else {
                        widget
                    }
                }
            )
            if (reqSeq != evalSeq || _state.value.activeDashboardId != dashboardId) return
            _state.value = _state.value.copy(
                loading = false,
                evaluation = sanitized,
                errorMessage = null
            )
        } catch (ex: Exception) {
            if (reqSeq != evalSeq || _state.value.activeDashboardId != dashboardId) return
            _state.value = _state.value.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }
}
