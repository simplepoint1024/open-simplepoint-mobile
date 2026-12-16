package org.simplepoint.mobile.android.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.qr.MobileQrRouter
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.personal.NotificationInboxItem
import org.simplepoint.mobile.feature.personal.PersonalMessageView

/** Sealed target rendered inside the shared Notification / Business Message Detail Bottom Sheet. */
sealed interface NotificationDetailTarget {
    data class System(val item: NotificationInboxItem) : NotificationDetailTarget
    data class BusinessMessage(val message: PersonalMessageView) : NotificationDetailTarget
}

fun localizedNotificationCategoryLabel(category: String?, locale: String): String {
    val isEn = locale.startsWith("en", ignoreCase = true)
    val isJa = locale.startsWith("ja", ignoreCase = true)
    return when (category?.trim()?.uppercase()) {
        "ANNOUNCEMENT" -> if (isEn) "Announcement" else if (isJa) "お知らせ" else "公告通知"
        "MAINTENANCE" -> if (isEn) "Maintenance" else if (isJa) "メンテナンス" else "维护通知"
        "SECURITY" -> if (isEn) "Security" else if (isJa) "セキュリティ" else "安全提醒"
        "SYSTEM", null, "" -> if (isEn) "System" else if (isJa) "システム" else "系统通知"
        else -> category.trim()
    }
}

fun localizedMessageSourceLabel(source: String?, locale: String): String {
    val isEn = locale.startsWith("en", ignoreCase = true)
    val isJa = locale.startsWith("ja", ignoreCase = true)
    return when (source?.trim()?.uppercase()) {
        "WORKFLOW" -> if (isEn) "Workflow" else if (isJa) "ワークフロー" else "工作流"
        "PERSONAL_ITEMS" -> if (isEn) "My Matters" else if (isJa) "マイ案件" else "我的事项"
        "MANUAL" -> if (isEn) "Manual" else if (isJa) "手動作成" else "手工创建"
        "ATTENDANCE" -> if (isEn) "Attendance" else if (isJa) "勤怠" else "考勤提醒"
        "APP_FORM", "FORM" -> if (isEn) "Business Form" else if (isJa) "業務フォーム" else "业务表单"
        null, "" -> if (isEn) "Business Message" else if (isJa) "業務メッセージ" else "业务消息"
        else -> source.trim()
    }
}

fun localizedNotificationPriorityLabel(priority: String?, locale: String): String {
    val isEn = locale.startsWith("en", ignoreCase = true)
    val isJa = locale.startsWith("ja", ignoreCase = true)
    return when (priority?.trim()?.uppercase()) {
        "URGENT", "3" -> if (isEn) "Urgent" else if (isJa) "緊急" else "紧急"
        "HIGH", "2" -> if (isEn) "High" else if (isJa) "高" else "重要"
        "LOW", "0" -> if (isEn) "Low" else if (isJa) "低" else "一般"
        else -> if (isEn) "Normal" else if (isJa) "通常" else "普通"
    }
}

fun notificationPriorityTone(priority: String?): SemanticStatusTone = when (priority?.trim()?.uppercase()) {
    "URGENT", "3" -> SemanticStatusTone.DANGER
    "HIGH", "2" -> SemanticStatusTone.WARNING
    "LOW", "0" -> SemanticStatusTone.DEFAULT
    else -> SemanticStatusTone.INFO
}

fun notificationCategoryTone(category: String?): SemanticStatusTone = when (category?.trim()?.uppercase()) {
    "SECURITY" -> SemanticStatusTone.DANGER
    "MAINTENANCE" -> SemanticStatusTone.WARNING
    "ANNOUNCEMENT" -> SemanticStatusTone.PRIMARY
    else -> SemanticStatusTone.INFO
}

