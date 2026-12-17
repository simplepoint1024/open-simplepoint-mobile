package org.simplepoint.mobile.android.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.ui.common.InfiniteScrollEffect
import org.simplepoint.mobile.android.ui.common.PaginationListFooter
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointEmptyState
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointSectionHeader
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.design.SimplePointDesignSystem
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.personal.NotificationInboxItem
import org.simplepoint.mobile.feature.personal.PersonalHomeUiState
import org.simplepoint.mobile.feature.personal.PersonalItemCreateInput
import org.simplepoint.mobile.feature.personal.PersonalItemView
import org.simplepoint.mobile.feature.personal.PersonalMessageView
import org.simplepoint.mobile.feature.personal.PersonalTodoCreateInput
import org.simplepoint.mobile.feature.personal.PersonalTodoView
import org.simplepoint.mobile.feature.personal.WorkflowOverviewMatter
import org.simplepoint.mobile.feature.personal.WorkflowOverviewTodo

enum class PersonalCenterSection {
    ITEMS,
    TODOS,
    MESSAGES
}

/**
 * Full-screen Personal Workbench List supporting Items (workflow matters + personal items with
 * ACTIVE/OVERDUE/ARCHIVED/TRASH filters), Todos (workflow pending + personal manual todos),
 * and Notifications (all/unread paginated inbox).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonalCenterScreen(
    initialSection: PersonalCenterSection,
    initialItemsView: String = "ACTIVE",
    initialUnreadOnly: Boolean = false,
    initialNotificationId: String? = null,
    initialNotificationKind: String? = null,
    personalState: PersonalHomeUiState,
    isNetworkOnline: Boolean = true,
    onBack: () -> Unit,
    onLoadItems: (view: String, keyword: String, resetPage: Boolean) -> Unit,
    onCreateItem: (PersonalItemCreateInput) -> Unit,
    onItemAction: (item: PersonalItemView, action: String) -> Unit,
    onLoadTodos: (status: String?, keyword: String, resetPage: Boolean) -> Unit,
    onCreateTodo: (PersonalTodoCreateInput) -> Unit,
    onToggleTodoComplete: (PersonalTodoView) -> Unit,
    onDeleteTodo: (PersonalTodoView) -> Unit,
    onLoadNotifications: (unreadOnly: Boolean, resetPage: Boolean) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onMarkAllNotificationsRead: () -> Unit,
    onLoadPersonalMessages: (view: String, keyword: String, resetPage: Boolean) -> Unit = { _, _, _ -> },
    onPersonalMessageAction: (PersonalMessageView, String) -> Unit = { _, _ -> },
    onDeletePersonalMessage: (PersonalMessageView) -> Unit = {},
    onMarkAllPersonalMessagesRead: () -> Unit = {},
    onLoadNotificationDetail: (String, (NotificationInboxItem) -> Unit) -> Unit = { _, _ -> },
    onLoadPersonalMessageDetail: (String, (PersonalMessageView) -> Unit) -> Unit = { _, _ -> },
    onOpenWorkflowTaskId: (String) -> Unit,
    onOpenWorkflowInstanceId: (String) -> Unit,
    onGoToWorkflowPending: () -> Unit,
    onGoToWorkflowStarted: () -> Unit,
    onOpenRoute: (String?) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    val isJa = tr.locale.startsWith("ja", ignoreCase = true)
    var section by remember(initialSection) { mutableStateOf(initialSection) }
    var itemsView by remember(initialItemsView) { mutableStateOf(initialItemsView) }
    var itemsKeyword by remember { mutableStateOf("") }
    var todosStatus by remember { mutableStateOf<String?>(null) }
    var todosKeyword by remember { mutableStateOf("") }
    var messagesSubTab by remember(initialNotificationKind, personalState.unreadPersonalMessages, personalState.unreadNotifications) {
        mutableStateOf(
            when {
                initialNotificationKind.equals("SYSTEM", ignoreCase = true) -> "SYSTEM"
                initialNotificationKind.equals("PERSONAL_MESSAGE", ignoreCase = true) -> "BUSINESS"
                personalState.unreadPersonalMessages > 0L -> "BUSINESS"
                personalState.unreadNotifications > 0L -> "SYSTEM"
                else -> "BUSINESS"
            }
        )
    }
    var notifUnreadOnly by remember(initialUnreadOnly) { mutableStateOf(initialUnreadOnly) }
    var businessMsgView by remember(initialUnreadOnly) {
        mutableStateOf(if (initialUnreadOnly) "UNREAD" else "ALL")
    }
    var businessMsgKeyword by remember { mutableStateOf("") }
    var selectedItem by remember { mutableStateOf<PersonalItemView?>(null) }
    var selectedNotification by remember { mutableStateOf<NotificationDetailTarget?>(null) }
    var showCreateItemSheet by remember { mutableStateOf(false) }
    var showCreateTodoSheet by remember { mutableStateOf(false) }

    LaunchedEffect(section, itemsView) {
        if (section == PersonalCenterSection.ITEMS) {
            onLoadItems(itemsView, itemsKeyword, true)
        }
    }
    LaunchedEffect(section, todosStatus) {
        if (section == PersonalCenterSection.TODOS) {
            onLoadTodos(todosStatus, todosKeyword, true)
        }
    }
    LaunchedEffect(section, messagesSubTab, notifUnreadOnly, businessMsgView) {
        if (section == PersonalCenterSection.MESSAGES) {
            if (messagesSubTab == "SYSTEM") {
                onLoadNotifications(notifUnreadOnly, true)
            } else {
                onLoadPersonalMessages(businessMsgView, businessMsgKeyword, true)
            }
        }
    }
    LaunchedEffect(initialNotificationId, initialNotificationKind) {
        val targetId = initialNotificationId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (initialNotificationKind.equals("SYSTEM", ignoreCase = true)) {
            val cached = personalState.notifications.firstOrNull { it.id == targetId }
            if (cached != null) {
                selectedNotification = NotificationDetailTarget.System(cached)
                if (!cached.read && isNetworkOnline) onMarkNotificationRead(cached.id)
            } else {
                onLoadNotificationDetail(targetId) { loaded ->
                    selectedNotification = NotificationDetailTarget.System(loaded)
                    if (!loaded.read && isNetworkOnline) onMarkNotificationRead(loaded.id)
                }
            }
        } else {
            val cached = personalState.personalMessages.firstOrNull { it.id == targetId }
                ?: personalState.overview?.messages?.firstOrNull { it.id == targetId }
            if (cached != null) {
                selectedNotification = NotificationDetailTarget.BusinessMessage(cached)
                if (cached.isUnread && isNetworkOnline) onPersonalMessageAction(cached, "READ")
            } else {
                onLoadPersonalMessageDetail(targetId) { loaded ->
                    selectedNotification = NotificationDetailTarget.BusinessMessage(loaded)
                    if (loaded.isUnread && isNetworkOnline) onPersonalMessageAction(loaded, "READ")
                }
            }
        }
    }

    val titleText = when (section) {
        PersonalCenterSection.ITEMS -> if (tr.locale.startsWith("en")) "My Matters" else if (tr.locale.startsWith("ja")) "マイ案件" else "我的事项"
        PersonalCenterSection.TODOS -> if (tr.locale.startsWith("en")) "My To-Dos" else if (tr.locale.startsWith("ja")) "マイタスク" else "我的待办"
        PersonalCenterSection.MESSAGES -> tr.notificationsTitle
    }

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(titleText, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back)
                        }
                    },
                    actions = {
                        if (section == PersonalCenterSection.ITEMS && isNetworkOnline) {
                            IconButton(onClick = { showCreateItemSheet = true }) {
                                Icon(Icons.Outlined.Add, contentDescription = "新建事项", tint = sp.primaryColor)
                            }
                        } else if (section == PersonalCenterSection.TODOS && isNetworkOnline) {
                            IconButton(onClick = { showCreateTodoSheet = true }) {
                                Icon(Icons.Outlined.Add, contentDescription = tr.todoNewAction, tint = sp.primaryColor)
                            }
                        } else if (section == PersonalCenterSection.MESSAGES) {
                            val canMarkAll = if (messagesSubTab == "SYSTEM") {
                                personalState.unreadNotifications > 0L
                            } else {
                                personalState.unreadPersonalMessages > 0L
                            }
                            if (canMarkAll) {
                                TextButton(
                                    onClick = {
                                        if (messagesSubTab == "SYSTEM") onMarkAllNotificationsRead()
                                        else onMarkAllPersonalMessagesRead()
                                    }
                                ) {
                                    Text(tr.markAllRead, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                when (section) {
                                    PersonalCenterSection.ITEMS -> onLoadItems(itemsView, itemsKeyword, true)
                                    PersonalCenterSection.TODOS -> onLoadTodos(todosStatus, todosKeyword, true)
                                    PersonalCenterSection.MESSAGES -> {
                                        if (messagesSubTab == "SYSTEM") onLoadNotifications(notifUnreadOnly, true)
                                        else onLoadPersonalMessages(businessMsgView, businessMsgKeyword, true)
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = tr.refresh, tint = sp.onSurfaceVariantColor)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = sp.surfaceColor,
                        titleContentColor = sp.onSurfaceColor
                    )
                )
                // 3-section switcher bar (我的事项 / 我的待办 / 消息通知)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(sp.surfaceColor)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = sp.surfaceContainerColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf(
                            PersonalCenterSection.ITEMS to (if (tr.locale.startsWith("en")) "Matters" else if (tr.locale.startsWith("ja")) "案件" else "我的事项"),
                            PersonalCenterSection.TODOS to (if (tr.locale.startsWith("en")) "To-Dos" else if (tr.locale.startsWith("ja")) "タスク" else "我的待办"),
                            PersonalCenterSection.MESSAGES to (if (tr.locale.startsWith("en")) "Messages" else if (tr.locale.startsWith("ja")) "通知" else "消息通知")
                        ).forEach { (sec, label) ->
                            val selected = section == sec
                            val shape = RoundedCornerShape(8.dp)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(shape)
                                    .clickable { section = sec },
                                shape = shape,
                                color = if (selected) sp.surfaceColor else Color.Transparent,
                                border = if (selected) BorderStroke(0.5.dp, sp.outlineVariantColor) else null
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) sp.primaryColor else sp.onSurfaceVariantColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
            }
        }
    ) { innerPadding ->
        val loading = when (section) {
            PersonalCenterSection.ITEMS -> personalState.itemsLoading || personalState.todoActionBusy
            PersonalCenterSection.TODOS -> personalState.todosLoading || personalState.todoActionBusy
            PersonalCenterSection.MESSAGES ->
                personalState.notificationsLoading || personalState.personalMessagesLoading || personalState.notificationActionBusy
        }
        val listState = rememberLazyListState()
        val hasMoreCurrent = when (section) {
            PersonalCenterSection.ITEMS -> personalState.itemsList.size < personalState.itemsTotal
            PersonalCenterSection.TODOS -> personalState.todosList.size < personalState.todosTotal
            PersonalCenterSection.MESSAGES -> if (messagesSubTab == "BUSINESS") {
                personalState.personalMessages.size < personalState.personalMessagesTotal
            } else {
                personalState.notifications.size < personalState.notificationsTotal
            }
        }
        InfiniteScrollEffect(
            listState = listState,
            hasMore = hasMoreCurrent,
            isLoading = loading,
            hasError = !personalState.errorMessage.isNullOrBlank(),
            prefetchDistance = 4,
            onLoadMore = {
                when (section) {
                    PersonalCenterSection.ITEMS -> onLoadItems(itemsView, itemsKeyword, false)
                    PersonalCenterSection.TODOS -> onLoadTodos(todosStatus, todosKeyword, false)
                    PersonalCenterSection.MESSAGES -> if (messagesSubTab == "BUSINESS") {
                        onLoadPersonalMessages(businessMsgView, businessMsgKeyword, false)
                    } else {
                        onLoadNotifications(notifUnreadOnly, false)
                    }
                }
            }
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (loading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor) }
            }
            personalState.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                item { SimplePointErrorBanner(message = err) }
            }

            when (section) {
                PersonalCenterSection.ITEMS -> {
                    // Search + view filter chips
                    item {
                        CompactSearchField(
                            value = itemsKeyword,
                            placeholder = if (tr.locale.startsWith("en")) "Search matters..." else "搜索事项标题或描述…",
                            onValueChange = { itemsKeyword = it },
                            onSearch = { onLoadItems(itemsView, itemsKeyword, true) },
                            onClear = {
                                itemsKeyword = ""
                                onLoadItems(itemsView, "", true)
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "ACTIVE" to (if (tr.locale.startsWith("en")) "Active" else "进行中"),
                                "OVERDUE" to (if (tr.locale.startsWith("en")) "Overdue" else "已逾期"),
                                "ARCHIVED" to (if (tr.locale.startsWith("en")) "Archived" else "已归档"),
                                "TRASH" to (if (tr.locale.startsWith("en")) "Trash" else "回收站")
                            ).forEach { (viewKey, viewLabel) ->
                                FilterChip(
                                    selected = itemsView == viewKey,
                                    onClick = { itemsView = viewKey },
                                    label = { Text(viewLabel, style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                        }
                    }

                    // Active Workflow Matters section (when viewing ACTIVE)
                    val wfMatters = personalState.workflowOverview?.matters.orEmpty()
                    if (itemsView == "ACTIVE" && wfMatters.isNotEmpty()) {
                        item {
                            SimplePointSectionHeader(
                                title = if (tr.locale.startsWith("en")) "Workflow Matters" else "进行中的流程事项",
                                trailing = {
                                    TextButton(onClick = onGoToWorkflowStarted) {
                                        Text(if (tr.locale.startsWith("en")) "View All" else "查看全部")
                                    }
                                }
                            )
                        }
                        items(wfMatters, key = { "wf-m-${it.id}" }) { matter: WorkflowOverviewMatter ->
                            SimplePointCard(onClick = { onOpenWorkflowInstanceId(matter.id) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = matter.title.ifBlank { matter.definitionName ?: matter.id },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SimplePointStatusBadge(
                                        label = tr.workflowStatusLabel(matter.status),
                                        tone = SimplePointDesignSystem.statusTone(matter.status)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = matter.definitionName.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = TemporalFormatter.formatInstant(matter.startedAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                        }
                    }

                    item {
                        SimplePointSectionHeader(
                            title = if (tr.locale.startsWith("en")) "Personal Items" else "个人事项"
                        )
                    }
                    if (personalState.itemsList.isEmpty() && !personalState.itemsLoading) {
                        item {
                            SimplePointEmptyState(
                                title = if (tr.locale.startsWith("en")) "No items" else "暂无个人事项",
                                subtitle = if (tr.locale.startsWith("en")) "Tap + to create a personal item" else "可点击右上角 + 新建个人事项，或切换筛选查看",
                                icon = Icons.AutoMirrored.Outlined.EventNote
                            )
                        }
                    } else {
                        items(personalState.itemsList, key = { "pi-${it.id}" }) { item ->
                            PersonalItemCard(item = item, onClick = { selectedItem = item })
                        }
                        if (personalState.itemsList.isNotEmpty()) {
                            item(key = "pi-footer") {
                                PaginationListFooter(
                                    loadedCount = personalState.itemsList.size,
                                    totalCount = personalState.itemsTotal,
                                    hasMore = personalState.itemsList.size < personalState.itemsTotal,
                                    loadingMore = personalState.itemsLoading && personalState.itemsList.isNotEmpty(),
                                    onLoadMore = { onLoadItems(itemsView, itemsKeyword, false) }
                                )
                            }
                        }
                    }
                }

                PersonalCenterSection.TODOS -> {
                    item {
                        CompactSearchField(
                            value = todosKeyword,
                            placeholder = if (tr.locale.startsWith("en")) "Search to-dos..." else "搜索待办标题…",
                            onValueChange = { todosKeyword = it },
                            onSearch = { onLoadTodos(todosStatus, todosKeyword, true) },
                            onClear = {
                                todosKeyword = ""
                                onLoadTodos(todosStatus, "", true)
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                null to (if (tr.locale.startsWith("en")) "All" else "全部"),
                                "PENDING" to (if (tr.locale.startsWith("en")) "Pending" else "待处理"),
                                "DONE" to (if (tr.locale.startsWith("en")) "Done" else "已完成")
                            ).forEach { (st, lbl) ->
                                FilterChip(
                                    selected = todosStatus == st,
                                    onClick = { todosStatus = st },
                                    label = { Text(lbl, style = MaterialTheme.typography.labelMedium) }
                                )
                            }
                        }
                    }

                    val wfTodos = personalState.workflowOverview?.todos.orEmpty()
                    if (todosStatus == null && wfTodos.isNotEmpty()) {
                        item {
                            SimplePointSectionHeader(
                                title = if (tr.locale.startsWith("en")) "Pending Approvals" else "待办审批",
                                trailing = {
                                    TextButton(onClick = onGoToWorkflowPending) {
                                        Text(if (tr.locale.startsWith("en")) "View All" else "查看全部")
                                    }
                                }
                            )
                        }
                        items(wfTodos, key = { "wf-t-${it.id}" }) { todo: WorkflowOverviewTodo ->
                            SimplePointCard(
                                onClick = {
                                    val tid = todo.taskId?.takeIf { it.isNotBlank() }
                                    if (tid != null) onOpenWorkflowTaskId(tid)
                                    else if (todo.processInstanceId.isNotBlank()) onOpenWorkflowInstanceId(todo.processInstanceId)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = todo.title.ifBlank { todo.taskName ?: todo.definitionName ?: todo.id },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SimplePointStatusBadge(
                                        label = if (todo.claimable) tr.workflowBadgeClaimable else tr.workflowBadgePending,
                                        tone = if (todo.claimable) SemanticStatusTone.WARNING else SemanticStatusTone.PRIMARY
                                    )
                                }
                                val meta = listOfNotNull(todo.definitionName, todo.taskName, todo.starterName).joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    item { SimplePointSectionHeader(title = tr.recentTodosTitle) }
                    val displayTodos = personalState.todosList.ifEmpty { personalState.overview?.todos.orEmpty() }
                    if (displayTodos.isEmpty() && !personalState.todosLoading) {
                        item {
                            SimplePointEmptyState(
                                title = tr.todoEmptyTitle,
                                subtitle = "",
                                icon = Icons.Outlined.AssignmentTurnedIn
                            )
                        }
                    } else {
                        items(displayTodos, key = { "pt-${it.id}" }) { todo ->
                            val isManual = todo.source.equals("MANUAL", ignoreCase = true)
                            val isDone = todo.status.equals("DONE", ignoreCase = true)
                            SimplePointCard(
                                onClick = {
                                    if (!isManual && !todo.linkPath.isNullOrBlank()) {
                                        onOpenRoute(todo.linkPath)
                                    } else if (isManual && isNetworkOnline) {
                                        onToggleTodoComplete(todo)
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isManual) {
                                        Checkbox(
                                            checked = isDone,
                                            enabled = isNetworkOnline && !personalState.todoActionBusy,
                                            onCheckedChange = { onToggleTodoComplete(todo) },
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = todo.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                            color = if (isDone) sp.onSurfaceVariantColor else sp.onSurfaceColor,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        todo.content?.takeIf { it.isNotBlank() }?.let { body ->
                                            Text(
                                                text = body,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = sp.onSurfaceVariantColor,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    SimplePointStatusBadge(
                                        label = tr.workflowStatusLabel(todo.status),
                                        tone = SimplePointDesignSystem.statusTone(todo.status)
                                    )
                                    if (isManual) {
                                        IconButton(
                                            onClick = { onDeleteTodo(todo) },
                                            enabled = isNetworkOnline && !personalState.todoActionBusy,
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = tr.delete, tint = sp.onSurfaceVariantColor, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                        if (personalState.todosList.isNotEmpty()) {
                            item(key = "pt-footer") {
                                PaginationListFooter(
                                    loadedCount = personalState.todosList.size,
                                    totalCount = personalState.todosTotal,
                                    hasMore = personalState.todosList.size < personalState.todosTotal,
                                    loadingMore = personalState.todosLoading && personalState.todosList.isNotEmpty(),
                                    onLoadMore = { onLoadTodos(todosStatus, todosKeyword, false) }
                                )
                            }
                        }
                    }
                }

                PersonalCenterSection.MESSAGES -> {
                    item {
                        // Sub-tabs: Business / Workflow Messages vs System Notifications
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val bizLabel = (if (isEn) "Business Messages" else if (isJa) "業務メッセージ" else "业务消息") +
                                if (personalState.unreadPersonalMessages > 0L) " (${personalState.unreadPersonalMessages})" else ""
                            val sysLabel = (if (isEn) "System Notices" else if (isJa) "システム通知" else "系统通知") +
                                if (personalState.unreadNotifications > 0L) " (${personalState.unreadNotifications})" else ""
                            FilterChip(
                                selected = messagesSubTab == "BUSINESS",
                                onClick = { messagesSubTab = "BUSINESS" },
                                label = { Text(bizLabel) }
                            )
                            FilterChip(
                                selected = messagesSubTab == "SYSTEM",
                                onClick = { messagesSubTab = "SYSTEM" },
                                label = { Text(sysLabel) }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        if (messagesSubTab == "BUSINESS") {
                            CompactSearchField(
                                value = businessMsgKeyword,
                                placeholder = if (isEn) "Search messages..." else if (isJa) "メッセージを検索…" else "搜索业务消息标题或内容…",
                                onValueChange = { businessMsgKeyword = it },
                                onSearch = { onLoadPersonalMessages(businessMsgView, businessMsgKeyword, true) },
                                onClear = {
                                    businessMsgKeyword = ""
                                    onLoadPersonalMessages(businessMsgView, "", true)
                                }
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "ALL" to (if (isEn) "Inbox" else if (isJa) "受信箱" else "全部"),
                                    "UNREAD" to (if (isEn) "Unread" else if (isJa) "未読" else "未读 (${personalState.unreadPersonalMessages})"),
                                    "ARCHIVED" to (if (isEn) "Archived" else if (isJa) "アーカイブ" else "已归档")
                                ).forEach { (key, lbl) ->
                                    FilterChip(
                                        selected = businessMsgView == key,
                                        onClick = { businessMsgView = key },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelMedium) }
                                    )
                                }
                            }
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = !notifUnreadOnly,
                                    onClick = { notifUnreadOnly = false },
                                    label = { Text(if (isEn) "All" else if (isJa) "すべて" else "全部通知") }
                                )
                                FilterChip(
                                    selected = notifUnreadOnly,
                                    onClick = { notifUnreadOnly = true },
                                    label = { Text(if (isEn) "Unread Only" else if (isJa) "未読のみ" else "仅看未读 (${personalState.unreadNotifications})") }
                                )
                            }
                        }
                    }

                    if (messagesSubTab == "BUSINESS") {
                        if (personalState.personalMessages.isEmpty() && !personalState.personalMessagesLoading) {
                            item {
                                SimplePointEmptyState(
                                    title = if (isEn) "No Business Messages" else if (isJa) "業務メッセージはありません" else "暂无业务消息",
                                    subtitle = if (isEn) "Workflow approvals and task reminders will appear here" else "工作流审批提醒、抄送与业务结果到达后会显示在这里",
                                    icon = Icons.Outlined.NotificationsNone
                                )
                            }
                        } else {
                            items(personalState.personalMessages, key = { "pm-${it.id}" }) { msg: PersonalMessageView ->
                                SimplePointCard(
                                    onClick = {
                                        if (msg.isUnread && isNetworkOnline) {
                                            onPersonalMessageAction(msg, "READ")
                                            selectedNotification = NotificationDetailTarget.BusinessMessage(
                                                msg.copy(readAt = msg.readAt ?: "read")
                                            )
                                        } else {
                                            selectedNotification = NotificationDetailTarget.BusinessMessage(msg)
                                        }
                                        if (isNetworkOnline) {
                                            onLoadPersonalMessageDetail(msg.id) { fresh ->
                                                val current = selectedNotification
                                                if (current is NotificationDetailTarget.BusinessMessage && current.message.id == fresh.id) {
                                                    selectedNotification = NotificationDetailTarget.BusinessMessage(fresh)
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = msg.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (msg.isUnread) FontWeight.SemiBold else FontWeight.Normal,
                                            color = sp.onSurfaceColor,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (msg.isUnread) {
                                            SimplePointStatusBadge(label = tr.unreadBadge, tone = SemanticStatusTone.PRIMARY)
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = sp.onSurfaceVariantColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    msg.content?.takeIf { it.isNotBlank() }?.let { body ->
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = sp.onSurfaceVariantColor,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            SimplePointStatusBadge(
                                                label = localizedMessageSourceLabel(msg.source, tr.locale),
                                                tone = SemanticStatusTone.PRIMARY
                                            )
                                            if (msg.priority >= 2) {
                                                SimplePointStatusBadge(
                                                    label = localizedNotificationPriorityLabel(msg.priority.toString(), tr.locale),
                                                    tone = notificationPriorityTone(msg.priority.toString())
                                                )
                                            }
                                        }
                                        Text(
                                            text = TemporalFormatter.formatInstant(msg.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor
                                        )
                                    }
                                }
                            }
                            if (personalState.personalMessages.isNotEmpty()) {
                                item(key = "pm-footer") {
                                    PaginationListFooter(
                                        loadedCount = personalState.personalMessages.size,
                                        totalCount = personalState.personalMessagesTotal,
                                        hasMore = personalState.personalMessages.size < personalState.personalMessagesTotal,
                                        loadingMore = personalState.personalMessagesLoading && personalState.personalMessages.isNotEmpty(),
                                        onLoadMore = { onLoadPersonalMessages(businessMsgView, businessMsgKeyword, false) }
                                    )
                                }
                            }
                        }
                    } else if (personalState.notifications.isEmpty() && !personalState.notificationsLoading) {
                        item {
                            SimplePointEmptyState(
                                title = tr.notificationsEmptyTitle,
                                subtitle = tr.notificationsEmptySubtitle,
                                icon = Icons.Outlined.NotificationsNone
                            )
                        }
                    } else {
                        items(personalState.notifications, key = { "pn-${it.id}" }) { notif: NotificationInboxItem ->
                            SimplePointCard(
                                onClick = {
                                    if (!notif.read && isNetworkOnline) {
                                        onMarkNotificationRead(notif.id)
                                        selectedNotification = NotificationDetailTarget.System(notif.copy(read = true))
                                    } else {
                                        selectedNotification = NotificationDetailTarget.System(notif)
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = notif.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (notif.read) FontWeight.Normal else FontWeight.SemiBold,
                                        color = sp.onSurfaceColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!notif.read) {
                                        SimplePointStatusBadge(label = tr.unreadBadge, tone = SemanticStatusTone.PRIMARY)
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = sp.onSurfaceVariantColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                notif.content?.takeIf { it.isNotBlank() }?.let { body ->
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        SimplePointStatusBadge(
                                            label = localizedNotificationCategoryLabel(notif.category, tr.locale),
                                            tone = notificationCategoryTone(notif.category)
                                        )
                                        if (notif.priority.equals("HIGH", true) || notif.priority.equals("URGENT", true)) {
                                            SimplePointStatusBadge(
                                                label = localizedNotificationPriorityLabel(notif.priority, tr.locale),
                                                tone = notificationPriorityTone(notif.priority)
                                            )
                                        }
                                    }
                                    Text(
                                        text = TemporalFormatter.formatInstant(notif.publishAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                        }
                        if (personalState.notifications.isNotEmpty()) {
                            item(key = "pn-footer") {
                                PaginationListFooter(
                                    loadedCount = personalState.notifications.size,
                                    totalCount = personalState.notificationsTotal,
                                    hasMore = personalState.notifications.size < personalState.notificationsTotal,
                                    loadingMore = personalState.notificationsLoading && personalState.notifications.isNotEmpty(),
                                    onLoadMore = { onLoadNotifications(notifUnreadOnly, false) }
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
    }

    // Full Notification / Business Message Detail Bottom Sheet
    selectedNotification?.let { detailTarget ->
        NotificationDetailBottomSheet(
            target = detailTarget,
            actionBusy = personalState.notificationActionBusy,
            isNetworkOnline = isNetworkOnline,
            onDismiss = { selectedNotification = null },
            onMarkSystemRead = onMarkNotificationRead,
            onPersonalMessageAction = onPersonalMessageAction,
            onDeletePersonalMessage = onDeletePersonalMessage,
            onOpenNotificationLink = { link -> onOpenRoute(link) }
        )
    }

    // Personal Item Detail & Status Transition Bottom Sheet
    selectedItem?.let { item ->
        ModalBottomSheet(
            onDismissRequest = { selectedItem = null },
            containerColor = sp.surfaceColor,
            shape = sp.modalShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor,
                        modifier = Modifier.weight(1f)
                    )
                    SimplePointStatusBadge(
                        label = tr.workflowStatusLabel(item.status),
                        tone = SimplePointDesignSystem.statusTone(item.status)
                    )
                }
                item.description?.takeIf { it.isNotBlank() }?.let { desc ->
                    Text(text = desc, style = MaterialTheme.typography.bodyMedium, color = sp.onSurfaceVariantColor)
                }
                val due = TemporalFormatter.formatInstant(item.dueAt)
                if (due.isNotBlank()) {
                    Text(text = "${tr.duePrefix}$due", style = MaterialTheme.typography.labelMedium, color = sp.onSurfaceVariantColor)
                }
                if (item.checklist.isNotEmpty()) {
                    HorizontalDivider(color = sp.outlineVariantColor)
                    item.checklist.forEach { entry ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircleOutline,
                                contentDescription = null,
                                tint = if (entry.done) sp.primaryColor else sp.onSurfaceVariantColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodySmall,
                                textDecoration = if (entry.done) TextDecoration.LineThrough else TextDecoration.None,
                                color = sp.onSurfaceColor
                            )
                        }
                    }
                }
                HorizontalDivider(color = sp.outlineVariantColor)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val statusUpper = item.status.uppercase()
                    if (statusUpper == "TODO") {
                        Button(
                            onClick = { onItemAction(item, "START"); selectedItem = null },
                            shape = sp.buttonShape
                        ) { Text("开始处理") }
                    }
                    if (statusUpper == "TODO" || statusUpper == "IN_PROGRESS") {
                        Button(
                            onClick = { onItemAction(item, "COMPLETE"); selectedItem = null },
                            shape = sp.buttonShape
                        ) { Text("标记完成") }
                    } else {
                        OutlinedButton(
                            onClick = { onItemAction(item, "REOPEN"); selectedItem = null },
                            shape = sp.buttonShape
                        ) { Text("重新打开") }
                    }
                    if (item.archived) {
                        OutlinedButton(
                            onClick = { onItemAction(item, "UNARCHIVE"); selectedItem = null },
                            shape = sp.buttonShape
                        ) { Text("取消归档") }
                    } else {
                        OutlinedButton(
                            onClick = { onItemAction(item, "ARCHIVE"); selectedItem = null },
                            shape = sp.buttonShape
                        ) { Text("归档") }
                    }
                    if (itemsView == "TRASH") {
                        OutlinedButton(
                            onClick = { onItemAction(item, "RESTORE"); selectedItem = null },
                            shape = sp.buttonShape
                        ) { Text("恢复") }
                    } else {
                        OutlinedButton(
                            onClick = { onItemAction(item, "DELETE"); selectedItem = null },
                            shape = sp.buttonShape,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(sp.colors.error))
                        ) { Text("移入回收站") }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Create Personal Item Modal Sheet
    if (showCreateItemSheet) {
        var title by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("") }
        var priority by remember { mutableIntStateOf(1) }
        ModalBottomSheet(
            onDismissRequest = { showCreateItemSheet = false },
            containerColor = sp.surfaceColor,
            shape = sp.modalShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("新建个人事项", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = sp.onSurfaceColor)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("事项标题 *") },
                    singleLine = true,
                    shape = sp.inputShape
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("详细说明（可选）") },
                    minLines = 2,
                    maxLines = 4,
                    shape = sp.inputShape
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("分类（可选）") },
                    singleLine = true,
                    shape = sp.inputShape
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to tr.todoPriorityLow, 1 to tr.todoPriorityNormal, 2 to tr.todoPriorityHigh, 3 to tr.todoPriorityUrgent).forEach { (lvl, lbl) ->
                        FilterChip(selected = priority == lvl, onClick = { priority = lvl }, label = { Text(lbl) })
                    }
                }
                Button(
                    onClick = {
                        val clean = title.trim()
                        if (clean.isNotEmpty()) {
                            onCreateItem(
                                PersonalItemCreateInput(
                                    title = clean,
                                    description = description.trim().takeIf { it.isNotEmpty() },
                                    category = category.trim().takeIf { it.isNotEmpty() },
                                    priority = priority
                                )
                            )
                            showCreateItemSheet = false
                        }
                    },
                    enabled = title.isNotBlank(),
                    shape = sp.buttonShape,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("创建事项") }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Create Personal Todo Modal Sheet
    if (showCreateTodoSheet) {
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var priority by remember { mutableIntStateOf(1) }
        ModalBottomSheet(
            onDismissRequest = { showCreateTodoSheet = false },
            containerColor = sp.surfaceColor,
            shape = sp.modalShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(tr.todoCreateTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = sp.onSurfaceColor)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr.todoTitleLabel) },
                    singleLine = true,
                    shape = sp.inputShape
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr.todoContentLabel) },
                    minLines = 2,
                    maxLines = 4,
                    shape = sp.inputShape
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to tr.todoPriorityLow, 1 to tr.todoPriorityNormal, 2 to tr.todoPriorityHigh, 3 to tr.todoPriorityUrgent).forEach { (lvl, lbl) ->
                        FilterChip(selected = priority == lvl, onClick = { priority = lvl }, label = { Text(lbl) })
                    }
                }
                Button(
                    onClick = {
                        val clean = title.trim()
                        if (clean.isNotEmpty()) {
                            onCreateTodo(
                                PersonalTodoCreateInput(
                                    title = clean,
                                    content = content.trim().takeIf { it.isNotEmpty() },
                                    priority = priority
                                )
                            )
                            showCreateTodoSheet = false
                        }
                    },
                    enabled = title.isNotBlank(),
                    shape = sp.buttonShape,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr.todoCreateSubmit) }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
internal fun PersonalItemCard(
    item: PersonalItemView,
    onClick: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    SimplePointCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            SimplePointStatusBadge(
                label = tr.workflowStatusLabel(item.status),
                tone = SimplePointDesignSystem.statusTone(item.status)
            )
        }
        item.description?.takeIf { it.isNotBlank() }?.let { desc ->
            Spacer(Modifier.height(4.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        val due = TemporalFormatter.formatInstant(item.dueAt)
        val metaParts = buildList {
            item.category?.takeIf { it.isNotBlank() }?.let { add(it) }
            if (item.checklist.isNotEmpty()) {
                val doneCount = item.checklist.count { it.done }
                add("清单 $doneCount/${item.checklist.size}")
            }
            if (due.isNotBlank()) add("${tr.duePrefix}$due")
        }
        if (metaParts.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = metaParts.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = sp.onSurfaceVariantColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactSearchField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        shape = sp.inputShape,
        color = sp.surfaceColor,
        border = BorderStroke(1.dp, sp.outlineVariantColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = sp.onSurfaceVariantColor, modifier = Modifier.size(18.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodySmall, color = sp.onSurfaceVariantColor, maxLines = 1)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = sp.onSurfaceColor),
                    cursorBrush = SolidColor(sp.primaryColor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = tr.clearSearch,
                    tint = sp.onSurfaceVariantColor,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onClear)
                )
            }
        }
    }
}
