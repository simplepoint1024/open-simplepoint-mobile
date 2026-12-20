package org.simplepoint.mobile.feature.personal

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.push.IncomingNotificationAlert
import org.simplepoint.mobile.core.push.IncomingNotificationKind
import org.simplepoint.mobile.core.push.MobileDeviceView
import org.simplepoint.mobile.core.push.PushDeviceRegistrationStatus
import org.simplepoint.mobile.core.push.RegisterDeviceRequest
import org.simplepoint.mobile.core.push.SseConnectionState
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument

@Serializable
data class PersonalChecklistEntry(
    val id: String,
    val title: String,
    val done: Boolean = false
)

@Serializable
data class PersonalItemView(
    val id: String,
    val version: Long? = null,
    val title: String,
    val description: String? = null,
    val category: String? = null,
    val priority: Int = 1,
    val status: String = "TODO",
    val dueAt: String? = null,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val checklist: List<PersonalChecklistEntry> = emptyList(),
    val createdAt: String? = null
)

@Serializable
data class PersonalTodoView(
    val id: String,
    val version: Long? = null,
    val title: String,
    val content: String? = null,
    val priority: Int = 1,
    val status: String = "TODO",
    val dueAt: String? = null,
    val source: String? = null,
    val linkPath: String? = null,
    val createdAt: String? = null
)

@Serializable
data class PersonalMessageView(
    val id: String,
    val version: Long? = null,
    val title: String,
    val content: String? = null,
    val priority: Int = 1,
    val source: String? = null,
    val linkPath: String? = null,
    val readAt: String? = null,
    val archived: Boolean = false,
    val deletedAt: String? = null,
    val createdAt: String? = null
) {
    val isUnread: Boolean get() = readAt.isNullOrBlank()
}

@Serializable
data class PersonalOverview(
    val activeItems: Long = 0,
    val overdueItems: Long = 0,
    val pendingTodos: Long = 0,
    val unreadMessages: Long = 0,
    val items: List<PersonalItemView> = emptyList(),
    val todos: List<PersonalTodoView> = emptyList(),
    val messages: List<PersonalMessageView> = emptyList()
)

@Serializable
data class NotificationInboxItem(
    val id: String,
    val title: String,
    val content: String? = null,
    val category: String = "SYSTEM",
    val priority: String = "NORMAL",
    val linkUrl: String? = null,
    val publishAt: String? = null,
    val expireAt: String? = null,
    val read: Boolean = false,
    val readAt: String? = null
)

@Serializable
data class SpringPageResponse<T>(
    val content: List<T> = emptyList(),
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val number: Int = 0,
    val size: Int = 20
)

@Serializable
data class PersonalTodoCreateInput(
    val title: String,
    val content: String? = null,
    val priority: Int = 1,
    val dueAt: String? = null
)

@Serializable
data class PersonalItemCreateInput(
    val version: Long? = null,
    val title: String,
    val description: String? = null,
    val category: String? = null,
    val priority: Int = 1,
    val startAt: String? = null,
    val dueAt: String? = null,
    val pinned: Boolean = false,
    val checklist: List<PersonalChecklistEntry> = emptyList()
)

@Serializable
data class WorkflowOverviewTodo(
    val id: String,
    val taskId: String? = null,
    val processInstanceId: String = "",
    val title: String = "",
    val definitionName: String? = null,
    val taskName: String? = null,
    val starterName: String? = null,
    val assigneeName: String? = null,
    val instanceStatus: String? = null,
    val createdAt: String? = null,
    val dueAt: String? = null,
    val priority: Int? = null,
    val claimable: Boolean = false,
    val actionable: Boolean = false
)

@Serializable
data class WorkflowOverviewMatter(
    val id: String,
    val definitionId: String? = null,
    val title: String = "",
    val definitionName: String? = null,
    val definitionVersion: Int = 1,
    val businessKey: String? = null,
    val starterName: String? = null,
    val status: String = "RUNNING",
    val startedAt: String? = null,
    val endedAt: String? = null,
    val canWithdraw: Boolean = false,
    val canCancel: Boolean = false,
    val canResubmit: Boolean = false
)

@Serializable
data class WorkflowOverviewSummary(
    val tenantWorkspace: Boolean = true,
    val canViewTodos: Boolean = false,
    val canViewMatters: Boolean = false,
    val pendingTodos: Long = 0,
    val activeMatters: Long = 0,
    val todos: List<WorkflowOverviewTodo> = emptyList(),
    val matters: List<WorkflowOverviewMatter> = emptyList()
)

