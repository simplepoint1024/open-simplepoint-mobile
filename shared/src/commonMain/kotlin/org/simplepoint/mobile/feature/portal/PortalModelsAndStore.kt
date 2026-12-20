package org.simplepoint.mobile.feature.portal

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.feature.ai.AiAgentItem
import org.simplepoint.mobile.feature.analytics.AnalyticsDashboardEvaluation
import org.simplepoint.mobile.feature.analytics.AnalyticsDateRangePreset
import org.simplepoint.mobile.feature.analytics.EvaluateAnalyticsDashboardRequest
import org.simplepoint.mobile.feature.contacts.ContactMemberView
import org.simplepoint.mobile.feature.contacts.ContactsPagedResult
import org.simplepoint.mobile.feature.content.ContentAnnouncementItem
import org.simplepoint.mobile.feature.content.ContentKind
import org.simplepoint.mobile.feature.content.ContentNewsItem
import org.simplepoint.mobile.feature.content.ContentPolicyItem
import org.simplepoint.mobile.feature.content.PortalBannerFeedItem
import org.simplepoint.mobile.feature.content.UnifiedContentItem
import org.simplepoint.mobile.feature.workflow.WorkflowInboxItem
import org.simplepoint.mobile.feature.workflow.WorkflowMatterRow
import org.simplepoint.mobile.feature.workflow.WorkflowPageResult
import kotlin.math.roundToLong

@Serializable
data class PortalLocalizedText(
    val defaultValue: String = "",
    val defaultLocale: String = "zh-CN",
    val translations: Map<String, String> = emptyMap()
) {
    fun resolve(locale: String, fallback: String = ""): String {
        val normalized = locale.replace('_', '-')
        val exact = translations[normalized]?.takeIf { it.isNotBlank() }
        if (exact != null) return exact
        val lang = normalized.substringBefore('-')
        val prefix = translations.entries.firstOrNull { (k, v) ->
            k.replace('_', '-').startsWith(lang, ignoreCase = true) && v.isNotBlank()
        }?.value
        if (prefix != null) return prefix
        return defaultValue.takeIf { it.isNotBlank() } ?: fallback
    }
}

@Serializable
data class PortalCapabilities(
    val scopeType: String = "TENANT",
    val manageView: Boolean = false,
    val manageCreate: Boolean = false,
    val manageEdit: Boolean = false,
    val managePublish: Boolean = false,
    val manageArchive: Boolean = false,
    val manageDelete: Boolean = false,
    val manageDuplicate: Boolean = false,
    val managePreview: Boolean = false,
    val manageRevisions: Boolean = false,
    val manageNavigation: Boolean = false,
    val runtimeView: Boolean = true,
    val runtimeSwitch: Boolean = true,
    val runtimeCustomize: Boolean = true,
    val runtimeReset: Boolean = true
)

@Serializable
data class PortalSwitchOption(
    val id: String,
    val scopeType: String = "TENANT",
    val code: String,
    val name: String,
    val nameLocalization: PortalLocalizedText? = null,
    val description: String? = null,
    val descriptionLocalization: PortalLocalizedText? = null,
    val icon: String? = null,
    val priority: Int = 0,
    val systemDefault: Boolean = false,
    val allowUserCustomization: Boolean = true,
    val showInHomeSwitcher: Boolean = true,
    val resourceCode: String? = null
) {
    fun localizedName(locale: String): String =
        nameLocalization?.resolve(locale, name) ?: name

    fun localizedDescription(locale: String): String? =
        (descriptionLocalization?.resolve(locale, description.orEmpty()) ?: description)
            ?.takeIf { it.isNotBlank() }
}

@Serializable
data class PortalLayoutConfig(
    val columns: Int = 24,
    val rowHeight: Int = 72,
    val gap: Int = 16
)

@Serializable
data class PortalWidgetLayout(
    val span: Int = 12,
    val minHeight: Int? = null,
    val order: Int = 0
)

@Serializable
data class PortalWidgetMobile(
    val visible: Boolean = true,
    val order: Int = 0,
    val mode: String = "FULL"
)

@Serializable
data class PortalWidgetVisibility(
    val roleAuthorities: List<String> = emptyList(),
    val departmentIds: List<String> = emptyList(),
    val includeSubDepartments: Boolean = true,
    val effectiveFrom: String? = null,
    val effectiveTo: String? = null
)

