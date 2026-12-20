package org.simplepoint.mobile.android.ui.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointEmptyState
import org.simplepoint.mobile.android.theme.SimplePointSectionHeader
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.design.SimplePointDesignSystem
import org.simplepoint.mobile.feature.contacts.ContactMemberView
import org.simplepoint.mobile.feature.contacts.ExternalContactView
import org.simplepoint.mobile.feature.personal.PersonalTodoView
import org.simplepoint.mobile.feature.search.GlobalSearchUiState
import org.simplepoint.mobile.feature.search.GlobalServerSearchHit
import org.simplepoint.mobile.feature.workflow.WorkflowInstanceSummary
import org.simplepoint.mobile.feature.workflow.WorkflowTaskSummary
import org.simplepoint.mobile.feature.workspace.MobileAppEntry

@Composable
fun GlobalSearchOverlay(
    searchState: GlobalSearchUiState,
    hasAiAccess: Boolean = false,
    onSearch: (String) -> Unit,
    onBack: () -> Unit,
    onOpenServerHit: (GlobalServerSearchHit) -> Unit = {},
    onAskAi: (String) -> Unit = {},
    onOpenApp: (MobileAppEntry) -> Unit,
    onOpenMember: (ContactMemberView) -> Unit,
    onOpenExternalContact: (ExternalContactView) -> Unit,
    onOpenWorkflowTask: (WorkflowTaskSummary) -> Unit,
    onOpenWorkflowInstance: (WorkflowInstanceSummary) -> Unit,
    onOpenTodo: (PersonalTodoView) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    var query by remember { mutableStateOf(searchState.query) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(query) {
        delay(240L)
        onSearch(query)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(sp.workspaceColor)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Search top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(sp.surfaceColor)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back, tint = sp.onSurfaceColor)
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                shape = RoundedCornerShape(21.dp),
                color = sp.surfaceContainerColor,
                border = BorderStroke(1.dp, sp.outlineVariantColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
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
                        if (query.isEmpty()) {
                            Text(
                                text = tr.globalSearchPlaceholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = sp.onSurfaceColor),
                            cursorBrush = SolidColor(sp.primaryColor),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = tr.clearSearch,
                            tint = sp.onSurfaceVariantColor,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable {
                                    query = ""
                                    onSearch("")
                                }
                        )
                    }
                }
            }
            Spacer(Modifier.size(6.dp))
        }
        HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)

        if (searchState.loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (hasAiAccess) {
                item(key = "global-search-ask-ai") {
                    val isEn = tr.locale.startsWith("en", ignoreCase = true)
                    val trimmed = query.trim()
                    Surface(
                        onClick = { onAskAi(trimmed) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = sp.cardShape,
                        color = sp.selectedColor.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = sp.primaryColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (trimmed.isNotEmpty()) {
                                    if (isEn) "Ask AI Assistant about \"$trimmed\"" else "交给 AI 助手深度分析：「$trimmed」"
                                } else {
                                    if (isEn) "Open AI Assistant" else "直接向 AI 全局助手提问"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = sp.onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (query.isBlank()) {
                item {
                    SimplePointEmptyState(
                        title = tr.globalSearchTitle,
                        subtitle = tr.globalSearchPlaceholder,
                        icon = Icons.Outlined.Search
                    )
                }
            } else if (!searchState.loading && searchState.isEmpty) {
                item {
                    SimplePointEmptyState(
                        title = tr.globalSearchEmpty,
                        subtitle = query,
                        icon = Icons.Outlined.Search
                    )
                }
            } else {
                // 0. Unified Server Categories (/common/search: Policy, Announcement, News, Contact, Workflow, Knowledge)
                val isEn = tr.locale.startsWith("en", ignoreCase = true)
                searchState.serverCategories.forEach { cat ->
                    val sectionLabel = when (cat.type.uppercase()) {
                        "POLICY" -> if (isEn) "Policies" else "规章制度"
                        "ANNOUNCEMENT" -> if (isEn) "Announcements" else "通知公告"
                        "NEWS" -> if (isEn) "Company News" else "新闻动态"
                        "CONTACT" -> if (isEn) "Contacts" else "通讯录"
                        "WORKFLOW" -> if (isEn) "Approvals" else "待办审批"
                        "KNOWLEDGE" -> if (isEn) "Knowledge Base" else "知识库"
                        else -> cat.key
                    }
                    val catIcon = when (cat.type.uppercase()) {
                        "POLICY" -> Icons.AutoMirrored.Outlined.MenuBook
                        "ANNOUNCEMENT" -> Icons.Outlined.Campaign
                        "NEWS" -> Icons.Outlined.Newspaper
                        "CONTACT" -> Icons.Outlined.PersonOutline
                        "WORKFLOW" -> Icons.Outlined.AssignmentTurnedIn
                        "KNOWLEDGE" -> Icons.Outlined.School
                        else -> Icons.Outlined.Search
                    }
                    item(key = "srv-cat-hdr-${cat.type}") {
                        SimplePointSectionHeader(title = "$sectionLabel (${cat.items.size})")
                    }
                    items(cat.items, key = { "srv-hit-${cat.type}-${it.id}" }) { hit ->
                        SimplePointCard(onClick = { onOpenServerHit(hit) }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(catIcon, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = hit.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    hit.snippet?.takeIf { it.isNotBlank() }?.let { snip ->
                                        Text(
                                            text = snip,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                hit.badge?.takeIf { it.isNotBlank() }?.let { badge ->
                                    SimplePointStatusBadge(label = badge, tone = SemanticStatusTone.INFO)
                                }
                            }
                        }
                    }
                }

                // 1. Business Apps
                if (searchState.apps.isNotEmpty()) {
                    item { SimplePointSectionHeader(title = "${tr.globalSearchSectionApps} (${searchState.apps.size})") }
                    items(searchState.apps, key = { "app-${it.id}-${it.path}" }) { app ->
                        SimplePointCard(onClick = { onOpenApp(app) }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Apps, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    app.groupTitle?.takeIf { it.isNotBlank() }?.let { group ->
                                        Text(
                                            text = group,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Directory Members & External Contacts
                val contactsTotal = searchState.members.size + searchState.externalContacts.size
                if (contactsTotal > 0) {
                    item { SimplePointSectionHeader(title = "${tr.globalSearchSectionContacts} ($contactsTotal)") }
                    items(searchState.members, key = { "member-${it.userId}" }) { member ->
                        SimplePointCard(onClick = { onOpenMember(member) }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.PersonOutline, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = listOfNotNull(member.orgName, member.jobTitle).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (sub.isNotEmpty()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                SimplePointStatusBadge(label = tr.contactsTabOrg, tone = SemanticStatusTone.INFO)
                            }
                        }
                    }
                    items(searchState.externalContacts, key = { "ext-${it.id}" }) { ext ->
                        SimplePointCard(onClick = { onOpenExternalContact(ext) }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Contacts, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ext.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = listOfNotNull(ext.company, ext.jobTitle, ext.phone).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (sub.isNotEmpty()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                SimplePointStatusBadge(label = tr.contactsTabExternal, tone = SemanticStatusTone.DEFAULT)
                            }
                        }
                    }
                }

                // 3. Workflows (Tasks + Instances)
                val wfTotal = searchState.workflowTasks.size + searchState.workflowInstances.size
                if (wfTotal > 0) {
                    item { SimplePointSectionHeader(title = "${tr.globalSearchSectionWorkflows} ($wfTotal)") }
                    items(searchState.workflowTasks, key = { "wft-${it.id}" }) { task ->
                        SimplePointCard(onClick = { onOpenWorkflowTask(task) }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.AssignmentTurnedIn, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.instanceTitle?.takeIf { it.isNotBlank() } ?: task.name ?: task.definitionName ?: task.id,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    task.definitionName?.takeIf { it.isNotBlank() }?.let { defName ->
                                        Text(
                                            text = defName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                SimplePointStatusBadge(label = tr.workflowBadgePending, tone = SemanticStatusTone.PRIMARY)
                            }
                        }
                    }
                    items(searchState.workflowInstances, key = { "wfi-${it.id}" }) { inst ->
                        SimplePointCard(onClick = { onOpenWorkflowInstance(inst) }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.AssignmentTurnedIn, contentDescription = null, tint = sp.onSurfaceVariantColor, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = inst.title?.takeIf { it.isNotBlank() } ?: inst.definitionName ?: inst.id,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    inst.definitionName?.takeIf { it.isNotBlank() }?.let { defName ->
                                        Text(
                                            text = defName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                SimplePointStatusBadge(
                                    label = tr.workflowStatusLabel(inst.status),
                                    tone = SimplePointDesignSystem.statusTone(inst.status)
                                )
                            }
                        }
                    }
                }

                // 4. Personal Todos
                if (searchState.todos.isNotEmpty()) {
                    item { SimplePointSectionHeader(title = "${tr.globalSearchSectionTodos} (${searchState.todos.size})") }
                    items(searchState.todos, key = { "todo-${it.id}" }) { todo ->
                        SimplePointCard(onClick = { onOpenTodo(todo) }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.CheckCircleOutline, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = todo.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    todo.content?.takeIf { it.isNotBlank() }?.let { body ->
                                        Text(
                                            text = body,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                SimplePointStatusBadge(
                                    label = tr.workflowStatusLabel(todo.status),
                                    tone = SimplePointDesignSystem.statusTone(todo.status)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