@Serializable
data class PersonalActionInput(
    val version: Long? = null,
    val action: String,
    val comment: String? = null
)

@Serializable
data class UnreadCountResponse(val count: Long = 0)

data class PersonalHomeUiState(
    val loading: Boolean = false,
    val todoActionBusy: Boolean = false,
    val notificationActionBusy: Boolean = false,
    val overview: PersonalOverview? = null,
    val workflowOverview: WorkflowOverviewSummary? = null,
    val unreadNotifications: Long = 0,
    val unreadPersonalMessages: Long = 0,
    val notifications: List<NotificationInboxItem> = emptyList(),
    val notificationsTotal: Long = 0,
    val notificationsPage: Int = 0,
    val notificationsUnreadOnly: Boolean = false,
    val notificationsLoading: Boolean = false,
    val personalMessages: List<PersonalMessageView> = emptyList(),
    val personalMessagesTotal: Long = 0,
    val personalMessagesPage: Int = 0,
    val personalMessagesView: String = "ALL",
    val personalMessagesKeyword: String = "",
    val personalMessagesLoading: Boolean = false,
    val itemsList: List<PersonalItemView> = emptyList(),
    val itemsTotal: Long = 0,
    val itemsPage: Int = 0,
    val itemsView: String = "ACTIVE",
    val itemsKeyword: String = "",
    val itemsLoading: Boolean = false,
    val todosList: List<PersonalTodoView> = emptyList(),
    val todosTotal: Long = 0,
    val todosPage: Int = 0,
    val todosStatus: String? = null,
    val todosKeyword: String = "",
    val todosLoading: Boolean = false,
    val registeredDevices: List<MobileDeviceView> = emptyList(),
    val sseState: SseConnectionState = SseConnectionState.DISCONNECTED,
    val deviceRegistrationStatus: PushDeviceRegistrationStatus = PushDeviceRegistrationStatus(),
    val fromOfflineCache: Boolean = false,
    val cachedAtEpochMs: Long? = null,
    val errorMessage: String? = null
) {
    /** Combined unread badge matching Web's NotificationButton (`system + personal messages`). */
    val totalUnreadCount: Long get() = unreadNotifications + unreadPersonalMessages
}

