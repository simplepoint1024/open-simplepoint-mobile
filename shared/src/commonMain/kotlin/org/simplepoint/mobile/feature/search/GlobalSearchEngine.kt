package org.simplepoint.mobile.feature.search

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.auth.WorkspaceScopeType
import org.simplepoint.mobile.core.network.SimplePointApiException
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.feature.contacts.ContactMemberView
import org.simplepoint.mobile.feature.contacts.ContactsPagedResult
import org.simplepoint.mobile.feature.contacts.ExternalContactView
import org.simplepoint.mobile.feature.personal.PersonalTodoView
import org.simplepoint.mobile.feature.workflow.WorkflowInstanceSummary
import org.simplepoint.mobile.feature.workflow.WorkflowPageResult
import org.simplepoint.mobile.feature.workflow.WorkflowTaskSummary
import org.simplepoint.mobile.feature.workspace.MobileAppEntry

/** Single authorized search hit returned by {@code GET /common/search}. */
@Serializable
data class GlobalServerSearchHit(
    val id: String = "",
    val type: String = "",
    val category: String = "",
    val title: String = "",
    val snippet: String? = null,
    val url: String = "",
    val badge: String? = null,
    val updatedAt: String? = null
)

/** Grouped hits for one authorized category returned by {@code GET /common/search}. */
@Serializable
data class GlobalServerSearchCategory(
    val key: String = "",
    val type: String = "",
    val count: Int = 0,
    val items: List<GlobalServerSearchHit> = emptyList()
)

/** Top-level response contract for {@code GET /common/search}. */
@Serializable
data class GlobalServerSearchResponse(
    val query: String = "",
    val limit: Int = 6,
    val totalHits: Int = 0,
    val searchedTypes: List<String> = emptyList(),
    val degradedTypes: List<String> = emptyList(),
    val categories: List<GlobalServerSearchCategory> = emptyList()
)

/** Aggregated cross-module search result shown by the mobile Global Search overlay. */
data class GlobalSearchUiState(
    val query: String = "",
    val loading: Boolean = false,
    val serverCategories: List<GlobalServerSearchCategory> = emptyList(),
    val degradedTypes: List<String> = emptyList(),
    val apps: List<MobileAppEntry> = emptyList(),
    val members: List<ContactMemberView> = emptyList(),
    val externalContacts: List<ExternalContactView> = emptyList(),
    val workflowTasks: List<WorkflowTaskSummary> = emptyList(),
    val workflowInstances: List<WorkflowInstanceSummary> = emptyList(),
    val todos: List<PersonalTodoView> = emptyList(),
    val usedUnifiedEndpoint: Boolean = false,
    val errorMessage: String? = null
) {
    val serverHitCount: Int
        get() = serverCategories.sumOf { it.items.size }

    val totalHitCount: Int
        get() = serverHitCount + apps.size + members.size + externalContacts.size +
            workflowTasks.size + workflowInstances.size + todos.size

    val isEmpty: Boolean get() = totalHitCount == 0
}

/**
 * Executes unified read-only search across platform global search ({@code GET /common/search}:
 * policies, announcements, news, contacts, approvals, knowledge base), published apps, and personal
 * todos while gracefully falling back to legacy contact/workflow endpoints on older servers.
 */