/**
 * Shared full-detail ModalBottomSheet for both System Notifications and Tenant Business/Workflow
 * Messages. Always opens on card tap, renders untruncated selectable body text, exposes read /
 * unread / archive / delete actions, and safely navigates validated internal routes or HTTPS links.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NotificationDetailBottomSheet(
    target: NotificationDetailTarget,
    actionBusy: Boolean = false,
    isNetworkOnline: Boolean = true,
    onDismiss: () -> Unit,
    onMarkSystemRead: (String) -> Unit = {},
    onPersonalMessageAction: (PersonalMessageView, String) -> Unit = { _, _ -> },
    onDeletePersonalMessage: (PersonalMessageView) -> Unit = {},
    onOpenNotificationLink: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    val isJa = tr.locale.startsWith("ja", ignoreCase = true)

    val title: String
    val body: String
    val categoryLabel: String
    val categoryTone: SemanticStatusTone
    val priorityLabel: String
    val priorityTone: SemanticStatusTone
    val isUnread: Boolean
    val isArchived: Boolean
    val timestampLabel: String
    val readAtLabel: String
    val expireAtLabel: String
    val rawLink: String?

    when (target) {
        is NotificationDetailTarget.System -> {
            val item = target.item
            title = item.title
            body = item.content?.trim().orEmpty()
            categoryLabel = localizedNotificationCategoryLabel(item.category, tr.locale)
            categoryTone = notificationCategoryTone(item.category)
            priorityLabel = localizedNotificationPriorityLabel(item.priority, tr.locale)
            priorityTone = notificationPriorityTone(item.priority)
            isUnread = !item.read
            isArchived = false
            timestampLabel = TemporalFormatter.formatInstant(item.publishAt)
            readAtLabel = TemporalFormatter.formatInstant(item.readAt)
            expireAtLabel = TemporalFormatter.formatInstant(item.expireAt)
            rawLink = item.linkUrl?.trim()?.takeIf { it.isNotEmpty() }
        }
        is NotificationDetailTarget.BusinessMessage -> {
            val msg = target.message
            title = msg.title
            body = msg.content?.trim().orEmpty()
            categoryLabel = localizedMessageSourceLabel(msg.source, tr.locale)
            categoryTone = SemanticStatusTone.PRIMARY
            priorityLabel = localizedNotificationPriorityLabel(msg.priority.toString(), tr.locale)
            priorityTone = notificationPriorityTone(msg.priority.toString())
            isUnread = msg.isUnread
            isArchived = msg.archived
            timestampLabel = TemporalFormatter.formatInstant(msg.createdAt)
            readAtLabel = TemporalFormatter.formatInstant(msg.readAt)
            expireAtLabel = ""
            rawLink = msg.linkPath?.trim()?.takeIf { it.isNotEmpty() }
        }
    }

    val validLink = rawLink?.takeIf { MobileQrRouter.parseNotificationLink(it) != null }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sp.surfaceColor,
        shape = sp.modalShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = when (target) {
                    is NotificationDetailTarget.System ->
                        if (isEn) "Notification Details" else if (isJa) "通知詳細" else "通知详情"
                    is NotificationDetailTarget.BusinessMessage ->
                        if (isEn) "Message Details" else if (isJa) "メッセージ詳細" else "消息详情"
                },
                style = MaterialTheme.typography.labelMedium,
                color = sp.onSurfaceVariantColor
            )

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SimplePointStatusBadge(label = categoryLabel, tone = categoryTone)
                SimplePointStatusBadge(label = priorityLabel, tone = priorityTone)
                SimplePointStatusBadge(
                    label = if (isUnread) {
                        tr.unreadBadge
                    } else {
                        if (isEn) "Read" else if (isJa) "既読" else "已读"
                    },
                    tone = if (isUnread) SemanticStatusTone.PRIMARY else SemanticStatusTone.DEFAULT
                )
                if (isArchived) {
                    SimplePointStatusBadge(
                        label = if (isEn) "Archived" else if (isJa) "アーカイブ済" else "已归档",
                        tone = SemanticStatusTone.DEFAULT
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (timestampLabel.isNotBlank()) {
                    Text(
                        text = (if (isEn) "Published: " else if (isJa) "送信日時：" else "发送时间：") + timestampLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
                if (readAtLabel.isNotBlank()) {
                    Text(
                        text = (if (isEn) "Read at: " else if (isJa) "既読日時：" else "阅读时间：") + readAtLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
                if (expireAtLabel.isNotBlank()) {
                    Text(
                        text = (if (isEn) "Valid until: " else if (isJa) "有効期限：" else "有效截止：") + expireAtLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 88.dp, max = 300.dp),
                shape = sp.cardShape,
                color = sp.surfaceContainerColor,
                border = BorderStroke(0.5.dp, sp.outlineVariantColor)
            ) {
                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        Text(
                            text = body.ifBlank {
                                if (isEn) "No additional content." else if (isJa) "詳細内容はありません。" else "暂无补充正文内容。"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (body.isBlank()) sp.onSurfaceVariantColor else sp.onSurfaceColor
                        )
                    }
                }
            }

            if (validLink != null) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenNotificationLink(validLink)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = sp.buttonShape
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isEn) "Open Related Content" else if (isJa) "関連ページを開く" else "去处理 / 查看关联内容"
                    )
                }
            }

            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)

            when (target) {
                is NotificationDetailTarget.System -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isUnread && isNetworkOnline) {
                            OutlinedButton(
                                onClick = {
                                    onMarkSystemRead(target.item.id)
                                    onDismiss()
                                },
                                enabled = !actionBusy,
                                shape = sp.buttonShape
                            ) {
                                Icon(Icons.Outlined.MarkEmailRead, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isEn) "Mark Read" else if (isJa) "既読にする" else "标记已读")
                            }
                        }
                        TextButton(onClick = onDismiss) {
                            Text(if (isEn) "Close" else if (isJa) "閉じる" else "关闭")
                        }
                    }
                }
                is NotificationDetailTarget.BusinessMessage -> {
                    val msg = target.message
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isNetworkOnline) {
                            OutlinedButton(
                                onClick = {
                                    onPersonalMessageAction(msg, if (msg.isUnread) "READ" else "UNREAD")
                                    onDismiss()
                                },
                                enabled = !actionBusy,
                                shape = sp.buttonShape
                            ) {
                                Icon(
                                    imageVector = if (msg.isUnread) Icons.Outlined.MarkEmailRead else Icons.Outlined.MarkEmailUnread,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (msg.isUnread) {
                                        if (isEn) "Mark Read" else if (isJa) "既読" else "标为已读"
                                    } else {
                                        if (isEn) "Mark Unread" else if (isJa) "未読にする" else "标为未读"
                                    }
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    onPersonalMessageAction(msg, if (msg.archived) "UNARCHIVE" else "ARCHIVE")
                                    onDismiss()
                                },
                                enabled = !actionBusy,
                                shape = sp.buttonShape
                            ) {
                                Icon(
                                    imageVector = if (msg.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (msg.archived) {
                                        if (isEn) "Unarchive" else if (isJa) "戻す" else "取消归档"
                                    } else {
                                        if (isEn) "Archive" else if (isJa) "アーカイブ" else "归档"
                                    }
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    onDeletePersonalMessage(msg)
                                    onDismiss()
                                },
                                enabled = !actionBusy,
                                shape = sp.buttonShape
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = Color(sp.colors.error),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(tr.delete, color = Color(sp.colors.error))
                            }
                        }
                        TextButton(onClick = onDismiss) {
                            Text(if (isEn) "Close" else if (isJa) "閉じる" else "关闭")
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
