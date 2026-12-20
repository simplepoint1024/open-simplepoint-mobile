package org.simplepoint.mobile.feature.workflow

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
import kotlinx.serialization.json.contentOrNull
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.crypto.Sha256Pkce
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.form.ApplicationFormRuntimeFieldDefinition
import org.simplepoint.mobile.form.ApplicationFormRuntimeView
import org.simplepoint.mobile.form.ApplicationFormSubmissionSnapshot
import org.simplepoint.mobile.form.FormAttachmentCodec
import org.simplepoint.mobile.form.FormAttachmentItem
import org.simplepoint.mobile.form.FormDetailRow
import org.simplepoint.mobile.form.FormRecordReferenceLabel
import org.simplepoint.mobile.form.FormReferenceLiveBatchQuery
import org.simplepoint.mobile.form.FormReferenceLiveView
import org.simplepoint.mobile.form.FormReferenceOption
import org.simplepoint.mobile.form.FormValueCodec
import org.simplepoint.mobile.form.IdentityDirectoryCodec
import org.simplepoint.mobile.form.MobileFormLayoutFlattener
import org.simplepoint.mobile.form.MobileRenderItem

enum class WorkflowListTab {
    PENDING,
    COMPLETED,
    STARTED,
    COPIED
}

@Serializable
data class WorkflowPageResult<T>(
    val content: List<T> = emptyList(),
    val page: Int = 0,
    val size: Int = 20,
    val totalElements: Long = 0
)

@Serializable
data class WorkflowRuntimePermissions(
    val canClaim: Boolean = false,
    val canComplete: Boolean = false,
    val canViewAllInstances: Boolean = false,
    val canCancelInstances: Boolean = false,
    val canStartInstances: Boolean = false
)

/** Mirrors PC Web {@code /workflow/inbox/{pending|completed}} rich row projection. */
@Serializable
data class WorkflowInboxItem(
    val id: String,
    val taskId: String? = null,
    val processInstanceId: String = "",
    val rowType: String? = null,
    val title: String? = null,
    val definitionName: String? = null,
    val taskName: String? = null,
    val starterName: String? = null,
    val assigneeName: String? = null,
    val actorName: String? = null,
    val outcome: String? = null,
    val instanceStatus: String? = null,
    val createdAt: String? = null,
    val dueAt: String? = null,
    val handledAt: String? = null,
    val priority: Int? = null,
    val comment: String? = null,
    val handledByMe: Boolean = false,
    val assigned: Boolean = false,
    val claimable: Boolean = false,
    val actionable: Boolean = false
)

/** Mirrors PC Web {@code /workflow/matters/{started|copied|all}} rich row projection. */
@Serializable
data class WorkflowMatterRow(
    val id: String,
    val definitionId: String? = null,
    val title: String? = null,
    val definitionName: String? = null,
    val definitionVersion: Int = 1,
    val businessKey: String? = null,
    val starterName: String? = null,
    val status: String = "RUNNING",
    val startedAt: String? = null,
    val endedAt: String? = null,
    val canWithdraw: Boolean = false,
    val canCancel: Boolean = false,
    val canResubmit: Boolean = false,
    val previousInstanceId: String? = null,
    val nextInstanceId: String? = null
)

@Serializable
data class WorkflowTaskSummary(
    val id: String,
    val processInstanceId: String,
    val definitionKey: String? = null,
    val definitionName: String? = null,
    val name: String? = null,
    val taskDefinitionKey: String? = null,
    val assignee: String? = null,
    val owner: String? = null,
    val createdAt: String? = null,
    val dueAt: String? = null,
    val completedAt: String? = null,
    val priority: Int = 0,
    val claimable: Boolean = false,
    val actionable: Boolean = false,
    val businessKey: String? = null,
    val instanceTitle: String? = null,
    val inboxRowId: String? = null,
    val hasTaskId: Boolean = true,
    val starterName: String? = null,
    val assigneeName: String? = null,
    val actorName: String? = null,
    val outcome: String? = null,
    val instanceStatus: String? = null,
    val comment: String? = null,
    val assigned: Boolean = false
)

@Serializable
data class WorkflowInstanceSummary(
    val id: String,
    val definitionId: String? = null,
    val definitionKey: String? = null,
    val definitionName: String? = null,
    val definitionVersion: Int = 1,
    val businessKey: String? = null,
    val title: String? = null,
    val starterId: String? = null,
    val starterName: String? = null,
    val status: String = "RUNNING",
    val startedAt: String? = null,
    val endedAt: String? = null,
    val canWithdraw: Boolean = false,
    val canCancel: Boolean = false,
    val canResubmit: Boolean = false,
    val previousInstanceId: String? = null,
    val nextInstanceId: String? = null
)

@Serializable
data class WorkflowFormVariable(
    val name: String,
    val label: String? = null,
    val type: String = "STRING",
    val scope: String = "BOTH",
    val required: Boolean = false,
    val defaultValue: JsonElement? = null
)

@Serializable
data class WorkflowFormBinding(
    val provider: String = "",
    val formId: String = "",
    val version: Int = 1,
    val variableMappings: Map<String, String> = emptyMap(),
    val sceneId: String? = null
)

@Serializable
data class WorkflowFormContractView(
    val schemaVersion: Int = 1,
    val variables: List<WorkflowFormVariable> = emptyList(),
    val startBinding: WorkflowFormBinding? = null,
    val taskBindings: Map<String, WorkflowFormBinding> = emptyMap()
)

@Serializable
data class WorkflowRuntimeForm(
    val definitionVersion: Int = 1,
    val formContract: WorkflowFormContractView? = null,
    val binding: WorkflowFormBinding? = null,
    val values: JsonObject = JsonObject(emptyMap()),
    val processInstanceId: String? = null,
    val businessKey: String? = null,
    val definitionId: String? = null,
    val protectedVariables: Set<String> = emptySet()
)

@Serializable
data class WorkflowIdentityLabel(val name: String? = null)

@Serializable
data class WorkflowNodeExecution(
    val id: String,
    val activityId: String? = null,
    val activityName: String? = null,
    val activityType: String? = null,
    val taskId: String? = null,
    val status: String = "COMPLETED",
    val assigned: Boolean = false,
    val assigneeName: String? = null,
    val actorName: String? = null,
    val outcome: String? = null,
    val comment: String? = null,
    val startedAt: String? = null,
    val endedAt: String? = null,
    val candidateUsers: List<WorkflowIdentityLabel> = emptyList(),
    val candidateRoles: List<WorkflowIdentityLabel> = emptyList()
)

@Serializable
data class WorkflowActivityState(
    val activityId: String,
    val activityName: String? = null,
    val activityType: String? = null,
    val status: String = "COMPLETED",
    val startedAt: String? = null,
    val endedAt: String? = null,
    val assignee: String? = null,
    val id: String? = null,
    val taskId: String? = null
)

@Serializable
data class WorkflowInstanceDiagram(
    val bpmnXml: String? = null,
    val activities: List<WorkflowActivityState> = emptyList(),
    val activeActivityIds: List<String> = emptyList(),
    val totalActivities: Long = 0,
    val historyTruncated: Boolean = false
)