/** Manages Personal homepage overview, system notification inbox, and mobile push device bindings. */
class PersonalHomeStore(
    private val api: SimplePointHttpClient
) {
    private val _state = MutableStateFlow(PersonalHomeUiState())
    val state: StateFlow<PersonalHomeUiState> = _state.asStateFlow()
    private val seenAlertKeysByScope = mutableMapOf<String, MutableSet<String>>()

    fun clearForScopeChange() {
        val currentStatus = _state.value.deviceRegistrationStatus
        _state.value = PersonalHomeUiState(deviceRegistrationStatus = currentStatus)
    }

    fun clearAllIncludingRegistration() {
        seenAlertKeysByScope.clear()
        _state.value = PersonalHomeUiState()
    }

    fun setSseState(connectionState: SseConnectionState) {
        if (_state.value.sseState != connectionState) {
            _state.value = _state.value.copy(sseState = connectionState)
        }
    }

    fun setDeviceRegistrationStatus(status: PushDeviceRegistrationStatus) {
        _state.value = _state.value.copy(deviceRegistrationStatus = status)
    }

    /** Populates read-only overview from tenant-scoped offline cache when network is unavailable. */
    fun applyOfflineSnapshot(overview: PersonalOverview, cachedAtEpochMs: Long) {
        if (_state.value.overview == null) {
            _state.value = _state.value.copy(
                loading = false,
                overview = overview,
                fromOfflineCache = true,
                cachedAtEpochMs = cachedAtEpochMs
            )
        }
    }

    suspend fun refresh(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ): Boolean {
        _state.value = _state.value.copy(loading = true, errorMessage = null)
        return try {
            val overview = api.get(
                discovery = discovery,
                path = discovery.endpoints.personalOverview,
                deserializer = PersonalOverview.serializer(),
                workspace = workspace
            )
            val workflowOverview = runCatching {
                api.get(
                    discovery = discovery,
                    path = "/workflow/overview",
                    deserializer = WorkflowOverviewSummary.serializer(),
                    workspace = workspace
                )
            }.getOrNull()
            val unread = runCatching {
                api.get(
                    discovery = discovery,
                    path = "/common/notifications/unread-count",
                    deserializer = UnreadCountResponse.serializer(),
                    workspace = workspace
                ).count
            }.getOrDefault(0L)
            val inboxPage = runCatching {
                api.get(
                    discovery = discovery,
                    path = discovery.endpoints.notificationsInbox,
                    deserializer = SpringPageResponse.serializer(NotificationInboxItem.serializer()),
                    workspace = workspace,
                    queryParams = mapOf("page" to "0", "size" to "20")
                )
            }.getOrNull()
            val inbox = inboxPage?.content.orEmpty()

            val devices = if (discovery.capabilities.mobilePush) {
                runCatching {
                    api.get(
                        discovery = discovery,
                        path = discovery.endpoints.mobileDevices,
                        deserializer = ListSerializer(MobileDeviceView.serializer())
                    )
                }.getOrDefault(_state.value.registeredDevices)
            } else {
                emptyList()
            }

            val scopeKey = alertScopeKey(discovery.serverId, workspace.tenantId)
            val seen = seenAlertKeysByScope.getOrPut(scopeKey) { linkedSetOf() }
            inbox.forEach { seen.add("sys:${it.id}") }
            overview.messages.forEach { seen.add("msg:${it.id}") }

            val mergedPersonalMessages = if (_state.value.personalMessages.isEmpty() ||
                (_state.value.personalMessagesView == "ALL" && _state.value.personalMessagesKeyword.isBlank())
            ) {
                overview.messages
            } else {
                _state.value.personalMessages
            }

            _state.value = _state.value.copy(
                loading = false,
                overview = overview,
                workflowOverview = workflowOverview,
                unreadNotifications = unread,
                unreadPersonalMessages = overview.unreadMessages,
                notifications = inbox,
                notificationsTotal = inboxPage?.totalElements ?: inbox.size.toLong(),
                notificationsPage = 0,
                personalMessages = mergedPersonalMessages,
                personalMessagesTotal = maxOf(_state.value.personalMessagesTotal, overview.messages.size.toLong()),
                registeredDevices = devices,
                fromOfflineCache = false,
                cachedAtEpochMs = null,
                errorMessage = null
            )
            true
        } catch (ex: Exception) {
            _state.value = _state.value.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
            false
        }
    }

    /** Loads paginated personal items (`ACTIVE`, `OVERDUE`, `ARCHIVED`, `TRASH`). */
    suspend fun loadPersonalItems(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        view: String = _state.value.itemsView,
        keyword: String = _state.value.itemsKeyword,
        resetPage: Boolean = true
    ) {
        val nextPage = if (resetPage) 0 else _state.value.itemsPage + 1
        _state.value = _state.value.copy(
            itemsLoading = true,
            itemsView = view,
            itemsKeyword = keyword,
            errorMessage = null
        )
        try {
            val page = api.get(
                discovery = discovery,
                path = "/common/personal/items",
                deserializer = SpringPageResponse.serializer(PersonalItemView.serializer()),
                workspace = workspace,
                queryParams = buildMap {
                    put("view", view)
                    put("page", nextPage.toString())
                    put("size", "20")
                    if (keyword.isNotBlank()) put("keyword", keyword.trim())
                }
            )
            val merged = if (resetPage) page.content else (_state.value.itemsList + page.content).distinctBy { it.id }
            _state.value = _state.value.copy(
                itemsLoading = false,
                itemsList = merged,
                itemsTotal = page.totalElements,
                itemsPage = nextPage,
                errorMessage = null
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(itemsLoading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    /** Creates a new personal item via {@code POST /common/personal/items}. */
    suspend fun createPersonalItem(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        input: PersonalItemCreateInput
    ): Result<PersonalItemView> {
        val cleanTitle = input.title.trim()
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("事项标题不能为空"))
        _state.value = _state.value.copy(todoActionBusy = true, errorMessage = null)
        return try {
            val created = api.post(
                discovery = discovery,
                path = "/common/personal/items",
                body = input.copy(
                    title = cleanTitle,
                    description = input.description?.trim()?.takeIf { it.isNotEmpty() },
                    category = input.category?.trim()?.takeIf { it.isNotEmpty() },
                    priority = input.priority.coerceIn(0, 3)
                ),
                serializer = PersonalItemCreateInput.serializer(),
                deserializer = PersonalItemView.serializer(),
                workspace = workspace,
                idempotent = false
            )
            _state.value = _state.value.copy(
                todoActionBusy = false,
                itemsList = listOf(created) + _state.value.itemsList.filterNot { it.id == created.id },
                itemsTotal = _state.value.itemsTotal + 1L
            )
            runCatching { refresh(discovery, workspace) }
            Result.success(created)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(todoActionBusy = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            Result.failure(ex)
        }
    }

    /** Executes a versioned personal item transition (`START`, `COMPLETE`, `REOPEN`, `ARCHIVE`, `UNARCHIVE`, `DELETE`, `RESTORE`). */
    suspend fun performItemAction(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        itemId: String,
        version: Long?,
        action: String,
        comment: String? = null
    ): Result<PersonalItemView> {
        _state.value = _state.value.copy(todoActionBusy = true, errorMessage = null)
        return try {
            val updated = api.post(
                discovery = discovery,
                path = "/common/personal/items/$itemId/actions",
                body = PersonalActionInput(version = version, action = action, comment = comment),
                serializer = PersonalActionInput.serializer(),
                deserializer = PersonalItemView.serializer(),
                workspace = workspace,
                idempotent = true
            )
            _state.value = _state.value.copy(
                todoActionBusy = false,
                itemsList = _state.value.itemsList.map { if (it.id == updated.id) updated else it }
            )
            runCatching {
                loadPersonalItems(discovery, workspace, _state.value.itemsView, _state.value.itemsKeyword, resetPage = true)
                refresh(discovery, workspace)
            }
            Result.success(updated)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(todoActionBusy = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            Result.failure(ex)
        }
    }

    /** Loads paginated personal todos via {@code GET /common/personal/todos}. */
    suspend fun loadPersonalTodos(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        status: String? = _state.value.todosStatus,
        keyword: String = _state.value.todosKeyword,
        resetPage: Boolean = true
    ) {
        val nextPage = if (resetPage) 0 else _state.value.todosPage + 1
        _state.value = _state.value.copy(
            todosLoading = true,
            todosStatus = status,
            todosKeyword = keyword,
            errorMessage = null
        )
        try {
            val page = api.get(
                discovery = discovery,
                path = "/common/personal/todos",
                deserializer = SpringPageResponse.serializer(PersonalTodoView.serializer()),
                workspace = workspace,
                queryParams = buildMap {
                    put("page", nextPage.toString())
                    put("size", "20")
                    if (!status.isNullOrBlank()) put("status", status)
                    if (keyword.isNotBlank()) put("keyword", keyword.trim())
                }
            )
            val merged = if (resetPage) page.content else (_state.value.todosList + page.content).distinctBy { it.id }
            _state.value = _state.value.copy(
                todosLoading = false,
                todosList = merged,
                todosTotal = page.totalElements,
                todosPage = nextPage,
                errorMessage = null
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(todosLoading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    /** Loads paginated notifications inbox with optional unread-only filter. */
    suspend fun loadNotificationsPage(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        unreadOnly: Boolean = _state.value.notificationsUnreadOnly,
        resetPage: Boolean = true
    ) {
        val nextPage = if (resetPage) 0 else _state.value.notificationsPage + 1
        _state.value = _state.value.copy(
            notificationsLoading = true,
            notificationsUnreadOnly = unreadOnly,
            errorMessage = null
        )
        try {
            val page = api.get(
                discovery = discovery,
                path = discovery.endpoints.notificationsInbox,
                deserializer = SpringPageResponse.serializer(NotificationInboxItem.serializer()),
                workspace = workspace,
                queryParams = buildMap {
                    put("page", nextPage.toString())
                    put("size", "20")
                    if (unreadOnly) {
                        put("unreadOnly", "true")
                        put("read", "false")
                    }
                }
            )
            val filtered = if (unreadOnly) page.content.filter { !it.read } else page.content
            val merged = if (resetPage) filtered else (_state.value.notifications + filtered).distinctBy { it.id }
            _state.value = _state.value.copy(
                notificationsLoading = false,
                notifications = merged,
                notificationsTotal = if (unreadOnly && page.content.size != filtered.size) {
                    filtered.size.toLong()
                } else {
                    page.totalElements
                },
                notificationsPage = nextPage,
                errorMessage = null
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(notificationsLoading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    /** Loads a single system notification detail, falling back to local cache when already loaded. */
    suspend fun loadNotificationDetail(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        notificationId: String
    ): Result<NotificationInboxItem> {
        val cleanId = notificationId.trim()
        if (cleanId.isEmpty()) return Result.failure(IllegalArgumentException("通知 ID 不能为空"))
        val remote = runCatching {
            api.get(
                discovery = discovery,
                path = "${discovery.endpoints.notificationsInbox.trimEnd('/')}/$cleanId",
                deserializer = NotificationInboxItem.serializer(),
                workspace = workspace
            )
        }
        if (remote.isSuccess) return remote
        val local = _state.value.notifications.firstOrNull { it.id == cleanId }
        return if (local != null) Result.success(local) else remote
    }

    /** Loads paginated tenant/workspace business & workflow messages from {@code GET /common/personal/messages}. */
    suspend fun loadPersonalMessages(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        view: String = _state.value.personalMessagesView,
        keyword: String = _state.value.personalMessagesKeyword,
        resetPage: Boolean = true
    ) {
        val nextPage = if (resetPage) 0 else _state.value.personalMessagesPage + 1
        _state.value = _state.value.copy(
            personalMessagesLoading = true,
            personalMessagesView = view,
            personalMessagesKeyword = keyword,
            errorMessage = null
        )
        try {
            val page = api.get(
                discovery = discovery,
                path = "/common/personal/messages",
                deserializer = SpringPageResponse.serializer(PersonalMessageView.serializer()),
                workspace = workspace,
                queryParams = buildMap {
                    put("page", nextPage.toString())
                    put("size", "20")
                    if (view.equals("UNREAD", ignoreCase = true)) put("unreadOnly", "true")
                    if (view.equals("ARCHIVED", ignoreCase = true)) put("archived", "true")
                    if (keyword.isNotBlank()) put("keyword", keyword.trim())
                }
            )
            val merged = if (resetPage) page.content else (_state.value.personalMessages + page.content).distinctBy { it.id }
            _state.value = _state.value.copy(
                personalMessagesLoading = false,
                personalMessages = merged,
                personalMessagesTotal = page.totalElements,
                personalMessagesPage = nextPage,
                errorMessage = null
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(personalMessagesLoading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    /** Loads authoritative detail (including latest optimistic-lock version) for one personal message. */
    suspend fun loadPersonalMessageDetail(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        messageId: String
    ): Result<PersonalMessageView> {
        val cleanId = messageId.trim()
        if (cleanId.isEmpty()) return Result.failure(IllegalArgumentException("消息 ID 不能为空"))
        return runCatching {
            val detail = api.get(
                discovery = discovery,
                path = "/common/personal/messages/$cleanId",
                deserializer = PersonalMessageView.serializer(),
                workspace = workspace
            )
            _state.value = _state.value.copy(
                personalMessages = _state.value.personalMessages.map { if (it.id == detail.id) detail else it }
            )
            detail
        }
    }

    /** Executes a versioned personal message transition (`READ`, `UNREAD`, `ARCHIVE`, `UNARCHIVE`). */
    suspend fun performPersonalMessageAction(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        messageId: String,
        version: Long?,
        action: String
    ): Result<PersonalMessageView> {
        _state.value = _state.value.copy(notificationActionBusy = true, errorMessage = null)
        return try {
            val existing = _state.value.personalMessages.firstOrNull { it.id == messageId }
                ?: _state.value.overview?.messages?.firstOrNull { it.id == messageId }
            val resolvedVersion = version ?: existing?.version
                ?: runCatching { loadPersonalMessageDetail(discovery, workspace, messageId).getOrNull()?.version }.getOrNull()
            val updated = api.post(
                discovery = discovery,
                path = "/common/personal/messages/$messageId/actions",
                body = PersonalActionInput(version = resolvedVersion, action = action),
                serializer = PersonalActionInput.serializer(),
                deserializer = PersonalMessageView.serializer(),
                workspace = workspace,
                idempotent = true
            )
            val wasUnread = existing?.isUnread ?: false
            val nowUnread = updated.isUnread
            val delta = when {
                wasUnread && !nowUnread -> -1L
                !wasUnread && nowUnread -> 1L
                else -> 0L
            }
            val currentView = _state.value.personalMessagesView
            val nextMessages = _state.value.personalMessages
                .map { if (it.id == updated.id) updated else it }
                .filter { msg ->
                    when {
                        currentView.equals("UNREAD", ignoreCase = true) -> msg.isUnread && !msg.archived
                        currentView.equals("ARCHIVED", ignoreCase = true) -> msg.archived
                        else -> !msg.archived
                    }
                }
            val nextOverview = _state.value.overview?.let { ov ->
                ov.copy(
                    unreadMessages = (ov.unreadMessages + delta).coerceAtLeast(0L),
                    messages = ov.messages.map { if (it.id == updated.id) updated else it }
                )
            }
            _state.value = _state.value.copy(
                notificationActionBusy = false,
                overview = nextOverview,
                unreadPersonalMessages = (_state.value.unreadPersonalMessages + delta).coerceAtLeast(0L),
                personalMessages = nextMessages
            )
            Result.success(updated)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(notificationActionBusy = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            Result.failure(ex)
        }
    }

    /** Moves one personal/business message into trash via {@code DELETE /common/personal/messages/{id}}. */
    suspend fun deletePersonalMessage(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        messageId: String,
        expectedVersion: Long?
    ): Result<Unit> {
        _state.value = _state.value.copy(notificationActionBusy = true, errorMessage = null)
        return try {
            val existing = _state.value.personalMessages.firstOrNull { it.id == messageId }
                ?: _state.value.overview?.messages?.firstOrNull { it.id == messageId }
            val resolvedVersion = expectedVersion ?: existing?.version ?: 0L
            api.delete(
                discovery = discovery,
                path = "/common/personal/messages/$messageId",
                workspace = workspace,
                queryParams = mapOf("expectedVersion" to resolvedVersion.toString()),
                idempotent = true
            )
            val unreadDelta = if (existing?.isUnread == true) -1L else 0L
            _state.value = _state.value.copy(
                notificationActionBusy = false,
                unreadPersonalMessages = (_state.value.unreadPersonalMessages + unreadDelta).coerceAtLeast(0L),
                personalMessages = _state.value.personalMessages.filterNot { it.id == messageId },
                personalMessagesTotal = (_state.value.personalMessagesTotal - 1L).coerceAtLeast(0L),
                overview = _state.value.overview?.let { ov ->
                    ov.copy(
                        unreadMessages = (ov.unreadMessages + unreadDelta).coerceAtLeast(0L),
                        messages = ov.messages.filterNot { it.id == messageId }
                    )
                }
            )
            Result.success(Unit)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(notificationActionBusy = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            Result.failure(ex)
        }
    }

    /** Marks all personal/workflow messages in the current workspace as read. */
    suspend fun markAllPersonalMessagesRead(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        api.putEmpty(
            discovery = discovery,
            path = "/common/personal/messages/read-all",
            workspace = workspace
        )
        val stamp = "read"
        _state.value = _state.value.copy(
            unreadPersonalMessages = 0L,
            personalMessages = _state.value.personalMessages
                .map { if (it.isUnread) it.copy(readAt = it.readAt ?: stamp) else it }
                .let { list ->
                    if (_state.value.personalMessagesView.equals("UNREAD", ignoreCase = true)) emptyList() else list
                },
            overview = _state.value.overview?.let { ov ->
                ov.copy(
                    unreadMessages = 0L,
                    messages = ov.messages.map { if (it.isUnread) it.copy(readAt = it.readAt ?: stamp) else it }
                )
            }
        )
    }

    /**
     * Reconciles durable system notifications and tenant business messages against the server,
     * returning only genuinely new unread items that have not been surfaced before in this scope.
     */
    suspend fun reconcileIncomingNotifications(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ): List<IncomingNotificationAlert> {
        val unreadSystem = runCatching {
            api.get(
                discovery = discovery,
                path = "/common/notifications/unread-count",
                deserializer = UnreadCountResponse.serializer(),
                workspace = workspace
            ).count
        }.getOrNull()
        val inboxPage = runCatching {
            api.get(
                discovery = discovery,
                path = discovery.endpoints.notificationsInbox,
                deserializer = SpringPageResponse.serializer(NotificationInboxItem.serializer()),
                workspace = workspace,
                queryParams = mapOf("page" to "0", "size" to "20")
            )
        }.getOrNull()
        val overview = runCatching {
            api.get(
                discovery = discovery,
                path = discovery.endpoints.personalOverview,
                deserializer = PersonalOverview.serializer(),
                workspace = workspace
            )
        }.getOrNull()

        val scopeKey = alertScopeKey(discovery.serverId, workspace.tenantId)
        val alreadyInitialized = seenAlertKeysByScope.containsKey(scopeKey)
        val seen = seenAlertKeysByScope.getOrPut(scopeKey) { linkedSetOf() }
        val newAlerts = mutableListOf<IncomingNotificationAlert>()

        val latestInbox = inboxPage?.content
        if (latestInbox != null) {
            latestInbox.forEach { item ->
                val key = "sys:${item.id}"
                val isNew = seen.add(key)
                if (alreadyInitialized && isNew && !item.read) {
                    newAlerts.add(
                        IncomingNotificationAlert(
                            id = item.id,
                            kind = IncomingNotificationKind.SYSTEM,
                            serverId = discovery.serverId,
                            tenantId = workspace.tenantId,
                            title = item.title,
                            body = item.content,
                            priority = item.priority,
                            routePath = item.linkUrl,
                            source = item.category
                        )
                    )
                }
            }
        }
        if (overview != null) {
            overview.messages.forEach { msg ->
                val key = "msg:${msg.id}"
                val isNew = seen.add(key)
                if (alreadyInitialized && isNew && msg.isUnread && !msg.archived) {
                    newAlerts.add(
                        IncomingNotificationAlert(
                            id = msg.id,
                            kind = IncomingNotificationKind.PERSONAL_MESSAGE,
                            serverId = discovery.serverId,
                            tenantId = workspace.tenantId,
                            title = msg.title,
                            body = msg.content,
                            priority = when (msg.priority) {
                                3 -> "URGENT"
                                2 -> "HIGH"
                                0 -> "LOW"
                                else -> "NORMAL"
                            },
                            routePath = msg.linkPath,
                            source = msg.source
                        )
                    )
                }
            }
        }

        val current = _state.value
        val nextNotifications = when {
            latestInbox == null -> current.notifications
            current.notificationsUnreadOnly -> latestInbox.filter { !it.read }
            else -> latestInbox
        }
        val nextMessages = when {
            overview == null -> current.personalMessages
            current.personalMessagesView.equals("ALL", ignoreCase = true) && current.personalMessagesKeyword.isBlank() ->
                overview.messages
            current.personalMessagesView.equals("UNREAD", ignoreCase = true) && current.personalMessagesKeyword.isBlank() ->
                overview.messages.filter { it.isUnread && !it.archived }
            else -> current.personalMessages
        }

        _state.value = current.copy(
            overview = overview ?: current.overview,
            unreadNotifications = unreadSystem ?: current.unreadNotifications,
            unreadPersonalMessages = overview?.unreadMessages ?: current.unreadPersonalMessages,
            notifications = nextNotifications,
            notificationsTotal = inboxPage?.totalElements ?: current.notificationsTotal,
            personalMessages = nextMessages
        )
        return newAlerts
    }

    private fun alertScopeKey(serverId: String, tenantId: String?): String =
        "$serverId|${tenantId?.takeIf { it.isNotBlank() } ?: "__platform__"}"

    /** Creates a manual personal todo via {@code POST /common/personal/todos} and refreshes overview. */
    suspend fun createTodo(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        input: PersonalTodoCreateInput
    ): Result<PersonalTodoView> {
        val cleanTitle = input.title.trim()
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("待办标题不能为空"))
        }
        _state.value = _state.value.copy(todoActionBusy = true, errorMessage = null)
        return try {
            val created = api.post(
                discovery = discovery,
                path = "/common/personal/todos",
                body = input.copy(
                    title = cleanTitle,
                    content = input.content?.trim()?.takeIf { it.isNotEmpty() },
                    priority = input.priority.coerceIn(0, 3)
                ),
                serializer = PersonalTodoCreateInput.serializer(),
                deserializer = PersonalTodoView.serializer(),
                workspace = workspace,
                idempotent = false
            )
            val currentOverview = _state.value.overview
            if (currentOverview != null) {
                val updatedTodos = listOf(created) + currentOverview.todos.filterNot { it.id == created.id }
                _state.value = _state.value.copy(
                    todoActionBusy = false,
                    overview = currentOverview.copy(
                        pendingTodos = currentOverview.pendingTodos + 1L,
                        todos = updatedTodos
                    )
                )
            } else {
                _state.value = _state.value.copy(todoActionBusy = false)
            }
            runCatching { refresh(discovery, workspace) }
            Result.success(created)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(todoActionBusy = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            Result.failure(ex)
        }
    }

    /**
     * Executes a versioned manual todo transition ({@code COMPLETE}, {@code REOPEN}, {@code CANCEL})
     * via {@code POST /common/personal/todos/{id}/actions}.
     */
    suspend fun performTodoAction(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        todoId: String,
        version: Long?,
        action: String
    ): Result<PersonalTodoView> {
        _state.value = _state.value.copy(todoActionBusy = true, errorMessage = null)
        return try {
            val updated = api.post(
                discovery = discovery,
                path = "/common/personal/todos/$todoId/actions",
                body = PersonalActionInput(version = version, action = action),
                serializer = PersonalActionInput.serializer(),
                deserializer = PersonalTodoView.serializer(),
                workspace = workspace,
                idempotent = true
            )
            val currentOverview = _state.value.overview
            if (currentOverview != null) {
                val updatedTodos = currentOverview.todos.map { if (it.id == updated.id) updated else it }
                val delta = when {
                    action == "COMPLETE" || action == "CANCEL" -> -1L
                    action == "REOPEN" -> 1L
                    else -> 0L
                }
                _state.value = _state.value.copy(
                    todoActionBusy = false,
                    overview = currentOverview.copy(
                        pendingTodos = (currentOverview.pendingTodos + delta).coerceAtLeast(0L),
                        todos = updatedTodos
                    )
                )
            } else {
                _state.value = _state.value.copy(todoActionBusy = false)
            }
            runCatching { refresh(discovery, workspace) }
            Result.success(updated)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(todoActionBusy = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            Result.failure(ex)
        }
    }

    /** Deletes a manual personal todo via {@code DELETE /common/personal/todos/{id}?expectedVersion=...}. */
    suspend fun deleteTodo(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        todoId: String,
        expectedVersion: Long?
    ): Result<Unit> {
        _state.value = _state.value.copy(todoActionBusy = true, errorMessage = null)
        return try {
            api.delete(
                discovery = discovery,
                path = "/common/personal/todos/$todoId",
                workspace = workspace,
                queryParams = mapOf("expectedVersion" to (expectedVersion ?: 0L).toString()),
                idempotent = true
            )
            val currentOverview = _state.value.overview
            if (currentOverview != null) {
                val removed = currentOverview.todos.firstOrNull { it.id == todoId }
                val pendingDelta = if (removed?.status.equals("PENDING", ignoreCase = true)) -1L else 0L
                _state.value = _state.value.copy(
                    todoActionBusy = false,
                    overview = currentOverview.copy(
                        pendingTodos = (currentOverview.pendingTodos + pendingDelta).coerceAtLeast(0L),
                        todos = currentOverview.todos.filterNot { it.id == todoId }
                    )
                )
            } else {
                _state.value = _state.value.copy(todoActionBusy = false)
            }
            runCatching { refresh(discovery, workspace) }
            Result.success(Unit)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(todoActionBusy = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            Result.failure(ex)
        }
    }

    suspend fun markNotificationRead(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        notificationId: String
    ) {
        val existing = _state.value.notifications.firstOrNull { it.id == notificationId }
        api.putEmpty(
            discovery = discovery,
            path = "/common/notifications/$notificationId/read",
            workspace = workspace
        )
        val updatedList = _state.value.notifications
            .map { item -> if (item.id == notificationId) item.copy(read = true) else item }
            .let { list -> if (_state.value.notificationsUnreadOnly) list.filterNot { it.id == notificationId } else list }
        val shouldDecrement = existing == null || !existing.read
        val decremented = if (shouldDecrement) (_state.value.unreadNotifications - 1L).coerceAtLeast(0L) else _state.value.unreadNotifications
        _state.value = _state.value.copy(
            notifications = updatedList,
            unreadNotifications = decremented
        )
    }

    suspend fun markAllNotificationsRead(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        api.putEmpty(
            discovery = discovery,
            path = "/common/notifications/read-all",
            workspace = workspace
        )
        _state.value = _state.value.copy(
            notifications = if (_state.value.notificationsUnreadOnly) {
                emptyList()
            } else {
                _state.value.notifications.map { it.copy(read = true) }
            },
            unreadNotifications = 0L
        )
    }

    suspend fun registerPushDevice(
        discovery: MobileDiscoveryDocument,
        request: RegisterDeviceRequest
    ): MobileDeviceView {
        val registered = api.put(
            discovery = discovery,
            path = discovery.endpoints.mobileDevices,
            body = request,
            serializer = RegisterDeviceRequest.serializer(),
            deserializer = MobileDeviceView.serializer()
        )
        refreshRegisteredDevices(discovery)
        return registered
    }

    suspend fun unregisterPushDevice(
        discovery: MobileDiscoveryDocument,
        deviceId: String
    ) {
        api.delete(
            discovery = discovery,
            path = "${discovery.endpoints.mobileDevices}/$deviceId"
        )
        _state.value = _state.value.copy(
            registeredDevices = _state.value.registeredDevices.filterNot { it.deviceId == deviceId }
        )
    }

    suspend fun refreshRegisteredDevices(discovery: MobileDiscoveryDocument) {
        val devices = runCatching {
            api.get(
                discovery = discovery,
                path = discovery.endpoints.mobileDevices,
                deserializer = ListSerializer(MobileDeviceView.serializer())
            )
        }.getOrDefault(emptyList())
        _state.value = _state.value.copy(registeredDevices = devices)
    }
}