@Serializable
data class PortalWidgetInstance(
    val instanceId: String,
    val widgetType: String,
    val widgetVersion: String = "1",
    val title: String = "",
    val titleLocalization: PortalLocalizedText? = null,
    val subtitle: String? = null,
    val subtitleLocalization: PortalLocalizedText? = null,
    val layout: PortalWidgetLayout = PortalWidgetLayout(),
    val mobile: PortalWidgetMobile = PortalWidgetMobile(),
    val locked: Boolean = false,
    val config: JsonObject = JsonObject(emptyMap()),
    val visibility: PortalWidgetVisibility? = null,
    val refreshIntervalSeconds: Int? = null
) {
    fun localizedTitle(locale: String): String =
        titleLocalization?.resolve(locale, title) ?: title

    fun localizedSubtitle(locale: String): String? =
        (subtitleLocalization?.resolve(locale, subtitle.orEmpty()) ?: subtitle)
            ?.takeIf { it.isNotBlank() }

    fun configString(key: String): String? =
        (config[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    fun configBoolean(key: String, default: Boolean): Boolean =
        (config[key] as? JsonPrimitive)?.booleanOrNull ?: default

    fun configInt(key: String, default: Int): Int =
        (config[key] as? JsonPrimitive)?.intOrNull ?: default

    fun configDouble(key: String): Double? =
        (config[key] as? JsonPrimitive)?.doubleOrNull

    fun configStringList(key: String): List<String> {
        val arr = config[key] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() } }
    }

    fun quickLinks(): List<PortalQuickLink> {
        val arr = config["items"] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val url = (obj["url"] as? JsonPrimitive)?.contentOrNull?.trim() ?: return@mapNotNull null
            if (!isSafePortalUrl(url)) return@mapNotNull null
            val title = (obj["title"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty().ifBlank { url }
            val subtitle = (obj["subtitle"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            PortalQuickLink(title = title, subtitle = subtitle, url = url)
        }
    }

    fun quickCreateItems(): List<PortalQuickCreateItem> {
        val arr = config["items"] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val appId = (obj["applicationId"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@mapNotNull null
            val pageId = (obj["pageId"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@mapNotNull null
            val label = (obj["label"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                ?: pageId
            val icon = (obj["icon"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            val tone = (obj["tone"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            PortalQuickCreateItem(applicationId = appId, pageId = pageId, label = label, icon = icon, tone = tone)
        }
    }

    fun bannerSlides(locale: String): List<PortalBannerSlide> {
        val arr = config["slides"] as? JsonArray ?: return emptyList()
        return arr.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val slideId = (obj["slideId"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty().ifBlank { "slide_$idx" }
            val rawTitle = (obj["title"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val title = resolveInlineLocalized(obj["titleLocalization"], locale, rawTitle)
            if (title.isBlank()) return@mapIndexedNotNull null
            val rawSubtitle = (obj["subtitle"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val subtitle = resolveInlineLocalized(obj["subtitleLocalization"], locale, rawSubtitle)
                .takeIf { it.isNotBlank() }
            val badge = (obj["badge"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            val rawImg = (obj["imageUrl"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            val imageUrl = rawImg?.takeIf { isSafePortalUrl(it) }
            val rawLink = (obj["linkUrl"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            val linkUrl = rawLink?.takeIf { isSafePortalUrl(it) }
            val tone = (obj["tone"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            PortalBannerSlide(
                slideId = slideId,
                title = title,
                subtitle = subtitle,
                badge = badge,
                imageUrl = imageUrl,
                linkUrl = linkUrl,
                tone = tone
            )
        }
    }

    fun featuredDocs(locale: String): List<PortalFeaturedDoc> {
        val arr = config["items"] as? JsonArray ?: return emptyList()
        return arr.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val docId = (obj["docId"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty().ifBlank { "doc_$idx" }
            val rawTitle = (obj["title"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val title = resolveInlineLocalized(obj["titleLocalization"], locale, rawTitle)
            if (title.isBlank()) return@mapIndexedNotNull null
            val category = (obj["category"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            val summary = (obj["summary"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            val objectId = (obj["objectId"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            val rawUrl = (obj["url"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            val safeUrl = rawUrl?.takeIf { isSafePortalUrl(it) }
                ?: objectId?.let { "/common/storage/objects/$it/download" }
            PortalFeaturedDoc(
                docId = docId,
                title = title,
                category = category,
                summary = summary,
                objectId = objectId,
                url = safeUrl
            )
        }
    }

    fun tabItems(locale: String): List<PortalTabItemConfig> {
        val arr = config["tabs"] as? JsonArray ?: return emptyList()
        return arr.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val tabId = (obj["tabId"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty().ifBlank { "tab_$idx" }
            val widgetType = (obj["widgetType"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@mapIndexedNotNull null
            if (widgetType == "layout.tabs") return@mapIndexedNotNull null
            val rawTitle = (obj["title"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty().ifBlank { tabId }
            val title = resolveInlineLocalized(obj["titleLocalization"], locale, rawTitle)
            val icon = (obj["icon"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            val childConfig = (obj["config"] as? JsonObject) ?: JsonObject(emptyMap())
            PortalTabItemConfig(
                tabId = tabId,
                title = title,
                icon = icon,
                widgetType = widgetType,
                config = childConfig
            )
        }
    }

    fun presetPrompts(): List<String> {
        val quick = configStringList("quickPrompts")
        return if (quick.isNotEmpty()) quick else configStringList("presetPrompts")
    }
}

private fun resolveInlineLocalized(elem: JsonElement?, locale: String, fallback: String): String {
    val obj = elem as? JsonObject ?: return fallback
    val defaultVal = (obj["defaultValue"] as? JsonPrimitive)?.contentOrNull.orEmpty()
    val transObj = obj["translations"] as? JsonObject
    val map = buildMap {
        transObj?.forEach { (k, v) ->
            (v as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let { put(k, it) }
        }
    }
    return PortalLocalizedText(defaultValue = defaultVal, translations = map).resolve(locale, fallback)
}

data class PortalQuickLink(
    val title: String,
    val subtitle: String?,
    val url: String
)

data class PortalQuickCreateItem(
    val applicationId: String,
    val pageId: String,
    val label: String,
    val icon: String? = null,
    val tone: String? = null
)

data class PortalBannerSlide(
    val slideId: String,
    val title: String,
    val subtitle: String? = null,
    val badge: String? = null,
    val imageUrl: String? = null,
    val linkUrl: String? = null,
    val tone: String? = null
)

data class PortalFeaturedDoc(
    val docId: String,
    val title: String,
    val category: String? = null,
    val summary: String? = null,
    val objectId: String? = null,
    val url: String? = null
)

data class PortalTabItemConfig(
    val tabId: String,
    val title: String,
    val icon: String? = null,
    val widgetType: String,
    val config: JsonObject = JsonObject(emptyMap())
) {
    fun toVirtualWidget(parent: PortalWidgetInstance): PortalWidgetInstance =
        PortalWidgetInstance(
            instanceId = "${parent.instanceId}::$tabId",
            widgetType = widgetType,
            title = title,
            layout = parent.layout,
            mobile = parent.mobile,
            locked = parent.locked,
            config = config
        )
}

@Serializable
data class PortalDocument(
    val contractVersion: String = "portal.v1",
    val layout: PortalLayoutConfig = PortalLayoutConfig(),
    val widgets: List<PortalWidgetInstance> = emptyList()
)

@Serializable
data class PortalPersonalOverlay(
    val portalId: String,
    val hiddenInstanceIds: List<String> = emptyList(),
    val widgetOrder: List<String> = emptyList(),
    val widgetSpans: Map<String, Int> = emptyMap(),
    val mobileHiddenInstanceIds: List<String> = emptyList(),
    val mobileWidgetOrder: List<String> = emptyList(),
    val version: Long? = null,
    val updatedAt: String? = null
)

@Serializable
data class ActivePortalBundle(
    val scopeType: String = "TENANT",
    val activePortal: PortalSwitchOption,
    val availablePortals: List<PortalSwitchOption> = emptyList(),
    val baseDocument: PortalDocument = PortalDocument(),
    val effectiveDocument: PortalDocument = PortalDocument(),
    val personalOverlay: PortalPersonalOverlay? = null,
    val canCustomize: Boolean = true,
    val canManage: Boolean = false,
    val capabilities: PortalCapabilities? = null,
    val fallback: Boolean = false
) {
    val effectiveCanSwitch: Boolean
        get() = (capabilities?.runtimeSwitch ?: true) && availablePortals.size > 1

    val effectiveCanCustomize: Boolean
        get() = canCustomize && (capabilities?.runtimeCustomize ?: true)

    val effectiveCanReset: Boolean
        get() = effectiveCanCustomize && (capabilities?.runtimeReset ?: true)
}

@Serializable
data class SavePortalPreferenceRequest(
    val preferredPortalId: String? = null
)

@Serializable
data class SavePortalPersonalOverlayRequest(
    val hiddenInstanceIds: List<String>? = null,
    val widgetOrder: List<String>? = null,
    val widgetSpans: Map<String, Int>? = null,
    val mobileHiddenInstanceIds: List<String>? = null,
    val mobileWidgetOrder: List<String>? = null
)

@Serializable
internal data class PortalFormRecordQueryPayload(
    val page: Int = 0,
    val size: Int = 5,
    val fieldIds: List<String> = emptyList(),
    val sorts: List<String> = emptyList()
)

@Serializable
internal data class PortalFormRecordViewDto(
    val recordId: String = "",
    val values: JsonObject = JsonObject(emptyMap()),
    val createdAt: String? = null
)

@Serializable
internal data class PortalFormRecordPageDto(
    val page: Int = 0,
    val size: Int = 5,
    val total: Long = 0L,
    val records: List<PortalFormRecordViewDto> = emptyList()
)

data class PortalFormListRow(
    val recordId: String,
    val primaryText: String,
    val secondaryText: String?
)

data class PortalFormListSnapshot(
    val applicationId: String,
    val pageId: String,
    val total: Long,
    val rows: List<PortalFormListRow>,
    val errorMessage: String? = null
)

data class PortalMetricSnapshot(
    val applicationId: String,
    val pageId: String,
    val formattedValue: String,
    val rawValue: Double,
    val target: Double? = null,
    val progressRatio: Float? = null,
    val sampleCount: Long = 0L,
    val errorMessage: String? = null
)

data class PortalApprovalRow(
    val id: String,
    val taskId: String?,
    val processInstanceId: String,
    val title: String,
    val subtitle: String?,
    val status: String?,
    val claimable: Boolean = false
)

data class PortalApprovalSnapshot(
    val pendingCount: Long,
    val pendingRows: List<PortalApprovalRow>,
    val startedRows: List<PortalApprovalRow>,
    val errorMessage: String? = null
)

data class PortalTeamMemberRow(
    val userId: String,
    val name: String,
    val jobTitle: String?,
    val orgName: String?,
    val departmentLeader: Boolean = false
)

data class PortalTeamDirectorySnapshot(
    val total: Long,
    val members: List<PortalTeamMemberRow>,
    val errorMessage: String? = null
)

data class PortalContentFeedSnapshot(
    val kind: ContentKind,
    val items: List<UnifiedContentItem> = emptyList(),
    val errorMessage: String? = null
)

@Serializable
data class PortalInfraBrokerOverview(
    val providerCode: String = "",
    val providerType: String = "",
    val status: String = "UNKNOWN",
    val clusterName: String = "",
    val version: String = "",
    val nodeCount: Int = 0,
    val queueCount: Int = 0,
    val exchangeCount: Int = 0,
    val connectionCount: Int = 0,
    val channelCount: Int = 0,
    val consumerCount: Int = 0,
    val messagesReady: Long = 0L,
    val messagesUnacknowledged: Long = 0L,
    val publishRatePerSec: Double = 0.0,
    val deliverRatePerSec: Double = 0.0,
    val message: String? = null
)

@Serializable
data class PortalInfraEventLedger(
    val tablesAvailable: Boolean = false,
    val outboxPending: Long = 0L,
    val outboxProcessing: Long = 0L,
    val outboxDead: Long = 0L,
    val inboxPending: Long = 0L,
    val inboxProcessing: Long = 0L,
    val inboxDead: Long = 0L,
    val quarantineCount: Long = 0L
)

@Serializable
data class PortalInfraServiceItem(
    val serviceId: String = "",
    val healthStatus: String = "UNKNOWN",
    val healthyInstances: Int = 0,
    val totalInstances: Int = 0,
    val rpcCapabilityCount: Int = 0,
    val providerType: String = ""
)

@Serializable
data class PortalInfraConfigRevisionItem(
    val id: String = "",
    val providerCode: String = "",
    val namespace: String = "",
    val groupName: String = "",
    val dataId: String = "",
    val versionNo: Long = 0L,
    val action: String = "",
    val changeSummary: String? = null,
    val operatorName: String? = null,
    val createdAt: String? = null
)

@Serializable
data class PortalInfraSnapshot(
    val totalServices: Int = 0,
    val healthyServices: Int = 0,
    val totalInstances: Int = 0,
    val healthyInstances: Int = 0,
    val rpcRouteCount: Int = 0,
    val httpRouteCount: Int = 0,
    val gatewayRouteCount: Int = 0,
    val rpcTotalCalls: Long = 0L,
    val rpcFailedCalls: Long = 0L,
    val brokerOverview: PortalInfraBrokerOverview? = null,
    val eventLedger: PortalInfraEventLedger? = null,
    val recentConfigChangeCount: Long = 0L,
    val recentConfigChanges: List<PortalInfraConfigRevisionItem> = emptyList(),
    val services: List<PortalInfraServiceItem> = emptyList(),
    val collectedAt: String? = null
)

data class PortalUiState(
    val loading: Boolean = false,
    val switching: Boolean = false,
    val savingOverlay: Boolean = false,
    val bundle: ActivePortalBundle? = null,
    val embeddedAnalytics: Map<String, AnalyticsDashboardEvaluation> = emptyMap(),
    val embeddedAnalyticsErrors: Map<String, String> = emptyMap(),
    val embeddedFormLists: Map<String, PortalFormListSnapshot> = emptyMap(),
    val embeddedMetrics: Map<String, PortalMetricSnapshot> = emptyMap(),
    val embeddedApprovals: Map<String, PortalApprovalSnapshot> = emptyMap(),
    val embeddedTeamDirectories: Map<String, PortalTeamDirectorySnapshot> = emptyMap(),
    val embeddedContentFeeds: Map<String, PortalContentFeedSnapshot> = emptyMap(),
    val embeddedBanners: Map<String, List<PortalBannerFeedItem>> = emptyMap(),
    val embeddedAiAgents: List<AiAgentItem> = emptyList(),
    val infraSnapshot: PortalInfraSnapshot? = null,
    val infraError: String? = null,
    val errorMessage: String? = null
) {
    /** Returns effective widgets visible on mobile ordered by `mobile.order`. */
    fun orderedMobileWidgets(): List<PortalWidgetInstance> {
        val widgets = bundle?.effectiveDocument?.widgets ?: return emptyList()
        return widgets
            .filter { it.mobile.visible }
            .sortedWith(compareBy<PortalWidgetInstance> { it.mobile.order }.thenBy { it.layout.order })
    }

    /** Returns all base widgets eligible for mobile customization sheet (including hidden ones). */
    fun customizableMobileWidgets(): List<PortalWidgetInstance> {
        val baseWidgets = bundle?.baseDocument?.widgets ?: return emptyList()
        val overlayOrder = bundle?.personalOverlay?.mobileWidgetOrder.orEmpty()
        val orderIdx = overlayOrder.withIndex().associate { it.value to it.index }
        return baseWidgets.sortedWith(
            compareBy<PortalWidgetInstance> { orderIdx[it.instanceId] ?: (overlayOrder.size + it.mobile.order) }
                .thenBy { it.layout.order }
        )
    }

    fun isMobileWidgetHidden(instanceId: String): Boolean {
        val hidden = bundle?.personalOverlay?.mobileHiddenInstanceIds.orEmpty()
        return hidden.contains(instanceId)
    }

    fun hasMobileOverrides(): Boolean {
        val overlay = bundle?.personalOverlay ?: return false
        return overlay.mobileHiddenInstanceIds.isNotEmpty() || overlay.mobileWidgetOrder.isNotEmpty()
    }
}

fun isSafePortalUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isEmpty() || trimmed.length > 500) return false
    if (trimmed.startsWith("/") && !trimmed.startsWith("//")) return true
    val lower = trimmed.lowercase()
    return lower.startsWith("https://") || lower.startsWith("http://")
}

/**
 * KMP runtime store governing mobile Enterprise Portal resolution, priority-ordered portal
 * switching, employee non-locked mobile overlay customization, and embedded Analytics / Low-Code
 * Form micro-list hydration.
 */
class PortalStore(
    private val api: SimplePointHttpClient
) {
    private val _state = MutableStateFlow(PortalUiState())
    val state: StateFlow<PortalUiState> = _state.asStateFlow()
    private var seq: Long = 0L

    fun clearForScopeChange() {
        seq += 1
        _state.value = PortalUiState()
    }

    suspend fun loadActivePortal(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        requestedPortalId: String? = null
    ): Boolean {
        val reqSeq = ++seq
        _state.value = _state.value.copy(loading = true, errorMessage = null)
        return try {
            val query = buildMap {
                put("client", "MOBILE")
                requestedPortalId?.takeIf { it.isNotBlank() }?.let { put("portalId", it) }
            }
            val bundle = api.get(
                discovery = discovery,
                path = "${discovery.endpoints.portal}/runtime/active",
                deserializer = ActivePortalBundle.serializer(),
                workspace = workspace,
                queryParams = query
            )
            if (reqSeq != seq) return false
            _state.value = _state.value.copy(
                loading = false,
                switching = false,
                bundle = bundle,
                errorMessage = null
            )
            hydrateEmbeddedWidgets(discovery, workspace, bundle, reqSeq)
            true
        } catch (ex: Exception) {
            if (reqSeq != seq) return false
            _state.value = _state.value.copy(
                loading = false,
                switching = false,
                errorMessage = api.formatError(ex, MobileErrorContext.LOAD)
            )
            false
        }
    }

    /** Loads a specific published portal directly via `/runtime/view/{portalId}` (supports standalone menu entries). */
    suspend fun loadPortalView(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        portalId: String
    ): Result<ActivePortalBundle> {
        val reqSeq = ++seq
        _state.value = _state.value.copy(switching = true, errorMessage = null)
        return try {
            val bundle = api.get(
                discovery = discovery,
                path = "${discovery.endpoints.portal}/runtime/view/$portalId",
                deserializer = ActivePortalBundle.serializer(),
                workspace = workspace,
                queryParams = mapOf("client" to "MOBILE")
            )
            if (reqSeq != seq) return Result.success(bundle)
            _state.value = _state.value.copy(
                loading = false,
                switching = false,
                bundle = bundle,
                embeddedAnalytics = emptyMap(),
                embeddedAnalyticsErrors = emptyMap(),
                embeddedFormLists = emptyMap(),
                embeddedMetrics = emptyMap(),
                embeddedApprovals = emptyMap(),
                embeddedTeamDirectories = emptyMap(),
                embeddedContentFeeds = emptyMap(),
                embeddedBanners = emptyMap(),
                embeddedAiAgents = emptyList(),
                infraSnapshot = null,
                infraError = null,
                errorMessage = null
            )
            hydrateEmbeddedWidgets(discovery, workspace, bundle, reqSeq)
            Result.success(bundle)
        } catch (ex: Exception) {
            if (reqSeq == seq) {
                _state.value = _state.value.copy(switching = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
            }
            Result.failure(ex)
        }
    }

    suspend fun switchPortal(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        portalId: String
    ): Result<ActivePortalBundle> {
        val reqSeq = ++seq
        _state.value = _state.value.copy(switching = true, errorMessage = null)
        return try {
            val updated = api.put(
                discovery = discovery,
                path = "${discovery.endpoints.portal}/runtime/preference",
                body = SavePortalPreferenceRequest(preferredPortalId = portalId),
                serializer = SavePortalPreferenceRequest.serializer(),
                deserializer = ActivePortalBundle.serializer(),
                workspace = workspace,
                queryParams = mapOf("client" to "MOBILE")
            )
            if (reqSeq != seq) return Result.success(updated)
            _state.value = _state.value.copy(
                switching = false,
                bundle = updated,
                embeddedAnalytics = emptyMap(),
                embeddedAnalyticsErrors = emptyMap(),
                embeddedFormLists = emptyMap(),
                embeddedMetrics = emptyMap(),
                embeddedApprovals = emptyMap(),
                embeddedTeamDirectories = emptyMap(),
                embeddedContentFeeds = emptyMap(),
                embeddedBanners = emptyMap(),
                embeddedAiAgents = emptyList(),
                infraSnapshot = null,
                infraError = null,
                errorMessage = null
            )
            hydrateEmbeddedWidgets(discovery, workspace, updated, reqSeq)
            Result.success(updated)
        } catch (ex: Exception) {
            if (reqSeq == seq) {
                _state.value = _state.value.copy(switching = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
            }
            Result.failure(ex)
        }
    }

    suspend fun saveMobileOverlay(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        portalId: String,
        mobileHiddenIds: List<String>,
        mobileOrder: List<String>
    ): Result<Unit> {
        val lockedIds = _state.value.bundle?.baseDocument?.widgets
            ?.filter { it.locked }
            ?.map { it.instanceId }
            ?.toSet()
            .orEmpty()
        val sanitizedHidden = mobileHiddenIds.filterNot { it in lockedIds }.distinct()
        _state.value = _state.value.copy(savingOverlay = true, errorMessage = null)
        return try {
            api.put(
                discovery = discovery,
                path = "${discovery.endpoints.portal}/runtime/overlays/$portalId",
                body = SavePortalPersonalOverlayRequest(
                    mobileHiddenInstanceIds = sanitizedHidden,
                    mobileWidgetOrder = mobileOrder.distinct()
                ),
                serializer = SavePortalPersonalOverlayRequest.serializer(),
                deserializer = PortalPersonalOverlay.serializer(),
                workspace = workspace
            )
            _state.value = _state.value.copy(savingOverlay = false)
            loadActivePortal(discovery, workspace, portalId)
            Result.success(Unit)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(savingOverlay = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            Result.failure(ex)
        }
    }

    suspend fun resetOverlay(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        portalId: String
    ): Result<Unit> {
        _state.value = _state.value.copy(savingOverlay = true, errorMessage = null)
        return try {
            api.delete(
                discovery = discovery,
                path = "${discovery.endpoints.portal}/runtime/overlays/$portalId",
                workspace = workspace
            )
            _state.value = _state.value.copy(savingOverlay = false)
            loadActivePortal(discovery, workspace, portalId)
            Result.success(Unit)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(savingOverlay = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            Result.failure(ex)
        }
    }

    private suspend fun hydrateEmbeddedWidgets(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        bundle: ActivePortalBundle,
        reqSeq: Long
    ) {
        val topVisible = bundle.effectiveDocument.widgets.filter { it.mobile.visible }
        val expanded = buildList {
            for (w in topVisible) {
                add(w)
                if (w.widgetType == "layout.tabs") {
                    w.tabItems("zh-CN").forEach { tab -> add(tab.toVirtualWidget(w)) }
                }
            }
        }
        val analyticsMap = LinkedHashMap<String, AnalyticsDashboardEvaluation>()
        val analyticsErrors = LinkedHashMap<String, String>()
        val formListsMap = LinkedHashMap<String, PortalFormListSnapshot>()
        val metricsMap = LinkedHashMap<String, PortalMetricSnapshot>()
        val approvalsMap = LinkedHashMap<String, PortalApprovalSnapshot>()
        val teamDirsMap = LinkedHashMap<String, PortalTeamDirectorySnapshot>()
        val contentFeedsMap = LinkedHashMap<String, PortalContentFeedSnapshot>()
        val bannersMap = LinkedHashMap<String, List<PortalBannerFeedItem>>()
        var aiAgents: List<AiAgentItem> = emptyList()
        var aiAgentsLoaded = false
        var infraSnap: PortalInfraSnapshot? = null
        var infraErr: String? = null
        var infraLoaded = false

        val contentRoot = discovery.endpoints.content.trimEnd('/').ifBlank { "/common/content" }
        val aiRoot = discovery.endpoints.aiAssistant.trimEnd('/').ifBlank { "/ai/assistant" }
        val infraRoot = discovery.endpoints.infra.trimEnd('/').ifBlank { "/auditing/infra" }

        val evaluatedCache = HashMap<String, Result<AnalyticsDashboardEvaluation>>()
        for (widget in expanded) {
            when (widget.widgetType) {
                "analytics.dashboard", "analytics.widget-slice" -> {
                    val dashboardId = widget.configString("dashboardId") ?: continue
                    val dateRange = parseDateRange(widget.configString("defaultDateRange"))
                    val cacheKey = "$dashboardId|${dateRange.name}"
                    val result = evaluatedCache.getOrPut(cacheKey) {
                        runCatching {
                            api.post(
                                discovery = discovery,
                                path = "${discovery.endpoints.analytics}/dashboards/$dashboardId/evaluate",
                                body = EvaluateAnalyticsDashboardRequest(dateRange = dateRange),
                                serializer = EvaluateAnalyticsDashboardRequest.serializer(),
                                deserializer = AnalyticsDashboardEvaluation.serializer(),
                                workspace = workspace,
                                idempotent = true
                            )
                        }
                    }
                    result.onSuccess { analyticsMap[widget.instanceId] = it }
                        .onFailure { err -> analyticsErrors[widget.instanceId] = api.formatError(err, MobileErrorContext.LOAD) }
                }
                "app.form-list" -> {
                    val appId = widget.configString("applicationId") ?: continue
                    val pageId = widget.configString("pageId") ?: continue
                    val limit = widget.configInt("limit", 5).coerceIn(1, 10)
                    val displayFields = widget.configStringList("displayFieldIds")
                    val sortField = widget.configString("sortField")
                    val sortDir = widget.configString("sortDirection")?.lowercase().takeIf { it == "asc" || it == "desc" } ?: "desc"
                    val sorts = if (sortField != null) listOf("$sortField,$sortDir") else emptyList()
                    val snapshot = runCatching {
                        val page = api.post(
                            discovery = discovery,
                            path = "/app/runtime/applications/$appId/pages/$pageId/records/query",
                            body = PortalFormRecordQueryPayload(
                                page = 0,
                                size = limit,
                                fieldIds = displayFields,
                                sorts = sorts
                            ),
                            serializer = PortalFormRecordQueryPayload.serializer(),
                            deserializer = PortalFormRecordPageDto.serializer(),
                            workspace = workspace,
                            idempotent = true
                        )
                        PortalFormListSnapshot(
                            applicationId = appId,
                            pageId = pageId,
                            total = page.total,
                            rows = page.records.map { rec -> summarizeRecord(rec, displayFields) }
                        )
                    }.getOrElse { err ->
                        PortalFormListSnapshot(
                            applicationId = appId,
                            pageId = pageId,
                            total = 0L,
                            rows = emptyList(),
                            errorMessage = api.formatError(err, MobileErrorContext.LOAD)
                        )
                    }
                    formListsMap[widget.instanceId] = snapshot
                }
                "app.metric-card" -> {
                    val appId = widget.configString("applicationId") ?: continue
                    val pageId = widget.configString("pageId") ?: continue
                    val aggregation = widget.configString("aggregation")?.uppercase() ?: "COUNT"
                    val metricFieldId = widget.configString("valueFieldId") ?: widget.configString("metricFieldId")
                    val prefix = widget.configString("prefix").orEmpty()
                    val suffix = widget.configString("suffix").orEmpty()
                    val unit = widget.configString("unit").orEmpty()
                    val target = (widget.configDouble("targetValue") ?: widget.configDouble("target"))?.takeIf { it > 0.0 }
                    val snapshot = runCatching {
                        val querySize = if (aggregation == "COUNT") 1 else 200
                        val fields = if (metricFieldId != null && aggregation != "COUNT") listOf(metricFieldId) else emptyList()
                        val page = api.post(
                            discovery = discovery,
                            path = "/app/runtime/applications/$appId/pages/$pageId/records/query",
                            body = PortalFormRecordQueryPayload(page = 0, size = querySize, fieldIds = fields),
                            serializer = PortalFormRecordQueryPayload.serializer(),
                            deserializer = PortalFormRecordPageDto.serializer(),
                            workspace = workspace,
                            idempotent = true
                        )
                        val rawVal = computePortalMetricValue(
                            aggregation = aggregation,
                            total = page.total,
                            records = page.records,
                            metricFieldId = metricFieldId
                        )
                        val formatted = formatPortalMetricValue(rawVal, prefix, suffix, unit)
                        val progress = target?.let { (rawVal / it).toFloat().coerceIn(0f, 1f) }
                        PortalMetricSnapshot(
                            applicationId = appId,
                            pageId = pageId,
                            formattedValue = formatted,
                            rawValue = rawVal,
                            target = target,
                            progressRatio = progress,
                            sampleCount = page.total
                        )
                    }.getOrElse { err ->
                        PortalMetricSnapshot(
                            applicationId = appId,
                            pageId = pageId,
                            formattedValue = "—",
                            rawValue = 0.0,
                            errorMessage = api.formatError(err, MobileErrorContext.LOAD)
                        )
                    }
                    metricsMap[widget.instanceId] = snapshot
                }
                "workflow.approval-center" -> {
                    if (!discovery.capabilities.workflow) continue
                    val limit = widget.configInt("limit", 5).coerceIn(1, 10)
                    val snapshot = runCatching {
                        val pendingPage = api.get(
                            discovery = discovery,
                            path = discovery.endpoints.workflowPending,
                            deserializer = WorkflowPageResult.serializer(WorkflowInboxItem.serializer()),
                            workspace = workspace,
                            queryParams = mapOf("page" to "0", "size" to limit.toString())
                        )
                        val startedPage = runCatching {
                            api.get(
                                discovery = discovery,
                                path = "/workflow/matters/started",
                                deserializer = WorkflowPageResult.serializer(WorkflowMatterRow.serializer()),
                                workspace = workspace,
                                queryParams = mapOf("page" to "0", "size" to limit.toString())
                            )
                        }.getOrNull()
                        PortalApprovalSnapshot(
                            pendingCount = pendingPage.totalElements,
                            pendingRows = pendingPage.content.map { item ->
                                PortalApprovalRow(
                                    id = item.id,
                                    taskId = item.taskId,
                                    processInstanceId = item.processInstanceId,
                                    title = item.title?.takeIf { it.isNotBlank() } ?: item.taskName ?: item.definitionName ?: item.id,
                                    subtitle = listOfNotNull(item.definitionName, item.taskName, item.starterName).joinToString(" · ").takeIf { it.isNotBlank() },
                                    status = item.instanceStatus,
                                    claimable = item.claimable
                                )
                            },
                            startedRows = startedPage?.content.orEmpty().map { m ->
                                PortalApprovalRow(
                                    id = m.id,
                                    taskId = null,
                                    processInstanceId = m.id,
                                    title = m.title?.takeIf { it.isNotBlank() } ?: m.definitionName ?: m.id,
                                    subtitle = m.definitionName,
                                    status = m.status
                                )
                            }
                        )
                    }.getOrElse { err ->
                        PortalApprovalSnapshot(
                            pendingCount = 0L,
                            pendingRows = emptyList(),
                            startedRows = emptyList(),
                            errorMessage = api.formatError(err, MobileErrorContext.LOAD)
                        )
                    }
                    approvalsMap[widget.instanceId] = snapshot
                }
                "contacts.team-directory" -> {
                    if (!discovery.capabilities.contacts) continue
                    val limit = widget.configInt("limit", 6).coerceIn(1, 12)
                    val orgId = widget.configString("departmentId")
                    val includeSub = widget.configBoolean("includeSubDepartments", true)
                    val contactsRoot = discovery.endpoints.contacts.ifBlank { "/common/contacts" }.trimEnd('/')
                    val snapshot = runCatching {
                        val query = buildMap {
                            put("page", "0")
                            put("size", limit.toString())
                            put("includeSubOrgs", includeSub.toString())
                            orgId?.let { put("orgId", it) }
                        }
                        val page = api.get(
                            discovery = discovery,
                            path = "$contactsRoot/members",
                            deserializer = ContactsPagedResult.serializer(ContactMemberView.serializer()),
                            workspace = workspace,
                            queryParams = query
                        )
                        PortalTeamDirectorySnapshot(
                            total = page.totalElements,
                            members = page.content.map { m ->
                                PortalTeamMemberRow(
                                    userId = m.userId,
                                    name = m.name,
                                    jobTitle = m.jobTitle,
                                    orgName = m.orgName,
                                    departmentLeader = m.departmentLeader
                                )
                            }
                        )
                    }.getOrElse { err ->
                        PortalTeamDirectorySnapshot(
                            total = 0L,
                            members = emptyList(),
                            errorMessage = api.formatError(err, MobileErrorContext.LOAD)
                        )
                    }
                    teamDirsMap[widget.instanceId] = snapshot
                }
                "content.announcements" -> {
                    val limit = widget.configInt("limit", 6).coerceIn(1, 15)
                    val category = widget.configString("category")?.takeIf { !it.equals("ALL", ignoreCase = true) }
                    val unackedOnly = widget.configBoolean("unackedOnly", false)
                    val query = buildMap {
                        put("limit", limit.toString())
                        category?.let { put("category", it) }
                        if (unackedOnly) put("unackedOnly", "true")
                    }
                    val snap = runCatching {
                        val rows = api.get(
                            discovery = discovery,
                            path = "$contentRoot/portal-feed/announcements",
                            deserializer = ListSerializer(ContentAnnouncementItem.serializer()),
                            workspace = workspace,
                            queryParams = query
                        )
                        PortalContentFeedSnapshot(
                            kind = ContentKind.ANNOUNCEMENT,
                            items = rows.map { UnifiedContentItem.fromAnnouncement(it) }
                        )
                    }.getOrElse { err ->
                        PortalContentFeedSnapshot(
                            kind = ContentKind.ANNOUNCEMENT,
                            items = emptyList(),
                            errorMessage = api.formatError(err, MobileErrorContext.LOAD)
                        )
                    }
                    contentFeedsMap[widget.instanceId] = snap
                }
                "content.policies" -> {
                    val limit = widget.configInt("limit", 6).coerceIn(1, 15)
                    val category = widget.configString("category")?.takeIf { !it.equals("ALL", ignoreCase = true) }
                    val unackedOnly = widget.configBoolean("unackedOnly", false)
                    val query = buildMap {
                        put("limit", limit.toString())
                        category?.let { put("category", it) }
                        if (unackedOnly) put("unackedOnly", "true")
                    }
                    val snap = runCatching {
                        val rows = api.get(
                            discovery = discovery,
                            path = "$contentRoot/portal-feed/policies",
                            deserializer = ListSerializer(ContentPolicyItem.serializer()),
                            workspace = workspace,
                            queryParams = query
                        )
                        PortalContentFeedSnapshot(
                            kind = ContentKind.POLICY,
                            items = rows.map { UnifiedContentItem.fromPolicy(it) }
                        )
                    }.getOrElse { err ->
                        PortalContentFeedSnapshot(
                            kind = ContentKind.POLICY,
                            items = emptyList(),
                            errorMessage = api.formatError(err, MobileErrorContext.LOAD)
                        )
                    }
                    contentFeedsMap[widget.instanceId] = snap
                }
                "content.news-feed" -> {
                    val limit = widget.configInt("limit", 5).coerceIn(1, 12)
                    val channel = widget.configString("channel")?.takeIf { !it.equals("ALL", ignoreCase = true) }
                    val headlineOnly = widget.configBoolean("headlineOnly", false)
                    val query = buildMap {
                        put("limit", limit.toString())
                        channel?.let { put("channel", it) }
                        if (headlineOnly) put("headlineOnly", "true")
                    }
                    val snap = runCatching {
                        val rows = api.get(
                            discovery = discovery,
                            path = "$contentRoot/portal-feed/news",
                            deserializer = ListSerializer(ContentNewsItem.serializer()),
                            workspace = workspace,
                            queryParams = query
                        )
                        PortalContentFeedSnapshot(
                            kind = ContentKind.NEWS,
                            items = rows.map { UnifiedContentItem.fromNews(it) }
                        )
                    }.getOrElse { err ->
                        PortalContentFeedSnapshot(
                            kind = ContentKind.NEWS,
                            items = emptyList(),
                            errorMessage = api.formatError(err, MobileErrorContext.LOAD)
                        )
                    }
                    contentFeedsMap[widget.instanceId] = snap
                }
                "content.banner-carousel" -> {
                    val sourceMode = widget.configString("sourceMode")?.uppercase() ?: "CONTENT_NEWS"
                    if (sourceMode != "STATIC") {
                        val limit = widget.configInt("maxDynamicItems", 5).coerceIn(1, 10)
                        val dynamicBanners = runCatching {
                            api.get(
                                discovery = discovery,
                                path = "$contentRoot/portal-feed/banners",
                                deserializer = ListSerializer(PortalBannerFeedItem.serializer()),
                                workspace = workspace,
                                queryParams = mapOf("limit" to limit.toString())
                            )
                        }.getOrDefault(emptyList())
                        bannersMap[widget.instanceId] = dynamicBanners
                    }
                }
                "ai.agent-chat", "ai.assistant-entry" -> {
                    if (!aiAgentsLoaded) {
                        aiAgentsLoaded = true
                        aiAgents = runCatching {
                            api.get(
                                discovery = discovery,
                                path = "$aiRoot/agents",
                                deserializer = ListSerializer(AiAgentItem.serializer()),
                                workspace = workspace
                            ).filter { it.enabled }
                        }.getOrDefault(emptyList())
                    }
                }
                "infra.service-health",
                "infra.mq-overview",
                "infra.service-routes",
                "infra.config-changes",
                "ops.admin-health" -> {
                    if (!infraLoaded) {
                        infraLoaded = true
                        runCatching {
                            api.get(
                                discovery = discovery,
                                path = "$infraRoot/snapshot",
                                deserializer = PortalInfraSnapshot.serializer(),
                                workspace = workspace
                            )
                        }.onSuccess { infraSnap = it }
                            .onFailure { err -> infraErr = api.formatError(err, MobileErrorContext.LOAD) }
                    }
                }
            }
        }

        if (reqSeq != seq) return
        _state.value = _state.value.copy(
            embeddedAnalytics = analyticsMap,
            embeddedAnalyticsErrors = analyticsErrors,
            embeddedFormLists = formListsMap,
            embeddedMetrics = metricsMap,
            embeddedApprovals = approvalsMap,
            embeddedTeamDirectories = teamDirsMap,
            embeddedContentFeeds = contentFeedsMap,
            embeddedBanners = bannersMap,
            embeddedAiAgents = aiAgents,
            infraSnapshot = infraSnap,
            infraError = infraErr
        )
    }

    private fun parseDateRange(raw: String?): AnalyticsDateRangePreset {
        val candidate = raw?.trim()?.uppercase().orEmpty()
        return AnalyticsDateRangePreset.entries.firstOrNull { it.name == candidate }
            ?: AnalyticsDateRangePreset.ALL
    }

    private fun summarizeRecord(
        record: PortalFormRecordViewDto,
        preferredFields: List<String>
    ): PortalFormListRow {
        val keys = if (preferredFields.isNotEmpty()) {
            preferredFields
        } else {
            record.values.keys.filterNot { it.startsWith("_") }.take(3)
        }
        val rendered = keys.mapNotNull { key ->
            val raw = record.values[key] ?: return@mapNotNull null
            formatScalarValue(raw)?.takeIf { it.isNotBlank() }
        }
        val primary = rendered.firstOrNull() ?: record.recordId.take(12)
        val secondary = rendered.drop(1).take(2).joinToString(" · ").takeIf { it.isNotBlank() }
        return PortalFormListRow(
            recordId = record.recordId,
            primaryText = primary,
            secondaryText = secondary
        )
    }

    private fun formatScalarValue(element: JsonElement): String? {
        return when (element) {
            is JsonNull -> null
            is JsonPrimitive -> element.contentOrNull
            is JsonObject -> {
                listOf("label", "name", "title", "value").firstNotNullOfOrNull { k ->
                    (element[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                }
            }
            is JsonArray -> element.mapNotNull { formatScalarValue(it) }.joinToString(", ").takeIf { it.isNotBlank() }
        }
    }
}

internal fun computePortalMetricValue(
    aggregation: String,
    total: Long,
    records: List<PortalFormRecordViewDto>,
    metricFieldId: String?
): Double {
    if (aggregation.equals("COUNT", ignoreCase = true) || metricFieldId.isNullOrBlank()) {
        return total.toDouble()
    }
    val nums = records.mapNotNull { rec ->
        val elem = rec.values[metricFieldId] ?: return@mapNotNull null
        (elem as? JsonPrimitive)?.contentOrNull?.replace(",", "")?.toDoubleOrNull()
    }
    if (nums.isEmpty()) return 0.0
    return when (aggregation.uppercase()) {
        "AVG" -> nums.average()
        else -> nums.sum()
    }
}

internal fun formatPortalMetricValue(
    value: Double,
    prefix: String = "",
    suffix: String = "",
    unit: String = ""
): String {
    val rounded = (value * 100.0).roundToLong() / 100.0
    val numText = if (rounded % 1.0 == 0.0) {
        formatThousands(rounded.toLong().toString())
    } else {
        val whole = rounded.toLong()
        val frac = ((kotlin.math.abs(rounded - whole)) * 100.0).roundToLong().toString().padStart(2, '0').trimEnd('0')
        if (frac.isEmpty()) formatThousands(whole.toString()) else "${formatThousands(whole.toString())}.$frac"
    }
    val tail = buildString {
        if (suffix.isNotEmpty()) append(suffix)
        if (unit.isNotEmpty()) {
            if (isNotEmpty()) append(' ')
            append(unit)
        }
    }
    return buildString {
        if (prefix.isNotEmpty()) append(prefix)
        append(numText)
        if (tail.isNotEmpty()) append(tail)
    }
}

private fun formatThousands(digits: String): String {
    val negative = digits.startsWith("-")
    val body = if (negative) digits.drop(1) else digits
    val sb = StringBuilder()
    body.reversed().forEachIndexed { idx, ch ->
        if (idx > 0 && idx % 3 == 0) sb.append(',')
        sb.append(ch)
    }
    return (if (negative) "-" else "") + sb.reverse().toString()
}
