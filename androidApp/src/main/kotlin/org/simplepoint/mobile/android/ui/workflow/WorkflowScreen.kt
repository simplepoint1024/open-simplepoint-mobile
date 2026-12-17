package org.simplepoint.mobile.android.ui.workflow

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonElement
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.ui.common.InfiniteScrollEffect
import org.simplepoint.mobile.android.ui.common.PaginationListFooter
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointEmptyState
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.design.SimplePointDesignSystem
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.workflow.StartWorkflowSheetState
import org.simplepoint.mobile.feature.workflow.WorkflowInstanceSummary
import org.simplepoint.mobile.feature.workflow.WorkflowListTab
import org.simplepoint.mobile.feature.workflow.WorkflowStartOption
import org.simplepoint.mobile.feature.workflow.WorkflowTaskSummary
import org.simplepoint.mobile.feature.workflow.WorkflowUiState

internal fun workflowStatusDisplayLabel(rawStatus: String?): String {
    val normalized = rawStatus?.trim()?.uppercase().orEmpty()
    return when (normalized) {
        "PENDING", "TODO", "WAITING" -> "待审批"
        "RUNNING", "ACTIVE", "IN_PROGRESS", "PROCESSING" -> "审批中"
        "COMPLETED", "APPROVED", "PASSED", "FINISHED", "DONE" -> "已通过"
        "REJECTED", "DENIED", "FAILED" -> "已驳回"
        "WITHDRAWN", "RECALLED" -> "已撤回"
        "CANCELED", "CANCELLED", "TERMINATED", "STOPPED" -> "已终止"
        "SUSPENDED", "PAUSED" -> "已挂起"
        "DRAFT" -> "草稿"
        "SUBMIT", "SUBMITTED", "START", "STARTED" -> "发起申请"
        "CLAIM", "CLAIMED" -> "已认领"
        "APPROVE", "COMPLETE" -> "同意"
        "REJECT" -> "驳回"
        "WITHDRAW" -> "撤回"
        "CANCEL" -> "终止"
        "RESUBMIT" -> "重新发起"
        "TRANSFER", "DELEGATE" -> "转交"
        "COMMENT" -> "评论"
        else -> rawStatus?.takeIf { it.isNotBlank() } ?: "未知"
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkflowScreen(
    workflowState: WorkflowUiState,
    onSelectTab: (WorkflowListTab, String?) -> Unit,
    onToggleArchived: (Boolean) -> Unit = {},
    onLoadMore: () -> Unit = {},
    onToggleArchiveItem: (String) -> Unit = {},
    onOpenStartProcess: () -> Unit = {},
    onOpenTask: (WorkflowTaskSummary) -> Unit,
    onOpenInstance: (WorkflowInstanceSummary) -> Unit,
    onBatchApproveTasks: (List<String>, String?) -> Unit = { _, _ -> },
    onClearBatchSummary: () -> Unit = {}
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en")
    var keyword by remember { mutableStateOf("") }
    var hasUserTypedKeyword by remember { mutableStateOf(false) }
    var batchMode by remember { mutableStateOf(false) }
    var selectedTaskIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchConfirm by remember { mutableStateOf(false) }
    var batchComment by remember { mutableStateOf("") }

    val canBatchApprove = workflowState.activeTab == WorkflowListTab.PENDING &&
        !workflowState.archivedFilter &&
        workflowState.permissions.canComplete &&
        workflowState.tasks.any { it.actionable }

    LaunchedEffect(workflowState.activeTab, workflowState.archivedFilter) {
        if (workflowState.activeTab != WorkflowListTab.PENDING || workflowState.archivedFilter) {
            batchMode = false
            selectedTaskIds = emptySet()
        }
    }

    LaunchedEffect(keyword) {
        if (!hasUserTypedKeyword) return@LaunchedEffect
        delay(280L)
        onSelectTab(workflowState.activeTab, keyword.trim().takeIf { it.isNotEmpty() })
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(sp.workspaceColor)
    ) {
        // Equal-width 4-segment tab switcher + compact search bar + active/archived filter + Start Process
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(sp.surfaceColor)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WorkflowSegmentedTabBar(
                activeTab = workflowState.activeTab,
                onSelect = { tab ->
                    onSelectTab(tab, keyword.trim().takeIf { it.isNotEmpty() })
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = sp.inputShape,
                    color = sp.surfaceContainerColor,
                    border = BorderStroke(1.dp, sp.outlineVariantColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = sp.onSurfaceVariantColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (keyword.isEmpty()) {
                                Text(
                                    text = tr.workflowSearchPlaceholder,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceVariantColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = keyword,
                                onValueChange = {
                                    hasUserTypedKeyword = true
                                    keyword = it
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = sp.onSurfaceColor),
                                cursorBrush = SolidColor(sp.primaryColor),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        onSelectTab(
                                            workflowState.activeTab,
                                            keyword.trim().takeIf { it.isNotEmpty() }
                                        )
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (keyword.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = tr.clearSearch,
                                tint = sp.onSurfaceVariantColor,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable {
                                        hasUserTypedKeyword = false
                                        keyword = ""
                                        onSelectTab(workflowState.activeTab, null)
                                    }
                            )
                        }
                    }
                }

                if (workflowState.permissions.canStartInstances) {
                    IconButton(
                        onClick = onOpenStartProcess,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = if (isEn) "Start Workflow" else "发起流程",
                            tint = sp.primaryColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                if (canBatchApprove) {
                    IconButton(
                        onClick = {
                            batchMode = !batchMode
                            selectedTaskIds = emptySet()
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Checklist,
                            contentDescription = if (batchMode) tr.workflowBatchCancelAction else tr.workflowBatchModeAction,
                            tint = if (batchMode) sp.primaryColor else sp.onSurfaceVariantColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = {
                        onSelectTab(
                            workflowState.activeTab,
                            keyword.trim().takeIf { it.isNotEmpty() }
                        )
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = tr.refresh,
                        tint = sp.onSurfaceVariantColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Active vs Archived filter row (matching PC inbox & matters archived tabs)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !workflowState.archivedFilter,
                    onClick = { if (workflowState.archivedFilter) onToggleArchived(false) },
                    label = {
                        Text(
                            text = if (isEn) "Active" else "当前列表",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                FilterChip(
                    selected = workflowState.archivedFilter,
                    onClick = { if (!workflowState.archivedFilter) onToggleArchived(true) },
                    label = {
                        Text(
                            text = if (isEn) "Archived" else "已归档",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                Spacer(Modifier.weight(1f))
                if (workflowState.totalElements > 0) {
                    Text(
                        text = if (isEn) "${workflowState.totalElements} total" else "共 ${workflowState.totalElements} 条",
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
            }
        }
        HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)

        if (workflowState.loading || workflowState.batchActionInFlight) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
        }

        workflowState.batchSummaryMessage?.takeIf { it.isNotBlank() }?.let { summary ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = sp.cardShape,
                color = sp.selectedColor.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceColor,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearBatchSummary, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = tr.close, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        val wfListState = rememberLazyListState()
        val wfIsTaskTab = workflowState.activeTab == WorkflowListTab.PENDING ||
            workflowState.activeTab == WorkflowListTab.COMPLETED
        val wfLoadedCount = if (wfIsTaskTab) workflowState.tasks.size else workflowState.instances.size
        val wfHasMore = wfLoadedCount.toLong() < workflowState.totalElements
        InfiniteScrollEffect(
            listState = wfListState,
            hasMore = wfHasMore,
            isLoading = workflowState.loading || workflowState.loadingMore,
            hasError = !workflowState.errorMessage.isNullOrBlank(),
            prefetchDistance = 4,
            onLoadMore = onLoadMore
        )

        PullToRefreshBox(
            isRefreshing = workflowState.loading,
            onRefresh = {
                onSelectTab(workflowState.activeTab, keyword.trim().takeIf { it.isNotEmpty() })
            },
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                state = wfListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                workflowState.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                    item(key = "wf-list-err") { SimplePointErrorBanner(message = err) }
                }

                val isTaskTab = workflowState.activeTab == WorkflowListTab.PENDING ||
                    workflowState.activeTab == WorkflowListTab.COMPLETED

                if (isTaskTab) {
                    if (workflowState.tasks.isEmpty() && !workflowState.loading) {
                        item(key = "wf-empty-tasks") {
                            SimplePointEmptyState(
                                title = if (workflowState.archivedFilter) {
                                    if (isEn) "No archived items" else "暂无已归档记录"
                                } else if (workflowState.activeTab == WorkflowListTab.PENDING) {
                                    tr.workflowEmptyPendingTitle
                                } else {
                                    tr.workflowEmptyCompletedTitle
                                },
                                subtitle = tr.workflowEmptySubtitle,
                                icon = Icons.Outlined.AssignmentTurnedIn
                            )
                        }
                    } else {
                        items(workflowState.tasks, key = { it.inboxRowId ?: it.id }) { task ->
                            val selectable = batchMode && task.actionable
                            val checked = task.id in selectedTaskIds
                            WorkflowTaskCard(
                                task = task,
                                isCompletedTab = workflowState.activeTab == WorkflowListTab.COMPLETED,
                                isArchived = workflowState.archivedFilter,
                                isEn = isEn,
                                showCheckbox = selectable,
                                checked = checked,
                                onToggleCheck = {
                                    selectedTaskIds = if (checked) selectedTaskIds - task.id else selectedTaskIds + task.id
                                },
                                onToggleArchive = {
                                    val archiveTargetId = task.inboxRowId ?: task.id
                                    onToggleArchiveItem(archiveTargetId)
                                },
                                onClick = {
                                    if (selectable) {
                                        selectedTaskIds = if (checked) selectedTaskIds - task.id else selectedTaskIds + task.id
                                    } else {
                                        onOpenTask(task)
                                    }
                                }
                            )
                        }
                        if (workflowState.tasks.isNotEmpty()) {
                            item(key = "wf-load-more-tasks") {
                                PaginationListFooter(
                                    loadedCount = workflowState.tasks.size,
                                    totalCount = workflowState.totalElements,
                                    hasMore = workflowState.tasks.size.toLong() < workflowState.totalElements,
                                    loadingMore = workflowState.loadingMore,
                                    onLoadMore = onLoadMore
                                )
                            }
                        }
                    }
                } else {
                    if (workflowState.instances.isEmpty() && !workflowState.loading) {
                        item(key = "wf-empty-inst") {
                            SimplePointEmptyState(
                                title = if (workflowState.archivedFilter) {
                                    if (isEn) "No archived matters" else "暂无已归档事项"
                                } else if (workflowState.activeTab == WorkflowListTab.STARTED) {
                                    tr.workflowEmptyStartedTitle
                                } else {
                                    tr.workflowEmptyCopiedTitle
                                },
                                subtitle = tr.workflowEmptySubtitle,
                                icon = Icons.Outlined.AssignmentTurnedIn
                            )
                        }
                    } else {
                        items(workflowState.instances, key = { it.id }) { instance ->
                            WorkflowInstanceCard(
                                instance = instance,
                                isArchived = workflowState.archivedFilter,
                                isEn = isEn,
                                onToggleArchive = { onToggleArchiveItem(instance.id) },
                                onClick = { onOpenInstance(instance) }
                            )
                        }
                        if (workflowState.instances.isNotEmpty()) {
                            item(key = "wf-load-more-inst") {
                                PaginationListFooter(
                                    loadedCount = workflowState.instances.size,
                                    totalCount = workflowState.totalElements,
                                    hasMore = workflowState.instances.size.toLong() < workflowState.totalElements,
                                    loadingMore = workflowState.loadingMore,
                                    onLoadMore = onLoadMore
                                )
                            }
                        }
                    }
                }
            }
        }

        if (batchMode && canBatchApprove) {
            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
            Surface(color = sp.surfaceColor) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${tr.workflowBatchSelectedPrefix}${selectedTaskIds.size}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = sp.onSurfaceColor
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                batchMode = false
                                selectedTaskIds = emptySet()
                            }
                        ) {
                            Text(tr.workflowBatchCancelAction)
                        }
                        Button(
                            onClick = {
                                batchComment = tr.workflowQuickApprove1
                                showBatchConfirm = true
                            },
                            enabled = selectedTaskIds.isNotEmpty() && !workflowState.batchActionInFlight,
                            shape = sp.buttonShape
                        ) {
                            Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(tr.workflowBatchApproveAction)
                        }
                    }
                }
            }
        }
    }

    if (showBatchConfirm) {
        AlertDialog(
            onDismissRequest = { showBatchConfirm = false },
            shape = sp.modalShape,
            title = { Text("${tr.workflowBatchApproveAction} (${selectedTaskIds.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = tr.workflowQuickPhrasesLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = sp.onSurfaceVariantColor
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            tr.workflowQuickApprove1,
                            tr.workflowQuickApprove2,
                            tr.workflowQuickApprove3
                        ).forEach { phrase ->
                            AssistChip(
                                onClick = { batchComment = phrase },
                                label = { Text(phrase, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = batchComment,
                        onValueChange = { batchComment = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        shape = sp.inputShape,
                        placeholder = { Text(tr.workflowApprovePlaceholder) }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ids = selectedTaskIds.toList()
                        showBatchConfirm = false
                        batchMode = false
                        selectedTaskIds = emptySet()
                        onBatchApproveTasks(ids, batchComment.takeIf { it.isNotBlank() })
                    },
                    shape = sp.buttonShape
                ) {
                    Text(tr.confirmSubmit)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchConfirm = false }) { Text(tr.cancel) }
            }
        )
    }
}

@Composable
private fun WorkflowLoadMoreFooter(
    loading: Boolean,
    isEn: Boolean,
    onLoadMore: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = sp.primaryColor)
        } else {
            OutlinedButton(onClick = onLoadMore, shape = sp.buttonShape) {
                Text(if (isEn) "Load More" else "加载更多")
            }
        }
    }
}

@Composable
private fun WorkflowSegmentedTabBar(
    activeTab: WorkflowListTab,
    onSelect: (WorkflowListTab) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val tabs = listOf(
        WorkflowListTab.PENDING to tr.workflowTabPending,
        WorkflowListTab.COMPLETED to tr.workflowTabCompleted,
        WorkflowListTab.STARTED to tr.workflowTabStarted,
        WorkflowListTab.COPIED to tr.workflowTabCopied
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = sp.surfaceContainerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            tabs.forEach { (tab, label) ->
                val selected = activeTab == tab
                val itemShape = RoundedCornerShape(8.dp)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(itemShape)
                        .clickable { onSelect(tab) },
                    shape = itemShape,
                    color = if (selected) sp.surfaceColor else Color.Transparent,
                    border = if (selected) BorderStroke(0.5.dp, sp.outlineVariantColor) else null,
                    shadowElevation = 0.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) sp.primaryColor else sp.onSurfaceVariantColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkflowTaskCard(
    task: WorkflowTaskSummary,
    isCompletedTab: Boolean,
    isArchived: Boolean,
    isEn: Boolean,
    showCheckbox: Boolean = false,
    checked: Boolean = false,
    onToggleCheck: () -> Unit = {},
    onToggleArchive: () -> Unit = {},
    onClick: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val badgeLabel = when {
        isCompletedTab && !task.outcome.isNullOrBlank() -> tr.workflowStatusLabel(task.outcome)
        isCompletedTab -> tr.workflowBadgeCompleted
        task.claimable -> tr.workflowBadgeClaimable
        else -> tr.workflowBadgePending
    }
    val badgeTone = when {
        isCompletedTab && !task.outcome.isNullOrBlank() -> SimplePointDesignSystem.statusTone(task.outcome)
        isCompletedTab -> SemanticStatusTone.SUCCESS
        task.claimable -> SemanticStatusTone.WARNING
        else -> SemanticStatusTone.PRIMARY
    }
    val subtitle = listOfNotNull(task.definitionName, task.name)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(" · ")
    val peopleLine = buildList {
        task.starterName?.takeIf { it.isNotBlank() }?.let { add((if (isEn) "By " else "发起人：") + it) }
        val handler = if (isCompletedTab) {
            task.actorName?.takeIf { it.isNotBlank() } ?: task.assigneeName?.takeIf { it.isNotBlank() }
        } else {
            task.assigneeName?.takeIf { it.isNotBlank() } ?: if (task.claimable) (if (isEn) "Unclaimed" else "待认领") else null
        }
        handler?.let { add((if (isEn) "Handler: " else "办理：") + it) }
    }.joinToString(" · ")
    val timeText = TemporalFormatter.formatInstant(task.completedAt ?: task.createdAt)

    SimplePointCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showCheckbox) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { onToggleCheck() },
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = task.instanceTitle?.takeIf { it.isNotBlank() }
                    ?: task.name?.takeIf { it.isNotBlank() }
                    ?: task.definitionName
                    ?: task.id,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (task.priority >= 75) {
                SimplePointStatusBadge(
                    label = if (isEn) "Urgent" else "加急",
                    tone = SemanticStatusTone.DANGER
                )
            }
            SimplePointStatusBadge(label = badgeLabel, tone = badgeTone)
        }
        if (subtitle.isNotEmpty()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (peopleLine.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = peopleLine,
                style = MaterialTheme.typography.labelSmall,
                color = sp.onSurfaceVariantColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        task.comment?.takeIf { it.isNotBlank() }?.let { comment ->
            Spacer(Modifier.height(5.dp))
            Text(
                text = comment,
                style = MaterialTheme.typography.labelSmall,
                color = sp.onSurfaceColor.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val statusHint = task.instanceStatus?.takeIf { isCompletedTab && it.isNotBlank() }
            if (statusHint != null) {
                SimplePointStatusBadge(
                    label = tr.workflowStatusLabel(statusHint),
                    tone = SimplePointDesignSystem.statusTone(statusHint)
                )
            }
            val keyLabel = task.businessKey?.takeIf { it.isNotBlank() && !it.startsWith("app-form:") }
                ?.let { "${tr.businessKeyPrefix}$it" }.orEmpty()
            Text(
                text = keyLabel,
                style = MaterialTheme.typography.labelSmall,
                color = sp.onSurfaceVariantColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (timeText.isNotBlank()) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (!task.inboxRowId.isNullOrBlank()) {
                IconButton(
                    onClick = onToggleArchive,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = if (isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                        contentDescription = if (isArchived) (if (isEn) "Restore" else "取消归档") else (if (isEn) "Archive" else "归档"),
                        tint = sp.onSurfaceVariantColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkflowInstanceCard(
    instance: WorkflowInstanceSummary,
    isArchived: Boolean,
    isEn: Boolean,
    onToggleArchive: () -> Unit = {},
    onClick: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val timeText = TemporalFormatter.formatInstant(instance.endedAt ?: instance.startedAt)
    val metaLine = buildList {
        instance.definitionName?.takeIf { it.isNotBlank() }?.let { add(it) }
        instance.starterName?.takeIf { it.isNotBlank() }?.let { add((if (isEn) "By " else "发起人：") + it) }
    }.joinToString(" · ")

    SimplePointCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = instance.title?.takeIf { it.isNotBlank() }
                    ?: instance.definitionName
                    ?: instance.id,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            SimplePointStatusBadge(
                label = tr.workflowStatusLabel(instance.status),
                tone = SimplePointDesignSystem.statusTone(instance.status)
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = metaLine.ifBlank {
                    instance.businessKey?.takeIf { !it.startsWith("app-form:") }
                        ?.let { "${tr.businessKeyPrefix}$it" }.orEmpty()
                },
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (timeText.isNotBlank()) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
            IconButton(
                onClick = onToggleArchive,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = if (isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                    contentDescription = if (isArchived) (if (isEn) "Restore" else "取消归档") else (if (isEn) "Archive" else "归档"),
                    tint = sp.onSurfaceVariantColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Reusable ModalBottomSheet for Starting a Published Process (`+ 发起流程`) or Resubmitting a
 * Rejected/Withdrawn Matter (`修改重提`), matching PC Web's `StartWorkflowDrawer` & `ResubmitDrawer`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartOrResubmitWorkflowSheet(
    sheet: StartWorkflowSheetState,
    onDismiss: () -> Unit,
    onSelectDefinition: (WorkflowStartOption) -> Unit,
    onSubmit: (title: String, businessKey: String?, variables: Map<String, JsonElement>) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en")

    var title by remember(sheet.selectedOption?.id, sheet.initialTitle) {
        mutableStateOf(sheet.initialTitle)
    }
    var businessKey by remember(sheet.selectedOption?.id, sheet.initialBusinessKey) {
        mutableStateOf(sheet.initialBusinessKey)
    }
    val startVariables = remember(sheet.runtimeForm) {
        sheet.runtimeForm?.formContract?.variables
            .orEmpty()
            .filter { v ->
                val sc = v.scope.uppercase()
                (sc == "START" || sc == "BOTH") &&
                    sheet.runtimeForm?.protectedVariables?.contains(v.name) != true
            }
    }
    val varDrafts = remember(sheet.selectedOption?.id, sheet.runtimeForm) {
        mutableStateMapOf<String, String>().apply {
            startVariables.forEach { v ->
                val raw = sheet.runtimeForm?.values?.get(v.name) ?: v.defaultValue
                put(v.name, jsonElementToEditableString(raw))
            }
        }
    }
    val isAppFormBound = sheet.runtimeForm?.binding?.provider.equals("app-form", ignoreCase = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sp.surfaceColor,
        shape = sp.modalShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val selectedOpt = sheet.selectedOption
                Text(
                    text = if (sheet.isResubmit) {
                        if (isEn) "Modify & Resubmit" else "修改后重新发起"
                    } else if (selectedOpt != null) {
                        selectedOpt.name
                    } else {
                        if (isEn) "Start Workflow" else "发起流程"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = tr.close)
                }
            }

            if (sheet.loading || sheet.submitting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            }
            sheet.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                SimplePointErrorBanner(message = err)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (sheet.selectedOption == null && !sheet.isResubmit) {
                    if (sheet.startableOptions.isEmpty() && !sheet.loading) {
                        Text(
                            text = if (isEn) "No published startable workflows available." else "当前工作空间暂无可直接发起的流程。",
                            style = MaterialTheme.typography.bodySmall,
                            color = sp.onSurfaceVariantColor
                        )
                    } else {
                        sheet.startableOptions.forEach { option ->
                            SimplePointCard(onClick = { onSelectDefinition(option) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PlayArrow,
                                        contentDescription = null,
                                        tint = sp.primaryColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = option.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = sp.onSurfaceColor
                                        )
                                        val descText = listOfNotNull(
                                            option.category?.takeIf { it.isNotBlank() },
                                            "v${option.latestVersion}",
                                            option.description?.takeIf { it.isNotBlank() }
                                        ).joinToString(" · ")
                                        if (descText.isNotEmpty()) {
                                            Text(
                                                text = descText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = sp.onSurfaceVariantColor,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (isAppFormBound) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = sp.cardShape,
                            color = Color(0xFFFFF7E6),
                            border = BorderStroke(1.dp, Color(0xFFFFD591))
                        ) {
                            Text(
                                text = if (isEn) {
                                    "This workflow is bound to a low-code app form. Please submit or modify the source record in Apps."
                                } else {
                                    "该流程已绑定应用业务表单，请前往“应用”中打开对应业务单据发起或修改提交。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF874D00),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isEn) "Matter Title *" else "事项标题 *") },
                        singleLine = true,
                        shape = sp.inputShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!sheet.isResubmit && !isAppFormBound) {
                        OutlinedTextField(
                            value = businessKey,
                            onValueChange = { businessKey = it },
                            label = { Text(if (isEn) "Business Key (Optional)" else "业务编号（可选）") },
                            singleLine = true,
                            shape = sp.inputShape,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    startVariables.forEach { variable ->
                        WorkflowVariableInputField(
                            variable = variable,
                            value = varDrafts[variable.name].orEmpty(),
                            onValueChange = { varDrafts[variable.name] = it }
                        )
                    }
                }
            }

            if (sheet.selectedOption != null && !isAppFormBound) {
                val missingRequired = title.isBlank() ||
                    startVariables.any { it.required && varDrafts[it.name].orEmpty().isBlank() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = sp.buttonShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(tr.cancel)
                    }
                    Button(
                        onClick = {
                            val vars = buildWorkflowVariablesPayload(startVariables, varDrafts)
                            onSubmit(title.trim(), businessKey.trim().takeIf { it.isNotEmpty() }, vars)
                        },
                        enabled = !sheet.submitting && !sheet.loading && !missingRequired,
                        shape = sp.buttonShape,
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Text(
                            if (sheet.isResubmit) {
                                if (isEn) "Resubmit" else "确认重新发起"
                            } else {
                                if (isEn) "Start Process" else "提交发起"
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