@Serializable
data class WorkflowMatterHeader(
    val id: String? = null,
    val definitionId: String? = null,
    val title: String? = null,
    val definitionName: String? = null,
    val definitionVersion: Int = 1,
    val businessKey: String? = null,
    val starterName: String? = null,
    val status: String? = null,
    val startedAt: String? = null,
    val endedAt: String? = null,
    val canWithdraw: Boolean = false,
    val canCancel: Boolean = false,
    val canResubmit: Boolean = false,
    val previousInstanceId: String? = null,
    val nextInstanceId: String? = null
)

@Serializable
data class WorkflowProgressResponse(
    val matter: WorkflowMatterHeader? = null,
    val diagram: WorkflowInstanceDiagram? = null
)

@Serializable
data class WorkflowAuditEvent(
    val id: String,
    val actionType: String,
    val actorName: String? = null,
    val comment: String? = null,
    val activityId: String? = null,
    val activityName: String? = null,
    val occurredAt: String? = null
)

@Serializable
data class WorkflowAuditTrailResponse(
    val events: WorkflowPageResult<WorkflowAuditEvent> = WorkflowPageResult(),
    val recordedFromStart: Boolean = true
)

@Serializable
data class WorkflowStartOption(
    val id: String,
    val key: String? = null,
    val name: String = "",
    val category: String? = null,
    val description: String? = null,
    val latestVersion: Int = 1
)

@Serializable
data class WorkflowResubmissionView(
    val source: WorkflowMatterHeader,
    val form: WorkflowRuntimeForm,
    val ccUserIds: List<String> = emptyList()
)

@Serializable
data class StartProcessCommand(
    val version: Int? = null,
    val businessKey: String? = null,
    val title: String? = null,
    val variables: Map<String, JsonElement> = emptyMap(),
    val ccUserIds: List<String> = emptyList(),
    val idempotencyKey: String
)

@Serializable
data class CompleteTaskCommand(
    val variables: Map<String, JsonElement> = emptyMap(),
    val comment: String? = null,
    val idempotencyKey: String
)

@Serializable
data class CancelWorkflowCommand(
    val reason: String? = null,
    val idempotencyKey: String
)

data class WorkflowBusinessFieldRow(
    val fieldId: String,
    val label: String,
    val value: String,
    val isLive: Boolean = false,
    val isAttachment: Boolean = false,
    val attachments: List<FormAttachmentItem> = emptyList(),
    val drillThroughRelationId: String? = null,
    val drillThroughTargetId: String? = null
)

data class WorkflowBusinessDetailSection(
    val detailId: String,
    val label: String,
    val rows: List<List<Pair<String, String>>> = emptyList()
)

data class WorkflowBusinessFormDisplay(
    val formName: String = "",
    val applicationId: String? = null,
    val pageId: String? = null,
    val formId: String? = null,
    val formVersion: Int? = null,
    val fields: List<WorkflowBusinessFieldRow> = emptyList(),
    val details: List<WorkflowBusinessDetailSection> = emptyList()
)

data class StartWorkflowSheetState(
    val isResubmit: Boolean = false,
    val sourceInstanceId: String? = null,
    val loading: Boolean = false,
    val submitting: Boolean = false,
    val startableOptions: List<WorkflowStartOption> = emptyList(),
    val selectedOption: WorkflowStartOption? = null,
    val runtimeForm: WorkflowRuntimeForm? = null,
    val initialTitle: String = "",
    val initialBusinessKey: String = "",
    val initialCcUserIds: List<String> = emptyList(),
    val errorMessage: String? = null
)

data class WorkflowDetailState(
    val loading: Boolean = false,
    val task: WorkflowTaskSummary? = null,
    val instance: WorkflowInstanceSummary? = null,
    val runtimeForm: WorkflowRuntimeForm? = null,
    val businessForm: WorkflowBusinessFormDisplay? = null,
    val businessFormDescriptor: ApplicationFormRuntimeView? = null,
    val progress: WorkflowProgressResponse? = null,
    val parsedDiagram: ParsedBpmnDiagram? = null,
    val selectedNodeId: String? = null,
    val nodeHistoryActiveOnly: Boolean = false,
    val nodeHistoryLoading: Boolean = false,
    val nodeHistory: List<WorkflowNodeExecution> = emptyList(),
    val nodeHistoryTotal: Long = 0,
    val nodeHistoryPage: Int = 0,
    val auditEvents: List<WorkflowAuditEvent> = emptyList(),
    val recordedFromStart: Boolean = true,
    val instanceChainStack: List<String> = emptyList(),
    val actionInFlight: Boolean = false,
    val errorMessage: String? = null
) {
    val activeInstanceId: String?
        get() = task?.processInstanceId?.takeIf { it.isNotBlank() }
            ?: instance?.id?.takeIf { it.isNotBlank() }
            ?: progress?.matter?.id?.takeIf { it.isNotBlank() }
    val displayTitle: String
        get() = progress?.matter?.title?.takeIf { it.isNotBlank() }
            ?: task?.instanceTitle?.takeIf { it.isNotBlank() }
            ?: instance?.title?.takeIf { it.isNotBlank() }
            ?: task?.name?.takeIf { it.isNotBlank() }
            ?: task?.definitionName
            ?: instance?.definitionName
            ?: activeInstanceId.orEmpty()
}

data class BatchApprovalResult(
    val succeededIds: List<String> = emptyList(),
    val failedErrors: Map<String, String> = emptyMap()
)

data class WorkflowUiState(
    val activeTab: WorkflowListTab = WorkflowListTab.PENDING,
    val archivedFilter: Boolean = false,
    val keyword: String? = null,
    val page: Int = 0,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val batchActionInFlight: Boolean = false,
    val batchSummaryMessage: String? = null,
    val permissions: WorkflowRuntimePermissions = WorkflowRuntimePermissions(),
    val tasks: List<WorkflowTaskSummary> = emptyList(),
    val instances: List<WorkflowInstanceSummary> = emptyList(),
    val totalElements: Long = 0,
    val detail: WorkflowDetailState? = null,
    val startSheet: StartWorkflowSheetState? = null,
    val errorMessage: String? = null
)

/**
 * Full PC-parity mobile Workflow store supporting:
 * - Rich PC `/workflow/inbox/{pending|completed}[/archived]` & `/workflow/matters/{started|copied}[/archived]` with pagination & archive/restore;
 * - Business form immutable snapshot (`/app/workflow/tasks/{id}/business-form` & `/app/workflow/instances/{id}/business-form`) with LIVE/reference/identity labels & attachments;
 * - Interactive BPMN status diagram (`progress.diagram`) & per-node approval execution inspector (`/workflow/instances/{id}/nodes/{nodeId}`);
 * - Immutable platform audit timeline (`/workflow/instances/{id}/actions`) & resubmission matter chain (`previousInstanceId` / `nextInstanceId`);
 * - Complete lifecycle actions: Claim, Approve (with task variables), Reject, Withdraw, Cancel, Resubmit, and Start Process.
 */
