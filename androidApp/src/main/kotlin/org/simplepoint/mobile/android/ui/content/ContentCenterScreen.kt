package org.simplepoint.mobile.android.ui.content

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointEmptyState
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.android.ui.common.SimpleMarkdownText
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.content.ContentAttachmentItem
import org.simplepoint.mobile.feature.content.ContentKind
import org.simplepoint.mobile.feature.content.ContentUiState
import org.simplepoint.mobile.feature.content.UnifiedContentItem

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContentCenterScreen(
    state: ContentUiState,
    hasAiAccess: Boolean,
    onBack: () -> Unit,
    onSelectKind: (ContentKind) -> Unit,
    onSearch: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenDetail: (ContentKind, String) -> Unit,
    onCloseDetail: () -> Unit,
    onAcknowledge: (ContentKind, String, String?) -> Unit,
    onToggleNewsLike: (String) -> Unit,
    onPostNewsComment: (String, String) -> Unit,
    onDownloadAttachment: (ContentAttachmentItem) -> Unit,
    onAskAiAboutItem: (UnifiedContentItem) -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val selected = state.selectedItem
    if (selected != null) {
        ContentDetailScreen(
            item = selected,
            comments = state.selectedComments,
            loading = state.detailLoading,
            actionBusy = state.actionBusy,
            feedbackMessage = state.feedbackMessage,
            errorMessage = state.errorMessage,
            hasAiAccess = hasAiAccess,
            onBack = onCloseDetail,
            onAcknowledge = { remark -> onAcknowledge(selected.kind, selected.id, remark) },
            onToggleLike = { onToggleNewsLike(selected.id) },
            onPostComment = { body -> onPostNewsComment(selected.id, body) },
            onDownloadAttachment = onDownloadAttachment,
            onAskAi = { onAskAiAboutItem(selected) },
            onOpenRoute = onOpenRoute
        )
        return
    }

    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    var searchText by remember(state.activeKind) { mutableStateOf(state.searchQuery) }
    val items = state.itemsFor(state.activeKind)
    val hasMore = state.hasMoreFor(state.activeKind)

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = if (isEn) "Enterprise Content" else "企业内容中心",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back)
                        }
                    },
                    actions = {
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Outlined.Refresh, contentDescription = tr.refresh)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = sp.surfaceColor,
                        titleContentColor = sp.onSurfaceColor
                    )
                )
                HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Kind tabs + search bar
            Surface(color = sp.surfaceColor) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ContentKind.entries.forEach { kind ->
                            val selectedTab = state.activeKind == kind
                            val label = contentKindLabel(kind, isEn)
                            FilterChip(
                                selected = selectedTab,
                                onClick = {
                                    searchText = ""
                                    onSelectKind(kind)
                                },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = searchText,
                        onValueChange = {
                            searchText = it
                            onSearch(it)
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        placeholder = {
                            Text(if (isEn) "Search title..." else "按标题检索内容...")
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (searchText.isNotEmpty()) {
                                IconButton(onClick = {
                                    searchText = ""
                                    onSearch("")
                                }) {
                                    Icon(Icons.Outlined.Close, contentDescription = tr.clearSearch, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    )
                }
            }
            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)

            if (state.loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            }

            PullToRefreshBox(
                isRefreshing = state.loading,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    state.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                        item { SimplePointErrorBanner(message = err) }
                    }

                    if (!state.loading && items.isEmpty()) {
                        item {
                            SimplePointEmptyState(
                                title = if (isEn) "No items available" else "暂无相关内容",
                                subtitle = contentKindLabel(state.activeKind, isEn),
                                icon = contentKindIcon(state.activeKind)
                            )
                        }
                    } else {
                        items(items, key = { "${it.kind.name}-${it.id}" }) { item ->
                            ContentSummaryCard(
                                item = item,
                                isEn = isEn,
                                onClick = { onOpenDetail(item.kind, item.id) }
                            )
                        }
                        if (hasMore) {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (state.loadingMore) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                    } else {
                                        TextButton(onClick = onLoadMore) {
                                            Text(if (isEn) "Load More" else "加载更多")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContentSummaryCard(
    item: UnifiedContentItem,
    isEn: Boolean,
    onClick: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    SimplePointCard(onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (item.pinnedOrHeadline) {
                    SimplePointStatusBadge(
                        label = if (item.kind == ContentKind.NEWS) {
                            if (isEn) "Top" else "头条"
                        } else {
                            if (isEn) "Pinned" else "置顶"
                        },
                        tone = SemanticStatusTone.PRIMARY
                    )
                }
                if (item.priority.equals("URGENT", ignoreCase = true)) {
                    SimplePointStatusBadge(
                        label = if (isEn) "Urgent" else "紧急",
                        tone = SemanticStatusTone.DANGER
                    )
                }
                item.versionLabel?.takeIf { it.isNotBlank() }?.let { ver ->
                    SimplePointStatusBadge(label = ver, tone = SemanticStatusTone.INFO)
                }
                if (item.requireAck) {
                    SimplePointStatusBadge(
                        label = if (item.acknowledged) {
                            if (isEn) "Acked" else "已签收"
                        } else {
                            if (isEn) "Ack Required" else "待签收"
                        },
                        tone = if (item.acknowledged) SemanticStatusTone.SUCCESS else SemanticStatusTone.WARNING
                    )
                }
                Spacer(Modifier.weight(1f))
                item.publishTime?.takeIf { it.isNotBlank() }?.let { ts ->
                    Text(
                        text = TemporalFormatter.formatInstant(ts),
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            item.summary?.takeIf { it.isNotBlank() }?.let { summary ->
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val meta = listOfNotNull(
                    item.code.takeIf { it.isNotBlank() },
                    item.departmentName?.takeIf { it.isNotBlank() },
                    item.publisherName?.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                Text(
                    text = meta.ifBlank { item.categoryOrChannel },
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (item.kind == ContentKind.NEWS) {
                        Text(
                            text = "♥ ${item.likeCount} · 💬 ${item.commentCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = sp.onSurfaceVariantColor
                        )
                    } else if (item.viewCount > 0L) {
                        Text(
                            text = if (isEn) "${item.viewCount} views" else "${item.viewCount} 阅读",
                            style = MaterialTheme.typography.labelSmall,
                            color = sp.onSurfaceVariantColor
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ContentDetailScreen(
    item: UnifiedContentItem,
    comments: List<org.simplepoint.mobile.feature.content.ContentNewsCommentItem>,
    loading: Boolean,
    actionBusy: Boolean,
    feedbackMessage: String?,
    errorMessage: String?,
    hasAiAccess: Boolean,
    onBack: () -> Unit,
    onAcknowledge: (String?) -> Unit,
    onToggleLike: () -> Unit,
    onPostComment: (String) -> Unit,
    onDownloadAttachment: (ContentAttachmentItem) -> Unit,
    onAskAi: () -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    var ackRemark by remember(item.id) { mutableStateOf("") }
    var commentDraft by remember(item.id) { mutableStateOf("") }

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = contentKindLabel(item.kind, isEn),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back)
                        }
                    },
                    actions = {
                        if (hasAiAccess) {
                            IconButton(onClick = onAskAi) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = if (isEn) "Ask AI" else "向 AI 提问",
                                    tint = sp.primaryColor
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = sp.surfaceColor,
                        titleContentColor = sp.onSurfaceColor
                    )
                )
                HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (loading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor) }
            }
            errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                item { SimplePointErrorBanner(message = err) }
            }
            feedbackMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = sp.cardShape,
                        color = sp.selectedColor.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = sp.onSurfaceColor,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Header & metadata card
            item {
                SimplePointCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (item.code.isNotBlank()) {
                                SimplePointStatusBadge(label = item.code, tone = SemanticStatusTone.DEFAULT)
                            }
                            item.versionLabel?.takeIf { it.isNotBlank() }?.let {
                                SimplePointStatusBadge(label = it, tone = SemanticStatusTone.INFO)
                            }
                            if (item.priority.equals("URGENT", ignoreCase = true)) {
                                SimplePointStatusBadge(label = if (isEn) "Urgent" else "紧急", tone = SemanticStatusTone.DANGER)
                            }
                            if (item.requireAck) {
                                SimplePointStatusBadge(
                                    label = if (item.acknowledged) {
                                        if (isEn) "Acknowledged" else "已签收"
                                    } else {
                                        if (isEn) "Ack Required" else "必读待签收"
                                    },
                                    tone = if (item.acknowledged) SemanticStatusTone.SUCCESS else SemanticStatusTone.WARNING
                                )
                            }
                        }
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = sp.onSurfaceColor
                        )
                        val metaLine = listOfNotNull(
                            item.departmentName?.takeIf { it.isNotBlank() },
                            item.publisherName?.takeIf { it.isNotBlank() },
                            item.publishTime?.takeIf { it.isNotBlank() }?.let { TemporalFormatter.formatInstant(it) },
                            item.effectiveDate?.takeIf { it.isNotBlank() }?.let {
                                (if (isEn) "Effective: " else "生效日期: ") + it
                            }
                        ).joinToString(" · ")
                        if (metaLine.isNotBlank()) {
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelMedium,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                        if (item.ackProgressLabel.isNotBlank()) {
                            Text(
                                text = (if (isEn) "Ack progress: " else "签收进度：") + item.ackProgressLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.primaryColor
                            )
                        }
                    }
                }
            }

            // Markdown Body
            item {
                SimplePointCard {
                    val bodyMd = item.contentMarkdown.ifBlank { item.summary.orEmpty() }
                    if (bodyMd.isBlank()) {
                        Text(
                            text = if (isEn) "No content body." else "暂无正文内容。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = sp.onSurfaceVariantColor
                        )
                    } else {
                        SimpleMarkdownText(
                            markdown = bodyMd,
                            onLinkClick = onOpenRoute
                        )
                    }
                }
            }

            // Attachments
            if (item.attachments.isNotEmpty()) {
                item {
                    SimplePointCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isEn) "Attachments (${item.attachments.size})" else "相关附件 (${item.attachments.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceColor
                            )
                            item.attachments.forEachIndexed { idx, att ->
                                if (idx > 0) HorizontalDivider(color = sp.outlineVariantColor.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onDownloadAttachment(att) }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AttachFile,
                                        contentDescription = null,
                                        tint = sp.primaryColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = att.fileName.ifBlank { att.objectId.orEmpty() },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = sp.onSurfaceColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        att.sizeBytes?.takeIf { it > 0L }?.let { bytes ->
                                            Text(
                                                text = formatByteSize(bytes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = sp.onSurfaceVariantColor
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (isEn) "Open" else "查看",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = sp.primaryColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Mandatory Read-Ack section for Announcements & Policies
            if (item.requireAck && item.kind != ContentKind.NEWS) {
                item {
                    SimplePointCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.acknowledged) Icons.Outlined.CheckCircle else Icons.Outlined.TaskAlt,
                                    contentDescription = null,
                                    tint = if (item.acknowledged) sp.primaryColor else sp.onSurfaceColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (item.acknowledged) {
                                        if (isEn) "You have acknowledged this document" else "您已完成阅读签收"
                                    } else {
                                        if (isEn) "Mandatory Read Acknowledgement" else "必读内容签收确认"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = sp.onSurfaceColor
                                )
                            }
                            if (item.acknowledged) {
                                item.acknowledgedAt?.takeIf { it.isNotBlank() }?.let { ts ->
                                    Text(
                                        text = (if (isEn) "Acknowledged at: " else "签收时间：") + TemporalFormatter.formatInstant(ts),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            } else {
                                OutlinedTextField(
                                    value = ackRemark,
                                    onValueChange = { ackRemark = it },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    placeholder = { Text(if (isEn) "Optional acknowledgement note..." else "可选：填写签收备注（如：已阅并知悉）") }
                                )
                                Button(
                                    onClick = { onAcknowledge(ackRemark.trim().ifBlank { null }) },
                                    enabled = !actionBusy,
                                    shape = sp.buttonShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (actionBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text(if (isEn) "Confirm Acknowledgement" else "确认已阅并签收")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // News Like & Comments
            if (item.kind == ContentKind.NEWS) {
                item {
                    SimplePointCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isEn) "Engagement" else "互动与评论 (${comments.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = sp.onSurfaceColor
                                )
                                OutlinedButton(
                                    onClick = onToggleLike,
                                    enabled = !actionBusy,
                                    shape = sp.buttonShape
                                ) {
                                    Icon(
                                        imageVector = if (item.currentUserLiked) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = null,
                                        tint = if (item.currentUserLiked) sp.primaryColor else sp.onSurfaceVariantColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.size(6.dp))
                                    Text("${item.likeCount}")
                                }
                            }

                            if (item.allowComments) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = commentDraft,
                                        onValueChange = { commentDraft = it },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        placeholder = { Text(if (isEn) "Write a comment..." else "发表评论...") }
                                    )
                                    IconButton(
                                        onClick = {
                                            val text = commentDraft.trim()
                                            if (text.isNotEmpty()) {
                                                commentDraft = ""
                                                onPostComment(text)
                                            }
                                        },
                                        enabled = !actionBusy && commentDraft.isNotBlank()
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, tint = sp.primaryColor)
                                    }
                                }
                            }

                            comments.forEachIndexed { idx, c ->
                                if (idx > 0) HorizontalDivider(color = sp.outlineVariantColor.copy(alpha = 0.5f))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = c.userName.ifBlank { if (isEn) "Member" else "成员" },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = sp.onSurfaceColor
                                        )
                                        c.createdAt?.takeIf { it.isNotBlank() }?.let { ts ->
                                            Text(
                                                text = TemporalFormatter.formatInstant(ts),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = sp.onSurfaceVariantColor
                                            )
                                        }
                                    }
                                    Text(
                                        text = c.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
        }
    }
}

internal fun contentKindLabel(kind: ContentKind, isEn: Boolean): String = when (kind) {
    ContentKind.ANNOUNCEMENT -> if (isEn) "Announcements" else "通知公告"
    ContentKind.POLICY -> if (isEn) "Policies" else "规章制度"
    ContentKind.NEWS -> if (isEn) "News" else "新闻动态"
}

private fun contentKindIcon(kind: ContentKind) = when (kind) {
    ContentKind.ANNOUNCEMENT -> Icons.Outlined.Campaign
    ContentKind.POLICY -> Icons.AutoMirrored.Outlined.MenuBook
    ContentKind.NEWS -> Icons.Outlined.Newspaper
}

private fun formatByteSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "${(bytes * 10L / (1024L * 1024L)) / 10.0} MB"
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}
