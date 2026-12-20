package org.simplepoint.mobile.feature.app

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.crypto.Sha256Pkce
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.feature.invoice.InvoiceFieldSelectionPayload
import org.simplepoint.mobile.feature.invoice.InvoiceFieldValueCodec
import org.simplepoint.mobile.form.ApplicationFormRecordMutationView
import org.simplepoint.mobile.form.ApplicationFormRecordPageQuery
import org.simplepoint.mobile.form.ApplicationFormRecordPageView
import org.simplepoint.mobile.form.ApplicationFormRecordPreviewView
import org.simplepoint.mobile.form.ApplicationFormRecordView
import org.simplepoint.mobile.form.ApplicationFormRuntimeDetailDefinition
import org.simplepoint.mobile.form.ApplicationFormRuntimeDocument
import org.simplepoint.mobile.form.ApplicationFormRuntimeFieldDefinition
import org.simplepoint.mobile.form.ApplicationFormRuntimeView
import org.simplepoint.mobile.form.ApplicationFormSubmissionPreparation
import org.simplepoint.mobile.form.ApplicationFormSubmissionView
import org.simplepoint.mobile.form.ApplicationFormWorkflowDefinitions
import org.simplepoint.mobile.form.CreateApplicationFormRecordCommand
import org.simplepoint.mobile.form.DirectoryEntityOption
import org.simplepoint.mobile.form.EncryptedDraftStore
import org.simplepoint.mobile.form.FormAttachmentItem
import org.simplepoint.mobile.form.FormCollectionView
import org.simplepoint.mobile.form.FormComponentDefinition
import org.simplepoint.mobile.form.FormDetailRow
import org.simplepoint.mobile.form.FormFieldType
import org.simplepoint.mobile.form.FormInverseRuntimeView
import org.simplepoint.mobile.form.FormInverseViewSummary
import org.simplepoint.mobile.form.FormQueryBuilder
import org.simplepoint.mobile.form.FormRecordReferenceLabel
import org.simplepoint.mobile.form.FormRecordState
import org.simplepoint.mobile.form.FormReferenceDetail
import org.simplepoint.mobile.form.FormReferenceLiveBatchQuery
import org.simplepoint.mobile.form.FormReferenceLiveView
import org.simplepoint.mobile.form.FormReferenceMappingConfirmation
import org.simplepoint.mobile.form.FormReferenceMappingIntent
import org.simplepoint.mobile.form.FormReferenceMappingObservation
import org.simplepoint.mobile.form.FormReferenceMappingQuery
import org.simplepoint.mobile.form.FormReferenceMappingView
import org.simplepoint.mobile.form.FormReferenceOption
import org.simplepoint.mobile.form.FormReferencePage
import org.simplepoint.mobile.form.FormReferenceSearchContext
import org.simplepoint.mobile.form.FormReferenceSnapshot
import org.simplepoint.mobile.form.FormRuntimeReference
import org.simplepoint.mobile.form.FormSceneType
import org.simplepoint.mobile.form.FormValidationEngine
import org.simplepoint.mobile.form.FormValidationIssue
import org.simplepoint.mobile.form.FormValue
import org.simplepoint.mobile.form.FormValueCodec
import org.simplepoint.mobile.form.FormValueKind
import org.simplepoint.mobile.form.FormWorkflowDefinitionSummary
import org.simplepoint.mobile.form.IdentityDirectoryCodec
import org.simplepoint.mobile.form.IdentityDirectoryKind
import org.simplepoint.mobile.form.MobileFormLayoutFlattener
import org.simplepoint.mobile.form.MobileRenderItem
import org.simplepoint.mobile.form.PreviewApplicationFormRecordCommand
import org.simplepoint.mobile.form.RecordCardSummaryConfig
import org.simplepoint.mobile.form.SubmitApplicationFormCommand
import org.simplepoint.mobile.form.UpdateApplicationFormRecordCommand
import org.simplepoint.mobile.form.UploadedObjectView

/** Confirmed mapping receipt tracked on the owning form buffer until submit/save. */
data class ReferenceMappingDraftEntry(
    val relationId: String,
    val fieldId: String,
    val detailId: String? = null,
    val rowKey: String? = null,
    val observation: FormReferenceMappingObservation,
    val snapshots: Map<String, JsonElement?> = emptyMap(),
    val appliedDefaultMappingIds: List<String> = emptyList(),
    val appliedDefaultValues: Map<String, JsonElement?> = emptyMap(),
    val appliedDefaultValuesByMappingId: Map<String, Pair<String, JsonElement?>> = emptyMap()
)

/** One suggested/snapshot row presented in the reference mapping confirmation dialog. */
data class ReferenceMappingReviewItem(
    val mappingId: String,
    val destinationFieldId: String,
    val destinationLabel: String,
    val currentValue: JsonElement?,
    val suggestedValue: JsonElement?,
    val isSnapshot: Boolean,
    val currentDisplay: String = "",
    val suggestedDisplay: String = ""
)

/** Pending reference mapping observation awaiting user confirmation. */
data class PendingReferenceMappingUiState(
    val relationId: String,
    val sourceFieldId: String,
    val detailId: String? = null,
    val detailRowIndex: Int? = null,
    val detailRowKey: String? = null,
    val targetRecordId: String?,
    val targetLabel: String?,
    val view: FormReferenceMappingView,
    val reviewItems: List<ReferenceMappingReviewItem>,
    val valueLabels: Map<String, String> = emptyMap()
)

/** Secondary DIALOG / DRAWER scene frame pushed by `action.open-dialog` or `action.open-drawer`. */
data class ActiveSceneFrame(
    val sceneId: String,
    val sceneName: String,
    val sceneType: FormSceneType,
    val renderItems: List<MobileRenderItem>,
    val snapshotValues: Map<String, JsonElement?>,
    val snapshotDetailRows: Map<String, List<FormDetailRow>>
)

/** Loaded inverse-relation or collection tab data beneath a persisted record detail view. */
data class RelatedRecordsTabState(
    val key: String,
    val isCollection: Boolean,
    val viewId: String,
    val label: String,
    val inverse: Boolean = false,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val page: Int = 0,
    val runtime: FormInverseRuntimeView? = null,
    val records: List<ApplicationFormRecordView> = emptyList(),
    val resolvedReferenceLabels: Map<String, String> = emptyMap(),
    val resolvedIdentityLabels: Map<String, String> = emptyMap(),
    val resolvedLiveValues: Map<String, JsonElement?> = emptyMap(),
    val total: Long = 0,
    val errorMessage: String? = null,
    val loadMoreError: String? = null
) {
    val hasMore: Boolean get() = records.size.toLong() < total
}

/** Read-only drill-through record detail frame (supports arbitrarily nested reference & inverse jumps). */
data class DrillThroughFrame(
    val title: String,
    val descriptor: ApplicationFormRuntimeView,
    val record: ApplicationFormRecordView,
    val values: Map<String, JsonElement?>,
    val detailRows: Map<String, List<FormDetailRow>>,
    val renderItems: List<MobileRenderItem>,
    val resolvedReferenceLabels: Map<String, String> = emptyMap(),
    val drillThroughFlags: Map<String, Boolean> = emptyMap(),
    val resolvedIdentityLabels: Map<String, String> = emptyMap(),
    val relatedTabs: List<RelatedRecordsTabState> = emptyList(),
    val valueLabels: Map<String, String> = emptyMap()
)

/** Record-level workflow submission history row mirroring backend `ApplicationFormSubmissionCatalog.SubmissionRow`. */
@Serializable
data class AppRecordSubmissionRow(
    val id: String,
    val title: String = "",
    val formVersion: Int = 1,
    val definitionId: String? = null,
    val definitionVersion: Int = 1,
    val status: String = "",
    val processStatus: String? = null,
    val receiptStatus: String? = null,
    val externalStatus: String? = null,
    val externalReason: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val processInstanceId: String? = null,
    val canSnapshot: Boolean = false,
    val canExecutionSteps: Boolean = false,
    val canProgress: Boolean = false,
    val canRetry: Boolean = false,
    val canResubmit: Boolean = false
)

@Serializable
private data class AppRecordSubmissionPage(
    val content: List<AppRecordSubmissionRow> = emptyList(),
    val totalElements: Long = 0
)

/** Single owning form buffer shared across parent fields, owned detail-table rows, and secondary scenes. */
data class AppRecordEditorState(
    val recordId: String? = null,
    val expectedVersion: Long? = null,
    val currentState: FormRecordState? = null,
    val readOnlyView: Boolean = false,
    val loading: Boolean = false,
    val previewing: Boolean = false,
    val submitting: Boolean = false,
    val uploadingAttachmentFieldId: String? = null,
    val values: Map<String, JsonElement?> = emptyMap(),
    val originalValues: Map<String, JsonElement?>? = null,
    val detailRows: Map<String, List<FormDetailRow>> = emptyMap(),
    val systemValues: Map<String, JsonElement?> = emptyMap(),
    val systemLabels: Map<String, FormRecordReferenceLabel> = emptyMap(),
    val referenceSnapshots: List<FormReferenceSnapshot> = emptyList(),
    val valueLabels: Map<String, String> = emptyMap(),
    val renderItems: List<MobileRenderItem> = emptyList(),
    val sceneStack: List<ActiveSceneFrame> = emptyList(),
    val mappingDrafts: List<ReferenceMappingDraftEntry> = emptyList(),
    val pendingMapping: PendingReferenceMappingUiState? = null,
    val relatedTabs: List<RelatedRecordsTabState> = emptyList(),
    val submissions: List<AppRecordSubmissionRow> = emptyList(),
    val submissionsLoading: Boolean = false,
    val validationIssues: List<FormValidationIssue> = emptyList(),
    val restoredFromOfflineDraft: Boolean = false,
    val errorMessage: String? = null
) {
    /** Display-ready values overlaying pending/confirmed SERVER_SNAPSHOT previews onto user values. */
    fun displayValues(): Map<String, JsonElement?> {
        val parentSnapshots = mappingDrafts.filter { it.detailId == null }.flatMap { it.snapshots.entries }
        if (parentSnapshots.isEmpty()) return values
        val merged = values.toMutableMap()
        parentSnapshots.forEach { (k, v) -> merged[k] = v }
        return merged
    }
}

data class ReferenceSearchUiState(
    val relationId: String,
    val targetFieldId: String,
    val detailId: String? = null,
    val detailRowIndex: Int? = null,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val keyword: String = "",
    val page: Int = 0,
    val size: Int = FormQueryBuilder.MOBILE_DEFAULT_PAGE_SIZE,
    val total: Long = 0L,
    val options: List<FormReferenceOption> = emptyList(),
    val errorMessage: String? = null,
    val loadMoreError: String? = null
) {
    val hasMore: Boolean get() = options.size.toLong() < total
}

data class IdentitySearchUiState(
    val kind: IdentityDirectoryKind,
    val targetFieldId: String,
    val detailId: String? = null,
    val detailRowIndex: Int? = null,
    val multiple: Boolean = false,
    val directory: String? = null,
    val excludeAdminRoles: Boolean = true,
    val parentOrgId: String? = null,
    val breadcrumb: List<Pair<String, String>> = emptyList(),
    val loading: Boolean = false,
    val keyword: String = "",
    val options: List<DirectoryEntityOption> = emptyList(),
    val errorMessage: String? = null
)

data class WorkflowSubmissionSheetState(
    val record: ApplicationFormRecordView,
    val loading: Boolean = false,
    val submitting: Boolean = false,
    val definitions: List<FormWorkflowDefinitionSummary> = emptyList(),
    val selectedDefinition: FormWorkflowDefinitionSummary? = null,
    val preparation: ApplicationFormSubmissionPreparation? = null,
    val title: String = "",
    val variables: Map<String, JsonElement?> = emptyMap(),
    val ccUserIds: List<String> = emptyList(),
    val accepted: ApplicationFormSubmissionView? = null,
    val errorMessage: String? = null
)

data class AppFormRuntimeUiState(
    val isPageOpen: Boolean = false,
    val requestedApplicationId: String? = null,
    val requestedPageId: String? = null,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val descriptor: ApplicationFormRuntimeView? = null,
    val cardConfig: RecordCardSummaryConfig = RecordCardSummaryConfig(null, emptyList()),
    val records: List<ApplicationFormRecordView> = emptyList(),
    val page: Int = 0,
    val size: Int = FormQueryBuilder.MOBILE_DEFAULT_PAGE_SIZE,
    val total: Long = 0,
    val keyword: String = "",
    val resolvedReferenceLabels: Map<String, String> = emptyMap(),
    val drillThroughFlags: Map<String, Boolean> = emptyMap(),
    val resolvedIdentityLabels: Map<String, String> = emptyMap(),
    val resolvedLiveValues: Map<String, JsonElement?> = emptyMap(),
    val editor: AppRecordEditorState? = null,
    val referencePicker: ReferenceSearchUiState? = null,
    val identityPicker: IdentitySearchUiState? = null,
    val drillThroughStack: List<DrillThroughFrame> = emptyList(),
    val submissionSheet: WorkflowSubmissionSheetState? = null,
    val errorMessage: String? = null,
    val loadMoreError: String? = null
) {
    val hasMore: Boolean get() = records.size.toLong() < total
}

/**
 * Full PC-parity low-code business runtime store supporting:
 * - Published form lists with server pagination ("Load More"), keyword search, batch reference/identity hydration;
 * - Single owning form buffer shared across parent fields, `{id, version, values}` detail envelopes, and DIALOG/DRAWER scenes;
 * - Business reference snapshots, batch `/resolve`, `/live/resolve`, contextual `/search`, `/mapping` confirmation, and `/references/{rel}/{id}` drill-through jumps;
 * - Platform identity pickers (`field.user`, `field.role`, `field.organization`, `field.tenant`);
 * - Real object-storage multipart attachment upload & authenticated download;
 * - Automatic `DETAIL_SUM` totals & server `/records/preview` formulas;
 * - Inverse relations & collections browsing with nested record jumps;
 * - Workflow approval submission (`canStartProcess`) and optimistic-locked delete (`canDelete`).
 */