class WorkflowStore(
    private val api: SimplePointHttpClient
) {
    private val _state = MutableStateFlow(WorkflowUiState())
    val state: StateFlow<WorkflowUiState> = _state.asStateFlow()

    private val uuidRegex = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    fun clearForScopeChange() {
        _state.value = WorkflowUiState()
    }

    fun closeDetail() {
        _state.value = _state.value.copy(detail = null)
    }

    fun closeStartSheet() {
        _state.value = _state.value.copy(startSheet = null)
    }

    fun clearBatchSummary() {
        _state.value = _state.value.copy(batchSummaryMessage = null)
    }

    suspend fun loadTab(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        tab: WorkflowListTab = _state.value.activeTab,
        keyword: String? = null,
        page: Int = 0,
        size: Int = 20
    ) = loadTab(
        discovery = discovery,
        workspace = workspace,
        tab = tab,
        keyword = keyword,
        page = page,
        size = size,
        archived = _state.value.archivedFilter,
        append = false
    )

    suspend fun loadTab(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        tab: WorkflowListTab = _state.value.activeTab,
        keyword: String? = _state.value.keyword,
        page: Int = 0,
        size: Int = 20,
        archived: Boolean = _state.value.archivedFilter,
        append: Boolean = false
    ) {
        _state.value = _state.value.copy(
            activeTab = tab,
            archivedFilter = archived,
            keyword = keyword,
            loading = !append,
            loadingMore = append,
            errorMessage = null
        )
        try {
            val permissions = runCatching {
                api.get(
                    discovery = discovery,
                    path = "/workflow/runtime/permissions",
                    deserializer = WorkflowRuntimePermissions.serializer(),
                    workspace = workspace
                )
            }.getOrDefault(_state.value.permissions)

            val trimmedKw = keyword?.trim()?.takeIf { it.isNotEmpty() }
            val richQuery = buildMap {
                put("page", page.toString())
                put("size", size.coerceIn(1, 50).toString())
                if (trimmedKw != null) put("title", "like:$trimmedKw")
            }
            val legacyQuery = buildMap {
                put("page", page.toString())
                put("size", size.coerceIn(1, 50).toString())
                if (trimmedKw != null) put("keyword", trimmedKw)
            }

            when (tab) {
                WorkflowListTab.PENDING, WorkflowListTab.COMPLETED -> {
                    val tabKey = if (tab == WorkflowListTab.PENDING) "pending" else "completed"
                    val inboxPath = "/workflow/inbox/$tabKey" + if (archived) "/archived" else ""
                    val richResult = runCatching {
                        api.get(
                            discovery = discovery,
                            path = inboxPath,
                            deserializer = WorkflowPageResult.serializer(WorkflowInboxItem.serializer()),
                            workspace = workspace,
                            queryParams = richQuery
                        )
                    }.getOrNull()

                    val (items, total) = if (richResult != null) {
                        richResult.content.map { it.toTaskSummary() } to richResult.totalElements
                    } else if (!archived) {
                        val legacyPath = if (tab == WorkflowListTab.PENDING) {
                            discovery.endpoints.workflowPending
                        } else {
                            discovery.endpoints.workflowCompleted
                        }
                        val fallback = api.get(
                            discovery = discovery,
                            path = legacyPath,
                            deserializer = WorkflowPageResult.serializer(WorkflowTaskSummary.serializer()),
                            workspace = workspace,
                            queryParams = legacyQuery
                        )
                        fallback.content to fallback.totalElements
                    } else {
                        emptyList<WorkflowTaskSummary>() to 0L
                    }
                    val merged = if (append) {
                        (_state.value.tasks + items).distinctBy { it.inboxRowId ?: it.id }
                    } else {
                        items
                    }
                    _state.value = _state.value.copy(
                        loading = false,
                        loadingMore = false,
                        page = page,
                        permissions = permissions,
                        tasks = merged,
                        instances = emptyList(),
                        totalElements = total
                    )
                }
                WorkflowListTab.STARTED, WorkflowListTab.COPIED -> {
                    val viewKey = if (tab == WorkflowListTab.STARTED) "started" else "copied"
                    val matterPath = "/workflow/matters/$viewKey" + if (archived) "/archived" else ""
                    val richResult = runCatching {
                        api.get(
                            discovery = discovery,
                            path = matterPath,
                            deserializer = WorkflowPageResult.serializer(WorkflowMatterRow.serializer()),
                            workspace = workspace,
                            queryParams = richQuery
                        )
                    }.getOrNull()

                    val (items, total) = if (richResult != null) {
                        richResult.content.map { it.toInstanceSummary() } to richResult.totalElements
                    } else if (!archived) {
                        val legacyPath = if (tab == WorkflowListTab.STARTED) {
                            "/workflow/instances/started"
                        } else {
                            "/workflow/instances/copied"
                        }
                        val fallback = api.get(
                            discovery = discovery,
                            path = legacyPath,
                            deserializer = WorkflowPageResult.serializer(WorkflowInstanceSummary.serializer()),
                            workspace = workspace,
                            queryParams = legacyQuery
                        )
                        fallback.content to fallback.totalElements
                    } else {
                        emptyList<WorkflowInstanceSummary>() to 0L
                    }
                    val merged = if (append) {
                        (_state.value.instances + items).distinctBy { it.id }
                    } else {
                        items
                    }
                    _state.value = _state.value.copy(
                        loading = false,
                        loadingMore = false,
                        page = page,
                        permissions = permissions,
                        tasks = emptyList(),
                        instances = merged,
                        totalElements = total
                    )
                }
            }
        } catch (ex: Exception) {
            _state.value = _state.value.copy(loading = false, loadingMore = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    suspend fun loadMore(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        val st = _state.value
        val currentSize = if (st.activeTab == WorkflowListTab.PENDING || st.activeTab == WorkflowListTab.COMPLETED) {
            st.tasks.size
        } else {
            st.instances.size
        }
        if (st.loading || st.loadingMore || currentSize >= st.totalElements) return
        loadTab(
            discovery = discovery,
            workspace = workspace,
            tab = st.activeTab,
            keyword = st.keyword,
            page = st.page + 1,
            size = 20,
            archived = st.archivedFilter,
            append = true
        )
    }

    /** Archives or unarchives personal inbox/matter rows via PC Web's exact archived endpoints. */
    suspend fun toggleArchiveItems(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        ids: List<String>,
        currentlyArchived: Boolean = _state.value.archivedFilter
    ): Result<Unit> {
        val cleanIds = ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) return Result.success(Unit)
        val path = when (_state.value.activeTab) {
            WorkflowListTab.PENDING -> "/workflow/inbox/pending/archived"
            WorkflowListTab.COMPLETED -> "/workflow/inbox/completed/archived"
            WorkflowListTab.STARTED -> "/workflow/matters/started/archived"
            WorkflowListTab.COPIED -> "/workflow/matters/copied/archived"
        }
        return runCatching {
            if (currentlyArchived) {
                api.deleteWithBody(
                    discovery = discovery,
                    path = path,
                    body = cleanIds,
                    serializer = ListSerializer(String.serializer()),
                    workspace = workspace
                )
            } else {
                api.putNoContent(
                    discovery = discovery,
                    path = path,
                    body = cleanIds,
                    serializer = ListSerializer(String.serializer()),
                    workspace = workspace
                )
            }
            loadTab(
                discovery = discovery,
                workspace = workspace,
                tab = _state.value.activeTab,
                keyword = _state.value.keyword,
                page = 0,
                archived = currentlyArchived
            )
        }
    }

    suspend fun openTaskDetail(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        task: WorkflowTaskSummary
    ) = openTaskDetail(discovery, workspace, task, locale = "zh-CN")

    suspend fun openTaskDetail(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        task: WorkflowTaskSummary,
        locale: String
    ) {
        _state.value = _state.value.copy(
            detail = WorkflowDetailState(loading = true, task = task)
        )
        try {
            val form = if (task.hasTaskId) {
                runCatching {
                    api.get(
                        discovery = discovery,
                        path = "/workflow/tasks/${task.id}/form",
                        deserializer = WorkflowRuntimeForm.serializer(),
                        workspace = workspace
                    )
                }.getOrNull()
            } else null

            val resolvedInstanceId = task.processInstanceId.takeIf { it.isNotBlank() }
                ?: form?.processInstanceId?.takeIf { it.isNotBlank() }
                ?: ""

            val progress = if (resolvedInstanceId.isNotBlank()) {
                runCatching {
                    api.get(
                        discovery = discovery,
                        path = "/workflow/instances/$resolvedInstanceId/progress",
                        deserializer = WorkflowProgressResponse.serializer(),
                        workspace = workspace
                    )
                }.getOrNull()
            } else null

            val auditTrail = if (resolvedInstanceId.isNotBlank()) {
                runCatching {
                    api.get(
                        discovery = discovery,
                        path = "/workflow/instances/$resolvedInstanceId/actions",
                        deserializer = WorkflowAuditTrailResponse.serializer(),
                        workspace = workspace,
                        queryParams = mapOf("page" to "0", "size" to "50")
                    )
                }.getOrNull()
            } else null

            val effectiveBusinessKey = task.businessKey ?: form?.businessKey ?: progress?.matter?.businessKey
            val businessPair = if (effectiveBusinessKey?.startsWith("app-form:") == true) {
                // Active tasks try task-scoped snapshot first; completed tasks & fallback ALWAYS use instance-scoped snapshot!
                val taskSnap = if (task.hasTaskId && task.actionable) {
                    loadAndFormatBusinessFormSnapshot(
                        discovery = discovery,
                        workspace = workspace,
                        snapshotPath = "/app/workflow/tasks/${task.id}/business-form",
                        locale = locale
                    )
                } else null
                taskSnap ?: if (resolvedInstanceId.isNotBlank()) {
                    loadAndFormatBusinessFormSnapshot(
                        discovery = discovery,
                        workspace = workspace,
                        snapshotPath = "/app/workflow/instances/$resolvedInstanceId/business-form",
                        locale = locale
                    )
                } else null
            } else null
            val businessForm = businessPair?.first
            val businessDesc = businessPair?.second

            val diagram = progress?.diagram
            val parsedDiagram = diagram?.let {
                BpmnDiagramParser.parse(it.bpmnXml, it.activities, it.activeActivityIds)
            }
            val initialNode = pickInitialNodeId(diagram, parsedDiagram)
            val initialActiveOnly = initialNode != null && diagram?.activeActivityIds?.contains(initialNode) == true

            // Fence stale load if the user already closed or switched to another task.
            if (_state.value.detail?.task?.id != task.id) return

            _state.value = _state.value.copy(
                detail = WorkflowDetailState(
                    loading = false,
                    task = task,
                    runtimeForm = form,
                    businessForm = businessForm,
                    businessFormDescriptor = businessDesc,
                    progress = progress,
                    parsedDiagram = parsedDiagram,
                    selectedNodeId = initialNode,
                    nodeHistoryActiveOnly = initialActiveOnly,
                    auditEvents = auditTrail?.events?.content.orEmpty(),
                    recordedFromStart = auditTrail?.recordedFromStart ?: true
                )
            )
            if (resolvedInstanceId.isNotBlank() && initialNode != null) {
                selectDiagramNode(discovery, workspace, initialNode, initialActiveOnly, page = 0)
            }
        } catch (ex: Exception) {
            if (_state.value.detail?.task?.id != task.id) return
            _state.value = _state.value.copy(
                detail = WorkflowDetailState(loading = false, task = task, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
            )
        }
    }

    suspend fun openInstanceDetail(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        instance: WorkflowInstanceSummary
    ) = openInstanceDetail(discovery, workspace, instance, locale = "zh-CN", chainStack = emptyList())

    suspend fun openInstanceDetail(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        instance: WorkflowInstanceSummary,
        locale: String,
        chainStack: List<String> = emptyList()
    ) {
        _state.value = _state.value.copy(
            detail = WorkflowDetailState(
                loading = true,
                instance = instance,
                instanceChainStack = chainStack
            )
        )
        try {
            val progress = runCatching {
                api.get(
                    discovery = discovery,
                    path = "/workflow/instances/${instance.id}/progress",
                    deserializer = WorkflowProgressResponse.serializer(),
                    workspace = workspace
                )
            }.getOrNull()
            val auditTrail = runCatching {
                api.get(
                    discovery = discovery,
                    path = "/workflow/instances/${instance.id}/actions",
                    deserializer = WorkflowAuditTrailResponse.serializer(),
                    workspace = workspace,
                    queryParams = mapOf("page" to "0", "size" to "50")
                )
            }.getOrNull()
            val effectiveBusinessKey = instance.businessKey ?: progress?.matter?.businessKey
            val (businessForm, businessDesc) = if (effectiveBusinessKey?.startsWith("app-form:") == true) {
                loadAndFormatBusinessFormSnapshot(
                    discovery = discovery,
                    workspace = workspace,
                    snapshotPath = "/app/workflow/instances/${instance.id}/business-form",
                    locale = locale
                ) ?: (null to null)
            } else (null to null)

            val diagram = progress?.diagram
            val parsedDiagram = diagram?.let {
                BpmnDiagramParser.parse(it.bpmnXml, it.activities, it.activeActivityIds)
            }
            val initialNode = pickInitialNodeId(diagram, parsedDiagram)
            val initialActiveOnly = initialNode != null && diagram?.activeActivityIds?.contains(initialNode) == true

            // Fence stale load if the user already closed or switched away.
            if (_state.value.detail?.instance?.id != instance.id) return

            _state.value = _state.value.copy(
                detail = WorkflowDetailState(
                    loading = false,
                    instance = instance,
                    businessForm = businessForm,
                    businessFormDescriptor = businessDesc,
                    progress = progress,
                    parsedDiagram = parsedDiagram,
                    selectedNodeId = initialNode,
                    nodeHistoryActiveOnly = initialActiveOnly,
                    auditEvents = auditTrail?.events?.content.orEmpty(),
                    recordedFromStart = auditTrail?.recordedFromStart ?: true,
                    instanceChainStack = chainStack
                )
            )
            if (initialNode != null) {
                selectDiagramNode(discovery, workspace, initialNode, initialActiveOnly, page = 0)
            }
        } catch (ex: Exception) {
            if (_state.value.detail?.instance?.id != instance.id) return
            _state.value = _state.value.copy(
                detail = WorkflowDetailState(
                    loading = false,
                    instance = instance,
                    instanceChainStack = chainStack,
                    errorMessage = api.formatError(ex, MobileErrorContext.LOAD)
                )
            )
        }
    }

    /** Loads paginated node execution & approval history for the clicked BPMN node (matching PC ProgressDrawer). */
    suspend fun selectDiagramNode(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        nodeId: String,
        activeOnly: Boolean = false,
        page: Int = 0
    ) {
        val current = _state.value.detail ?: return
        val instanceId = current.activeInstanceId ?: return
        _state.value = _state.value.copy(
            detail = current.copy(
                selectedNodeId = nodeId,
                nodeHistoryActiveOnly = activeOnly,
                nodeHistoryLoading = true,
                nodeHistoryPage = page
            )
        )
        try {
            val res = api.get(
                discovery = discovery,
                path = "/workflow/instances/$instanceId/nodes/$nodeId",
                deserializer = WorkflowPageResult.serializer(WorkflowNodeExecution.serializer()),
                workspace = workspace,
                queryParams = mapOf(
                    "page" to page.toString(),
                    "size" to "20",
                    "activeOnly" to activeOnly.toString()
                )
            )
            val latest = _state.value.detail ?: return
            if (latest.activeInstanceId != instanceId || latest.selectedNodeId != nodeId) return
            _state.value = _state.value.copy(
                detail = latest.copy(
                    nodeHistoryLoading = false,
                    nodeHistory = res.content,
                    nodeHistoryTotal = res.totalElements,
                    nodeHistoryPage = page
                )
            )
        } catch (_: Exception) {
            val latest = _state.value.detail ?: return
            if (latest.activeInstanceId != instanceId || latest.selectedNodeId != nodeId) return
            _state.value = _state.value.copy(
                detail = latest.copy(nodeHistoryLoading = false, nodeHistory = emptyList(), nodeHistoryTotal = 0)
            )
        }
    }

    /** Navigates to `previousInstanceId` or `nextInstanceId` in a resubmission chain (matching PC ProgressChain). */
    suspend fun navigateLinkedInstance(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        targetInstanceId: String,
        locale: String = "zh-CN"
    ) {
        val cur = _state.value.detail ?: return
        val curId = cur.activeInstanceId
        val nextStack = if (!curId.isNullOrBlank()) cur.instanceChainStack + curId else cur.instanceChainStack
        openInstanceDetail(
            discovery = discovery,
            workspace = workspace,
            instance = WorkflowInstanceSummary(id = targetInstanceId),
            locale = locale,
            chainStack = nextStack
        )
    }

    suspend fun navigateBackLinkedInstance(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        locale: String = "zh-CN"
    ) {
        val cur = _state.value.detail ?: return
        val previousId = cur.instanceChainStack.lastOrNull() ?: return
        val remaining = cur.instanceChainStack.dropLast(1)
        openInstanceDetail(
            discovery = discovery,
            workspace = workspace,
            instance = WorkflowInstanceSummary(id = previousId),
            locale = locale,
            chainStack = remaining
        )
    }

    private fun pickInitialNodeId(
        diagram: WorkflowInstanceDiagram?,
        parsed: ParsedBpmnDiagram?
    ): String? {
        if (diagram == null) return parsed?.nodes?.firstOrNull { it.kind == BpmnNodeKind.USER_TASK }?.id
        diagram.activeActivityIds.firstOrNull { it.isNotBlank() }?.let { return it }
        diagram.activities.lastOrNull { it.activityType.equals("userTask", ignoreCase = true) }?.activityId?.let { return it }
        diagram.activities.lastOrNull()?.activityId?.let { return it }
        return parsed?.nodes?.firstOrNull { it.kind == BpmnNodeKind.USER_TASK }?.id ?: parsed?.nodes?.firstOrNull()?.id
    }

    /**
     * Loads the server-authorized immutable business form snapshot for `app-form:` workflow tasks/instances,
     * hydrates any `LIVE` fields, reference labels, and identity labels, and flattens visible fields and
     * detail tables into human-readable rows (zero raw field keys or UUIDs).
     */
    private suspend fun loadAndFormatBusinessFormSnapshot(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        snapshotPath: String,
        locale: String
    ): Pair<WorkflowBusinessFormDisplay, ApplicationFormRuntimeView>? {
        val snapshot = runCatching {
            api.get(
                discovery = discovery,
                path = snapshotPath,
                deserializer = ApplicationFormSubmissionSnapshot.serializer(),
                workspace = workspace
            )
        }.getOrNull() ?: return null

        val desc = snapshot.form
        val record = snapshot.record
        val doc = desc.document
        val detailIds = doc.details.map { it.detailId }.toSet()

        val values = linkedMapOf<String, JsonElement?>()
        val detailRows = linkedMapOf<String, List<FormDetailRow>>()
        record.values.forEach { (k, v) ->
            if (k in detailIds && v is JsonArray) {
                detailRows[k] = v.mapIndexedNotNull { idx, el ->
                    (el as? JsonObject)?.let { FormDetailRow.fromJsonObject(it, fallbackClientId = "$k-$idx") }
                }
            } else {
                values[k] = v
            }
        }

        val refLabels = linkedMapOf<String, String>()
        record.referenceSnapshots.forEach { snap ->
            snap.label?.takeIf { it.isNotBlank() }?.let { lbl ->
                refLabels["${snap.relationId}:${snap.targetRecordId}"] = lbl
                refLabels["${snap.relationId}:${snap.targetRecordId.lowercase()}"] = lbl
            }
        }

        val valueLabels = record.valueLabels
            .mapValues { it.value.label.orEmpty() }
            .filterValues { it.isNotBlank() }
            .toMutableMap()
        val fieldComponents = MobileFormLayoutFlattener.indexFieldComponents(doc)
        val identityLabels = linkedMapOf<String, String>()

        fun seedIdentityFromLabels(vals: Map<String, JsonElement?>, labels: Map<String, FormRecordReferenceLabel>) {
            labels.forEach { (fid, labelObj) ->
                val lbl = labelObj.label?.trim().orEmpty()
                if (lbl.isEmpty()) return@forEach
                val field = doc.fieldById(fid) ?: return@forEach
                val comp = fieldComponents[fid] ?: return@forEach
                val kind = IdentityDirectoryCodec.kindForComponent(comp.componentType) ?: return@forEach
                if (IdentityDirectoryCodec.isMultiple(field, comp)) return@forEach
                val rawId = labelObj.id?.trim()?.takeIf { it.isNotEmpty() }
                    ?: (vals[fid] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (rawId.isNotEmpty() && rawId != "***") {
                    identityLabels["${kind.name}:$rawId"] = lbl
                    identityLabels["${kind.name}:${rawId.lowercase()}"] = lbl
                }
            }
        }
        seedIdentityFromLabels(values, record.valueLabels)

        // Hydrate LIVE reference values & server valueLabels (e.g. 转正申请.originDepartmentId)
        val liveQueries = linkedMapOf<String, MutableSet<String>>()
        for (source in doc.fields) {
            val ref = source.reference ?: continue
            if (!ref.hasLiveMappings()) continue
            val targetId = (values[source.fieldId] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (uuidRegex.matches(targetId)) {
                liveQueries.getOrPut(ref.relationId) { linkedSetOf() }.add(targetId)
            }
        }
        if (liveQueries.isNotEmpty()) {
            val liveByKey = linkedMapOf<String, FormReferenceLiveView>()
            for ((relId, ids) in liveQueries) {
                ids.chunked(100).forEach { chunk ->
                    val rows = runCatching {
                        api.post(
                            discovery = discovery,
                            path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/references/$relId/live/resolve",
                            body = FormReferenceLiveBatchQuery(desc.runtimeIdentity(), chunk),
                            serializer = FormReferenceLiveBatchQuery.serializer(),
                            deserializer = ListSerializer(FormReferenceLiveView.serializer()),
                            workspace = workspace,
                            idempotent = true
                        )
                    }.getOrNull().orEmpty()
                    rows.forEach { view ->
                        val tid = view.targetRecordId ?: return@forEach
                        liveByKey["$relId:$tid"] = view
                        liveByKey["$relId:${tid.lowercase()}"] = view
                    }
                }
            }
            for (source in doc.fields) {
                val ref = source.reference ?: continue
                val liveMaps = ref.mappings.filter { it.mode == "LIVE" }
                if (liveMaps.isEmpty()) continue
                val targetId = (values[source.fieldId] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                val liveRow = liveByKey["${ref.relationId}:$targetId"]
                    ?: liveByKey["${ref.relationId}:${targetId.lowercase()}"]
                    ?: continue
                liveMaps.forEach { m ->
                    val dest = doc.fieldById(m.destinationFieldId) ?: return@forEach
                    if (dest.referenceValueMode == "LIVE") {
                        values[dest.fieldId] = FormValueCodec.toJsonElement(dest, liveRow.values[dest.fieldId])
                        liveRow.valueLabels[dest.fieldId]?.label?.takeIf { it.isNotBlank() }?.let { lbl ->
                            valueLabels[dest.fieldId] = lbl
                        }
                    }
                }
                seedIdentityFromLabels(values, liveRow.valueLabels)
            }
        }

        // Resolve any missing business reference labels (parent + detail rows)
        val missingRefIds = linkedMapOf<String, MutableSet<String>>()
        fun collectMissingRefs(fields: List<ApplicationFormRuntimeFieldDefinition>, row: Map<String, JsonElement?>) {
            fields.forEach { f ->
                val relId = f.reference?.relationId ?: return@forEach
                val tid = (row[f.fieldId] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (uuidRegex.matches(tid) &&
                    !refLabels.containsKey("$relId:$tid") &&
                    !refLabels.containsKey("$relId:${tid.lowercase()}")
                ) {
                    missingRefIds.getOrPut(relId) { linkedSetOf() }.add(tid)
                }
            }
        }
        collectMissingRefs(doc.fields, values)
        doc.details.forEach { d -> detailRows[d.detailId].orEmpty().forEach { r -> collectMissingRefs(d.fields, r.values) } }
        val identityQuery = mapOf("formId" to desc.formId, "formVersion" to desc.formVersion.toString())
        for ((relId, ids) in missingRefIds) {
            ids.chunked(100).forEach { chunk ->
                val resolved = runCatching {
                    api.post(
                        discovery = discovery,
                        path = "/app/runtime/applications/${desc.applicationId}/pages/${desc.pageId}/references/$relId/resolve",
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
                        refLabels["$relId:${opt.id}"] = opt.label
                        refLabels["$relId:${opt.id.lowercase()}"] = opt.label
                    }
                }
            }
        }

        // Flatten visible items in PC scene layout order
        val renderItems = MobileFormLayoutFlattener.flatten(
            document = doc,
            values = values,
            currentRecordState = record.state,
            canWriteRecord = false,
            locale = locale,
            sceneId = desc.sceneId,
            readOnlyView = true
        )
        val outFields = mutableListOf<WorkflowBusinessFieldRow>()
        val outDetails = mutableListOf<WorkflowBusinessDetailSection>()
        val seenFields = linkedSetOf<String>()

        fun collectItems(items: List<MobileRenderItem>) {
            for (item in items) {
                when (item) {
                    is MobileRenderItem.FieldItem -> {
                        val f = item.field
                        if (!seenFields.add(f.fieldId)) continue
                        val raw = values[f.fieldId]
                        val isAtt = item.component.componentType == "field.attachment"
                        val attachments = if (isAtt) FormAttachmentCodec.parse(raw) else emptyList()
                        val display = MobileFormLayoutFlattener.formatFieldValueForDisplay(
                            field = f,
                            raw = raw,
                            component = item.component,
                            valueLabel = valueLabels[f.fieldId],
                            resolvedReferenceLabels = refLabels,
                            resolvedIdentityLabels = identityLabels,
                            locale = locale
                        )
                        val label = item.component.localizedLabel(locale).ifBlank { f.localizedLabel(locale) }
                        val rawTargetId = (raw as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                        val canDrill = f.reference?.allowDrillThrough == true && uuidRegex.matches(rawTargetId)
                        outFields.add(
                            WorkflowBusinessFieldRow(
                                fieldId = f.fieldId,
                                label = label,
                                value = display,
                                isLive = f.referenceValueMode == "LIVE",
                                isAttachment = isAtt,
                                attachments = attachments,
                                drillThroughRelationId = if (canDrill) f.reference?.relationId else null,
                                drillThroughTargetId = if (canDrill) rawTargetId else null
                            )
                        )
                    }
                    is MobileRenderItem.DetailTableItem -> {
                        val rows = detailRows[item.detail.detailId].orEmpty()
                        val formattedRows = rows.map { row ->
                            item.detail.fields.map { df ->
                                val rawCell = row.values[df.fieldId]
                                val rawStr = (rawCell as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                                val snapLabel = df.reference?.let { ref ->
                                    record.referenceSnapshots.firstOrNull {
                                        it.detailId == item.detail.detailId &&
                                            it.relationId == ref.relationId &&
                                            it.targetRecordId.equals(rawStr, ignoreCase = true)
                                    }?.label
                                }
                                val display = MobileFormLayoutFlattener.formatFieldValueForDisplay(
                                    field = df,
                                    raw = rawCell,
                                    valueLabel = snapLabel,
                                    resolvedReferenceLabels = refLabels,
                                    resolvedIdentityLabels = identityLabels,
                                    locale = locale
                                )
                                df.localizedLabel(locale) to display
                            }
                        }
                        val detailLabel = item.component.localizedLabel(locale).ifBlank { item.detail.localizedLabel(locale) }
                        outDetails.add(
                            WorkflowBusinessDetailSection(
                                detailId = item.detail.detailId,
                                label = detailLabel,
                                rows = formattedRows
                            )
                        )
                    }
                    is MobileRenderItem.MatrixContainer -> item.cells.forEach(::collectItems)
                    is MobileRenderItem.TabBar -> item.tabs.forEach { collectItems(it.items) }
                    else -> Unit
                }
            }
        }
        collectItems(renderItems)
        if (outFields.isEmpty() && outDetails.isEmpty()) return null
        val displayObj = WorkflowBusinessFormDisplay(
            formName = desc.formName.ifBlank { desc.pageName },
            applicationId = desc.applicationId,
            pageId = desc.pageId,
            formId = desc.formId,
            formVersion = desc.formVersion,
            fields = outFields,
            details = outDetails
        )
        return displayObj to desc
    }

    suspend fun claimTask(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        taskId: String
    ): Result<WorkflowTaskSummary> = runTaskMutation {
        api.postEmpty(
            discovery = discovery,
            path = "/workflow/tasks/$taskId/claim",
            deserializer = WorkflowTaskSummary.serializer(),
            workspace = workspace,
            idempotent = true
        )
    }

    suspend fun completeTask(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        taskId: String,
        comment: String? = null,
        variables: Map<String, JsonElement> = emptyMap(),
        idempotencyKey: String = "mob-complete-${Sha256Pkce.randomUrlSafeToken(16)}"
    ): Result<WorkflowInstanceSummary> = runTaskMutation {
        api.post(
            discovery = discovery,
            path = "/workflow/tasks/$taskId/complete",
            body = CompleteTaskCommand(variables = variables, comment = comment, idempotencyKey = idempotencyKey),
            serializer = CompleteTaskCommand.serializer(),
            deserializer = WorkflowInstanceSummary.serializer(),
            workspace = workspace,
            idempotent = true
        )
    }

    suspend fun rejectTask(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        taskId: String,
        reason: String,
        idempotencyKey: String = "mob-reject-${Sha256Pkce.randomUrlSafeToken(16)}"
    ): Result<WorkflowInstanceSummary> = runTaskMutation {
        api.post(
            discovery = discovery,
            path = "/workflow/tasks/$taskId/reject",
            body = CancelWorkflowCommand(reason = reason.trim(), idempotencyKey = idempotencyKey),
            serializer = CancelWorkflowCommand.serializer(),
            deserializer = WorkflowInstanceSummary.serializer(),
            workspace = workspace,
            idempotent = true
        )
    }

    suspend fun withdrawInstance(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        instanceId: String,
        reason: String,
        idempotencyKey: String = "mob-withdraw-${Sha256Pkce.randomUrlSafeToken(16)}"
    ): Result<WorkflowInstanceSummary> = runTaskMutation {
        api.post(
            discovery = discovery,
            path = "/workflow/instances/$instanceId/withdraw",
            body = CancelWorkflowCommand(reason = reason.trim(), idempotencyKey = idempotencyKey),
            serializer = CancelWorkflowCommand.serializer(),
            deserializer = WorkflowInstanceSummary.serializer(),
            workspace = workspace,
            idempotent = true
        )
    }

    /** Cancels/terminates a running process instance (`POST /workflow/instances/{id}/cancel`, matching PC Matters). */
    suspend fun cancelInstance(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        instanceId: String,
        reason: String,
        idempotencyKey: String = "mob-cancel-${Sha256Pkce.randomUrlSafeToken(16)}"
    ): Result<WorkflowInstanceSummary> = runTaskMutation {
        api.post(
            discovery = discovery,
            path = "/workflow/instances/$instanceId/cancel",
            body = CancelWorkflowCommand(reason = reason.trim(), idempotencyKey = idempotencyKey),
            serializer = CancelWorkflowCommand.serializer(),
            deserializer = WorkflowInstanceSummary.serializer(),
            workspace = workspace,
            idempotent = true
        )
    }

    /** Opens the Start Process picker (`GET /workflow/matters/startable`). */
    suspend fun openStartProcessSheet(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        _state.value = _state.value.copy(startSheet = StartWorkflowSheetState(loading = true))
        try {
            val res = api.get(
                discovery = discovery,
                path = "/workflow/matters/startable",
                deserializer = WorkflowPageResult.serializer(WorkflowStartOption.serializer()),
                workspace = workspace,
                queryParams = mapOf("page" to "0", "size" to "50", "sort" to "name,asc")
            )
            _state.value = _state.value.copy(
                startSheet = StartWorkflowSheetState(
                    loading = false,
                    startableOptions = res.content,
                    errorMessage = if (res.content.isEmpty()) "暂无可发起的已发布流程" else null
                )
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                startSheet = StartWorkflowSheetState(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
            )
        }
    }

    suspend fun selectStartProcessDefinition(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        option: WorkflowStartOption
    ) {
        val current = _state.value.startSheet ?: StartWorkflowSheetState()
        _state.value = _state.value.copy(
            startSheet = current.copy(loading = true, selectedOption = option, initialTitle = option.name, errorMessage = null)
        )
        try {
            val form = api.get(
                discovery = discovery,
                path = "/workflow/definitions/${option.id}/start-form",
                deserializer = WorkflowRuntimeForm.serializer(),
                workspace = workspace,
                queryParams = if (option.latestVersion > 0) mapOf("version" to option.latestVersion.toString()) else emptyMap()
            )
            _state.value = _state.value.copy(
                startSheet = _state.value.startSheet?.copy(
                    loading = false,
                    runtimeForm = form,
                    errorMessage = null
                )
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                startSheet = _state.value.startSheet?.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
            )
        }
    }

    /** Opens the Resubmit Process sheet (`GET /workflow/instances/{id}/resubmission-form`). */
    suspend fun openResubmitProcessSheet(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        instanceId: String
    ) {
        _state.value = _state.value.copy(
            startSheet = StartWorkflowSheetState(isResubmit = true, sourceInstanceId = instanceId, loading = true)
        )
        try {
            val res = api.get(
                discovery = discovery,
                path = "/workflow/instances/$instanceId/resubmission-form",
                deserializer = WorkflowResubmissionView.serializer(),
                workspace = workspace
            )
            val option = WorkflowStartOption(
                id = res.source.definitionId.orEmpty(),
                name = res.source.definitionName ?: res.source.title.orEmpty(),
                latestVersion = res.source.definitionVersion
            )
            _state.value = _state.value.copy(
                startSheet = StartWorkflowSheetState(
                    isResubmit = true,
                    sourceInstanceId = instanceId,
                    loading = false,
                    selectedOption = option,
                    runtimeForm = res.form,
                    initialTitle = res.source.title.orEmpty(),
                    initialBusinessKey = res.source.businessKey.orEmpty(),
                    initialCcUserIds = res.ccUserIds
                )
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                startSheet = StartWorkflowSheetState(
                    isResubmit = true,
                    sourceInstanceId = instanceId,
                    loading = false,
                    errorMessage = api.formatError(ex, MobileErrorContext.LOAD)
                )
            )
        }
    }

    suspend fun submitStartOrResubmitProcess(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        title: String,
        businessKey: String?,
        variables: Map<String, JsonElement>,
        ccUserIds: List<String> = emptyList(),
        idempotencyKey: String = "mob-start-${Sha256Pkce.randomUrlSafeToken(16)}"
    ): Result<WorkflowInstanceSummary> {
        val sheet = _state.value.startSheet ?: return Result.failure(IllegalStateException("发起弹窗未打开"))
        val option = sheet.selectedOption ?: return Result.failure(IllegalStateException("请选择流程"))
        val form = sheet.runtimeForm
        _state.value = _state.value.copy(startSheet = sheet.copy(submitting = true, errorMessage = null))
        return try {
            val cmd = StartProcessCommand(
                version = form?.definitionVersion ?: option.latestVersion.takeIf { it > 0 },
                businessKey = businessKey?.trim()?.takeIf { it.isNotEmpty() },
                title = title.trim().ifBlank { option.name },
                variables = variables,
                ccUserIds = ccUserIds,
                idempotencyKey = idempotencyKey
            )
            val created = if (sheet.isResubmit && !sheet.sourceInstanceId.isNullOrBlank()) {
                api.post(
                    discovery = discovery,
                    path = "/workflow/instances/${sheet.sourceInstanceId}/resubmit",
                    body = cmd,
                    serializer = StartProcessCommand.serializer(),
                    deserializer = WorkflowInstanceSummary.serializer(),
                    workspace = workspace,
                    idempotent = true
                )
            } else {
                api.post(
                    discovery = discovery,
                    path = "/workflow/definitions/${option.id}/instances",
                    body = cmd,
                    serializer = StartProcessCommand.serializer(),
                    deserializer = WorkflowInstanceSummary.serializer(),
                    workspace = workspace,
                    idempotent = true
                )
            }
            _state.value = _state.value.copy(startSheet = null, detail = null)
            runCatching { loadTab(discovery, workspace, tab = WorkflowListTab.STARTED, archived = false) }
            Result.success(created)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                startSheet = _state.value.startSheet?.copy(submitting = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            )
            Result.failure(ex)
        }
    }

    /** Opens a task detail directly by {@code taskId} (e.g. from notification, Home overview, or QR deep link). */
    suspend fun openTaskById(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        taskId: String,
        locale: String = "zh-CN"
    ) {
        val existing = _state.value.tasks.firstOrNull { it.id == taskId || it.inboxRowId == taskId }
        if (existing != null) {
            openTaskDetail(discovery, workspace, existing, locale)
            return
        }
        val inboxItem = runCatching {
            api.get(
                discovery = discovery,
                path = "/workflow/inbox/tasks/$taskId",
                deserializer = WorkflowInboxItem.serializer(),
                workspace = workspace
            )
        }.getOrNull()
        if (inboxItem != null) {
            openTaskDetail(discovery, workspace, inboxItem.toTaskSummary(), locale)
            return
        }
        val form = runCatching {
            api.get(
                discovery = discovery,
                path = "/workflow/tasks/$taskId/form",
                deserializer = WorkflowRuntimeForm.serializer(),
                workspace = workspace
            )
        }.getOrNull()
        val synthetic = WorkflowTaskSummary(
            id = taskId,
            processInstanceId = form?.processInstanceId.orEmpty(),
            businessKey = form?.businessKey,
            actionable = form != null
        )
        openTaskDetail(discovery, workspace, synthetic, locale)
    }

    /** Opens a workflow instance detail directly by {@code instanceId}. */
    suspend fun openInstanceById(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        instanceId: String,
        locale: String = "zh-CN"
    ) {
        val existing = _state.value.instances.firstOrNull { it.id == instanceId }
        if (existing != null) {
            openInstanceDetail(discovery, workspace, existing, locale)
            return
        }
        openInstanceDetail(
            discovery = discovery,
            workspace = workspace,
            instance = WorkflowInstanceSummary(id = instanceId),
            locale = locale
        )
    }

    /** Approves multiple selected pending tasks sequentially with independent per-task idempotency keys. */
    suspend fun batchApproveTasks(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        taskIds: List<String>,
        comment: String? = null
    ): BatchApprovalResult {
        val distinctIds = taskIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (distinctIds.isEmpty()) return BatchApprovalResult()
        _state.value = _state.value.copy(batchActionInFlight = true, batchSummaryMessage = null, errorMessage = null)
        val succeeded = mutableListOf<String>()
        val failed = linkedMapOf<String, String>()
        for (taskId in distinctIds) {
            try {
                api.post(
                    discovery = discovery,
                    path = "/workflow/tasks/$taskId/complete",
                    body = CompleteTaskCommand(
                        variables = emptyMap(),
                        comment = comment?.trim()?.takeIf { it.isNotEmpty() },
                        idempotencyKey = "mob-batch-approve-${Sha256Pkce.randomUrlSafeToken(16)}"
                    ),
                    serializer = CompleteTaskCommand.serializer(),
                    deserializer = WorkflowInstanceSummary.serializer(),
                    workspace = workspace,
                    idempotent = true
                )
                succeeded.add(taskId)
            } catch (ex: Exception) {
                failed[taskId] = api.formatError(ex, MobileErrorContext.SUBMIT)
            }
        }
        val summary = if (failed.isEmpty()) {
            "已批量同意 ${succeeded.size} 项审批"
        } else {
            "已完成 ${succeeded.size} 项，${failed.size} 项失败"
        }
        _state.value = _state.value.copy(
            batchActionInFlight = false,
            batchSummaryMessage = summary
        )
        runCatching { loadTab(discovery, workspace, tab = WorkflowListTab.PENDING) }
        return BatchApprovalResult(succeededIds = succeeded, failedErrors = failed)
    }

    private suspend fun <T> runTaskMutation(block: suspend () -> T): Result<T> {
        _state.value = _state.value.copy(
            detail = _state.value.detail?.copy(actionInFlight = true, errorMessage = null)
        )
        return try {
            val result = block()
            _state.value = _state.value.copy(
                detail = _state.value.detail?.copy(actionInFlight = false)
            )
            Result.success(result)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(
                detail = _state.value.detail?.copy(actionInFlight = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            )
            Result.failure(ex)
        }
    }

    private fun WorkflowInboxItem.toTaskSummary(): WorkflowTaskSummary = WorkflowTaskSummary(
        id = taskId?.takeIf { it.isNotBlank() } ?: id,
        processInstanceId = processInstanceId,
        definitionName = definitionName,
        name = taskName,
        createdAt = createdAt,
        dueAt = dueAt,
        completedAt = handledAt,
        priority = priority ?: 0,
        claimable = claimable,
        actionable = actionable,
        instanceTitle = title,
        inboxRowId = id,
        hasTaskId = !taskId.isNullOrBlank(),
        starterName = starterName,
        assigneeName = assigneeName,
        actorName = actorName,
        outcome = outcome,
        instanceStatus = instanceStatus,
        comment = comment,
        assigned = assigned
    )

    private fun WorkflowMatterRow.toInstanceSummary(): WorkflowInstanceSummary = WorkflowInstanceSummary(
        id = id,
        definitionId = definitionId,
        definitionName = definitionName,
        definitionVersion = definitionVersion,
        businessKey = businessKey,
        title = title,
        starterName = starterName,
        status = status,
        startedAt = startedAt,
        endedAt = endedAt,
        canWithdraw = canWithdraw,
        canCancel = canCancel,
        canResubmit = canResubmit,
        previousInstanceId = previousInstanceId,
        nextInstanceId = nextInstanceId
    )
}
