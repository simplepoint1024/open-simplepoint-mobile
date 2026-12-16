package org.simplepoint.mobile.feature.search

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.auth.WorkspaceScopeType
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

/** Aggregated cross-module search result shown by the mobile Global Search overlay. */
data class GlobalSearchUiState(
    val query: String = "",
    val loading: Boolean = false,
    val apps: List<MobileAppEntry> = emptyList(),
    val members: List<ContactMemberView> = emptyList(),
    val externalContacts: List<ExternalContactView> = emptyList(),
    val workflowTasks: List<WorkflowTaskSummary> = emptyList(),
    val workflowInstances: List<WorkflowInstanceSummary> = emptyList(),
    val todos: List<PersonalTodoView> = emptyList(),
    val errorMessage: String? = null
) {
    val totalHitCount: Int
        get() = apps.size + members.size + externalContacts.size + workflowTasks.size + workflowInstances.size + todos.size

    val isEmpty: Boolean get() = totalHitCount == 0
}

/**
 * Executes unified read-only search across published apps, personal todos, directory contacts,
 * and workflow tasks/instances while strictly respecting active workspace capabilities and scope.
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
            errorMessage = null
        )
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
