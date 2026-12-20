package org.simplepoint.mobile.android.ui.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.android.ui.common.SimpleMarkdownText
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.feature.ai.AiAssistantUiState
import org.simplepoint.mobile.feature.ai.AiConversationMessageItem
import org.simplepoint.mobile.feature.ai.AiPendingToolActionItem

/**
 * Antigravity-inspired Enterprise Global AI Assistant workspace supporting agent selection,
 * per-agent model & thinking effort controls, multimodal document/image attachments,
 * GFM Markdown replies, collapsible reasoning traces, tool traces, citations, and HITL approvals.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantScreen(
    state: AiAssistantUiState,
    initialPrompt: String? = null,
    onConsumeInitialPrompt: () -> Unit = {},
    onBack: () -> Unit,
    onSelectAgent: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onSelectThinkingEffort: (String) -> Unit,
    onNewChat: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onPickAttachment: () -> Unit,
    onRemoveAttachment: (Int) -> Unit,
    onSendMessage: (String) -> Unit,
    onDecidePendingAction: (actionId: String, approve: Boolean) -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    var composerText by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showAgentSheet by remember { mutableStateOf(false) }
    var showModelSheet by remember { mutableStateOf(false) }
    var showThinkingSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val activeAgent = state.activeAgent
    val availableModels = state.effectiveModelOptions
    val activeModelName = availableModels.firstOrNull { it.id == state.selectedModelId }
        ?.let { it.displayName.ifBlank { it.modelId } }
        ?: activeAgent?.defaultModelName?.takeIf { it.isNotBlank() }
        ?: (if (isEn) "Default Model" else "默认模型")

    LaunchedEffect(initialPrompt) {
        val prompt = initialPrompt?.trim().orEmpty()
        if (prompt.isNotEmpty()) {
            composerText = prompt
            onConsumeInitialPrompt()
        }
    }

    LaunchedEffect(state.messages.size, state.sending) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size)
        }
    }

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = state.agents.size > 1) { showAgentSheet = true }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = sp.primaryColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = activeAgent?.name ?: (if (isEn) "AI Assistant" else "AI 全局助手"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.agents.size > 1) {
                                Icon(
                                    imageVector = Icons.Outlined.ExpandMore,
                                    contentDescription = null,
                                    tint = sp.onSurfaceVariantColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back)
                        }
                    },
                    actions = {
                        IconButton(onClick = { showHistorySheet = true }) {
                            Icon(Icons.Outlined.History, contentDescription = if (isEn) "History" else "会话历史")
                        }
                        IconButton(onClick = onNewChat) {
                            Icon(Icons.Outlined.Add, contentDescription = if (isEn) "New Chat" else "新对话")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = sp.surfaceColor,
                        titleContentColor = sp.onSurfaceColor
                    )
                )

                // Model & Thinking effort quick controls strip
                Surface(color = sp.surfaceColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val canSwitchModel = (activeAgent?.allowUserModelSwitch != false) && availableModels.isNotEmpty()
                        ControlPill(
                            icon = Icons.Outlined.Memory,
                            label = activeModelName,
                            enabled = canSwitchModel,
                            onClick = { if (canSwitchModel) showModelSheet = true }
                        )
                        val canSwitchThinking = activeAgent?.allowUserThinkingSwitch != false
                        ControlPill(
                            icon = Icons.Outlined.Psychology,
                            label = thinkingEffortLabel(state.selectedThinkingEffort, isEn),
                            enabled = canSwitchThinking,
                            onClick = { if (canSwitchThinking) showThinkingSheet = true }
                        )
                    }
                }
                HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
            }
        },
        bottomBar = {
            Surface(
                color = sp.surfaceColor,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.draftAttachments.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.draftAttachments.forEachIndexed { index, att ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = sp.selectedColor.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.25f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AttachFile,
                                            contentDescription = null,
                                            tint = sp.primaryColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = att.fileName.orEmpty().ifBlank { "file" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 120.dp)
                                        )
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = null,
                                            tint = sp.onSurfaceVariantColor,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { onRemoveAttachment(index) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = onPickAttachment,
                            enabled = !state.sending && state.draftAttachments.size < 5
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AttachFile,
                                contentDescription = if (isEn) "Attach file or image" else "添加图片或文档附件",
                                tint = sp.primaryColor
                            )
                        }
                        OutlinedTextField(
                            value = composerText,
                            onValueChange = { composerText = it },
                            maxLines = 4,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            placeholder = {
                                Text(
                                    text = if (isEn) "Ask anything about policies, data, or apps..." else "问制度、查数据、办业务，支持附带图片或文档...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                        val canSend = !state.sending && (composerText.isNotBlank() || state.draftAttachments.isNotEmpty())
                        Surface(
                            onClick = {
                                if (canSend) {
                                    val msg = composerText
                                    composerText = ""
                                    onSendMessage(msg)
                                }
                            },
                            enabled = canSend,
                            shape = CircleShape,
                            color = if (canSend) sp.primaryColor else sp.surfaceContainerColor,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (state.sending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = sp.primaryColor
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Send,
                                        contentDescription = if (isEn) "Send" else "发送",
                                        tint = if (canSend) Color.White else sp.onSurfaceVariantColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (state.loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            }
            state.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    SimplePointErrorBanner(message = err)
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.messages.isEmpty()) {
                    item {
                        AiWelcomeEmptyCard(
                            agentName = activeAgent?.name ?: (if (isEn) "Enterprise AI Copilot" else "企业全局 AI 助手"),
                            agentSummary = activeAgent?.summaryText,
                            isEn = isEn,
                            onTapPrompt = { prompt ->
                                onSendMessage(prompt)
                            }
                        )
                    }
                } else {
                    items(state.messages, key = { it.id }) { msg ->
                        AiMessageBubble(
                            message = msg,
                            agentName = activeAgent?.name ?: "AI",
                            decidingActionId = state.decidingActionId,
                            isEn = isEn,
                            onDecideAction = onDecidePendingAction,
                            onOpenRoute = onOpenRoute
                        )
                    }
                }

                if (state.sending) {
                    item(key = "ai-thinking-indicator") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = sp.primaryColor)
                            Text(
                                text = if (isEn) "Thinking & invoking enterprise tools..." else "正在思考并检索企业知识与工具...",
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
            }
        }
    }

    // Conversation History Bottom Sheet
    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            containerColor = sp.surfaceColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEn) "Conversations" else "历史会话",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor
                    )
                    TextButton(onClick = {
                        showHistorySheet = false
                        onNewChat()
                    }) {
                        Text(if (isEn) "+ New Chat" else "+ 新建对话")
                    }
                }
                if (state.conversations.isEmpty()) {
                    Text(
                        text = if (isEn) "No conversation history yet" else "暂无历史会话",
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    state.conversations.take(20).forEach { conv ->
                        val active = conv.id == state.activeConversationId
                        Surface(
                            onClick = {
                                showHistorySheet = false
                                onOpenConversation(conv.id)
                            },
                            shape = sp.cardShape,
                            color = if (active) sp.selectedColor.copy(alpha = 0.55f) else sp.surfaceContainerColor,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = conv.title.ifBlank { if (isEn) "Untitled" else "未命名会话" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${conv.agentName.ifBlank { conv.agentCode }} · ${conv.messageCount} 条消息",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                                IconButton(onClick = { onDeleteConversation(conv.id) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        tint = sp.onSurfaceVariantColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Agent Picker Sheet
    if (showAgentSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAgentSheet = false },
            containerColor = sp.surfaceColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isEn) "Switch AI Agent" else "切换智能体",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                state.agents.forEach { agent ->
                    val selected = agent.code == state.activeAgentCode
                    Surface(
                        onClick = {
                            showAgentSheet = false
                            onSelectAgent(agent.code)
                        },
                        shape = sp.cardShape,
                        color = if (selected) sp.selectedColor.copy(alpha = 0.55f) else sp.surfaceContainerColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.SmartToy, contentDescription = null, tint = sp.primaryColor)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(agent.name, style = MaterialTheme.typography.titleSmall, color = sp.onSurfaceColor)
                                agent.summaryText?.takeIf { it.isNotBlank() }?.let { desc ->
                                    Text(desc, style = MaterialTheme.typography.labelSmall, color = sp.onSurfaceVariantColor, maxLines = 2)
                                }
                            }
                            if (selected) {
                                Icon(Icons.Outlined.Check, contentDescription = null, tint = sp.primaryColor)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Model Picker Sheet
    if (showModelSheet) {
        ModalBottomSheet(
            onDismissRequest = { showModelSheet = false },
            containerColor = sp.surfaceColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isEn) "Select Model" else "选择对话模型",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                availableModels.forEach { m ->
                    val selected = m.id == state.selectedModelId
                    Surface(
                        onClick = {
                            showModelSheet = false
                            onSelectModel(m.id)
                        },
                        shape = sp.cardShape,
                        color = if (selected) sp.selectedColor.copy(alpha = 0.55f) else sp.surfaceContainerColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.displayName.ifBlank { m.modelId }, style = MaterialTheme.typography.titleSmall, color = sp.onSurfaceColor)
                                val sub = listOfNotNull(m.modelId.takeIf { it.isNotBlank() }, m.scopeType.takeIf { it.isNotBlank() }).joinToString(" · ")
                                if (sub.isNotBlank()) {
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = sp.onSurfaceVariantColor)
                                }
                            }
                            if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = sp.primaryColor)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Thinking Effort Picker Sheet
    if (showThinkingSheet) {
        val efforts = listOf("NONE", "LOW", "MEDIUM", "HIGH")
        ModalBottomSheet(
            onDismissRequest = { showThinkingSheet = false },
            containerColor = sp.surfaceColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isEn) "Thinking Effort" else "切换思考强度",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                efforts.forEach { eff ->
                    val selected = state.selectedThinkingEffort.equals(eff, ignoreCase = true)
                    Surface(
                        onClick = {
                            showThinkingSheet = false
                            onSelectThinkingEffort(eff)
                        },
                        shape = sp.cardShape,
                        color = if (selected) sp.selectedColor.copy(alpha = 0.55f) else sp.surfaceContainerColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(thinkingEffortLabel(eff, isEn), style = MaterialTheme.typography.bodyMedium, color = sp.onSurfaceColor)
                            if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = sp.primaryColor)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ControlPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = sp.surfaceContainerColor,
        border = BorderStroke(1.dp, sp.outlineVariantColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = sp.onSurfaceColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (enabled) {
                Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = sp.onSurfaceVariantColor, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiWelcomeEmptyCard(
    agentName: String,
    agentSummary: String?,
    isEn: Boolean,
    onTapPrompt: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val starterPrompts = if (isEn) {
        listOf(
            "Search the latest expense & travel policy",
            "List business apps I can access",
            "Summarize my pending approvals and announcements"
        )
    } else {
        listOf(
            "帮我检索公司最新的差旅与费用报销制度",
            "列出我当前有权访问的业务应用与表单",
            "汇总近期重要通知公告与待办事项"
        )
    }
    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(sp.primaryColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = sp.primaryColor)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(agentName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = sp.onSurfaceColor)
                    Text(
                        text = agentSummary?.takeIf { it.isNotBlank() }
                            ?: if (isEn) "Enterprise Copilot connected to policies, apps, and DNA data" else "已接入企业制度、业务应用与 DNA 数据分析能力",
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                starterPrompts.forEach { prompt ->
                    Surface(
                        onClick = { onTapPrompt(prompt) },
                        shape = RoundedCornerShape(14.dp),
                        color = sp.selectedColor.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelMedium,
                            color = sp.onSurfaceColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiMessageBubble(
    message: AiConversationMessageItem,
    agentName: String,
    decidingActionId: String?,
    isEn: Boolean,
    onDecideAction: (String, Boolean) -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val context = LocalContext.current
    val isUser = message.role.equals("USER", ignoreCase = true)

    val contentText = message.content.orEmpty()
    if (isUser) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (message.attachments.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    message.attachments.forEach { att ->
                        SimplePointStatusBadge(label = "📎 ${att.fileName}", tone = SemanticStatusTone.INFO)
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                color = sp.primaryColor,
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Text(
                    text = contentText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
        return
    }

    var reasoningExpanded by remember(message.id) { mutableStateOf(false) }

    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(16.dp))
                    Text(agentName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = sp.onSurfaceColor)
                    message.thinkingEffort?.takeIf { it.isNotBlank() && !it.equals("NONE", ignoreCase = true) }?.let { eff ->
                        SimplePointStatusBadge(label = eff.uppercase(), tone = SemanticStatusTone.INFO)
                    }
                }
                if (contentText.isNotBlank()) {
                    IconButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("AI Reply", contentText))
                            Toast.makeText(context, if (isEn) "Copied" else "已复制回复", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = sp.onSurfaceVariantColor, modifier = Modifier.size(15.dp))
                    }
                }
            }

            // Collapsible Reasoning Block
            message.reasoningContent?.takeIf { it.isNotBlank() }?.let { reasoning ->
                Surface(
                    onClick = { reasoningExpanded = !reasoningExpanded },
                    shape = RoundedCornerShape(10.dp),
                    color = sp.surfaceContainerColor,
                    border = BorderStroke(1.dp, sp.outlineVariantColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.Psychology, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(15.dp))
                                Text(
                                    text = if (isEn) "Thinking Process" else "思考过程",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = sp.onSurfaceVariantColor
                                )
                            }
                            Icon(
                                imageVector = if (reasoningExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                tint = sp.onSurfaceVariantColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (reasoningExpanded) {
                            Text(
                                text = reasoning,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
            }

            // Tool Execution Traces
            if (message.toolTraces.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    message.toolTraces.forEach { trace ->
                        val tone = when (trace.status.uppercase()) {
                            "SUCCESS", "SUCCEEDED" -> SemanticStatusTone.SUCCESS
                            "FAILED", "ERROR", "DENIED" -> SemanticStatusTone.DANGER
                            else -> SemanticStatusTone.WARNING
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = sp.surfaceContainerColor,
                            border = BorderStroke(1.dp, sp.outlineVariantColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Outlined.Build, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(12.dp))
                                Text(
                                    text = trace.toolName.ifBlank { trace.toolCode },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceColor
                                )
                                SimplePointStatusBadge(label = trace.status, tone = tone)
                            }
                        }
                    }
                }
            }

            // Main Markdown Reply
            if (contentText.isNotBlank()) {
                SimpleMarkdownText(
                    markdown = contentText,
                    onLinkClick = onOpenRoute
                )
            }

            // HITL Pending Tool Action Confirmation Card
            message.pendingAction?.let { pending ->
                AiPendingActionCard(
                    action = pending,
                    busy = decidingActionId == pending.id,
                    isEn = isEn,
                    onApprove = { onDecideAction(pending.id, true) },
                    onReject = { onDecideAction(pending.id, false) }
                )
            }

            // Citations
            if (message.citations.isNotEmpty()) {
                HorizontalDivider(color = sp.outlineVariantColor.copy(alpha = 0.5f))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    message.citations.forEach { cit ->
                        Surface(
                            onClick = { cit.linkUrl?.takeIf { it.isNotBlank() }?.let(onOpenRoute) },
                            enabled = !cit.linkUrl.isNullOrBlank(),
                            shape = RoundedCornerShape(10.dp),
                            color = sp.selectedColor.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.Link, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(13.dp))
                                Text(
                                    text = cit.title.ifBlank { cit.sourceType },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiPendingActionCard(
    action: AiPendingToolActionItem,
    busy: Boolean,
    isEn: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val isPending = action.status.equals("PENDING", ignoreCase = true)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = sp.surfaceContainerColor,
        border = BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SimplePointStatusBadge(
                    label = if (isPending) {
                        if (isEn) "Confirmation Required" else "待确认执行"
                    } else {
                        action.status
                    },
                    tone = if (isPending) SemanticStatusTone.WARNING else SemanticStatusTone.SUCCESS
                )
                Text(
                    text = action.toolName.ifBlank { action.toolCode },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
            }
            if (action.argumentsJson.isNotBlank()) {
                Text(
                    text = action.argumentsJson,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = sp.onSurfaceVariantColor,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isPending) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onApprove,
                        enabled = !busy,
                        shape = sp.buttonShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isEn) "Approve & Run" else "确认执行")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !busy,
                        shape = sp.buttonShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isEn) "Reject" else "取消拒绝")
                    }
                }
            }
        }
    }
}

private fun thinkingEffortLabel(raw: String, isEn: Boolean): String = when (raw.uppercase()) {
    "NONE" -> if (isEn) "Thinking: Off" else "思考: 关闭"
    "LOW" -> if (isEn) "Thinking: Low" else "思考: 低"
    "HIGH" -> if (isEn) "Thinking: High" else "思考: 高"
    else -> if (isEn) "Thinking: Medium" else "思考: 中"
}