class AppFormRuntimeStore(
    private val api: SimplePointHttpClient,
    private val draftStore: EncryptedDraftStore = EncryptedDraftStore()
) {
    private val _state = MutableStateFlow(AppFormRuntimeUiState())
    val state: StateFlow<AppFormRuntimeUiState> = _state.asStateFlow()

    private val uuidRegex = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
    private var recordsLoadSeq: Long = 0L
    private var referenceSearchSeq: Long = 0L
    private var identitySearchSeq: Long = 0L

    fun clearForScopeChange(serverId: String? = null, tenantId: String? = null) {
        recordsLoadSeq++
        referenceSearchSeq++
        identitySearchSeq++
        draftStore.clearScope(serverId = serverId, tenantId = tenantId)
        _state.value = AppFormRuntimeUiState()
    }

    fun closePage() {
        recordsLoadSeq++
        referenceSearchSeq++
        identitySearchSeq++
        _state.value = AppFormRuntimeUiState()
    }

    fun closeEditor() {
        _state.value = _state.value.copy(
            editor = null,
            referencePicker = null,
            identityPicker = null
        )
    }

    fun closeReferencePicker() {
        _state.value = _state.value.copy(referencePicker = null)
    }

    fun closeIdentityPicker() {
        _state.value = _state.value.copy(identityPicker = null)
    }

    fun closeSubmissionSheet() {
        _state.value = _state.value.copy(submissionSheet = null)
    }

    fun popDrillThrough() {
        val current = _state.value.drillThroughStack
        if (current.isEmpty()) return
        _state.value = _state.value.copy(drillThroughStack = current.dropLast(1))
    }

    fun clearDrillThrough() {
        _state.value = _state.value.copy(drillThroughStack = emptyList())
    }

    /** Opens a published low-code business page directly on its standard resource record list. */
    suspend fun openPage(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        applicationId: String,
        pageId: String
    ) {
        recordsLoadSeq++
        _state.value = AppFormRuntimeUiState(
            isPageOpen = true,
            requestedApplicationId = applicationId,
            requestedPageId = pageId,
            loading = true
        )
        try {
            val descriptor = api.get(
                discovery = discovery,
                path = "/app/runtime/applications/$applicationId/pages/$pageId",
                deserializer = ApplicationFormRuntimeView.serializer(),
                workspace = workspace
            )
            if (_state.value.requestedApplicationId != applicationId || _state.value.requestedPageId != pageId) return
            val cardConfig = MobileFormLayoutFlattener.deriveRecordCardConfig(descriptor.document)
            _state.value = _state.value.copy(
                descriptor = descriptor,
                cardConfig = cardConfig,
                errorMessage = null,
                loadMoreError = null
            )
            loadRecords(
                discovery = discovery,
                workspace = workspace,
                page = 0,
                size = FormQueryBuilder.MOBILE_DEFAULT_PAGE_SIZE,
                keyword = ""
            )
        } catch (ex: Exception) {
            if (_state.value.requestedApplicationId != applicationId || _state.value.requestedPageId != pageId) return
            _state.value = _state.value.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    suspend fun loadRecords(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        page: Int = _state.value.page,
        size: Int = _state.value.size,
        keyword: String = _state.value.keyword,
        append: Boolean = false
    ) {
        val desc = _state.value.descriptor
        if (desc == null) {
            val reqAppId = _state.value.requestedApplicationId
            val reqPageId = _state.value.requestedPageId
            if (!reqAppId.isNullOrBlank() && !reqPageId.isNullOrBlank()) {
                openPage(discovery, workspace, reqAppId, reqPageId)
            }
            return
        }
        val reqSeq = ++recordsLoadSeq
        _state.value = if (append) {
            _state.value.copy(loadingMore = true, loadMoreError = null)
        } else {
            _state.value.copy(
                loading = true,
                loadingMore = false,
                keyword = keyword,
                errorMessage = null,
                loadMoreError = null
            )
        }
        try {
            val query = FormQueryBuilder.buildListQuery(
                document = desc.document,
                page = page,
                size = size,
                keyword = keyword
            )
            val result = api.post(
                discovery = discovery,
                path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/records/query",
                body = query,
                serializer = ApplicationFormRecordPageQuery.serializer(),
                deserializer = ApplicationFormRecordPageView.serializer(),
                workspace = workspace,
                idempotent = true
            )
            if (reqSeq != recordsLoadSeq || _state.value.descriptor?.pageId != desc.pageId) return
            val mergedRecords = if (append) {
                (_state.value.records + result.records).distinctBy { it.id }
            } else {
                result.records
            }
            val effectiveTotal = if (append && result.records.isEmpty()) {
                mergedRecords.size.toLong()
            } else {
                maxOf(result.total, mergedRecords.size.toLong())
            }
            // Seed reference labels immediately from any embedded snapshots
            val seedRefLabels = _state.value.resolvedReferenceLabels.toMutableMap()
            result.records.forEach { rec ->
                rec.referenceSnapshots.forEach { snap ->
                    snap.label?.takeIf { it.isNotBlank() }?.let { lbl ->
                        seedRefLabels["${snap.relationId}:${snap.targetRecordId}"] = lbl
                        seedRefLabels["${snap.relationId}:${snap.targetRecordId.lowercase()}"] = lbl
                    }
                }
            }
            // Hydrate business reference labels, identity labels, and LIVE reference values concurrently
            // before publishing records so list cards never flash or stick on raw UUIDs.
            val hydrated = runCatching {
                hydrateRecordsPresentationBatch(
                    discovery = discovery,
                    workspace = workspace,
                    desc = desc,
                    records = result.records,
                    existingRefLabels = seedRefLabels,
                    existingIdentityLabels = _state.value.resolvedIdentityLabels
                )
            }.getOrDefault(HydratedPresentationBatch())
            if (reqSeq != recordsLoadSeq || _state.value.descriptor?.pageId != desc.pageId) return
            _state.value = _state.value.copy(
                loading = false,
                loadingMore = false,
                records = mergedRecords,
                page = result.page,
                size = result.size,
                total = effectiveTotal,
                resolvedReferenceLabels = seedRefLabels + hydrated.referenceLabels,
                drillThroughFlags = _state.value.drillThroughFlags + hydrated.drillThroughFlags,
                resolvedIdentityLabels = _state.value.resolvedIdentityLabels + hydrated.identityLabels,
                resolvedLiveValues = _state.value.resolvedLiveValues + hydrated.liveValues,
                errorMessage = null,
                loadMoreError = null
            )
        } catch (ex: Exception) {
            if (reqSeq != recordsLoadSeq || _state.value.descriptor?.pageId != desc.pageId) return
            _state.value = if (append) {
                _state.value.copy(
                    loadingMore = false,
                    loadMoreError = api.formatError(ex, MobileErrorContext.LOAD_MORE)
                )
            } else {
                _state.value.copy(
                    loading = false,
                    loadingMore = false,
                    errorMessage = api.formatError(ex, MobileErrorContext.LOAD)
                )
            }
        }
    }

    suspend fun loadMoreRecords(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        val current = _state.value
        if (current.loading || current.loadingMore || !current.hasMore) return
        loadRecords(
            discovery = discovery,
            workspace = workspace,
            page = current.page + 1,
            size = current.size,
            keyword = current.keyword,
            append = true
        )
    }

    /** Opens a new record editor, restoring any matching version-pinned encrypted offline draft. */
    fun openNewRecord(
        workspace: TenantWorkspaceContext,
        locale: String = "zh-CN",
        currentUserDisplayName: String? = null
    ) {
        val desc = _state.value.descriptor ?: return
        val defaults = linkedMapOf<String, JsonElement?>()
        for (field in desc.document.fields) {
            field.defaultValue?.let { def ->
                val converted = FormValueCodec.toJsonElement(field, def)
                if (converted != null) {
                    defaults[field.fieldId] = converted
                }
            }
        }
        val savedDraft = workspace.tenantId?.let { tid ->
            draftStore.loadDraft(workspace.serverId, tid, desc.pageId, recordId = null)
                ?.takeIf { it.formVersion == desc.formVersion }
        }
        val initialValues = defaults.toMutableMap()
        val initialDetails = linkedMapOf<String, List<FormDetailRow>>()
        if (savedDraft != null) {
            savedDraft.values.forEach { (k, v) ->
                if (desc.document.detailById(k) != null && v is JsonArray) {
                    initialDetails[k] = v.mapIndexedNotNull { idx, el ->
                        (el as? JsonObject)?.let {
                            FormDetailRow.fromJsonObject(it, fallbackClientId = generateClientRowId(k, idx))
                        }
                    }
                } else {
                    initialValues[k] = v
                }
            }
        }
        val derivedValues = FormValidationEngine.deriveFormTotals(desc.document, initialValues, initialDetails)
        val canWrite = desc.capabilities.canCreate
        val renderItems = MobileFormLayoutFlattener.flatten(
            document = desc.document,
            values = derivedValues,
            currentRecordState = null,
            canWriteRecord = canWrite,
            locale = locale,
            sceneId = desc.sceneId,
            readOnlyView = !canWrite
        )
        val seededIdentityLabels = if (!currentUserDisplayName.isNullOrBlank() && workspace.userId.isNotBlank()) {
            _state.value.resolvedIdentityLabels + mapOf(
                "USER:${workspace.userId}" to currentUserDisplayName.trim(),
                "USER:${workspace.userId.lowercase()}" to currentUserDisplayName.trim()
            )
        } else {
            _state.value.resolvedIdentityLabels
        }
        _state.value = _state.value.copy(
            resolvedIdentityLabels = seededIdentityLabels,
            editor = AppRecordEditorState(
                recordId = null,
                expectedVersion = null,
                currentState = null,
                readOnlyView = !canWrite,
                values = derivedValues,
                detailRows = initialDetails,
                renderItems = renderItems,
                restoredFromOfflineDraft = savedDraft != null
            )
        )
    }

    /** Loads one authorized record into the editor/detail view with stale-read fencing and full hydration. */
    suspend fun openRecord(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        recordId: String,
        readOnly: Boolean = false,
        locale: String = "zh-CN"
    ) {
        val desc = _state.value.descriptor ?: return
        _state.value = _state.value.copy(
            editor = AppRecordEditorState(recordId = recordId, readOnlyView = readOnly, loading = true)
        )
        try {
            val record = api.get(
                discovery = discovery,
                path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/records/$recordId",
                deserializer = ApplicationFormRecordView.serializer(),
                workspace = workspace
            )
            if (_state.value.editor?.recordId != recordId) return

            val (values, details) = unpackRecordValues(desc.document, record)
            val labels = record.valueLabels.mapValues { it.value.label.orEmpty() }.filterValues { it.isNotBlank() }
            val seedRefs = _state.value.resolvedReferenceLabels.toMutableMap()
            record.referenceSnapshots.forEach { snap ->
                snap.label?.takeIf { it.isNotBlank() }?.let { lbl ->
                    seedRefs["${snap.relationId}:${snap.targetRecordId}"] = lbl
                    seedRefs["${snap.relationId}:${snap.targetRecordId.lowercase()}"] = lbl
                }
            }
            val seedIdLabels = _state.value.resolvedIdentityLabels +
                indexIdentityLabelsFromValueLabels(desc.document, values, record.valueLabels)
            val canWrite = !readOnly && desc.capabilities.canEdit
            val renderItems = MobileFormLayoutFlattener.flatten(
                document = desc.document,
                values = values,
                currentRecordState = record.state,
                canWriteRecord = canWrite,
                locale = locale,
                sceneId = desc.sceneId,
                readOnlyView = readOnly
            )
            _state.value = _state.value.copy(
                resolvedReferenceLabels = seedRefs,
                resolvedIdentityLabels = seedIdLabels,
                editor = AppRecordEditorState(
                    recordId = record.id,
                    expectedVersion = record.version,
                    currentState = record.state,
                    readOnlyView = readOnly,
                    loading = false,
                    values = values,
                    originalValues = values,
                    detailRows = details,
                    systemValues = record.systemValues.toMap(),
                    systemLabels = record.systemLabels,
                    referenceSnapshots = record.referenceSnapshots,
                    valueLabels = labels,
                    renderItems = renderItems
                )
            )
            // Hydrate parent + detail reference labels, live display values, identity labels, and related tabs
            hydrateEditorRelationsAndLabels(discovery, workspace, desc, record, values, details, locale)
            if (desc.capabilities.supportsApprovalHistory) {
                loadRecordSubmissions(discovery, workspace, desc, record.id)
            }
            if (readOnly) {
                loadEditorRelatedCatalogs(discovery, workspace, desc, record.id, locale)
            }
        } catch (ex: Exception) {
            if (_state.value.editor?.recordId != recordId) return
            _state.value = _state.value.copy(
                editor = _state.value.editor?.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
            )
        }
    }

    /** Hydrates reference/identity labels & LIVE projections for a newly opened or draft-restored editor. */
    suspend fun hydrateEditorIfNeeded(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        locale: String = "zh-CN"
    ) {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        val openingRecordId = editor.recordId
        val existingValueLabels = editor.valueLabels.mapValues { FormRecordReferenceLabel(label = it.value) }
        val (refIdsByRelation, identityIdsByKey) = collectReferenceAndIdentityIds(
            document = desc.document,
            values = editor.values,
            details = editor.detailRows,
            existingLabels = existingValueLabels,
            existingRefLabels = _state.value.resolvedReferenceLabels,
            existingIdentityLabels = _state.value.resolvedIdentityLabels
        )
        if (refIdsByRelation.isNotEmpty() || identityIdsByKey.isNotEmpty()) {
            val (resolvedRefs, resolvedFlags, resolvedIds) = coroutineScope {
                val refsD = async { resolveReferenceBatches(discovery, workspace, desc, refIdsByRelation) }
                val idsD = async { resolveIdentityBatches(discovery, workspace, identityIdsByKey) }
                val (refs, flags) = refsD.await()
                Triple(refs, flags, idsD.await())
            }
            if (_state.value.editor?.recordId != openingRecordId) return
            if (resolvedRefs.isNotEmpty() || resolvedFlags.isNotEmpty() || resolvedIds.isNotEmpty()) {
                _state.value = _state.value.copy(
                    resolvedReferenceLabels = _state.value.resolvedReferenceLabels + resolvedRefs,
                    drillThroughFlags = _state.value.drillThroughFlags + resolvedFlags,
                    resolvedIdentityLabels = _state.value.resolvedIdentityLabels + resolvedIds
                )
            }
        }
        hydrateLiveReferenceValues(discovery, workspace, desc, locale)
        val latestEditor = _state.value.editor
        if (latestEditor != null && latestEditor.recordId == null && !latestEditor.readOnlyView) {
            autoSelectSingleReferences(discovery, workspace, desc, locale, triggerFieldId = null)
        }
    }

    /** Re-evaluates contextual `autoSelectSingle` references when a parent context field changes on create. */
    suspend fun refreshContextualAutoSelect(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        changedFieldId: String,
        locale: String = "zh-CN"
    ) {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        if (editor.recordId != null || editor.readOnlyView) return
        val hasDependent = desc.document.fields.any { f ->
            val ref = f.reference ?: return@any false
            ref.autoSelectSingle == true &&
                ref.contextInputs.any { it.source.equals("FORM", ignoreCase = true) && it.fieldId == changedFieldId }
        }
        if (!hasDependent) return
        autoSelectSingleReferences(discovery, workspace, desc, locale, triggerFieldId = changedFieldId)
    }

    private suspend fun autoSelectSingleReferences(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        desc: ApplicationFormRuntimeView,
        locale: String,
        triggerFieldId: String?
    ) {
        val candidates = desc.document.fields.filter { field ->
            val ref = field.reference ?: return@filter false
            if (ref.autoSelectSingle != true) return@filter false
            if (triggerFieldId != null) {
                ref.contextInputs.any { it.source.equals("FORM", ignoreCase = true) && it.fieldId == triggerFieldId }
            } else {
                true
            }
        }
        if (candidates.isEmpty()) return

        var anyChanged = false
        for (field in candidates) {
            val currentEditor = _state.value.editor ?: return
            if (currentEditor.recordId != null || currentEditor.readOnlyView) return
            if (_state.value.descriptor?.pageId != desc.pageId) return

            val ref = field.reference ?: continue
            val existingVal = (currentEditor.values[field.fieldId] as? JsonPrimitive)?.contentOrNull?.trim()
            if (triggerFieldId == null && !existingVal.isNullOrBlank()) continue

            val queryParams = mapOf(
                "keyword" to "",
                "page" to "0",
                "size" to "2",
                "formId" to desc.formId,
                "formVersion" to desc.formVersion.toString()
            )
            val page = runCatching {
                if (ref.contextual == true) {
                    val ctx = buildSearchContext(ref, currentEditor.displayValues(), emptyMap())
                    if (!isReferenceContextReady(ref, ctx)) {
                        return@runCatching null
                    }
                    api.post(
                        discovery = discovery,
                        path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/references/${ref.relationId}/search",
                        body = ctx,
                        serializer = FormReferenceSearchContext.serializer(),
                        deserializer = FormReferencePage.serializer(),
                        workspace = workspace,
                        queryParams = queryParams,
                        idempotent = true
                    )
                } else {
                    api.get(
                        discovery = discovery,
                        path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/references/${ref.relationId}",
                        deserializer = FormReferencePage.serializer(),
                        workspace = workspace,
                        queryParams = queryParams
                    )
                }
            }.getOrNull() ?: continue

            val latestEditor = _state.value.editor ?: return
            if (latestEditor.recordId != null || latestEditor.readOnlyView) return
            if (_state.value.descriptor?.pageId != desc.pageId) return

            if (page.total == 1L && page.records.size == 1) {
                val opt = page.records.first()
                if (opt.id == existingVal) continue
                val nextRefs = _state.value.resolvedReferenceLabels + mapOf(
                    "${ref.relationId}:${opt.id}" to opt.label,
                    "${ref.relationId}:${opt.id.lowercase()}" to opt.label
                )
                val nextFlags = _state.value.drillThroughFlags + mapOf(
                    "${ref.relationId}:${opt.id}" to opt.canDrillThrough,
                    "${ref.relationId}:${opt.id.lowercase()}" to opt.canDrillThrough
                )
                _state.value = _state.value.copy(
                    resolvedReferenceLabels = nextRefs,
                    drillThroughFlags = nextFlags
                )
                if (ref.hasWritableMappings()) {
                    observeReferenceMapping(
                        discovery = discovery,
                        workspace = workspace,
                        relationId = ref.relationId,
                        fieldId = field.fieldId,
                        targetRecordId = opt.id,
                        targetLabel = opt.label,
                        detailId = null,
                        detailRowIndex = null,
                        locale = locale,
                        silent = true
                    )
                } else {
                    updateFieldValue(workspace, field.fieldId, JsonPrimitive(opt.id), opt.label, locale)
                    if (ref.hasLiveMappings()) {
                        hydrateLiveReferenceValues(discovery, workspace, desc, locale)
                    }
                }
                anyChanged = true
            }
        }
        if (anyChanged && FormValueCodec.hasPreviewFields(desc.document)) {
            previewCalculations(discovery, workspace, locale)
        }
    }

    /** Updates one parent field in the active owning buffer, re-evaluates rules & totals, and persists safe draft. */
    fun updateFieldValue(
        workspace: TenantWorkspaceContext?,
        fieldId: String,
        value: JsonElement?,
        displayLabel: String? = null,
        locale: String = "zh-CN"
    ) {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        if (editor.readOnlyView) return

        val fieldDef = desc.document.fieldById(fieldId)
        val nextRawValues = editor.values.toMutableMap().apply { put(fieldId, value) }
        val updatedLabels = editor.valueLabels.toMutableMap().apply {
            if (displayLabel != null) put(fieldId, displayLabel) else remove(fieldId)
        }
        // Clear any LIVE destination values & labels owned by this reference when its selection changes or clears.
        val liveMaps = fieldDef?.reference?.mappings?.filter { it.mode == "LIVE" }.orEmpty()
        if (liveMaps.isNotEmpty()) {
            liveMaps.forEach { m ->
                val dest = desc.document.fieldById(m.destinationFieldId)
                if (dest?.referenceValueMode == "LIVE") {
                    nextRawValues[dest.fieldId] = null
                    updatedLabels.remove(dest.fieldId)
                }
            }
        }
        val updatedValues = FormValidationEngine.deriveFormTotals(
            desc.document,
            nextRawValues,
            editor.detailRows
        )
        val reconciledMappings = reconcileMappings(editor.mappingDrafts, updatedValues, editor.detailRows)
        val refLabels = _state.value.resolvedReferenceLabels.toMutableMap()
        val rawId = (value as? JsonPrimitive)?.contentOrNull?.trim()
        if (fieldDef?.reference != null && !rawId.isNullOrBlank() && !displayLabel.isNullOrBlank()) {
            refLabels["${fieldDef.reference.relationId}:$rawId"] = displayLabel
            refLabels["${fieldDef.reference.relationId}:${rawId.lowercase()}"] = displayLabel
        }
        val newEditor = rebuildEditorRenderItems(
            desc = desc,
            editor = editor.copy(
                values = updatedValues,
                valueLabels = updatedLabels,
                mappingDrafts = reconciledMappings,
                validationIssues = editor.validationIssues.filterNot { it.targetId == fieldId }
            ),
            locale = locale
        )
        _state.value = _state.value.copy(
            resolvedReferenceLabels = refLabels,
            editor = newEditor
        )
        persistSafeDraftIfEditable(workspace, desc, newEditor.values, newEditor.detailRows, newEditor.recordId, newEditor.currentState)
    }

    /**
     * Applies a canonical `field.invoice@1` selection payload onto either a main form field or an
     * owned detail-table row, automatically filling any linked numeric target fields declared on
     * the component (gross reimbursement total, expense/budget amount, deductible input VAT).
     */
    fun applyInvoiceFieldSelection(
        workspace: TenantWorkspaceContext?,
        fieldId: String,
        payload: InvoiceFieldSelectionPayload?,
        component: FormComponentDefinition? = null,
        detailId: String? = null,
        detailRowIndex: Int? = null,
        locale: String = "zh-CN"
    ) {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        if (editor.readOnlyView) return

        val encoded: JsonElement? = payload?.takeIf { it.allocations.isNotEmpty() }?.let {
            InvoiceFieldValueCodec.encode(it)
        }
        val summaryLabel: String? = payload?.takeIf { it.allocations.isNotEmpty() }?.let {
            InvoiceFieldValueCodec.formatPayloadSummary(it, locale)
        }
        val resolvedComp = component ?: MobileFormLayoutFlattener.indexFieldComponents(desc.document)[fieldId]
        val cfg = InvoiceFieldValueCodec.extractConfig(resolvedComp)

        if (detailId != null && detailRowIndex != null) {
            val detailDef = desc.document.detailById(detailId) ?: return
            val existingRow = editor.detailRows[detailId]?.getOrNull(detailRowIndex) ?: return
            val nextRow = existingRow.values.toMutableMap()
            nextRow[fieldId] = encoded
            if (payload != null && payload.allocations.isNotEmpty()) {
                fun maybeFillDetail(targetFieldId: String?, decimalStr: String) {
                    val tid = targetFieldId?.takeIf { it.isNotBlank() } ?: return
                    val targetField = detailDef.fields.firstOrNull { it.fieldId == tid } ?: return
                    if (!detailDef.readOnlyFieldIds.contains(tid) &&
                        FormValueCodec.isFieldWriteAllowed(targetField, if (existingRow.id == null) null else editor.currentState)
                    ) {
                        nextRow[tid] = JsonPrimitive(decimalStr)
                    }
                }
                maybeFillDetail(cfg.grossTargetFieldId, payload.totals.grossTotal)
                maybeFillDetail(cfg.expenseBookTargetFieldId, payload.totals.expenseBookTotal)
                maybeFillDetail(cfg.deductibleTaxTargetFieldId, payload.totals.deductibleTaxTotal)
            }
            upsertDetailRow(workspace, detailId, detailRowIndex, nextRow, locale)
            return
        }

        val nextValues = editor.values.toMutableMap()
        nextValues[fieldId] = encoded
        val nextLabels = editor.valueLabels.toMutableMap()
        if (summaryLabel != null) nextLabels[fieldId] = summaryLabel else nextLabels.remove(fieldId)

        if (payload != null && payload.allocations.isNotEmpty()) {
            fun maybeFillParent(targetFieldId: String?, decimalStr: String) {
                val tid = targetFieldId?.takeIf { it.isNotBlank() } ?: return
                val targetField = desc.document.fieldById(tid) ?: return
                if (FormValueCodec.isFieldWriteAllowed(targetField, editor.currentState) &&
                    targetField.calculated != true
                ) {
                    nextValues[tid] = JsonPrimitive(decimalStr)
                    nextLabels.remove(tid)
                }
            }
            maybeFillParent(cfg.grossTargetFieldId, payload.totals.grossTotal)
            maybeFillParent(cfg.expenseBookTargetFieldId, payload.totals.expenseBookTotal)
            maybeFillParent(cfg.deductibleTaxTargetFieldId, payload.totals.deductibleTaxTotal)
        }

        val updatedValues = FormValidationEngine.deriveFormTotals(desc.document, nextValues, editor.detailRows)
        val reconciledMappings = reconcileMappings(editor.mappingDrafts, updatedValues, editor.detailRows)
        val newEditor = rebuildEditorRenderItems(
            desc = desc,
            editor = editor.copy(
                values = updatedValues,
                valueLabels = nextLabels,
                mappingDrafts = reconciledMappings,
                validationIssues = editor.validationIssues.filterNot { it.targetId == fieldId }
            ),
            locale = locale
        )
        _state.value = _state.value.copy(editor = newEditor)
        persistSafeDraftIfEditable(workspace, desc, newEditor.values, newEditor.detailRows, newEditor.recordId, newEditor.currentState)
    }

    /**
     * Selects a reference value (for parent or detail row). If the relation declares writable
     * mappings (`SERVER_SNAPSHOT` / `EDITABLE_DEFAULT`), automatically invokes `POST .../mapping`
     * to load suggested/snapshot values for user review — matching PC Web `FormReferenceWidget`.
     */
    suspend fun selectReferenceOption(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        relationId: String,
        fieldId: String,
        option: FormReferenceOption?,
        detailId: String? = null,
        detailRowIndex: Int? = null,
        locale: String = "zh-CN"
    ) {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        if (editor.readOnlyView) return

        val fieldDef = if (detailId != null) {
            desc.document.detailById(detailId)?.fields?.firstOrNull { it.fieldId == fieldId }
        } else {
            desc.document.fieldById(fieldId)
        }

        // Cache label & drill-through flag immediately
        if (option != null) {
            val nextRefs = _state.value.resolvedReferenceLabels + mapOf(
                "$relationId:${option.id}" to option.label,
                "$relationId:${option.id.lowercase()}" to option.label
            )
            val nextFlags = _state.value.drillThroughFlags + mapOf(
                "$relationId:${option.id}" to option.canDrillThrough,
                "$relationId:${option.id.lowercase()}" to option.canDrillThrough
            )
            _state.value = _state.value.copy(resolvedReferenceLabels = nextRefs, drillThroughFlags = nextFlags)
        }

        val reference = fieldDef?.reference
        val targetId = option?.id
        if (reference != null && reference.hasWritableMappings()) {
            observeReferenceMapping(
                discovery = discovery,
                workspace = workspace,
                relationId = relationId,
                fieldId = fieldId,
                targetRecordId = targetId,
                targetLabel = option?.label,
                detailId = detailId,
                detailRowIndex = detailRowIndex,
                locale = locale
            )
            return
        }

        val jsonVal = targetId?.let { JsonPrimitive(it) }
        if (detailId != null) {
            val rows = editor.detailRows[detailId].orEmpty()
            val idx = detailRowIndex ?: return
            if (idx !in rows.indices) return
            val existingRow = rows[idx]
            val nextRowValues = existingRow.values.toMutableMap().apply { put(fieldId, jsonVal) }
            upsertDetailRow(workspace, detailId, idx, nextRowValues, locale)
        } else {
            updateFieldValue(workspace, fieldId, jsonVal, option?.label, locale)
        }

        // Refresh LIVE reference display values if this relation has LIVE mappings
        if (reference != null && reference.hasLiveMappings()) {
            hydrateLiveReferenceValues(discovery, workspace, desc, locale)
        }
        // Trigger calculation preview if document has calculated/snapshot fields
        if (FormValueCodec.hasPreviewFields(desc.document)) {
            previewCalculations(discovery, workspace, locale)
        }
    }

    /** Calls `POST .../references/{relationId}/mapping` to observe snapshot & default mappings. */
    suspend fun observeReferenceMapping(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        relationId: String,
        fieldId: String,
        targetRecordId: String?,
        targetLabel: String?,
        detailId: String? = null,
        detailRowIndex: Int? = null,
        locale: String = "zh-CN",
        silent: Boolean = false
    ) {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        val detailDef = detailId?.let { desc.document.detailById(it) }
        val fields = detailDef?.fields ?: desc.document.fields
        val sourceField = fields.firstOrNull { it.fieldId == fieldId } ?: return
        val reference = sourceField.reference ?: return

        val rowObj = if (detailId != null && detailRowIndex != null) {
            editor.detailRows[detailId]?.getOrNull(detailRowIndex)
        } else null
        val rowState = if (detailId != null && rowObj?.id == null) null else editor.currentState
        val defaultIds = reference.mappings
            .filter { m ->
                m.mode == "EDITABLE_DEFAULT" &&
                    fields.any { f -> f.fieldId == m.destinationFieldId && FormValueCodec.isFieldWriteAllowed(f, rowState) } &&
                    detailDef?.readOnlyFieldIds?.contains(m.destinationFieldId) != true
            }
            .map { it.mappingId }
            .sorted()

        try {
            val view = api.post(
                discovery = discovery,
                path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/references/$relationId/mapping",
                body = FormReferenceMappingQuery(
                    runtime = desc.runtimeIdentity(),
                    recordId = editor.recordId,
                    expectedVersion = editor.expectedVersion,
                    targetRecordId = targetRecordId,
                    applyDefaultMappingIds = defaultIds,
                    sourceRowId = if (detailId != null) rowObj?.id else null,
                    newDetailRow = if (detailId != null && rowObj?.id == null) true else null
                ),
                serializer = FormReferenceMappingQuery.serializer(),
                deserializer = FormReferenceMappingView.serializer(),
                workspace = workspace,
                idempotent = true
            )
            val currentRowValues = rowObj?.values ?: editor.values
            val fieldComponents = if (detailId == null) MobileFormLayoutFlattener.indexFieldComponents(desc.document) else emptyMap()
            val suggestedRawMap = linkedMapOf<String, JsonElement?>()
            view.snapshots.forEach { (destId, formVal) ->
                val destField = fields.firstOrNull { it.fieldId == destId } ?: return@forEach
                suggestedRawMap[destId] = FormValueCodec.toJsonElement(destField, formVal)
            }
            reference.mappings.filter { it.mode == "EDITABLE_DEFAULT" }.forEach { m ->
                val formVal = view.defaults[m.destinationFieldId] ?: return@forEach
                val destField = fields.firstOrNull { it.fieldId == m.destinationFieldId } ?: return@forEach
                suggestedRawMap[m.destinationFieldId] = FormValueCodec.toJsonElement(destField, formVal)
            }
            val mappingFieldLabels = if (detailId == null) {
                view.valueLabels.mapValues { it.value.label.orEmpty() }.filterValues { it.isNotBlank() }
            } else emptyMap()
            val mappingIdLabels = if (detailId == null) {
                indexIdentityLabelsFromValueLabels(desc.document, suggestedRawMap, view.valueLabels)
            } else emptyMap()

            // Hydrate any missing identity/reference labels for BOTH current and suggested mapped fields
            // so the confirmation dialog and post-confirm editor never display raw UUIDs.
            val missingRefIds = linkedMapOf<String, MutableSet<String>>()
            val missingIdIds = linkedMapOf<Triple<IdentityDirectoryKind, String?, Boolean>, MutableSet<String>>()
            val knownRefs = _state.value.resolvedReferenceLabels
            val knownIds = _state.value.resolvedIdentityLabels + mappingIdLabels
            fun collectForReview(destField: ApplicationFormRuntimeFieldDefinition, raw: JsonElement?, serverLabel: String?) {
                if (raw == null || raw is JsonNull) return
                val destRef = destField.reference
                if (destRef != null) {
                    val tid = (raw as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (tid.isNotEmpty() && tid != "***" && uuidRegex.matches(tid) &&
                        serverLabel.isNullOrBlank() &&
                        !knownRefs.containsKey("${destRef.relationId}:$tid") &&
                        !knownRefs.containsKey("${destRef.relationId}:${tid.lowercase()}")
                    ) {
                        missingRefIds.getOrPut(destRef.relationId) { linkedSetOf() }.add(tid)
                    }
                }
                val comp = fieldComponents[destField.fieldId]
                val idKind = comp?.let { IdentityDirectoryCodec.kindForComponent(it.componentType) }
                if (idKind != null && serverLabel.isNullOrBlank()) {
                    val multi = IdentityDirectoryCodec.isMultiple(destField, comp)
                    val dir = comp.properties["directory"]?.value
                    val excludeAdmin = comp.properties["excludeAdminRoles"]?.value != "false"
                    IdentityDirectoryCodec.parseIds(raw, multi).forEach { id ->
                        if (!knownIds.containsKey("${idKind.name}:$id") &&
                            !knownIds.containsKey("${idKind.name}:${id.lowercase()}")
                        ) {
                            missingIdIds.getOrPut(Triple(idKind, dir, excludeAdmin)) { linkedSetOf() }.add(id)
                        }
                    }
                }
            }
            suggestedRawMap.forEach { (destId, suggestedEl) ->
                val destField = fields.firstOrNull { it.fieldId == destId } ?: return@forEach
                collectForReview(destField, currentRowValues[destId], if (detailId == null) editor.valueLabels[destId] else null)
                collectForReview(destField, suggestedEl, mappingFieldLabels[destId])
            }
            val (extraRefs, extraFlags, extraIds) = if (missingRefIds.isNotEmpty() || missingIdIds.isNotEmpty()) {
                coroutineScope {
                    val rD = async { resolveReferenceBatches(discovery, workspace, desc, missingRefIds) }
                    val iD = async { resolveIdentityBatches(discovery, workspace, missingIdIds) }
                    val (refs, flags) = rD.await()
                    Triple(refs, flags, iD.await())
                }
            } else Triple(emptyMap(), emptyMap(), emptyMap())

            val mergedRefLabels = _state.value.resolvedReferenceLabels + extraRefs
            val mergedFlags = _state.value.drillThroughFlags + extraFlags
            val mergedIdLabels = _state.value.resolvedIdentityLabels + mappingIdLabels + extraIds
            if (extraRefs.isNotEmpty() || extraFlags.isNotEmpty() || mappingIdLabels.isNotEmpty() || extraIds.isNotEmpty()) {
                _state.value = _state.value.copy(
                    resolvedReferenceLabels = mergedRefLabels,
                    drillThroughFlags = mergedFlags,
                    resolvedIdentityLabels = mergedIdLabels
                )
            }

            fun formatReviewVal(destField: ApplicationFormRuntimeFieldDefinition, raw: JsonElement?, valueLabel: String?): String =
                MobileFormLayoutFlattener.formatFieldValueForDisplay(
                    field = destField,
                    raw = raw,
                    component = fieldComponents[destField.fieldId],
                    valueLabel = valueLabel,
                    resolvedReferenceLabels = mergedRefLabels,
                    resolvedIdentityLabels = mergedIdLabels,
                    locale = locale
                )

            val reviewItems = buildList {
                view.snapshots.forEach { (destId, formVal) ->
                    val destField = fields.firstOrNull { it.fieldId == destId } ?: return@forEach
                    val curEl = currentRowValues[destId]
                    val sugEl = suggestedRawMap[destId] ?: FormValueCodec.toJsonElement(destField, formVal)
                    add(
                        ReferenceMappingReviewItem(
                            mappingId = "snapshot:$destId",
                            destinationFieldId = destId,
                            destinationLabel = destField.localizedLabel(locale),
                            currentValue = curEl,
                            suggestedValue = sugEl,
                            isSnapshot = true,
                            currentDisplay = formatReviewVal(destField, curEl, if (detailId == null) editor.valueLabels[destId] else null),
                            suggestedDisplay = formatReviewVal(destField, sugEl, mappingFieldLabels[destId])
                        )
                    )
                }
                reference.mappings.filter { it.mode == "EDITABLE_DEFAULT" }.forEach { m ->
                    val formVal = view.defaults[m.destinationFieldId] ?: return@forEach
                    val destField = fields.firstOrNull { it.fieldId == m.destinationFieldId } ?: return@forEach
                    val curEl = currentRowValues[m.destinationFieldId]
                    val sugEl = suggestedRawMap[m.destinationFieldId] ?: FormValueCodec.toJsonElement(destField, formVal)
                    add(
                        ReferenceMappingReviewItem(
                            mappingId = m.mappingId,
                            destinationFieldId = m.destinationFieldId,
                            destinationLabel = destField.localizedLabel(locale),
                            currentValue = curEl,
                            suggestedValue = sugEl,
                            isSnapshot = false,
                            currentDisplay = formatReviewVal(destField, curEl, if (detailId == null) editor.valueLabels[m.destinationFieldId] else null),
                            suggestedDisplay = formatReviewVal(destField, sugEl, mappingFieldLabels[m.destinationFieldId])
                        )
                    )
                }
            }
            val pending = PendingReferenceMappingUiState(
                relationId = relationId,
                sourceFieldId = fieldId,
                detailId = detailId,
                detailRowIndex = detailRowIndex,
                detailRowKey = rowObj?.stableRowKey,
                targetRecordId = targetRecordId,
                targetLabel = targetLabel,
                view = view,
                reviewItems = reviewItems,
                valueLabels = mappingFieldLabels
            )
            if (reviewItems.isEmpty() || silent) {
                val autoDefaultIds = if (silent) {
                    reviewItems.filter { !it.isSnapshot }.map { it.mappingId }.toSet()
                } else {
                    emptySet()
                }
                confirmPendingReferenceMapping(discovery, workspace, pending, autoDefaultIds, locale)
            } else {
                _state.value = _state.value.copy(
                    editor = _state.value.editor?.copy(pendingMapping = pending)
                )
            }
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                editor = _state.value.editor?.copy(errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
            )
        }
    }

    fun dismissPendingReferenceMapping() {
        _state.value = _state.value.copy(
            editor = _state.value.editor?.copy(pendingMapping = null)
        )
    }

    /** Confirms a pending reference mapping, applying selected EDITABLE_DEFAULT values & snapshot receipts. */
    suspend fun confirmPendingReferenceMapping(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        pending: PendingReferenceMappingUiState,
        selectedDefaultMappingIds: Set<String>,
        locale: String = "zh-CN"
    ) {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        val detailDef = pending.detailId?.let { desc.document.detailById(it) }
        val fields = detailDef?.fields ?: desc.document.fields

        val snapshotsMap = linkedMapOf<String, JsonElement?>()
        pending.view.snapshots.forEach { (destId, formVal) ->
            val f = fields.firstOrNull { it.fieldId == destId }
            if (f != null) snapshotsMap[destId] = FormValueCodec.toJsonElement(f, formVal)
        }
        val selectedDefaults = pending.reviewItems.filter { !it.isSnapshot && it.mappingId in selectedDefaultMappingIds }
        val appliedDefaultValues = selectedDefaults.associate { it.destinationFieldId to it.suggestedValue }
        val targetElement = pending.targetRecordId?.let { JsonPrimitive(it) }

        var nextValues = editor.values
        var nextDetails = editor.detailRows
        if (pending.detailId != null && pending.detailRowIndex != null) {
            val rows = editor.detailRows[pending.detailId].orEmpty().toMutableList()
            if (pending.detailRowIndex in rows.indices) {
                val existing = rows[pending.detailRowIndex]
                val mergedRow = existing.values.toMutableMap()
                mergedRow[pending.sourceFieldId] = targetElement
                appliedDefaultValues.forEach { (k, v) -> mergedRow[k] = v }
                snapshotsMap.forEach { (k, v) -> mergedRow[k] = v }
                rows[pending.detailRowIndex] = existing.copy(values = mergedRow)
                nextDetails = editor.detailRows + (pending.detailId to rows)
                nextValues = FormValidationEngine.deriveFormTotals(desc.document, nextValues, nextDetails)
            }
        } else {
            val merged = editor.values.toMutableMap()
            merged[pending.sourceFieldId] = targetElement
            appliedDefaultValues.forEach { (k, v) -> merged[k] = v }
            snapshotsMap.forEach { (k, v) -> merged[k] = v }
            nextValues = FormValidationEngine.deriveFormTotals(desc.document, merged, nextDetails)
        }

        val entry = ReferenceMappingDraftEntry(
            relationId = pending.relationId,
            fieldId = pending.sourceFieldId,
            detailId = pending.detailId,
            rowKey = pending.detailRowKey,
            observation = pending.view.observation,
            snapshots = snapshotsMap,
            appliedDefaultMappingIds = selectedDefaults.map { it.mappingId }.sorted(),
            appliedDefaultValues = appliedDefaultValues,
            appliedDefaultValuesByMappingId = selectedDefaults.associate {
                it.mappingId to (it.destinationFieldId to it.suggestedValue)
            }
        )
        val filteredDrafts = editor.mappingDrafts.filterNot {
            it.detailId == entry.detailId && it.rowKey == entry.rowKey && it.fieldId == entry.fieldId
        } + entry
        val updatedLabels = editor.valueLabels.toMutableMap()
        if (pending.detailId == null) {
            if (!pending.targetLabel.isNullOrBlank()) {
                updatedLabels[pending.sourceFieldId] = pending.targetLabel
            } else {
                updatedLabels.remove(pending.sourceFieldId)
            }
            val appliedDestIds = snapshotsMap.keys + appliedDefaultValues.keys
            appliedDestIds.forEach { destId ->
                updatedLabels.remove(destId)
                pending.valueLabels[destId]?.takeIf { it.isNotBlank() }?.let { lbl ->
                    updatedLabels[destId] = lbl
                }
            }
            // Clear LIVE destination fields owned by this relation before re-hydrating
            val srcField = desc.document.fieldById(pending.sourceFieldId)
            val liveMaps = srcField?.reference?.mappings?.filter { it.mode == "LIVE" }.orEmpty()
            if (liveMaps.isNotEmpty() && pending.targetRecordId.isNullOrBlank()) {
                val clearedValues = nextValues.toMutableMap()
                liveMaps.forEach { m ->
                    val dest = desc.document.fieldById(m.destinationFieldId)
                    if (dest?.referenceValueMode == "LIVE") {
                        clearedValues[dest.fieldId] = null
                        updatedLabels.remove(dest.fieldId)
                    }
                }
                nextValues = clearedValues
            }
        }

        val newEditor = rebuildEditorRenderItems(
            desc = desc,
            editor = editor.copy(
                values = nextValues,
                detailRows = nextDetails,
                valueLabels = updatedLabels,
                mappingDrafts = reconcileMappings(filteredDrafts, nextValues, nextDetails),
                pendingMapping = null
            ),
            locale = locale
        )
        _state.value = _state.value.copy(editor = newEditor)
        persistSafeDraftIfEditable(workspace, desc, newEditor.values, newEditor.detailRows, newEditor.recordId, newEditor.currentState)

        // Refresh LIVE values and server calculations if needed
        hydrateLiveReferenceValues(discovery, workspace, desc, locale)
        if (FormValueCodec.hasPreviewFields(desc.document)) {
            previewCalculations(discovery, workspace, locale)
        }
    }

    /** Mutates an owned detail row directly inside the single owning form buffer, preserving `{id, version, clientId}`. */
    fun upsertDetailRow(
        workspace: TenantWorkspaceContext?,
        detailId: String,
        rowIndex: Int?,
        rowValues: Map<String, JsonElement?>,
        locale: String = "zh-CN"
    ) {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        if (editor.readOnlyView) return

        val existing = editor.detailRows[detailId].orEmpty().toMutableList()
        if (rowIndex != null && rowIndex in existing.indices) {
            existing[rowIndex] = existing[rowIndex].copy(values = rowValues)
        } else {
            existing.add(
                FormDetailRow(
                    id = null,
                    version = null,
                    clientId = generateClientRowId(detailId, existing.size),
                    values = rowValues
                )
            )
        }
        val updatedDetails = editor.detailRows + (detailId to existing)
        val derivedValues = FormValidationEngine.deriveFormTotals(desc.document, editor.values, updatedDetails)
        val reconciledMappings = reconcileMappings(editor.mappingDrafts, derivedValues, updatedDetails)
        val newEditor = rebuildEditorRenderItems(
            desc = desc,
            editor = editor.copy(
                values = derivedValues,
                detailRows = updatedDetails,
                mappingDrafts = reconciledMappings,
                validationIssues = editor.validationIssues.filterNot { it.targetId.startsWith(detailId) }
            ),
            locale = locale
        )
        _state.value = _state.value.copy(editor = newEditor)
        persistSafeDraftIfEditable(workspace, desc, newEditor.values, newEditor.detailRows, newEditor.recordId, newEditor.currentState)
    }

    fun removeDetailRow(
        workspace: TenantWorkspaceContext?,
        detailId: String,
        rowIndex: Int,
        locale: String = "zh-CN"
    ) {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        if (editor.readOnlyView) return

        val existing = editor.detailRows[detailId].orEmpty().toMutableList()
        if (rowIndex !in existing.indices) return
        existing.removeAt(rowIndex)
        val updatedDetails = editor.detailRows + (detailId to existing)
        val derivedValues = FormValidationEngine.deriveFormTotals(desc.document, editor.values, updatedDetails)
        val reconciledMappings = reconcileMappings(editor.mappingDrafts, derivedValues, updatedDetails)
        val newEditor = rebuildEditorRenderItems(
            desc = desc,
            editor = editor.copy(
                values = derivedValues,
                detailRows = updatedDetails,
                mappingDrafts = reconciledMappings
            ),
            locale = locale
        )
        _state.value = _state.value.copy(editor = newEditor)
        persistSafeDraftIfEditable(workspace, desc, newEditor.values, newEditor.detailRows, newEditor.recordId, newEditor.currentState)
    }

    /** Pushes a secondary DIALOG or DRAWER scene onto the active editor's scene stack (`action.open-dialog`/`open-drawer`). */
    fun openScene(sceneId: String, locale: String = "zh-CN") {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        val scene = desc.document.scenes.firstOrNull { it.sceneId == sceneId } ?: return
        if (editor.sceneStack.any { it.sceneId == sceneId }) return
        val canWrite = !editor.readOnlyView &&
            (if (editor.recordId == null) desc.capabilities.canCreate else desc.capabilities.canEdit)
        val items = MobileFormLayoutFlattener.flatten(
            document = desc.document,
            values = editor.displayValues(),
            currentRecordState = editor.currentState,
            canWriteRecord = canWrite,
            locale = locale,
            sceneId = sceneId,
            readOnlyView = editor.readOnlyView
        )
        val frame = ActiveSceneFrame(
            sceneId = scene.sceneId,
            sceneName = scene.name.ifBlank { scene.code.ifBlank { scene.sceneId } },
            sceneType = scene.type,
            renderItems = items,
            snapshotValues = editor.values,
            snapshotDetailRows = editor.detailRows
        )
        _state.value = _state.value.copy(
            editor = editor.copy(sceneStack = editor.sceneStack + frame)
        )
    }

    /** Applies changes made in the top secondary scene and pops it (`action.apply`). */
    fun applyTopScene(locale: String = "zh-CN") {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        if (editor.sceneStack.isEmpty()) return
        val nextEditor = rebuildEditorRenderItems(
            desc = desc,
            editor = editor.copy(sceneStack = editor.sceneStack.dropLast(1)),
            locale = locale
        )
        _state.value = _state.value.copy(editor = nextEditor)
    }

    /** Discards changes made in the top secondary scene and restores its opening snapshot (`action.close`). */
    fun dismissTopScene(workspace: TenantWorkspaceContext?, locale: String = "zh-CN") {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        val top = editor.sceneStack.lastOrNull() ?: return
        val nextEditor = rebuildEditorRenderItems(
            desc = desc,
            editor = editor.copy(
                values = top.snapshotValues,
                detailRows = top.snapshotDetailRows,
                sceneStack = editor.sceneStack.dropLast(1)
            ),
            locale = locale
        )
        _state.value = _state.value.copy(editor = nextEditor)
        persistSafeDraftIfEditable(workspace, desc, nextEditor.values, nextEditor.detailRows, nextEditor.recordId, nextEditor.currentState)
    }

    /** Resets editable values in the active editor (`action.reset`). */
    fun resetEditorValues(workspace: TenantWorkspaceContext?, locale: String = "zh-CN") {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        if (editor.readOnlyView) return
        val defaults = linkedMapOf<String, JsonElement?>()
        for (field in desc.document.fields) {
            if (!FormValueCodec.isFieldWriteAllowed(field, editor.currentState)) {
                editor.values[field.fieldId]?.let { defaults[field.fieldId] = it }
            } else {
                field.defaultValue?.let { def ->
                    FormValueCodec.toJsonElement(field, def)?.let { defaults[field.fieldId] = it }
                }
            }
        }
        val nextEditor = rebuildEditorRenderItems(
            desc = desc,
            editor = editor.copy(
                values = defaults,
                detailRows = emptyMap(),
                mappingDrafts = emptyList(),
                validationIssues = emptyList(),
                errorMessage = null
            ),
            locale = locale
        )
        _state.value = _state.value.copy(editor = nextEditor)
        persistSafeDraftIfEditable(workspace, desc, nextEditor.values, nextEditor.detailRows, nextEditor.recordId, nextEditor.currentState)
    }

    /** Calls backend {@code POST /records/preview} for exact 38-digit formulas and reference snapshots. */
    suspend fun previewCalculations(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        locale: String = "zh-CN"
    ) {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor ?: return
        _state.value = _state.value.copy(editor = editor.copy(previewing = true))
        try {
            val payload = composePayloadValues(
                document = desc.document,
                values = editor.values,
                detailRows = editor.detailRows,
                currentState = editor.currentState,
                originalValues = editor.originalValues
            )
            val intent = buildMappingIntent(editor.mappingDrafts, editor.values, editor.detailRows)
            val preview = api.post(
                discovery = discovery,
                path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/records/preview",
                body = PreviewApplicationFormRecordCommand(
                    runtime = desc.runtimeIdentity(),
                    recordId = editor.recordId,
                    expectedVersion = editor.expectedVersion,
                    state = editor.currentState ?: FormRecordState.DRAFT,
                    values = payload,
                    referenceMappings = intent
                ),
                serializer = PreviewApplicationFormRecordCommand.serializer(),
                deserializer = ApplicationFormRecordPreviewView.serializer(),
                workspace = workspace,
                idempotent = true
            )
            val current = _state.value.editor ?: return
            val mergedValues = current.values.toMutableMap()
            preview.values.forEach { (k, v) -> mergedValues[k] = v }
            // Merge detail calculated outputs onto existing detail envelopes (preserving id/version/user inputs!)
            val mergedDetails = current.detailRows.toMutableMap()
            preview.details.forEach { (detailId, outputRows) ->
                val existingRows = current.detailRows[detailId].orEmpty()
                if (existingRows.size == outputRows.size) {
                    mergedDetails[detailId] = existingRows.mapIndexed { idx, row ->
                        val updatedRowValues = row.values.toMutableMap()
                        outputRows[idx].forEach { (k, v) -> updatedRowValues[k] = v }
                        row.copy(values = updatedRowValues)
                    }
                } else if (existingRows.isEmpty()) {
                    mergedDetails[detailId] = outputRows.mapIndexed { idx, obj ->
                        FormDetailRow.fromJsonObject(obj, fallbackClientId = generateClientRowId(detailId, idx))
                    }
                }
            }
            val nextEditor = rebuildEditorRenderItems(
                desc = desc,
                editor = current.copy(
                    previewing = false,
                    values = mergedValues,
                    detailRows = mergedDetails
                ),
                locale = locale
            )
            _state.value = _state.value.copy(editor = nextEditor)
            hydrateEditorIfNeeded(discovery, workspace, locale)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                editor = _state.value.editor?.copy(previewing = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
            )
        }
    }

    /**
     * Searches authorized reference candidates for parent or detail-row reference fields.
     * Automatically switches to `POST .../references/{relationId}/search` with `FormReferenceSearchContext`
     * when `field.reference.contextual == true` (matching PC Web `useRecordReferences.ts`).
     */
    suspend fun searchReferences(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        relationId: String,
        targetFieldId: String,
        keyword: String = "",
        detailId: String? = null,
        detailRowIndex: Int? = null,
        pageIndex: Int = 0,
        append: Boolean = false
    ) {
        val desc = _state.value.descriptor ?: return
        val editor = _state.value.editor
        val pageSize = FormQueryBuilder.MOBILE_DEFAULT_PAGE_SIZE
        val reqSeq = ++referenceSearchSeq
        val existingPicker = _state.value.referencePicker
        _state.value = _state.value.copy(
            referencePicker = if (append && existingPicker != null && existingPicker.relationId == relationId) {
                existingPicker.copy(loadingMore = true, loadMoreError = null)
            } else {
                ReferenceSearchUiState(
                    relationId = relationId,
                    targetFieldId = targetFieldId,
                    detailId = detailId,
                    detailRowIndex = detailRowIndex,
                    loading = true,
                    loadingMore = false,
                    keyword = keyword,
                    page = 0,
                    size = pageSize
                )
            }
        )
        try {
            val fieldDef = if (detailId != null) {
                desc.document.detailById(detailId)?.fields?.firstOrNull { it.fieldId == targetFieldId }
            } else {
                desc.document.fieldById(targetFieldId)
            }
            val reference = fieldDef?.reference
            val queryParams = mapOf(
                "keyword" to keyword,
                "page" to pageIndex.coerceAtLeast(0).toString(),
                "size" to pageSize.toString(),
                "formId" to desc.formId,
                "formVersion" to desc.formVersion.toString()
            )
            val page = if (reference?.contextual == true && editor != null) {
                val rowValues = if (detailId != null && detailRowIndex != null) {
                    editor.detailRows[detailId]?.getOrNull(detailRowIndex)?.values.orEmpty()
                } else emptyMap()
                val ctx = buildSearchContext(reference, editor.displayValues(), rowValues)
                if (!isReferenceContextReady(reference, ctx)) {
                    _state.value = _state.value.copy(
                        referencePicker = ReferenceSearchUiState(
                            relationId = relationId,
                            targetFieldId = targetFieldId,
                            detailId = detailId,
                            detailRowIndex = detailRowIndex,
                            loading = false,
                            keyword = keyword,
                            options = emptyList(),
                            errorMessage = "请先填写有效的联动条件字段，再选择关联记录"
                        )
                    )
                    return
                }
                api.post(
                    discovery = discovery,
                    path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/references/$relationId/search",
                    body = ctx,
                    serializer = FormReferenceSearchContext.serializer(),
                    deserializer = FormReferencePage.serializer(),
                    workspace = workspace,
                    queryParams = queryParams,
                    idempotent = true
                )
            } else {
                api.get(
                    discovery = discovery,
                    path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/references/$relationId",
                    deserializer = FormReferencePage.serializer(),
                    workspace = workspace,
                    queryParams = queryParams
                )
            }
            if (reqSeq != referenceSearchSeq || _state.value.referencePicker?.relationId != relationId) return
            val nextRefLabels = _state.value.resolvedReferenceLabels.toMutableMap()
            val nextFlags = _state.value.drillThroughFlags.toMutableMap()
            page.records.forEach { opt ->
                if (opt.label.isNotBlank()) {
                    nextRefLabels["$relationId:${opt.id}"] = opt.label
                    nextRefLabels["$relationId:${opt.id.lowercase()}"] = opt.label
                }
                nextFlags["$relationId:${opt.id}"] = opt.canDrillThrough
                nextFlags["$relationId:${opt.id.lowercase()}"] = opt.canDrillThrough
            }
            val mergedOptions = if (append) {
                (_state.value.referencePicker?.options.orEmpty() + page.records).distinctBy { it.id }
            } else {
                page.records
            }
            val effectiveTotal = if (append && page.records.isEmpty()) {
                mergedOptions.size.toLong()
            } else {
                maxOf(page.total, mergedOptions.size.toLong())
            }
            _state.value = _state.value.copy(
                resolvedReferenceLabels = nextRefLabels,
                drillThroughFlags = nextFlags,
                referencePicker = ReferenceSearchUiState(
                    relationId = relationId,
                    targetFieldId = targetFieldId,
                    detailId = detailId,
                    detailRowIndex = detailRowIndex,
                    loading = false,
                    loadingMore = false,
                    keyword = keyword,
                    page = page.page,
                    size = page.size.takeIf { it > 0 } ?: pageSize,
                    total = effectiveTotal,
                    options = mergedOptions,
                    errorMessage = null,
                    loadMoreError = null
                )
            )
        } catch (ex: Exception) {
            if (reqSeq != referenceSearchSeq || _state.value.referencePicker?.relationId != relationId) return
            _state.value = _state.value.copy(
                referencePicker = if (append) {
                    _state.value.referencePicker?.copy(
                        loadingMore = false,
                        loadMoreError = api.formatError(ex, MobileErrorContext.LOAD_MORE)
                    )
                } else {
                    _state.value.referencePicker?.copy(
                        loading = false,
                        loadingMore = false,
                        errorMessage = api.formatError(ex, MobileErrorContext.LOAD)
                    )
                }
            )
        }
    }

    /** Appends the next page of authorized reference picker candidates when scrolling near the end. */
    suspend fun loadMoreReferences(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        val picker = _state.value.referencePicker ?: return
        if (picker.loading || picker.loadingMore || !picker.hasMore) return
        searchReferences(
            discovery = discovery,
            workspace = workspace,
            relationId = picker.relationId,
            targetFieldId = picker.targetFieldId,
            keyword = picker.keyword,
            detailId = picker.detailId,
            detailRowIndex = picker.detailRowIndex,
            pageIndex = picker.page + 1,
            append = true
        )
    }

    /**
     * Searches authorized platform identity directories (`USER`, `ROLE`, `ORGANIZATION`, `TENANT`)
     * using the exact endpoints from PC Web `DomainSelectWidget` & `OrganizationSelect`.
     */
    suspend fun searchIdentityDirectory(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        kind: IdentityDirectoryKind,
        targetFieldId: String,
        keyword: String = "",
        multiple: Boolean = false,
        directory: String? = null,
        excludeAdminRoles: Boolean = true,
        detailId: String? = null,
        detailRowIndex: Int? = null,
        parentOrgId: String? = null,
        breadcrumb: List<Pair<String, String>> = emptyList()
    ) {
        val reqSeq = ++identitySearchSeq
        _state.value = _state.value.copy(
            identityPicker = IdentitySearchUiState(
                kind = kind,
                targetFieldId = targetFieldId,
                detailId = detailId,
                detailRowIndex = detailRowIndex,
                multiple = multiple,
                directory = directory,
                excludeAdminRoles = excludeAdminRoles,
                parentOrgId = parentOrgId,
                breadcrumb = breadcrumb,
                loading = true,
                keyword = keyword
            )
        )
        try {
            val options = fetchIdentityOptions(
                discovery = discovery,
                workspace = workspace,
                kind = kind,
                keyword = keyword,
                directory = directory,
                excludeAdminRoles = excludeAdminRoles,
                parentOrgId = parentOrgId
            )
            if (reqSeq != identitySearchSeq || _state.value.identityPicker?.targetFieldId != targetFieldId) return
            val nextIdLabels = _state.value.resolvedIdentityLabels.toMutableMap()
            options.forEach { opt ->
                nextIdLabels["${kind.name}:${opt.id}"] = opt.label
                nextIdLabels["${kind.name}:${opt.id.lowercase()}"] = opt.label
            }
            _state.value = _state.value.copy(
                resolvedIdentityLabels = nextIdLabels,
                identityPicker = _state.value.identityPicker?.copy(
                    loading = false,
                    options = options,
                    errorMessage = null
                )
            )
        } catch (ex: Exception) {
            if (reqSeq != identitySearchSeq || _state.value.identityPicker?.targetFieldId != targetFieldId) return
            _state.value = _state.value.copy(
                identityPicker = _state.value.identityPicker?.copy(
                    loading = false,
                    errorMessage = api.formatError(ex, MobileErrorContext.LOAD)
                )
            )
        }
    }

    /** Caches identity labels chosen by the user so display never reverts to raw UUIDs. */
    fun cacheIdentityLabels(kind: IdentityDirectoryKind, labels: Map<String, String>) {
        if (labels.isEmpty()) return
        val next = _state.value.resolvedIdentityLabels.toMutableMap()
        labels.forEach { (id, lbl) ->
            if (lbl.isNotBlank()) {
                next["${kind.name}:$id"] = lbl
                next["${kind.name}:${id.lowercase()}"] = lbl
            }
        }
        _state.value = _state.value.copy(resolvedIdentityLabels = next)
    }

    /** Uploads an attachment file via SimplePoint's standard multipart endpoint (`POST /common/object-storage/upload`). */
    suspend fun uploadAttachment(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        fieldId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<FormAttachmentItem> {
        if (bytes.isEmpty() || bytes.size > 10 * 1024 * 1024) {
            return Result.failure(IllegalArgumentException("每个附件须大于 0 字节且不超过 10 MB"))
        }
        _state.value = _state.value.copy(editor = _state.value.editor?.copy(uploadingAttachmentFieldId = fieldId))
        return try {
            val uploaded = api.uploadMultipartFile(
                discovery = discovery,
                path = "/common/object-storage/upload",
                fileName = fileName,
                mimeType = mimeType,
                bytes = bytes,
                fields = mapOf(
                    "directory" to "files/app-forms",
                    "sourceServiceName" to "simplepoint-app-form"
                ),
                deserializer = UploadedObjectView.serializer(),
                workspace = workspace
            )
            _state.value = _state.value.copy(editor = _state.value.editor?.copy(uploadingAttachmentFieldId = null))
            Result.success(
                FormAttachmentItem(
                    id = uploaded.id,
                    name = uploaded.originalFileName?.takeIf { it.isNotBlank() } ?: fileName,
                    size = uploaded.contentLength ?: bytes.size.toLong()
                )
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                editor = _state.value.editor?.copy(uploadingAttachmentFieldId = null, errorMessage = api.formatError(ex, MobileErrorContext.UPLOAD))
            )
            Result.failure(ex)
        }
    }

    /** Downloads raw binary attachment content (`GET /common/object-storage/objects/{id}/content`). */
    suspend fun downloadAttachment(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        objectId: String
    ): Result<ByteArray> = runCatching {
        api.getBytes(
            discovery = discovery,
            path = "/common/object-storage/objects/$objectId/content",
            workspace = workspace
        )
    }

    /**
     * Performs an authorized reference drill-through jump (`GET .../references/{relationId}/{recordId}`),
     * pushing the resolved target record and form onto `drillThroughStack`. Works recursively from both
     * the main editor/detail view AND inside an existing drill-through frame!
     */
    suspend fun openReferenceDetail(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        relationId: String,
        targetRecordId: String,
        locale: String = "zh-CN"
    ): Result<DrillThroughFrame> {
        val sourceDesc = _state.value.drillThroughStack.lastOrNull()?.descriptor
            ?: _state.value.descriptor
            ?: return Result.failure(IllegalStateException("页面未加载"))
        return openReferenceDetailFromDescriptor(
            discovery = discovery,
            workspace = workspace,
            sourceDesc = sourceDesc,
            relationId = relationId,
            targetRecordId = targetRecordId,
            locale = locale
        )
    }

    /** Opens an authorized reference drill-through directly from an explicit form descriptor (e.g. workflow business form snapshot). */
    suspend fun openReferenceDetailFromDescriptor(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        sourceDesc: ApplicationFormRuntimeView,
        relationId: String,
        targetRecordId: String,
        locale: String = "zh-CN"
    ): Result<DrillThroughFrame> = runCatching {
        val detail = api.get(
            discovery = discovery,
            path = "/app/runtime/applications/${sourceDesc.applicationId}/pages/${sourceDesc.pageId}/references/$relationId/$targetRecordId",
            deserializer = FormReferenceDetail.serializer(),
            workspace = workspace,
            queryParams = mapOf(
                "formId" to sourceDesc.formId,
                "formVersion" to sourceDesc.formVersion.toString()
            )
        )
        pushReadOnlyDrillFrame(discovery, workspace, detail.form, detail.record, locale)
    }

    /** Opens an inverse-relation or collection record in the drill-through detail stack. */
    suspend fun openRelatedRecordDetail(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        descriptor: ApplicationFormRuntimeView,
        record: ApplicationFormRecordView,
        locale: String = "zh-CN"
    ): Result<DrillThroughFrame> = runCatching {
        // Fetch full record detail (including detail tables & reference snapshots) when possible
        val fullRecord = runCatching {
            api.get(
                discovery = discovery,
                path = "/app/runtime/applications/${descriptor.applicationId}/pages/${descriptor.pageId}/records/${record.id}",
                deserializer = ApplicationFormRecordView.serializer(),
                workspace = workspace
            )
        }.getOrDefault(record)
        pushReadOnlyDrillFrame(discovery, workspace, descriptor, fullRecord, locale)
    }

    /** Loads the records inside a specific inverse-relation or collection tab for the active editor or drill-through frame. */
    suspend fun loadRelatedTabRecords(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        tabKey: String,
        forDrillThroughTop: Boolean = false,
        pageIndex: Int = 0,
        append: Boolean = false
    ) {
        val desc = if (forDrillThroughTop) {
            _state.value.drillThroughStack.lastOrNull()?.descriptor
        } else {
            _state.value.descriptor
        } ?: return
        val parentRecordId = if (forDrillThroughTop) {
            _state.value.drillThroughStack.lastOrNull()?.record?.id
        } else {
            _state.value.editor?.recordId
        } ?: return
        val tabs = if (forDrillThroughTop) {
            _state.value.drillThroughStack.lastOrNull()?.relatedTabs.orEmpty()
        } else {
            _state.value.editor?.relatedTabs.orEmpty()
        }
        val tab = tabs.firstOrNull { it.key == tabKey } ?: return

        fun updateTab(transform: (RelatedRecordsTabState) -> RelatedRecordsTabState) {
            if (forDrillThroughTop) {
                val stack = _state.value.drillThroughStack
                if (stack.isEmpty()) return
                val top = stack.last()
                val nextTabs = top.relatedTabs.map { if (it.key == tabKey) transform(it) else it }
                _state.value = _state.value.copy(drillThroughStack = stack.dropLast(1) + top.copy(relatedTabs = nextTabs))
            } else {
                val ed = _state.value.editor ?: return
                val nextTabs = ed.relatedTabs.map { if (it.key == tabKey) transform(it) else it }
                _state.value = _state.value.copy(editor = ed.copy(relatedTabs = nextTabs))
            }
        }

        updateTab {
            if (append) it.copy(loadingMore = true, loadMoreError = null)
            else it.copy(loading = true, loadingMore = false, errorMessage = null, loadMoreError = null)
        }
        try {
            val reqPage = pageIndex.coerceAtLeast(0)
            val pageSize = FormQueryBuilder.MOBILE_DEFAULT_PAGE_SIZE
            if (!tab.isCollection) {
                val params = mapOf(
                    "parentFormId" to desc.formId,
                    "parentFormVersion" to desc.formVersion.toString()
                )
                val basePath = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/records/$parentRecordId/relations/${tab.viewId}/records"
                val runtime = tab.runtime ?: api.get(
                    discovery = discovery,
                    path = "$basePath/runtime",
                    deserializer = FormInverseRuntimeView.serializer(),
                    workspace = workspace,
                    queryParams = params
                )
                val page = api.post(
                    discovery = discovery,
                    path = "$basePath/query",
                    body = ApplicationFormRecordPageQuery(page = reqPage, size = pageSize),
                    serializer = ApplicationFormRecordPageQuery.serializer(),
                    deserializer = ApplicationFormRecordPageView.serializer(),
                    workspace = workspace,
                    queryParams = params,
                    idempotent = true
                )
                val tabHydrated = runCatching {
                    hydrateRecordsPresentationBatch(
                        discovery = discovery,
                        workspace = workspace,
                        desc = runtime.source,
                        records = page.records,
                        existingRefLabels = if (append) tab.resolvedReferenceLabels else emptyMap(),
                        existingIdentityLabels = if (append) tab.resolvedIdentityLabels else emptyMap()
                    )
                }.getOrDefault(HydratedPresentationBatch())
                updateTab { current ->
                    val merged = if (append) (current.records + page.records).distinctBy { it.id } else page.records
                    val effectiveTotal = if (append && page.records.isEmpty()) merged.size.toLong() else maxOf(page.total, merged.size.toLong())
                    current.copy(
                        loading = false,
                        loadingMore = false,
                        page = page.page,
                        runtime = runtime,
                        records = merged,
                        resolvedReferenceLabels = (if (append) current.resolvedReferenceLabels else emptyMap()) + tabHydrated.referenceLabels,
                        resolvedIdentityLabels = (if (append) current.resolvedIdentityLabels else emptyMap()) + tabHydrated.identityLabels,
                        resolvedLiveValues = (if (append) current.resolvedLiveValues else emptyMap()) + tabHydrated.liveValues,
                        total = effectiveTotal,
                        errorMessage = null,
                        loadMoreError = null
                    )
                }
            } else {
                val params = mapOf(
                    "formId" to desc.formId,
                    "formVersion" to desc.formVersion.toString(),
                    "inverse" to tab.inverse.toString(),
                    "candidates" to "false"
                )
                val page = api.post(
                    discovery = discovery,
                    path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/records/$parentRecordId/collections/${tab.viewId}/query",
                    body = ApplicationFormRecordPageQuery(page = reqPage, size = pageSize),
                    serializer = ApplicationFormRecordPageQuery.serializer(),
                    deserializer = ApplicationFormRecordPageView.serializer(),
                    workspace = workspace,
                    queryParams = params,
                    idempotent = true
                )
                updateTab { current ->
                    val merged = if (append) (current.records + page.records).distinctBy { it.id } else page.records
                    val effectiveTotal = if (append && page.records.isEmpty()) merged.size.toLong() else maxOf(page.total, merged.size.toLong())
                    current.copy(
                        loading = false,
                        loadingMore = false,
                        page = page.page,
                        records = merged,
                        total = effectiveTotal,
                        errorMessage = null,
                        loadMoreError = null
                    )
                }
            }
        } catch (ex: Exception) {
            updateTab {
                if (append) it.copy(loadingMore = false, loadMoreError = api.formatError(ex, MobileErrorContext.LOAD_MORE))
                else it.copy(loading = false, loadingMore = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
            }
        }
    }

    /** Appends the next page of records inside an active inverse-relation or collection tab. */
    suspend fun loadMoreRelatedTabRecords(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        tabKey: String,
        forDrillThroughTop: Boolean = false
    ) {
        val tabs = if (forDrillThroughTop) {
            _state.value.drillThroughStack.lastOrNull()?.relatedTabs.orEmpty()
        } else {
            _state.value.editor?.relatedTabs.orEmpty()
        }
        val tab = tabs.firstOrNull { it.key == tabKey } ?: return
        if (tab.loading || tab.loadingMore || !tab.hasMore) return
        loadRelatedTabRecords(
            discovery = discovery,
            workspace = workspace,
            tabKey = tabKey,
            forDrillThroughTop = forDrillThroughTop,
            pageIndex = tab.page + 1,
            append = true
        )
    }

    /** Loads submission/approval history for the active persisted record (matching PC Web `SubmissionHistory`). */
    private suspend fun loadRecordSubmissions(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        desc: ApplicationFormRuntimeView,
        recordId: String
    ) {
        if (_state.value.editor?.recordId != recordId) return
        _state.value = _state.value.copy(editor = _state.value.editor?.copy(submissionsLoading = true))
        val rows = runCatching {
            api.get(
                discovery = discovery,
                path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/records/$recordId/submissions",
                deserializer = AppRecordSubmissionPage.serializer(),
                workspace = workspace,
                queryParams = mapOf("page" to "0", "size" to "20")
            ).content
        }.getOrDefault(emptyList())
        if (_state.value.editor?.recordId != recordId) return
        _state.value = _state.value.copy(
            editor = _state.value.editor?.copy(submissionsLoading = false, submissions = rows)
        )
    }

    /** Retries a failed/attention submission receipt (`POST .../submissions/{id}/retry`). */
    suspend fun retryRecordSubmission(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        submissionId: String
    ): Result<Unit> {
        val desc = _state.value.descriptor ?: return Result.failure(IllegalStateException("页面未加载"))
        val recordId = _state.value.editor?.recordId ?: return Result.failure(IllegalStateException("记录未加载"))
        return runCatching {
            api.postEmpty(
                discovery = discovery,
                path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/submissions/$submissionId/retry",
                deserializer = JsonElement.serializer(),
                workspace = workspace,
                idempotent = true
            )
            loadRecordSubmissions(discovery, workspace, desc, recordId)
        }
    }

    /** Opens the approval workflow start sheet (`capabilities.canStartProcess`) mirroring Web `SubmissionDialog`. */
    suspend fun openWorkflowSubmission(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        record: ApplicationFormRecordView
    ) {
        val desc = _state.value.descriptor ?: return
        if (!desc.capabilities.canStartProcess) return
        _state.value = _state.value.copy(
            submissionSheet = WorkflowSubmissionSheetState(record = record, loading = true)
        )
        try {
            val defs = api.get(
                discovery = discovery,
                path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/submissions/definitions",
                deserializer = ApplicationFormWorkflowDefinitions.serializer(),
                workspace = workspace,
                queryParams = mapOf("page" to "0", "size" to "20")
            )
            if (defs.content.size == 1) {
                selectWorkflowSubmissionDefinition(discovery, workspace, defs.content.first(), defs.content)
            } else {
                _state.value = _state.value.copy(
                    submissionSheet = _state.value.submissionSheet?.copy(
                        loading = false,
                        definitions = defs.content,
                        errorMessage = if (defs.content.isEmpty()) "当前表单没有可用的已发布审批流程" else null
                    )
                )
            }
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                submissionSheet = _state.value.submissionSheet?.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
            )
        }
    }

    suspend fun selectWorkflowSubmissionDefinition(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        definition: FormWorkflowDefinitionSummary,
        allDefinitions: List<FormWorkflowDefinitionSummary> = _state.value.submissionSheet?.definitions.orEmpty()
    ) {
        val desc = _state.value.descriptor ?: return
        val currentSheet = _state.value.submissionSheet ?: return
        _state.value = _state.value.copy(
            submissionSheet = currentSheet.copy(
                loading = true,
                definitions = allDefinitions,
                selectedDefinition = definition,
                errorMessage = null
            )
        )
        try {
            val prep = api.get(
                discovery = discovery,
                path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/submissions/preparation",
                deserializer = ApplicationFormSubmissionPreparation.serializer(),
                workspace = workspace,
                queryParams = mapOf(
                    "definitionId" to definition.id,
                    "definitionVersion" to definition.version.toString()
                )
            )
            val seededVars = linkedMapOf<String, JsonElement?>()
            prep.variables.forEach { v ->
                if (v.defaultValue != null && v.defaultValue !is JsonNull) {
                    seededVars[v.name] = v.defaultValue
                }
            }
            prep.values.forEach { (k, v) ->
                if (v !is JsonNull) seededVars[k] = v
            }
            _state.value = _state.value.copy(
                submissionSheet = _state.value.submissionSheet?.copy(
                    loading = false,
                    preparation = prep,
                    title = prep.title.ifBlank { "${desc.formName.ifBlank { desc.pageName }}审批" },
                    variables = seededVars,
                    ccUserIds = prep.ccUserIds,
                    errorMessage = null
                )
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                submissionSheet = _state.value.submissionSheet?.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
            )
        }
    }

    fun updateWorkflowSubmissionTitle(title: String) {
        _state.value = _state.value.copy(
            submissionSheet = _state.value.submissionSheet?.copy(title = title)
        )
    }

    fun updateWorkflowSubmissionVariable(name: String, value: JsonElement?) {
        val current = _state.value.submissionSheet ?: return
        val nextVars = current.variables.toMutableMap().apply {
            if (value == null || value is JsonNull) remove(name) else put(name, value)
        }
        _state.value = _state.value.copy(
            submissionSheet = current.copy(variables = nextVars, errorMessage = null)
        )
    }

    fun updateWorkflowSubmissionCcUsers(ccUserIds: List<String>) {
        val current = _state.value.submissionSheet ?: return
        _state.value = _state.value.copy(
            submissionSheet = current.copy(ccUserIds = ccUserIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct())
        )
    }

    suspend fun submitWorkflowApproval(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        idempotencyKey: String = "mob-sub-${Sha256Pkce.randomUrlSafeToken(16)}"
    ): Result<ApplicationFormSubmissionView> {
        val desc = _state.value.descriptor ?: return Result.failure(IllegalStateException("页面未加载"))
        val sheet = _state.value.submissionSheet ?: return Result.failure(IllegalStateException("审批弹窗未打开"))
        val prep = sheet.preparation ?: return Result.failure(IllegalStateException("审批流程尚未准备完成"))
        val cleanTitle = sheet.title.trim()
        if (cleanTitle.isEmpty()) {
            _state.value = _state.value.copy(submissionSheet = sheet.copy(errorMessage = "请填写审批事项标题"))
            return Result.failure(IllegalArgumentException("请填写审批事项标题"))
        }
        val missingVar = prep.variables.firstOrNull { v ->
            v.required && org.simplepoint.mobile.form.FormConditionEngine.isEmptyValue(sheet.variables[v.name])
        }
        if (missingVar != null) {
            val msg = "请填写${missingVar.label.ifBlank { missingVar.name }}"
            _state.value = _state.value.copy(submissionSheet = sheet.copy(errorMessage = msg))
            return Result.failure(IllegalArgumentException(msg))
        }
        val effectiveVars = linkedMapOf<String, JsonElement>()
        sheet.variables.forEach { (k, v) ->
            if (v == null || v is JsonNull) return@forEach
            val varDef = prep.variables.firstOrNull { it.name == k }
            val normalized = normalizeSubmissionVariableValue(varDef?.type, v) ?: return@forEach
            effectiveVars[k] = normalized
        }
        _state.value = _state.value.copy(submissionSheet = sheet.copy(submitting = true, errorMessage = null))
        return try {
            val result = api.post(
                discovery = discovery,
                path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/submissions",
                body = SubmitApplicationFormCommand(
                    runtime = prep.form.runtimeIdentity(),
                    idempotencyKey = idempotencyKey,
                    recordId = sheet.record.id,
                    expectedVersion = sheet.record.version,
                    definitionId = prep.definitionId,
                    definitionVersion = prep.definitionVersion,
                    previousSubmissionId = prep.previousSubmissionId,
                    title = cleanTitle,
                    values = emptyMap(),
                    variables = effectiveVars,
                    ccUserIds = sheet.ccUserIds
                ),
                serializer = SubmitApplicationFormCommand.serializer(),
                deserializer = ApplicationFormSubmissionView.serializer(),
                workspace = workspace,
                idempotent = true
            )
            _state.value = _state.value.copy(
                submissionSheet = _state.value.submissionSheet?.copy(
                    submitting = false,
                    accepted = result,
                    errorMessage = null
                )
            )
            loadRecords(discovery, workspace)
            Result.success(result)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                submissionSheet = _state.value.submissionSheet?.copy(submitting = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            )
            Result.failure(ex)
        }
    }

    /** Validates and persists the active form record with optimistic locking, detail envelopes, and mapping intents. */
    suspend fun saveOrSubmit(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        targetState: FormRecordState,
        locale: String = "zh-CN",
        idempotencyKey: String = "mob-app-${Sha256Pkce.randomUrlSafeToken(16)}"
    ): Result<ApplicationFormRecordMutationView> {
        val desc = _state.value.descriptor
            ?: return Result.failure(IllegalStateException("页面尚未加载"))
        val editor = _state.value.editor
            ?: return Result.failure(IllegalStateException("编辑器未打开"))
        if (editor.submitting) {
            return Result.failure(IllegalStateException("正在提交中，请勿重复操作"))
        }

        val issues = FormValidationEngine.validateRecordWithEnvelopes(
            document = desc.document,
            values = editor.values,
            detailRows = editor.detailRows,
            currentRecordState = editor.currentState,
            targetState = targetState,
            canWriteRecord = !editor.readOnlyView,
            locale = locale
        )
        if (issues.isNotEmpty()) {
            _state.value = _state.value.copy(
                editor = editor.copy(
                    validationIssues = issues,
                    errorMessage = issues.first().message
                )
            )
            return Result.failure(IllegalArgumentException(issues.first().message))
        }

        _state.value = _state.value.copy(
            editor = editor.copy(submitting = true, validationIssues = emptyList(), errorMessage = null)
        )
        return try {
            val payload = composePayloadValues(
                document = desc.document,
                values = editor.values,
                detailRows = editor.detailRows,
                currentState = editor.currentState,
                originalValues = editor.originalValues
            )
            val intent = buildMappingIntent(editor.mappingDrafts, editor.values, editor.detailRows)
            val result = if (editor.recordId == null) {
                api.post(
                    discovery = discovery,
                    path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/records",
                    body = CreateApplicationFormRecordCommand(
                        runtime = desc.runtimeIdentity(),
                        idempotencyKey = idempotencyKey,
                        state = targetState,
                        values = payload,
                        referenceMappings = intent
                    ),
                    serializer = CreateApplicationFormRecordCommand.serializer(),
                    deserializer = ApplicationFormRecordMutationView.serializer(),
                    workspace = workspace,
                    idempotent = true
                )
            } else {
                api.put(
                    discovery = discovery,
                    path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/records/${editor.recordId}",
                    body = UpdateApplicationFormRecordCommand(
                        runtime = desc.runtimeIdentity(),
                        expectedVersion = editor.expectedVersion ?: 0L,
                        idempotencyKey = idempotencyKey,
                        state = targetState,
                        values = payload,
                        referenceMappings = intent
                    ),
                    serializer = UpdateApplicationFormRecordCommand.serializer(),
                    deserializer = ApplicationFormRecordMutationView.serializer(),
                    workspace = workspace,
                    idempotent = true
                )
            }
            workspace.tenantId?.let { tid ->
                draftStore.deleteDraft(workspace.serverId, tid, desc.pageId, editor.recordId)
            }
            _state.value = _state.value.copy(editor = null, referencePicker = null, identityPicker = null)
            loadRecords(discovery, workspace)
            Result.success(result)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                editor = _state.value.editor?.copy(submitting = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            )
            Result.failure(ex)
        }
    }

    suspend fun deleteRecord(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        record: ApplicationFormRecordView,
        idempotencyKey: String = "mob-del-${Sha256Pkce.randomUrlSafeToken(16)}"
    ): Result<Unit> {
        val desc = _state.value.descriptor ?: return Result.failure(IllegalStateException("页面未加载"))
        return runCatching {
            val path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/records/${record.id}" +
                "?expectedVersion=${record.version}&formId=${desc.formId}&formVersion=${desc.formVersion}&idempotencyKey=$idempotencyKey"
            api.delete(discovery = discovery, path = path, workspace = workspace)
            if (_state.value.editor?.recordId == record.id) {
                _state.value = _state.value.copy(editor = null)
            }
            loadRecords(discovery, workspace)
        }
    }

    // -------------------------------------------------------------------------
    // Internal Hydration, Envelope & Projection Helpers
    // -------------------------------------------------------------------------

    private fun unpackRecordValues(
        document: ApplicationFormRuntimeDocument,
        record: ApplicationFormRecordView
    ): Pair<Map<String, JsonElement?>, Map<String, List<FormDetailRow>>> {
        val values = linkedMapOf<String, JsonElement?>()
        val details = linkedMapOf<String, List<FormDetailRow>>()
        record.values.forEach { (k, v) ->
            if (document.detailById(k) != null && v is JsonArray) {
                details[k] = v.mapIndexedNotNull { idx, el ->
                    (el as? JsonObject)?.let {
                        FormDetailRow.fromJsonObject(it, fallbackClientId = generateClientRowId(k, idx))
                    }
                }
            } else {
                values[k] = v
            }
        }
        return values to details
    }

    private fun rebuildEditorRenderItems(
        desc: ApplicationFormRuntimeView,
        editor: AppRecordEditorState,
        locale: String
    ): AppRecordEditorState {
        val canWrite = !editor.readOnlyView &&
            (if (editor.recordId == null) desc.capabilities.canCreate else desc.capabilities.canEdit)
        val displayVals = editor.displayValues()
        val mainItems = MobileFormLayoutFlattener.flatten(
            document = desc.document,
            values = displayVals,
            currentRecordState = editor.currentState,
            canWriteRecord = canWrite,
            locale = locale,
            sceneId = desc.sceneId,
            readOnlyView = editor.readOnlyView
        )
        val updatedStack = editor.sceneStack.map { frame ->
            frame.copy(
                renderItems = MobileFormLayoutFlattener.flatten(
                    document = desc.document,
                    values = displayVals,
                    currentRecordState = editor.currentState,
                    canWriteRecord = canWrite,
                    locale = locale,
                    sceneId = frame.sceneId,
                    readOnlyView = editor.readOnlyView
                )
            )
        }
        return editor.copy(renderItems = mainItems, sceneStack = updatedStack)
    }

    /**
     * Composes the backend write/preview payload matching PC Web `recordTableModel.ts` + `Detail/payload.ts`:
     * - Omits unknown, read-only component, non-writable, calculated, SERVER_SNAPSHOT, LIVE, and
     *   generatedSerialNumber parent fields (so server-enforced auto-fill & anti-spoofing work cleanly);
     * - Normalizes typed values (blank non-text -> null, JSON objects/arrays -> lossless JSON string);
     * - On updates (`originalValues != null`), omits unchanged values (preserving masked `"***"` fields)
     *   and sends explicit `JsonNull` when an editable previously-non-null field is cleared;
     * - Wraps detail rows in canonical `{"id", "version", "values": {...}}` envelopes (omitting id/version
     *   on new rows and stripping read-only/non-writable detail columns).
     */
    private fun composePayloadValues(
        document: ApplicationFormRuntimeDocument,
        values: Map<String, JsonElement?>,
        detailRows: Map<String, List<FormDetailRow>>,
        currentState: FormRecordState?,
        originalValues: Map<String, JsonElement?>? = null
    ): Map<String, JsonElement> {
        val out = linkedMapOf<String, JsonElement>()
        val fieldsById = document.fields.associateBy { it.fieldId }
        val (editableParentIds, editableDetailIds) = computeEditableIds(document, currentState)

        for (field in document.fields) {
            if (field.fieldId !in editableParentIds) continue
            val rawVal = values[field.fieldId]
            val normalized = normalizePayloadValue(field, rawVal)
            if (originalValues == null) {
                if (normalized != null) {
                    out[field.fieldId] = normalized
                }
            } else {
                val origNorm = normalizePayloadValue(field, originalValues[field.fieldId])
                if (normalized == null && origNorm == null) continue
                if (normalized == origNorm) continue
                out[field.fieldId] = normalized ?: JsonNull
            }
        }

        detailRows.forEach { (detailId, rows) ->
            val detailDef = document.detailById(detailId) ?: return@forEach
            if (detailId !in editableDetailIds) return@forEach
            val arr = JsonArray(rows.map { row ->
                val rowState = if (row.id == null) null else currentState
                val filteredValues = linkedMapOf<String, JsonElement>()
                for (df in detailDef.fields) {
                    if (df.fieldId in detailDef.readOnlyFieldIds) continue
                    if (!FormValueCodec.isFieldWriteAllowed(df, rowState)) continue
                    if (!row.values.containsKey(df.fieldId)) continue
                    val norm = normalizePayloadValue(df, row.values[df.fieldId])
                    if (row.id == null && norm == null) continue
                    filteredValues[df.fieldId] = norm ?: JsonNull
                }
                val envelope = linkedMapOf<String, JsonElement>()
                if (row.id != null) {
                    envelope["id"] = JsonPrimitive(row.id)
                    envelope["version"] = JsonPrimitive(row.version ?: 0L)
                }
                envelope["values"] = JsonObject(filteredValues)
                JsonObject(envelope)
            })
            out[detailId] = arr
        }
        return out
    }

    private fun computeEditableIds(
        document: ApplicationFormRuntimeDocument,
        currentState: FormRecordState?
    ): Pair<Set<String>, Set<String>> {
        val fieldsById = document.fields.associateBy { it.fieldId }
        val scenesWithRoots = document.scenes.mapNotNull { it.root }
        if (scenesWithRoots.isEmpty()) {
            val editableFields = document.fields
                .filter { FormValueCodec.isFieldWriteAllowed(it, currentState) }
                .map { it.fieldId }
                .toSet()
            val editableDetails = document.details.map { it.detailId }.toSet()
            return editableFields to editableDetails
        }
        val editableFields = linkedSetOf<String>()
        val editableDetails = linkedSetOf<String>()
        fun visit(node: FormComponentDefinition, parentReadOnly: Boolean) {
            val readOnly = parentReadOnly || node.readOnly
            if (node.componentType == "data.detail" && !readOnly) {
                node.properties["detailId"]?.value?.takeIf { it.isNotBlank() }?.let { editableDetails.add(it) }
            }
            val fid = node.fieldId
            if (!fid.isNullOrBlank() && !readOnly) {
                val field = fieldsById[fid]
                if (field != null && FormValueCodec.isFieldWriteAllowed(field, currentState)) {
                    editableFields.add(fid)
                }
            }
            node.children.forEach { visit(it, readOnly) }
        }
        scenesWithRoots.forEach { visit(it, false) }
        return editableFields to editableDetails
    }

    private fun normalizePayloadValue(
        field: ApplicationFormRuntimeFieldDefinition,
        raw: JsonElement?
    ): JsonElement? {
        if (raw == null || raw is JsonNull) return null
        return when (field.type) {
            FormFieldType.STRING, FormFieldType.TEXT -> {
                if (raw is JsonPrimitive && raw.isString && raw.content.isEmpty()) null else raw
            }
            FormFieldType.JSON -> {
                when (raw) {
                    is JsonPrimitive -> {
                        val text = raw.contentOrNull?.trim().orEmpty()
                        if (text.isEmpty()) null else JsonPrimitive(text)
                    }
                    is JsonObject, is JsonArray -> JsonPrimitive(raw.toString())
                }
            }
            FormFieldType.INT32 -> {
                val text = (raw as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (text.isEmpty()) null else text.toIntOrNull()?.let { JsonPrimitive(it) } ?: raw
            }
            FormFieldType.BOOLEAN -> {
                val prim = raw as? JsonPrimitive ?: return raw
                val boolVal = prim.booleanOrNull ?: prim.contentOrNull?.trim()?.lowercase()?.toBooleanStrictOrNull()
                if (prim.isString && prim.content.trim().isEmpty()) null else boolVal?.let { JsonPrimitive(it) } ?: raw
            }
            FormFieldType.INT64,
            FormFieldType.DECIMAL,
            FormFieldType.DATE,
            FormFieldType.TIME,
            FormFieldType.DATETIME,
            FormFieldType.UUID -> {
                val prim = raw as? JsonPrimitive ?: return raw
                if (prim.isString && prim.content.trim().isEmpty()) null else raw
            }
        }
    }

    private fun normalizeSubmissionVariableValue(type: String?, raw: JsonElement): JsonElement? {
        val prim = raw as? JsonPrimitive ?: return raw
        val trimmed = prim.contentOrNull?.trim().orEmpty()
        return when (type?.uppercase()) {
            "INTEGER", "INT", "INT32", "INT64", "LONG" -> {
                if (trimmed.isEmpty()) null else trimmed.toLongOrNull()?.let { JsonPrimitive(it) } ?: raw
            }
            "NUMBER", "DECIMAL", "DOUBLE" -> {
                if (trimmed.isEmpty()) null else trimmed.toDoubleOrNull()?.let { JsonPrimitive(it) } ?: raw
            }
            "BOOLEAN" -> {
                if (trimmed.isEmpty()) null else (prim.booleanOrNull ?: trimmed.lowercase().toBooleanStrictOrNull())?.let { JsonPrimitive(it) } ?: raw
            }
            else -> if (prim.isString && trimmed.isEmpty()) null else raw
        }
    }

    private data class HydratedPresentationBatch(
        val referenceLabels: Map<String, String> = emptyMap(),
        val drillThroughFlags: Map<String, Boolean> = emptyMap(),
        val identityLabels: Map<String, String> = emptyMap(),
        val liveValues: Map<String, JsonElement?> = emptyMap()
    )

    private data class LiveBatchHydration(
        val liveValues: Map<String, JsonElement?> = emptyMap(),
        val identityLabels: Map<String, String> = emptyMap()
    )

    private fun indexIdentityLabelsFromValueLabels(
        document: ApplicationFormRuntimeDocument,
        values: Map<String, JsonElement?>,
        valueLabels: Map<String, FormRecordReferenceLabel>
    ): Map<String, String> {
        if (valueLabels.isEmpty()) return emptyMap()
        val fieldComponents = MobileFormLayoutFlattener.indexFieldComponents(document)
        val out = linkedMapOf<String, String>()
        valueLabels.forEach { (fieldId, labelObj) ->
            val lbl = labelObj.label?.trim().orEmpty()
            if (lbl.isEmpty()) return@forEach
            val field = document.fieldById(fieldId) ?: return@forEach
            val comp = fieldComponents[fieldId] ?: return@forEach
            val kind = IdentityDirectoryCodec.kindForComponent(comp.componentType) ?: return@forEach
            val multi = IdentityDirectoryCodec.isMultiple(field, comp)
            if (multi) return@forEach
            val rawId = labelObj.id?.trim()?.takeIf { it.isNotEmpty() }
                ?: (values[fieldId] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (rawId.isNotEmpty() && rawId != "***") {
                out["${kind.name}:$rawId"] = lbl
                out["${kind.name}:${rawId.lowercase()}"] = lbl
            }
        }
        return out
    }

    private fun extractLiveValueLabels(
        document: ApplicationFormRuntimeDocument,
        values: Map<String, JsonElement?>,
        liveByKey: Map<String, FormReferenceLiveView>
    ): Pair<Map<String, String>, Map<String, String>> {
        val fieldLabels = linkedMapOf<String, String>()
        val identityLabels = linkedMapOf<String, String>()
        val fieldComponents = MobileFormLayoutFlattener.indexFieldComponents(document)
        for (source in document.fields) {
            val ref = source.reference ?: continue
            val liveMaps = ref.mappings.filter { it.mode == "LIVE" }
            if (liveMaps.isEmpty()) continue
            val targetId = (values[source.fieldId] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (targetId.isEmpty()) continue
            val liveRow = liveByKey["${ref.relationId}:$targetId"]
                ?: liveByKey["${ref.relationId}:${targetId.lowercase()}"]
                ?: continue
            liveMaps.forEach { m ->
                val dest = document.fieldById(m.destinationFieldId) ?: return@forEach
                if (dest.referenceValueMode != "LIVE") return@forEach
                val labelObj = liveRow.valueLabels[dest.fieldId] ?: return@forEach
                val lbl = labelObj.label?.trim().orEmpty()
                if (lbl.isEmpty()) return@forEach
                fieldLabels[dest.fieldId] = lbl
                val comp = fieldComponents[dest.fieldId]
                val kind = comp?.let { IdentityDirectoryCodec.kindForComponent(it.componentType) }
                if (kind != null && !IdentityDirectoryCodec.isMultiple(dest, comp)) {
                    val rawId = labelObj.id?.trim()?.takeIf { it.isNotEmpty() }
                        ?: (values[dest.fieldId] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (rawId.isNotEmpty() && rawId != "***") {
                        identityLabels["${kind.name}:$rawId"] = lbl
                        identityLabels["${kind.name}:${rawId.lowercase()}"] = lbl
                    }
                }
            }
        }
        return fieldLabels to identityLabels
    }

    private suspend fun hydrateRecordsPresentationBatch(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        desc: ApplicationFormRuntimeView,
        records: List<ApplicationFormRecordView>,
        existingRefLabels: Map<String, String>,
        existingIdentityLabels: Map<String, String>
    ): HydratedPresentationBatch {
        if (records.isEmpty()) return HydratedPresentationBatch()
        val refIdsByRelation = linkedMapOf<String, MutableSet<String>>()
        val liveIdsByRelation = linkedMapOf<String, MutableSet<String>>()
        val identityIdsByKey = linkedMapOf<Triple<IdentityDirectoryKind, String?, Boolean>, MutableSet<String>>()
        val fieldComponents = MobileFormLayoutFlattener.indexFieldComponents(desc.document)
        val seedIdentityLabels = linkedMapOf<String, String>()

        for (rec in records) {
            seedIdentityLabels.putAll(indexIdentityLabelsFromValueLabels(desc.document, rec.values, rec.valueLabels))
            for (field in desc.document.fields) {
                val raw = rec.values[field.fieldId]
                if (raw == null || raw is JsonNull) continue
                val ref = field.reference
                if (ref != null) {
                    val targetId = (raw as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (targetId.isNotEmpty() && targetId != "***" && uuidRegex.matches(targetId)) {
                        val normalizedKey = "${ref.relationId}:${targetId.lowercase()}"
                        if (!existingRefLabels.containsKey("${ref.relationId}:$targetId") &&
                            !existingRefLabels.containsKey(normalizedKey)
                        ) {
                            refIdsByRelation.getOrPut(ref.relationId) { linkedSetOf() }.add(targetId)
                        }
                        if (ref.hasLiveMappings()) {
                            liveIdsByRelation.getOrPut(ref.relationId) { linkedSetOf() }.add(targetId)
                        }
                    }
                }
                val comp = fieldComponents[field.fieldId]
                val idKind = comp?.let { IdentityDirectoryCodec.kindForComponent(it.componentType) }
                if (idKind != null && rec.valueLabels[field.fieldId]?.label.isNullOrBlank()) {
                    val multi = IdentityDirectoryCodec.isMultiple(field, comp)
                    val ids = IdentityDirectoryCodec.parseIds(raw, multi)
                    val dir = comp.properties["directory"]?.value
                    val excludeAdmin = comp.properties["excludeAdminRoles"]?.value != "false"
                    ids.forEach { id ->
                        if (!existingIdentityLabels.containsKey("${idKind.name}:$id") &&
                            !existingIdentityLabels.containsKey("${idKind.name}:${id.lowercase()}") &&
                            !seedIdentityLabels.containsKey("${idKind.name}:$id") &&
                            !seedIdentityLabels.containsKey("${idKind.name}:${id.lowercase()}")
                        ) {
                            identityIdsByKey.getOrPut(Triple(idKind, dir, excludeAdmin)) { linkedSetOf() }.add(id)
                        }
                    }
                }
            }
        }

        return coroutineScope {
            val refsDeferred = async { resolveReferenceBatches(discovery, workspace, desc, refIdsByRelation) }
            val idsDeferred = async { resolveIdentityBatches(discovery, workspace, identityIdsByKey) }
            val liveDeferred = async { resolveLiveBatchesForDocument(discovery, workspace, desc, liveIdsByRelation) }
            val (resolvedRefs, resolvedFlags) = refsDeferred.await()
            val resolvedIds = idsDeferred.await()
            val liveHydration = liveDeferred.await()

            val knownIdLabels = existingIdentityLabels + seedIdentityLabels + resolvedIds + liveHydration.identityLabels
            val knownRefLabels = existingRefLabels + resolvedRefs

            // Second-pass fallback: resolve any LIVE destination values whose identity/reference labels
            // were not returned by server `valueLabels` (e.g. older server or chained reference).
            val postLiveRefIds = linkedMapOf<String, MutableSet<String>>()
            val postLiveIdIds = linkedMapOf<Triple<IdentityDirectoryKind, String?, Boolean>, MutableSet<String>>()
            for (source in desc.document.fields) {
                val ref = source.reference ?: continue
                val liveMaps = ref.mappings.filter { it.mode == "LIVE" }
                if (liveMaps.isEmpty()) continue
                val targetIds = liveIdsByRelation[ref.relationId].orEmpty()
                for (targetId in targetIds) {
                    for (m in liveMaps) {
                        val dest = desc.document.fieldById(m.destinationFieldId) ?: continue
                        if (dest.referenceValueMode != "LIVE") continue
                        val liveEl = liveHydration.liveValues["${ref.relationId}:${targetId.lowercase()}:${dest.fieldId}"]
                            ?: continue
                        val destRef = dest.reference
                        if (destRef != null) {
                            val tid = (liveEl as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                            if (tid.isNotEmpty() && tid != "***" && uuidRegex.matches(tid) &&
                                !knownRefLabels.containsKey("${destRef.relationId}:$tid") &&
                                !knownRefLabels.containsKey("${destRef.relationId}:${tid.lowercase()}")
                            ) {
                                postLiveRefIds.getOrPut(destRef.relationId) { linkedSetOf() }.add(tid)
                            }
                        }
                        val comp = fieldComponents[dest.fieldId]
                        val idKind = comp?.let { IdentityDirectoryCodec.kindForComponent(it.componentType) }
                        if (idKind != null) {
                            val multi = IdentityDirectoryCodec.isMultiple(dest, comp)
                            val dir = comp.properties["directory"]?.value
                            val excludeAdmin = comp.properties["excludeAdminRoles"]?.value != "false"
                            IdentityDirectoryCodec.parseIds(liveEl, multi).forEach { id ->
                                if (!knownIdLabels.containsKey("${idKind.name}:$id") &&
                                    !knownIdLabels.containsKey("${idKind.name}:${id.lowercase()}")
                                ) {
                                    postLiveIdIds.getOrPut(Triple(idKind, dir, excludeAdmin)) { linkedSetOf() }.add(id)
                                }
                            }
                        }
                    }
                }
            }
            val (extraRefs, extraFlags, extraIds) = if (postLiveRefIds.isNotEmpty() || postLiveIdIds.isNotEmpty()) {
                val rD = async { resolveReferenceBatches(discovery, workspace, desc, postLiveRefIds) }
                val iD = async { resolveIdentityBatches(discovery, workspace, postLiveIdIds) }
                val (r, f) = rD.await()
                Triple(r, f, iD.await())
            } else Triple(emptyMap(), emptyMap(), emptyMap())

            HydratedPresentationBatch(
                referenceLabels = resolvedRefs + extraRefs,
                drillThroughFlags = resolvedFlags + extraFlags,
                identityLabels = seedIdentityLabels + resolvedIds + liveHydration.identityLabels + extraIds,
                liveValues = liveHydration.liveValues
            )
        }
    }

    private suspend fun resolveLiveBatchesForDocument(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        desc: ApplicationFormRuntimeView,
        liveIdsByRelation: Map<String, Set<String>>
    ): LiveBatchHydration {
        if (liveIdsByRelation.isEmpty()) return LiveBatchHydration()
        val liveByKey = fetchLiveReferenceViews(discovery, workspace, desc, liveIdsByRelation)
        if (liveByKey.isEmpty()) return LiveBatchHydration()
        val out = linkedMapOf<String, JsonElement?>()
        val idLabels = linkedMapOf<String, String>()
        val fieldComponents = MobileFormLayoutFlattener.indexFieldComponents(desc.document)
        for (source in desc.document.fields) {
            val ref = source.reference ?: continue
            val liveMaps = ref.mappings.filter { it.mode == "LIVE" }
            if (liveMaps.isEmpty()) continue
            val targetIds = liveIdsByRelation[ref.relationId].orEmpty()
            for (targetId in targetIds) {
                val view = liveByKey["${ref.relationId}:${targetId.lowercase()}"]
                    ?: liveByKey["${ref.relationId}:$targetId"]
                    ?: continue
                liveMaps.forEach { m ->
                    val dest = desc.document.fieldById(m.destinationFieldId) ?: return@forEach
                    if (dest.referenceValueMode == "LIVE") {
                        val el = FormValueCodec.toJsonElement(dest, view.values[dest.fieldId])
                        out["${ref.relationId}:${targetId.lowercase()}:${dest.fieldId}"] = el
                        val serverLabel = view.valueLabels[dest.fieldId]
                        val lbl = serverLabel?.label?.trim().orEmpty()
                        if (lbl.isNotEmpty()) {
                            val comp = fieldComponents[dest.fieldId]
                            val kind = comp?.let { IdentityDirectoryCodec.kindForComponent(it.componentType) }
                            if (kind != null && !IdentityDirectoryCodec.isMultiple(dest, comp)) {
                                val rawId = serverLabel?.id?.trim()?.takeIf { it.isNotEmpty() }
                                    ?: (el as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                                if (rawId.isNotEmpty() && rawId != "***") {
                                    idLabels["${kind.name}:$rawId"] = lbl
                                    idLabels["${kind.name}:${rawId.lowercase()}"] = lbl
                                }
                            }
                        }
                    }
                }
            }
        }
        return LiveBatchHydration(liveValues = out, identityLabels = idLabels)
    }

    private suspend fun fetchLiveReferenceViews(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        desc: ApplicationFormRuntimeView,
        queriesByRelation: Map<String, Set<String>>
    ): Map<String, FormReferenceLiveView> {
        if (queriesByRelation.isEmpty()) return emptyMap()
        val liveByKey = linkedMapOf<String, FormReferenceLiveView>()
        for ((relationId, ids) in queriesByRelation) {
            val validIds = ids.filter { uuidRegex.matches(it) }.distinct()
            validIds.chunked(100).forEach { chunk ->
                val rows = runCatching {
                    api.post(
                        discovery = discovery,
                        path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/references/$relationId/live/resolve",
                        body = FormReferenceLiveBatchQuery(desc.runtimeIdentity(), chunk),
                        serializer = FormReferenceLiveBatchQuery.serializer(),
                        deserializer = ListSerializer(FormReferenceLiveView.serializer()),
                        workspace = workspace,
                        idempotent = true
                    )
                }.getOrNull().orEmpty()
                rows.forEach { view ->
                    val tid = view.targetRecordId ?: return@forEach
                    liveByKey["$relationId:$tid"] = view
                    liveByKey["$relationId:${tid.lowercase()}"] = view
                }
            }
        }
        return liveByKey
    }

    private suspend fun hydrateEditorRelationsAndLabels(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        desc: ApplicationFormRuntimeView,
        record: ApplicationFormRecordView,
        values: Map<String, JsonElement?>,
        details: Map<String, List<FormDetailRow>>,
        locale: String
    ) {
        val (refIdsByRelation, identityIdsByKey) = collectReferenceAndIdentityIds(desc.document, values, details, record.valueLabels)
        val (resolvedRefs, resolvedFlags, resolvedIds) = coroutineScope {
            val refsD = async { resolveReferenceBatches(discovery, workspace, desc, refIdsByRelation) }
            val idsD = async { resolveIdentityBatches(discovery, workspace, identityIdsByKey) }
            val (refs, flags) = refsD.await()
            Triple(refs, flags, idsD.await())
        }
        if (_state.value.editor?.recordId != record.id) return
        if (resolvedRefs.isNotEmpty() || resolvedFlags.isNotEmpty() || resolvedIds.isNotEmpty()) {
            _state.value = _state.value.copy(
                resolvedReferenceLabels = _state.value.resolvedReferenceLabels + resolvedRefs,
                drillThroughFlags = _state.value.drillThroughFlags + resolvedFlags,
                resolvedIdentityLabels = _state.value.resolvedIdentityLabels + resolvedIds
            )
        }
        hydrateLiveReferenceValues(discovery, workspace, desc, locale)
    }

    private suspend fun hydrateLiveReferenceValues(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        desc: ApplicationFormRuntimeView,
        locale: String
    ) {
        val editor = _state.value.editor ?: return
        val openingRecordId = editor.recordId
        val queriesByRelation = collectLiveQueries(desc.document, editor.values, editor.detailRows)
        if (queriesByRelation.isEmpty()) return

        val liveByKey = fetchLiveReferenceViews(discovery, workspace, desc, queriesByRelation)
        if (liveByKey.isEmpty()) return

        val current = _state.value.editor ?: return
        if (current.recordId != openingRecordId) return
        val (nextValues, nextDetails) = applyLiveReferenceViews(desc.document, current.values, current.detailRows, liveByKey)
        val (liveFieldLabels, liveIdentityLabels) = extractLiveValueLabels(desc.document, nextValues, liveByKey)

        // Build clean updated valueLabels: drop stale labels for LIVE fields and overlay fresh server labels.
        val nextValueLabels = current.valueLabels.toMutableMap()
        desc.document.fields.forEach { field ->
            if (field.referenceValueMode == "LIVE") {
                nextValueLabels.remove(field.fieldId)
            }
        }
        nextValueLabels.putAll(liveFieldLabels)

        // Second-pass fallback: hydrate any newly populated LIVE identity/reference fields lacking labels.
        val knownRefLabels = _state.value.resolvedReferenceLabels
        val knownIdLabels = _state.value.resolvedIdentityLabels + liveIdentityLabels
        val (missingRefIds, missingIdIds) = collectReferenceAndIdentityIds(
            document = desc.document,
            values = nextValues,
            details = nextDetails,
            existingLabels = nextValueLabels.mapValues { FormRecordReferenceLabel(label = it.value) },
            existingRefLabels = knownRefLabels,
            existingIdentityLabels = knownIdLabels
        )
        val (extraRefs, extraFlags, extraIds) = if (missingRefIds.isNotEmpty() || missingIdIds.isNotEmpty()) {
            coroutineScope {
                val rD = async { resolveReferenceBatches(discovery, workspace, desc, missingRefIds) }
                val iD = async { resolveIdentityBatches(discovery, workspace, missingIdIds) }
                val (r, f) = rD.await()
                Triple(r, f, iD.await())
            }
        } else Triple(emptyMap(), emptyMap(), emptyMap())

        val latestEditor = _state.value.editor ?: return
        if (latestEditor.recordId != openingRecordId) return
        val updatedEditor = rebuildEditorRenderItems(
            desc = desc,
            editor = latestEditor.copy(
                values = nextValues,
                detailRows = nextDetails,
                valueLabels = nextValueLabels
            ),
            locale = locale
        )
        _state.value = _state.value.copy(
            resolvedReferenceLabels = _state.value.resolvedReferenceLabels + extraRefs,
            drillThroughFlags = _state.value.drillThroughFlags + extraFlags,
            resolvedIdentityLabels = _state.value.resolvedIdentityLabels + liveIdentityLabels + extraIds,
            editor = updatedEditor
        )
    }

    private fun collectLiveQueries(
        document: ApplicationFormRuntimeDocument,
        values: Map<String, JsonElement?>,
        detailRows: Map<String, List<FormDetailRow>>
    ): Map<String, Set<String>> {
        val queriesByRelation = linkedMapOf<String, MutableSet<String>>()
        fun collectLive(fields: List<ApplicationFormRuntimeFieldDefinition>, row: Map<String, JsonElement?>) {
            for (source in fields) {
                val ref = source.reference ?: continue
                if (!ref.hasLiveMappings()) continue
                val targetId = (row[source.fieldId] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (uuidRegex.matches(targetId)) {
                    queriesByRelation.getOrPut(ref.relationId) { linkedSetOf() }.add(targetId)
                }
            }
        }
        collectLive(document.fields, values)
        document.details.forEach { detail ->
            detailRows[detail.detailId].orEmpty().forEach { row ->
                collectLive(detail.fields, row.values)
            }
        }
        return queriesByRelation
    }

    private fun applyLiveReferenceViews(
        document: ApplicationFormRuntimeDocument,
        values: Map<String, JsonElement?>,
        detailRows: Map<String, List<FormDetailRow>>,
        liveByKey: Map<String, FormReferenceLiveView>
    ): Pair<Map<String, JsonElement?>, Map<String, List<FormDetailRow>>> {
        val nextValues = values.toMutableMap()
        for (source in document.fields) {
            val ref = source.reference ?: continue
            val liveMaps = ref.mappings.filter { it.mode == "LIVE" }
            if (liveMaps.isEmpty()) continue
            val targetId = (nextValues[source.fieldId] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val liveRow = liveByKey["${ref.relationId}:$targetId"]
                ?: liveByKey["${ref.relationId}:${targetId.lowercase()}"]
            liveMaps.forEach { m ->
                val dest = document.fieldById(m.destinationFieldId) ?: return@forEach
                if (dest.referenceValueMode == "LIVE") {
                    nextValues[dest.fieldId] = FormValueCodec.toJsonElement(dest, liveRow?.values?.get(dest.fieldId))
                }
            }
        }
        val nextDetails = detailRows.toMutableMap()
        document.details.forEach { detail ->
            val rows = nextDetails[detail.detailId] ?: return@forEach
            val hasLive = detail.fields.any { it.reference?.hasLiveMappings() == true }
            if (!hasLive) return@forEach
            nextDetails[detail.detailId] = rows.map { row ->
                val rv = row.values.toMutableMap()
                for (source in detail.fields) {
                    val ref = source.reference ?: continue
                    val liveMaps = ref.mappings.filter { it.mode == "LIVE" }
                    if (liveMaps.isEmpty()) continue
                    val targetId = (rv[source.fieldId] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    val liveRow = liveByKey["${ref.relationId}:$targetId"]
                        ?: liveByKey["${ref.relationId}:${targetId.lowercase()}"]
                    liveMaps.forEach { m ->
                        val dest = detail.fields.firstOrNull { it.fieldId == m.destinationFieldId } ?: return@forEach
                        if (dest.referenceValueMode == "LIVE") {
                            rv[dest.fieldId] = FormValueCodec.toJsonElement(dest, liveRow?.values?.get(dest.fieldId))
                        }
                    }
                }
                row.copy(values = rv)
            }
        }
        return nextValues to nextDetails
    }

    private suspend fun loadEditorRelatedCatalogs(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        desc: ApplicationFormRuntimeView,
        recordId: String,
        locale: String
    ) {
        val tabs = fetchRelatedCatalogTabs(discovery, workspace, desc, recordId, locale)
        if (_state.value.editor?.recordId != recordId) return
        _state.value = _state.value.copy(
            editor = _state.value.editor?.copy(relatedTabs = tabs)
        )
        tabs.firstOrNull()?.let { first ->
            loadRelatedTabRecords(discovery, workspace, first.key, forDrillThroughTop = false)
        }
    }

    private data class DrillHydrationResult(
        val referenceLabels: Map<String, String>,
        val drillThroughFlags: Map<String, Boolean>,
        val identityLabels: Map<String, String>,
        val liveViews: Map<String, FormReferenceLiveView>
    )

    private suspend fun pushReadOnlyDrillFrame(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        descriptor: ApplicationFormRuntimeView,
        record: ApplicationFormRecordView,
        locale: String
    ): DrillThroughFrame {
        val (rawValues, rawDetails) = unpackRecordValues(descriptor.document, record)
        val seedRefs = linkedMapOf<String, String>()
        record.referenceSnapshots.forEach { snap ->
            snap.label?.takeIf { it.isNotBlank() }?.let { lbl ->
                seedRefs["${snap.relationId}:${snap.targetRecordId}"] = lbl
                seedRefs["${snap.relationId}:${snap.targetRecordId.lowercase()}"] = lbl
            }
        }
        val seedIdLabels = indexIdentityLabelsFromValueLabels(descriptor.document, rawValues, record.valueLabels)
        val (refIdsByRelation, identityIdsByKey) = collectReferenceAndIdentityIds(
            document = descriptor.document,
            values = rawValues,
            details = rawDetails,
            existingLabels = record.valueLabels,
            existingRefLabels = seedRefs,
            existingIdentityLabels = seedIdLabels
        )
        val liveQueries = collectLiveQueries(descriptor.document, rawValues, rawDetails)
        val drillHydration = coroutineScope {
            val refsD = async { resolveReferenceBatches(discovery, workspace, descriptor, refIdsByRelation) }
            val idsD = async { resolveIdentityBatches(discovery, workspace, identityIdsByKey) }
            val liveD = async { fetchLiveReferenceViews(discovery, workspace, descriptor, liveQueries) }
            val (refs, flags) = refsD.await()
            DrillHydrationResult(
                referenceLabels = refs,
                drillThroughFlags = flags,
                identityLabels = idsD.await(),
                liveViews = liveD.await()
            )
        }
        val liveViews = drillHydration.liveViews
        val (values, details) = if (liveViews.isNotEmpty()) {
            applyLiveReferenceViews(descriptor.document, rawValues, rawDetails, liveViews)
        } else {
            rawValues to rawDetails
        }
        val (liveFieldLabels, liveIdentityLabels) = if (liveViews.isNotEmpty()) {
            extractLiveValueLabels(descriptor.document, values, liveViews)
        } else emptyMap<String, String>() to emptyMap()

        val frameValueLabels = record.valueLabels
            .mapValues { it.value.label.orEmpty() }
            .filterValues { it.isNotBlank() }
            .toMutableMap()
        descriptor.document.fields.forEach { field ->
            if (field.referenceValueMode == "LIVE") frameValueLabels.remove(field.fieldId)
        }
        frameValueLabels.putAll(liveFieldLabels)

        val baseRefs = seedRefs + drillHydration.referenceLabels
        val baseIds = seedIdLabels + drillHydration.identityLabels + liveIdentityLabels
        val (postLiveRefIds, postLiveIdIds) = if (liveViews.isNotEmpty()) {
            collectReferenceAndIdentityIds(
                document = descriptor.document,
                values = values,
                details = details,
                existingLabels = frameValueLabels.mapValues { FormRecordReferenceLabel(label = it.value) },
                existingRefLabels = baseRefs,
                existingIdentityLabels = baseIds
            )
        } else emptyMap<String, Set<String>>() to emptyMap()
        val (extraRefs, extraFlags, extraIds) = if (postLiveRefIds.isNotEmpty() || postLiveIdIds.isNotEmpty()) {
            coroutineScope {
                val rD = async { resolveReferenceBatches(discovery, workspace, descriptor, postLiveRefIds) }
                val iD = async { resolveIdentityBatches(discovery, workspace, postLiveIdIds) }
                val (r, f) = rD.await()
                Triple(r, f, iD.await())
            }
        } else Triple(emptyMap(), emptyMap(), emptyMap())

        val allRefs = baseRefs + extraRefs
        val allFlags = drillHydration.drillThroughFlags + extraFlags
        val allIds = baseIds + extraIds
        val renderItems = MobileFormLayoutFlattener.flatten(
            document = descriptor.document,
            values = values,
            currentRecordState = record.state,
            canWriteRecord = false,
            locale = locale,
            sceneId = descriptor.sceneId,
            readOnlyView = true
        )
        val relatedTabs = fetchRelatedCatalogTabs(discovery, workspace, descriptor, record.id, locale)
        val cardCfg = MobileFormLayoutFlattener.deriveRecordCardConfig(descriptor.document)
        val titleField = cardCfg.titleFieldId?.let { descriptor.document.fieldById(it) }
        val titleComp = titleField?.let { MobileFormLayoutFlattener.indexFieldComponents(descriptor.document)[it.fieldId] }
        val title = titleField?.let {
            MobileFormLayoutFlattener.formatFieldValueForDisplay(
                field = it,
                raw = values[it.fieldId],
                component = titleComp,
                valueLabel = frameValueLabels[it.fieldId],
                resolvedReferenceLabels = allRefs,
                resolvedIdentityLabels = allIds,
                locale = locale
            )
        }?.takeIf { it.isNotBlank() && it != "—" } ?: descriptor.formName.ifBlank { descriptor.pageName }

        val frame = DrillThroughFrame(
            title = title,
            descriptor = descriptor,
            record = record,
            values = values,
            detailRows = details,
            renderItems = renderItems,
            resolvedReferenceLabels = allRefs,
            drillThroughFlags = allFlags,
            resolvedIdentityLabels = allIds,
            relatedTabs = relatedTabs,
            valueLabels = frameValueLabels
        )
        _state.value = _state.value.copy(
            drillThroughStack = _state.value.drillThroughStack + frame
        )
        relatedTabs.firstOrNull()?.let { first ->
            loadRelatedTabRecords(discovery, workspace, first.key, forDrillThroughTop = true)
        }
        return frame
    }

    private suspend fun fetchRelatedCatalogTabs(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        desc: ApplicationFormRuntimeView,
        recordId: String,
        locale: String
    ): List<RelatedRecordsTabState> {
        val tabs = mutableListOf<RelatedRecordsTabState>()
        val inverseSummaries = runCatching {
            api.get(
                discovery = discovery,
                path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/records/$recordId/relations",
                deserializer = ListSerializer(FormInverseViewSummary.serializer()),
                workspace = workspace,
                queryParams = mapOf(
                    "parentFormId" to desc.formId,
                    "parentFormVersion" to desc.formVersion.toString()
                )
            )
        }.getOrNull().orEmpty()
        inverseSummaries.forEach { summary ->
            tabs.add(
                RelatedRecordsTabState(
                    key = "inv:${summary.viewId}",
                    isCollection = false,
                    viewId = summary.viewId,
                    label = summary.localizedLabel(locale).ifBlank { summary.viewId }
                )
            )
        }
        val collections = runCatching {
            api.get(
                discovery = discovery,
                path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/records/$recordId/collections",
                deserializer = ListSerializer(FormCollectionView.serializer()),
                workspace = workspace,
                queryParams = mapOf(
                    "formId" to desc.formId,
                    "formVersion" to desc.formVersion.toString()
                )
            )
        }.getOrNull().orEmpty()
        collections.forEach { col ->
            tabs.add(
                RelatedRecordsTabState(
                    key = "col:${col.inverse}:${col.id}",
                    isCollection = true,
                    viewId = col.id,
                    label = col.localizedLabel(locale).ifBlank { col.id },
                    inverse = col.inverse
                )
            )
        }
        return tabs
    }

    private fun collectReferenceAndIdentityIds(
        document: ApplicationFormRuntimeDocument,
        values: Map<String, JsonElement?>,
        details: Map<String, List<FormDetailRow>>,
        existingLabels: Map<String, FormRecordReferenceLabel>,
        existingRefLabels: Map<String, String> = emptyMap(),
        existingIdentityLabels: Map<String, String> = emptyMap()
    ): Pair<Map<String, Set<String>>, Map<Triple<IdentityDirectoryKind, String?, Boolean>, Set<String>>> {
        val refIds = linkedMapOf<String, MutableSet<String>>()
        val idIds = linkedMapOf<Triple<IdentityDirectoryKind, String?, Boolean>, MutableSet<String>>()
        val fieldComponents = MobileFormLayoutFlattener.indexFieldComponents(document)

        fun collectRow(
            fields: List<ApplicationFormRuntimeFieldDefinition>,
            row: Map<String, JsonElement?>,
            isParent: Boolean
        ) {
            for (field in fields) {
                val raw = row[field.fieldId]
                if (raw == null || raw is JsonNull) continue
                val ref = field.reference
                if (ref != null) {
                    val targetId = (raw as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (targetId.isNotEmpty() && targetId != "***" && uuidRegex.matches(targetId) &&
                        !existingRefLabels.containsKey("${ref.relationId}:$targetId") &&
                        !existingRefLabels.containsKey("${ref.relationId}:${targetId.lowercase()}")
                    ) {
                        refIds.getOrPut(ref.relationId) { linkedSetOf() }.add(targetId)
                    }
                }
                val comp = if (isParent) fieldComponents[field.fieldId] else null
                val idKind = comp?.let { IdentityDirectoryCodec.kindForComponent(it.componentType) }
                if (idKind != null && (!isParent || existingLabels[field.fieldId]?.label.isNullOrBlank())) {
                    val multi = IdentityDirectoryCodec.isMultiple(field, comp)
                    val ids = IdentityDirectoryCodec.parseIds(raw, multi)
                    val dir = comp.properties["directory"]?.value
                    val excludeAdmin = comp.properties["excludeAdminRoles"]?.value != "false"
                    ids.forEach { id ->
                        if (!existingIdentityLabels.containsKey("${idKind.name}:$id") &&
                            !existingIdentityLabels.containsKey("${idKind.name}:${id.lowercase()}")
                        ) {
                            idIds.getOrPut(Triple(idKind, dir, excludeAdmin)) { linkedSetOf() }.add(id)
                        }
                    }
                }
            }
        }
        collectRow(document.fields, values, isParent = true)
        document.details.forEach { detail ->
            details[detail.detailId].orEmpty().forEach { row ->
                collectRow(detail.fields, row.values, isParent = false)
            }
        }
        return refIds to idIds
    }

    private suspend fun resolveReferenceBatches(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        desc: ApplicationFormRuntimeView,
        refIdsByRelation: Map<String, Set<String>>
    ): Pair<Map<String, String>, Map<String, Boolean>> {
        if (refIdsByRelation.isEmpty()) return emptyMap<String, String>() to emptyMap()
        val labels = linkedMapOf<String, String>()
        val flags = linkedMapOf<String, Boolean>()
        val identityQuery = mapOf(
            "formId" to desc.formId,
            "formVersion" to desc.formVersion.toString()
        )
        for ((relationId, ids) in refIdsByRelation) {
            val validIds = ids.filter { uuidRegex.matches(it) }.distinct()
            validIds.chunked(100).forEach { chunk ->
                val resolved = runCatching {
                    api.post(
                        discovery = discovery,
                        path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/references/$relationId/resolve",
                        body = chunk,
                        serializer = ListSerializer(String.serializer()),
                        deserializer = ListSerializer(FormReferenceOption.serializer()),
                        workspace = workspace,
                        queryParams = identityQuery,
                        idempotent = true
                    )
                }.getOrNull().orEmpty()
                resolved.forEach { opt ->
                    if (opt.label.isNotBlank()) {
                        labels["$relationId:${opt.id}"] = opt.label
                        labels["$relationId:${opt.id.lowercase()}"] = opt.label
                    }
                    flags["$relationId:${opt.id}"] = opt.canDrillThrough
                    flags["$relationId:${opt.id.lowercase()}"] = opt.canDrillThrough
                }
            }
        }
        return labels to flags
    }

    private suspend fun resolveIdentityBatches(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        identityIdsByKey: Map<Triple<IdentityDirectoryKind, String?, Boolean>, Set<String>>
    ): Map<String, String> {
        if (identityIdsByKey.isEmpty()) return emptyMap()
        val resolved = linkedMapOf<String, String>()
        fun putLabel(kind: IdentityDirectoryKind, id: String, label: String) {
            if (id.isBlank() || label.isBlank()) return
            resolved["${kind.name}:$id"] = label
            resolved["${kind.name}:${id.lowercase()}"] = label
        }
        for ((key, ids) in identityIdsByKey) {
            val (kind, directory, _) = key
            when (kind) {
                IdentityDirectoryKind.USER -> {
                    val useAccounts = directory == "accounts"
                    ids.chunked(50).forEach { chunk ->
                        val path = if (useAccounts) "/common/users/picker/selected" else "/common/tenant-directory/users/selected"
                        val paramName = if (useAccounts) "ids" else "values"
                        val raw = runCatching {
                            api.get(
                                discovery = discovery,
                                path = path,
                                deserializer = JsonElement.serializer(),
                                workspace = workspace,
                                queryParams = mapOf(paramName to chunk.joinToString(","))
                            )
                        }.getOrNull()
                        parseDirectoryArray(raw, kind).forEach { opt ->
                            putLabel(kind, opt.id, opt.label)
                        }
                    }
                    // Contacts fallback for unresolved user IDs (e.g., older server without tenant-directory APP grant).
                    val unresolvedUserIds = ids.filter { id ->
                        !resolved.containsKey("${kind.name}:$id") &&
                            !resolved.containsKey("${kind.name}:${id.lowercase()}")
                    }.take(15)
                    if (unresolvedUserIds.isNotEmpty() && discovery.capabilities.contacts) {
                        val contactsBase = discovery.endpoints.contacts.trimEnd('/').ifBlank { "/common/contacts" }
                        unresolvedUserIds.forEach { uid ->
                            val detailRaw = runCatching {
                                api.get(
                                    discovery = discovery,
                                    path = "$contactsBase/members/$uid",
                                    deserializer = JsonElement.serializer(),
                                    workspace = workspace
                                )
                            }.getOrNull() as? JsonObject ?: return@forEach
                            val name = (detailRaw["name"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                                ?: (detailRaw["nickname"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                                ?: return@forEach
                            putLabel(kind, uid, name)
                        }
                    }
                }
                IdentityDirectoryKind.ROLE -> {
                    val path = when (directory) {
                        "current" -> "/common/current-directory/roles/selected"
                        "tenant-ids" -> "/common/tenant-directory/role-ids/selected"
                        else -> "/common/tenant-directory/roles/selected"
                    }
                    ids.chunked(50).forEach { chunk ->
                        val params = buildMap<String, String?> {
                            put("values", chunk.joinToString(","))
                            if (directory == "current") put("tenantId", workspace.tenantId.orEmpty())
                        }
                        val raw = runCatching {
                            api.get(
                                discovery = discovery,
                                path = path,
                                deserializer = JsonElement.serializer(),
                                workspace = workspace,
                                queryParams = params
                            )
                        }.getOrNull()
                        parseDirectoryArray(raw, kind).forEach { opt ->
                            putLabel(kind, opt.id, opt.label)
                        }
                    }
                }
                IdentityDirectoryKind.ORGANIZATION -> {
                    ids.chunked(50).forEach { chunk ->
                        val raw = runCatching {
                            api.get(
                                discovery = discovery,
                                path = "/common/platform/organizations/options",
                                deserializer = JsonElement.serializer(),
                                workspace = workspace,
                                queryParams = mapOf("ids" to chunk.joinToString(","), "page" to "0", "size" to "50")
                            )
                        }.getOrNull()
                        parseDirectoryArray(raw, kind).forEach { opt ->
                            putLabel(kind, opt.id, opt.label)
                        }
                    }
                    // Non-admin fallback: resolve any remaining org IDs via `/common/contacts/tree`
                    // (bounded BFS up to 10 pages so ordinary employees without `organizations.view` still see org names).
                    val unresolvedOrgIds = ids.filter { id ->
                        !resolved.containsKey("${kind.name}:$id") &&
                            !resolved.containsKey("${kind.name}:${id.lowercase()}")
                    }.map { it.lowercase() }.toMutableSet()
                    if (unresolvedOrgIds.isNotEmpty()) {
                        val queue = ArrayDeque<String?>()
                        queue.add(null)
                        val visitedParents = linkedSetOf<String>()
                        var fetches = 0
                        while (queue.isNotEmpty() && unresolvedOrgIds.isNotEmpty() && fetches < 10) {
                            val parentId = queue.removeFirst()
                            val visitKey = parentId.orEmpty()
                            if (!visitedParents.add(visitKey)) continue
                            fetches++
                            val rawTree = runCatching {
                                api.get(
                                    discovery = discovery,
                                    path = "/common/contacts/tree",
                                    deserializer = JsonElement.serializer(),
                                    workspace = workspace,
                                    queryParams = buildMap {
                                        if (!parentId.isNullOrBlank()) put("parentId", parentId)
                                        put("page", "0")
                                        put("size", "200")
                                    }
                                )
                            }.getOrNull() ?: continue
                            val nodes = parseDirectoryArray(rawTree, kind)
                            nodes.forEach { opt ->
                                val lower = opt.id.lowercase()
                                if (lower in unresolvedOrgIds) {
                                    putLabel(kind, opt.id, opt.label)
                                    unresolvedOrgIds.remove(lower)
                                }
                                if (opt.hasChildren && unresolvedOrgIds.isNotEmpty()) {
                                    queue.add(opt.id)
                                }
                            }
                        }
                    }
                }
                IdentityDirectoryKind.TENANT -> {
                    val path = if (directory == "platform") "/common/platform/tenants" else "/common/current-directory/tenants"
                    val raw = runCatching {
                        api.get(
                            discovery = discovery,
                            path = path,
                            deserializer = JsonElement.serializer(),
                            workspace = workspace,
                            queryParams = mapOf("page" to "0", "size" to "50")
                        )
                    }.getOrNull()
                    val lowerIds = ids.map { it.lowercase() }.toSet()
                    parseDirectoryArray(raw, kind).forEach { opt ->
                        if (opt.id in ids || opt.id.lowercase() in lowerIds) {
                            putLabel(kind, opt.id, opt.label)
                        }
                    }
                }
            }
        }
        return resolved
    }

    private suspend fun fetchIdentityOptions(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        kind: IdentityDirectoryKind,
        keyword: String,
        directory: String?,
        excludeAdminRoles: Boolean,
        parentOrgId: String?
    ): List<DirectoryEntityOption> {
        val cleanKeyword = keyword.trim()
        val (path, params) = when (kind) {
            IdentityDirectoryKind.USER -> {
                if (directory == "accounts") {
                    "/common/users/picker/items" to mapOf("keyword" to cleanKeyword, "page" to "0", "size" to "30")
                } else {
                    "/common/tenant-directory/users" to mapOf("keyword" to cleanKeyword, "page" to "0", "size" to "30")
                }
            }
            IdentityDirectoryKind.ROLE -> {
                when (directory) {
                    "current" -> "/common/current-directory/roles" to mapOf(
                        "tenantId" to workspace.tenantId.orEmpty(),
                        "keyword" to cleanKeyword,
                        "page" to "0",
                        "size" to "30"
                    )
                    "tenant-ids" -> "/common/tenant-directory/role-ids" to buildMap {
                        put("keyword", cleanKeyword)
                        put("page", "0")
                        put("size", "30")
                        if (excludeAdminRoles) put("excludeAdmin", "true")
                    }
                    else -> "/common/tenant-directory/roles" to mapOf(
                        "keyword" to cleanKeyword,
                        "page" to "0",
                        "size" to "30"
                    )
                }
            }
            IdentityDirectoryKind.ORGANIZATION -> {
                "/common/platform/organizations/options" to buildMap {
                    put("page", "0")
                    put("size", "50")
                    if (cleanKeyword.isNotEmpty()) {
                        put("keyword", cleanKeyword)
                    } else if (!parentOrgId.isNullOrBlank()) {
                        put("parentId", parentOrgId)
                    }
                }
            }
            IdentityDirectoryKind.TENANT -> {
                val p = if (directory == "platform") "/common/platform/tenants" else "/common/current-directory/tenants"
                p to mapOf("keyword" to cleanKeyword, "page" to "0", "size" to "50")
            }
        }
        val primary = runCatching {
            api.get(
                discovery = discovery,
                path = path,
                deserializer = JsonElement.serializer(),
                workspace = workspace,
                queryParams = params
            )
        }
        if (primary.isSuccess) {
            return parseDirectoryArray(primary.getOrNull(), kind)
        }
        // Fallback to authorized contacts directory for non-admin users picking colleagues or departments.
        if (kind == IdentityDirectoryKind.USER && discovery.capabilities.contacts) {
            val contactsBase = discovery.endpoints.contacts.trimEnd('/').ifBlank { "/common/contacts" }
            val fallbackRaw = runCatching {
                api.get(
                    discovery = discovery,
                    path = "$contactsBase/members",
                    deserializer = JsonElement.serializer(),
                    workspace = workspace,
                    queryParams = buildMap {
                        if (cleanKeyword.isNotEmpty()) put("keyword", cleanKeyword)
                        put("includeSubOrgs", "true")
                        put("page", "0")
                        put("size", "30")
                    }
                )
            }.getOrNull()
            if (fallbackRaw != null) {
                return parseDirectoryArray(fallbackRaw, kind)
            }
        }
        if (kind == IdentityDirectoryKind.ORGANIZATION) {
            val fallbackRaw = runCatching {
                api.get(
                    discovery = discovery,
                    path = "/common/contacts/tree",
                    deserializer = JsonElement.serializer(),
                    workspace = workspace,
                    queryParams = buildMap {
                        if (!parentOrgId.isNullOrBlank()) put("parentId", parentOrgId)
                        put("page", "0")
                        put("size", "200")
                    }
                )
            }.getOrNull()
            if (fallbackRaw != null) {
                val all = parseDirectoryArray(fallbackRaw, kind)
                return if (cleanKeyword.isBlank()) all else all.filter {
                    it.label.contains(cleanKeyword, ignoreCase = true) ||
                        it.subtitle?.contains(cleanKeyword, ignoreCase = true) == true
                }
            }
        }
        throw primary.exceptionOrNull() ?: IllegalStateException("暂无法加载目录数据，请稍后重试")
    }

    private fun parseDirectoryArray(raw: JsonElement?, kind: IdentityDirectoryKind): List<DirectoryEntityOption> {
        if (raw == null || raw is JsonNull) return emptyList()
        val array = when (raw) {
            is JsonArray -> raw
            is JsonObject -> (raw["content"] as? JsonArray)
                ?: (raw["records"] as? JsonArray)
                ?: (raw["items"] as? JsonArray)
                ?: return emptyList()
            else -> return emptyList()
        }
        fun cleanText(el: JsonElement?): String? {
            val s = (el as? JsonPrimitive)?.contentOrNull?.trim() ?: return null
            if (s.isEmpty() || s.all { it == '*' }) return null
            return s
        }
        return array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            when (kind) {
                IdentityDirectoryKind.USER -> {
                    val id = cleanText(obj["value"])
                        ?: cleanText(obj["userId"])
                        ?: cleanText(obj["id"])
                        ?: return@mapNotNull null
                    val name = cleanText(obj["name"]) ?: cleanText(obj["nickname"])
                    val orgName = cleanText(obj["orgName"])
                    val jobTitle = cleanText(obj["jobTitle"])
                    val email = cleanText(obj["email"])
                    val phone = cleanText(obj["phoneNumber"]) ?: cleanText(obj["phone"])
                    val avatar = cleanText(obj["avatarUrl"]) ?: cleanText(obj["picture"]) ?: cleanText(obj["avatar"])
                    val primary = name ?: email ?: id
                    val sub = listOfNotNull(
                        orgName?.takeIf { it != primary },
                        jobTitle?.takeIf { it != primary },
                        email?.takeIf { it != primary && orgName == null },
                        phone?.takeIf { it != primary && orgName == null }
                    ).joinToString(" · ").takeIf { it.isNotBlank() }
                    DirectoryEntityOption(id = id, label = primary, subtitle = sub, avatarUrl = avatar)
                }
                IdentityDirectoryKind.ROLE -> {
                    val id = cleanText(obj["value"]) ?: cleanText(obj["id"]) ?: return@mapNotNull null
                    val name = cleanText(obj["name"]) ?: cleanText(obj["label"]) ?: id
                    val code = cleanText(obj["authority"]) ?: cleanText(obj["code"])
                    DirectoryEntityOption(id = id, label = name, subtitle = code?.takeIf { it != name })
                }
                IdentityDirectoryKind.ORGANIZATION -> {
                    val id = cleanText(obj["id"]) ?: return@mapNotNull null
                    val name = cleanText(obj["name"]) ?: id
                    val code = cleanText(obj["code"])
                    val label = if (!code.isNullOrBlank() && code != name) "$name ($code)" else name
                    val hasChildren = (obj["hasChildren"] as? JsonPrimitive)?.booleanOrNull == true
                    DirectoryEntityOption(id = id, label = label, subtitle = code?.takeIf { it != name }, hasChildren = hasChildren)
                }
                IdentityDirectoryKind.TENANT -> {
                    val id = cleanText(obj["id"]) ?: return@mapNotNull null
                    val name = cleanText(obj["name"]) ?: id
                    val type = cleanText(obj["tenantType"]) ?: cleanText(obj["type"])
                    DirectoryEntityOption(id = id, label = name, subtitle = type)
                }
            }
        }
    }

    private fun buildSearchContext(
        reference: FormRuntimeReference,
        parentValues: Map<String, JsonElement?>,
        rowValues: Map<String, JsonElement?>
    ): FormReferenceSearchContext {
        val fieldsMap = linkedMapOf<String, FormValue>()
        val rowMap = linkedMapOf<String, FormValue>()
        for (input in reference.contextInputs) {
            val raw = if (input.source.equals("FORM", ignoreCase = true)) {
                parentValues[input.fieldId]
            } else {
                rowValues[input.fieldId]
            }
            val literal = FormValueCodec.toTypedFormLiteral(input.type, raw) ?: continue
            if (input.source.equals("FORM", ignoreCase = true)) {
                fieldsMap[input.fieldId] = literal
            } else {
                rowMap[input.fieldId] = literal
            }
        }
        return FormReferenceSearchContext(fields = fieldsMap, row = rowMap)
    }

    private fun isReferenceContextReady(
        reference: FormRuntimeReference,
        context: FormReferenceSearchContext
    ): Boolean {
        if (reference.contextual != true) return true
        return reference.contextInputs.all { input ->
            if (input.source.equals("FORM", ignoreCase = true)) {
                context.fields.containsKey(input.fieldId)
            } else {
                context.row.containsKey(input.fieldId)
            }
        }
    }

    private fun reconcileMappings(
        drafts: List<ReferenceMappingDraftEntry>,
        values: Map<String, JsonElement?>,
        detailRows: Map<String, List<FormDetailRow>>
    ): List<ReferenceMappingDraftEntry> {
        return drafts.mapNotNull { entry ->
            val rowVals = if (entry.detailId != null) {
                detailRows[entry.detailId]?.firstOrNull { it.stableRowKey == entry.rowKey }?.values ?: return@mapNotNull null
            } else {
                values
            }
            val currentTarget = (rowVals[entry.fieldId] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            if (currentTarget != entry.observation.targetRecordId) return@mapNotNull null
            val keptDefaultIds = entry.appliedDefaultMappingIds.filter { mId ->
                val tracked = entry.appliedDefaultValuesByMappingId[mId]
                if (tracked != null) {
                    rowVals[tracked.first] == tracked.second
                } else {
                    // Legacy fallback when per-mapping map wasn't populated
                    entry.appliedDefaultValues.isNotEmpty() && entry.appliedDefaultValues.entries.all { (fId, expected) ->
                        rowVals[fId] == expected
                    }
                }
            }
            entry.copy(appliedDefaultMappingIds = keptDefaultIds)
        }
    }

    private fun buildMappingIntent(
        drafts: List<ReferenceMappingDraftEntry>,
        values: Map<String, JsonElement?>,
        detailRows: Map<String, List<FormDetailRow>>
    ): FormReferenceMappingIntent? {
        val active = reconcileMappings(drafts, values, detailRows)
        if (active.isEmpty()) return null
        val confirmations = active.mapNotNull { entry ->
            if (entry.detailId != null) {
                val rows = detailRows[entry.detailId].orEmpty()
                val idx = rows.indexOfFirst { it.stableRowKey == entry.rowKey }
                if (idx < 0) return@mapNotNull null
                val row = rows[idx]
                FormReferenceMappingConfirmation(
                    relationId = entry.relationId,
                    detailId = entry.detailId,
                    rowIndex = idx,
                    sourceRowId = row.id,
                    observation = entry.observation,
                    applyDefaultMappingIds = entry.appliedDefaultMappingIds
                )
            } else {
                FormReferenceMappingConfirmation(
                    relationId = entry.relationId,
                    observation = entry.observation,
                    applyDefaultMappingIds = entry.appliedDefaultMappingIds
                )
            }
        }
        return if (confirmations.isEmpty()) null else FormReferenceMappingIntent(confirmations = confirmations)
    }

    private fun persistSafeDraftIfEditable(
        workspace: TenantWorkspaceContext?,
        descriptor: ApplicationFormRuntimeView,
        values: Map<String, JsonElement?>,
        detailRows: Map<String, List<FormDetailRow>>,
        recordId: String?,
        currentState: FormRecordState?
    ) {
        val tenantId = workspace?.tenantId ?: return
        val combined = composePayloadValues(descriptor.document, values, detailRows, currentState)
        draftStore.saveDraft(
            serverId = workspace.serverId,
            tenantId = tenantId,
            applicationId = descriptor.applicationId,
            pageId = descriptor.pageId,
            recordId = recordId,
            document = descriptor.document,
            formVersion = descriptor.formVersion,
            rawValues = combined,
            currentRecordState = currentState
        )
    }

    private fun generateClientRowId(detailId: String, index: Int): String =
        "${detailId}_${index}_${Sha256Pkce.randomUrlSafeToken(16)}"
}