class GlobalSearchEngine(
    private val api: SimplePointHttpClient
) {
    private val _state = MutableStateFlow(GlobalSearchUiState())
    val state: StateFlow<GlobalSearchUiState> = _state.asStateFlow()

    fun clear() {
        _state.value = GlobalSearchUiState()
    }

    suspend fun search(
        query: String,
        discovery: MobileDiscoveryDocument?,
        workspace: TenantWorkspaceContext?,
        localApps: List<MobileAppEntry>,
        localTodos: List<PersonalTodoView>
    ) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _state.value = GlobalSearchUiState()
            return
        }
        val lower = trimmed.lowercase()
        val matchedApps = localApps.filter { app ->
            app.title.lowercase().contains(lower) ||
                app.groupTitle.orEmpty().lowercase().contains(lower) ||
                app.menuHierarchy.any { it.lowercase().contains(lower) }
        }.take(10)

        val matchedTodos = localTodos.filter { todo ->
            todo.title.lowercase().contains(lower) ||
                todo.content.orEmpty().lowercase().contains(lower)
        }.take(10)

        _state.value = GlobalSearchUiState(
            query = trimmed,
            loading = discovery != null && workspace != null,
            apps = matchedApps,
            todos = matchedTodos
        )

        if (discovery == null || workspace == null) {
            return
        }

        // Prefer the unified server-authorized GET /common/search endpoint when advertised.
        val unifiedPath = discovery.endpoints.globalSearch.trim().ifBlank { "/common/search" }
        val tryUnified = discovery.capabilities.globalSearch && unifiedPath.isNotBlank()
        if (tryUnified) {
            val unifiedRes = runCatching {
                api.get(
                    discovery = discovery,
                    path = unifiedPath,
                    deserializer = GlobalServerSearchResponse.serializer(),
                    workspace = workspace,
                    queryParams = mapOf(
                        "q" to trimmed,
                        "limit" to "6"
                    )
                )
            }
            if (unifiedRes.isSuccess) {
                if (_state.value.query != trimmed) return
                val payload = unifiedRes.getOrThrow()
                val nonEmptyCategories = payload.categories.filter { it.items.isNotEmpty() }
                _state.value = _state.value.copy(
                    loading = false,
                    serverCategories = nonEmptyCategories,
                    degradedTypes = payload.degradedTypes,
                    usedUnifiedEndpoint = true,
                    errorMessage = null
                )
                return
            }
            val err = unifiedRes.exceptionOrNull()
            val shouldFallback = err is SimplePointApiException && (err.statusCode == 404 || err.statusCode == 405)
            if (!shouldFallback) {
                // Non-404 errors (e.g., temporary timeout) still allow graceful fallback to legacy fan-out.
            }
        }

        val canSearchContacts = discovery.capabilities.contacts &&
            workspace.scopeType != WorkspaceScopeType.PLATFORM &&
            workspace.scopeType != WorkspaceScopeType.SYSTEM
        val canSearchOrgMembers = canSearchContacts &&
            workspace.scopeType == WorkspaceScopeType.TENANT
        val canSearchWorkflow = discovery.capabilities.workflow

        val (members, externalContacts, tasks, instances) = coroutineScope {
            val membersDeferred = async {
                if (!canSearchOrgMembers) emptyList() else runCatching {
                    api.get(
                        discovery = discovery,
                        path = "${discovery.endpoints.contacts}/members",
                        deserializer = ContactsPagedResult.serializer(ContactMemberView.serializer()),
                        workspace = workspace,
                        queryParams = mapOf(
                            "keyword" to trimmed,
                            "includeSubOrgs" to "true",
                            "page" to "0",
                            "size" to "8"
                        )
                    ).content
                }.getOrDefault(emptyList())
            }
            val externalDeferred = async {
                if (!canSearchContacts) emptyList() else runCatching {
                    api.get(
                        discovery = discovery,
                        path = "${discovery.endpoints.contacts}/external",
                        deserializer = ContactsPagedResult.serializer(ExternalContactView.serializer()),
                        workspace = workspace,
                        queryParams = mapOf(
                            "keyword" to trimmed,
                            "page" to "0",
                            "size" to "8"
                        )
                    ).content
                }.getOrDefault(emptyList())
            }
            val tasksDeferred = async {
                if (!canSearchWorkflow) emptyList() else runCatching {
                    api.get(
                        discovery = discovery,
                        path = discovery.endpoints.workflowPending,
                        deserializer = WorkflowPageResult.serializer(WorkflowTaskSummary.serializer()),
                        workspace = workspace,
                        queryParams = mapOf(
                            "keyword" to trimmed,
                            "page" to "0",
                            "size" to "8"
                        )
                    ).content
                }.getOrDefault(emptyList())
            }
            val instancesDeferred = async {
                if (!canSearchWorkflow) emptyList() else runCatching {
                    api.get(
                        discovery = discovery,
                        path = "/workflow/instances/started",
                        deserializer = WorkflowPageResult.serializer(WorkflowInstanceSummary.serializer()),
                        workspace = workspace,
                        queryParams = mapOf(
                            "keyword" to trimmed,
                            "page" to "0",
                            "size" to "8"
                        )
                    ).content
                }.getOrDefault(emptyList())
            }
            Quad(
                membersDeferred.await(),
                externalDeferred.await(),
                tasksDeferred.await(),
                instancesDeferred.await()
            )
        }

        // Fence stale search response if query changed while requests were in flight.
        if (_state.value.query != trimmed) return

        _state.value = _state.value.copy(
            loading = false,
            members = members,
            externalContacts = externalContacts,
            workflowTasks = tasks,
            workflowInstances = instances,
            usedUnifiedEndpoint = false,
            errorMessage = null
        )
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
