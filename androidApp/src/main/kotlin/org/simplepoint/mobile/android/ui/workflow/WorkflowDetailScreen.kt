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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointSectionHeader
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.design.SimplePointDesignSystem
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.workflow.WorkflowAuditEvent
import org.simplepoint.mobile.feature.workflow.WorkflowDetailState
import org.simplepoint.mobile.feature.workflow.WorkflowFormVariable
import org.simplepoint.mobile.feature.workflow.WorkflowNodeExecution
import org.simplepoint.mobile.feature.workflow.WorkflowRuntimePermissions
import org.simplepoint.mobile.form.ApplicationFormRuntimeView
import org.simplepoint.mobile.form.FormAttachmentItem

private enum class PendingWorkflowDialogAction {
    APPROVE,
    REJECT,
    WITHDRAW,
    CANCEL
}

private enum class WorkflowDetailSectionTab {
    FORM,
    DIAGRAM,
    ACTIONS
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkflowDetailScreen(
    detail: WorkflowDetailState,
    permissions: WorkflowRuntimePermissions,
    onBack: () -> Unit,
    onClaim: (String) -> Unit,
    onApprove: (taskId: String, comment: String?, variables: Map<String, JsonElement>) -> Unit,
    onReject: (taskId: String, reason: String) -> Unit,
    onWithdraw: (instanceId: String, reason: String) -> Unit,
    onCancelInstance: (instanceId: String, reason: String) -> Unit = { _, _ -> },
    onOpenResubmit: (instanceId: String) -> Unit = {},
    onSelectNode: (nodeId: String, activeOnly: Boolean, page: Int) -> Unit = { _, _, _ -> },
    onNavigateLinkedInstance: (instanceId: String) -> Unit = {},
    onNavigateBackLinkedInstance: () -> Unit = {},
    onDownloadAttachment: ((FormAttachmentItem) -> Unit)? = null,
    onOpenReferenceDrillThrough: ((ApplicationFormRuntimeView, String, String) -> Unit)? = null,
    onOpenColleagueByName: ((String) -> Unit)? = null
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en")
    var pendingDialog by remember { mutableStateOf<PendingWorkflowDialogAction?>(null) }
    var dialogText by remember { mutableStateOf("") }
    var activeSection by remember(detail.activeInstanceId, detail.task?.id) {
        mutableStateOf(WorkflowDetailSectionTab.FORM)
    }
    var userPinnedSection by remember(detail.activeInstanceId, detail.task?.id) {
        mutableStateOf(false)
    }

    val task = detail.task
    val matter = detail.progress?.matter
    val detailBusinessForm = detail.businessForm
    val detailRuntimeForm = detail.runtimeForm
    val hasBusinessForm = detailBusinessForm != null &&
        (detailBusinessForm.fields.isNotEmpty() || detailBusinessForm.details.isNotEmpty())
    val hasRuntimeVars = detailRuntimeForm != null &&
        (detailRuntimeForm.values.isNotEmpty() || detailRuntimeForm.formContract?.variables?.isNotEmpty() == true)
    val hasAnyForm = hasBusinessForm || hasRuntimeVars

    // Mirror PC Web progressSelection: default to Business Form when present, otherwise Diagram
    LaunchedEffect(detail.loading, hasAnyForm, detail.activeInstanceId) {
        if (!detail.loading && !userPinnedSection) {
            activeSection = if (hasAnyForm) WorkflowDetailSectionTab.FORM else WorkflowDetailSectionTab.DIAGRAM
        }
    }

    val editableTaskVars = remember(detail.runtimeForm, hasBusinessForm) {
        if (hasBusinessForm) emptyList()
        else detail.runtimeForm?.formContract?.variables
            .orEmpty()
            .filter { v ->
                val sc = v.scope.uppercase()
                (sc == "TASK" || sc == "BOTH") &&
                    detail.runtimeForm?.protectedVariables?.contains(v.name) != true
            }
    }
    val taskVarDrafts = remember(detail.task?.id, detail.runtimeForm) {
        mutableStateMapOf<String, String>().apply {
            editableTaskVars.forEach { v ->
                val raw = detail.runtimeForm?.values?.get(v.name) ?: v.defaultValue
                put(v.name, jsonElementToEditableString(raw))
            }
        }
    }

    val canClaim = task != null && task.claimable && permissions.canClaim
    val canApproveOrReject = task != null && task.actionable && permissions.canComplete
    val canWithdraw = detail.activeInstanceId != null && (matter?.canWithdraw == true || detail.instance?.canWithdraw == true)
    val canCancel = detail.activeInstanceId != null &&
        (matter?.canCancel == true || detail.instance?.canCancel == true) &&
        permissions.canCancelInstances
    val canResubmit = detail.activeInstanceId != null &&
        (matter?.canResubmit == true || detail.instance?.canResubmit == true) &&
        permissions.canStartInstances

    val prevInstanceId = matter?.previousInstanceId?.takeIf { it.isNotBlank() }
        ?: detail.instance?.previousInstanceId?.takeIf { it.isNotBlank() }
    val nextInstanceId = matter?.nextInstanceId?.takeIf { it.isNotBlank() }
        ?: detail.instance?.nextInstanceId?.takeIf { it.isNotBlank() }
    val hasChainBack = detail.instanceChainStack.isNotEmpty()

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = tr.workflowDetailTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (hasChainBack) {
                                Text(
                                    text = if (isEn) "Linked Matter (Tap back for previous)" else "关联流转事项 · 返回上一事项",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.primaryColor,
                                    maxLines = 1
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (hasChainBack) onNavigateBackLinkedInstance() else onBack()
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = sp.surfaceColor,
                        titleContentColor = sp.onSurfaceColor
                    )
                )
                HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
            }
        },
        bottomBar = {
            if (canClaim || canApproveOrReject || canWithdraw || canCancel || canResubmit) {
                Surface(
                    color = sp.surfaceColor,
                    shadowElevation = 4.dp
                ) {
                    Column {
                        HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (canClaim) {
                                val claimableTask = task!!
                                Button(
                                    onClick = { onClaim(claimableTask.id) },
                                    enabled = !detail.actionInFlight,
                                    shape = sp.buttonShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(tr.workflowClaimButton)
                                }
                            }
                            if (canApproveOrReject) {
                                OutlinedButton(
                                    onClick = {
                                        dialogText = ""
                                        pendingDialog = PendingWorkflowDialogAction.REJECT
                                    },
                                    enabled = !detail.actionInFlight,
                                    shape = sp.buttonShape,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = Color(sp.colors.error)
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(tr.workflowRejectButton)
                                }
                                Button(
                                    onClick = {
                                        dialogText = ""
                                        pendingDialog = PendingWorkflowDialogAction.APPROVE
                                    },
                                    enabled = !detail.actionInFlight,
                                    shape = sp.buttonShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(tr.workflowApproveButton)
                                }
                            }
                            if (canWithdraw && !canApproveOrReject) {
                                OutlinedButton(
                                    onClick = {
                                        dialogText = ""
                                        pendingDialog = PendingWorkflowDialogAction.WITHDRAW
                                    },
                                    enabled = !detail.actionInFlight,
                                    shape = sp.buttonShape,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = Color(sp.colors.error)
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(tr.workflowWithdrawButton)
                                }
                            }
                            if (canCancel && !canApproveOrReject) {
                                OutlinedButton(
                                    onClick = {
                                        dialogText = ""
                                        pendingDialog = PendingWorkflowDialogAction.CANCEL
                                    },
                                    enabled = !detail.actionInFlight,
                                    shape = sp.buttonShape,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = Color(sp.colors.error)
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isEn) "Terminate" else "终止流程")
                                }
                            }
                            if (canResubmit && !canApproveOrReject) {
                                Button(
                                    onClick = {
                                        detail.activeInstanceId?.let(onOpenResubmit)
                                    },
                                    enabled = !detail.actionInFlight,
                                    shape = sp.buttonShape,
                                    modifier = Modifier.weight(1.2f)
                                ) {
                                    Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isEn) "Resubmit" else "修改重提")
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (detail.loading || detail.actionInFlight) {
                item(key = "wf-loading") {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
                }
            }
            detail.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                item(key = "wf-error") { SimplePointErrorBanner(message = err) }
            }

            // 1. Rich Summary Header Card (matching PC ProgressDrawer header)
            item(key = "wf-summary") {
                SimplePointCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = detail.displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = sp.onSurfaceColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val status = matter?.status
                            ?: detail.instance?.status
                            ?: task?.instanceStatus
                            ?: if (task?.actionable == true) "PENDING" else "COMPLETED"
                        SimplePointStatusBadge(
                            label = tr.workflowStatusLabel(status),
                            tone = SimplePointDesignSystem.statusTone(status)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val defName = matter?.definitionName ?: task?.definitionName ?: detail.instance?.definitionName
                    val defVer = matter?.definitionVersion ?: detail.instance?.definitionVersion
                    val processDisplay = when {
                        defName.isNullOrBlank() -> tr.emptyDash
                        defVer != null && defVer > 0 -> "$defName (v$defVer)"
                        else -> defName
                    }
                    MetaRow(tr.workflowProcessName, processDisplay)
                    val starterName = matter?.starterName?.takeIf { it.isNotBlank() }
                        ?: task?.starterName?.takeIf { it.isNotBlank() }
                        ?: detail.instance?.starterName?.takeIf { it.isNotBlank() }
                    MetaRow(
                        label = tr.workflowStarter,
                        value = starterName ?: tr.emptyDash,
                        onValueClick = if (starterName != null && onOpenColleagueByName != null) {
                            { onOpenColleagueByName(starterName) }
                        } else null
                    )
                    task?.name?.takeIf { it.isNotBlank() }?.let { nodeName ->
                        MetaRow(if (isEn) "Current Node" else "审批环节", nodeName)
                    }
                    task?.outcome?.takeIf { it.isNotBlank() }?.let { outcome ->
                        MetaRow(if (isEn) "My Decision" else "处理结果", tr.workflowStatusLabel(outcome))
                    }
                    val businessKey = matter?.businessKey ?: task?.businessKey ?: detail.instance?.businessKey
                    if (!businessKey.isNullOrBlank() && !businessKey.startsWith("app-form:")) {
                        MetaRow(tr.workflowBusinessKey, businessKey)
                    }
                    MetaRow(
                        tr.workflowStartedAt,
                        TemporalFormatter.formatInstant(
                            matter?.startedAt ?: detail.instance?.startedAt ?: task?.createdAt
                        ).ifBlank { tr.emptyDash }
                    )
                    val endedAt = matter?.endedAt ?: detail.instance?.endedAt
                    if (!endedAt.isNullOrBlank()) {
                        MetaRow(
                            if (isEn) "Ended At" else "结束时间",
                            TemporalFormatter.formatInstant(endedAt).ifBlank { tr.emptyDash }
                        )
                    }

                    // Resubmission chain navigation buttons (matching PC previousInstanceId / nextInstanceId)
                    if (prevInstanceId != null || nextInstanceId != null) {
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (prevInstanceId != null) {
                                AssistChip(
                                    onClick = { onNavigateLinkedInstance(prevInstanceId) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(if (isEn) "Previous Matter" else "查看原事项") }
                                )
                            }
                            if (nextInstanceId != null) {
                                AssistChip(
                                    onClick = { onNavigateLinkedInstance(nextInstanceId) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(if (isEn) "Resubmitted Matter" else "查看重提事项") }
                                )
                            }
                        }
                    }
                }
            }

            // 2. 3-Segment PC-Parity Switcher: 业务表单 | 流程图与节点 | 操作记录
            item(key = "wf-detail-tabs") {
                WorkflowDetailSectionBar(
                    active = activeSection,
                    formCountLabel = if (hasBusinessForm) {
                        detail.businessForm?.fields?.size?.takeIf { it > 0 }?.toString()
                    } else null,
                    nodeCountLabel = detail.parsedDiagram?.nodes?.size?.takeIf { it > 0 }?.toString(),
                    auditCountLabel = detail.auditEvents.size.takeIf { it > 0 }?.toString(),
                    onSelect = { next ->
                        userPinnedSection = true
                        activeSection = next
                    }
                )
            }

            // 3. Selected Tab Content
            when (activeSection) {
                WorkflowDetailSectionTab.FORM -> {
                    val businessForm = detail.businessForm
                    val runtimeForm = detail.runtimeForm
                    if (businessForm != null && (businessForm.fields.isNotEmpty() || businessForm.details.isNotEmpty())) {
                        item(key = "wf-form-header") {
                            SimplePointSectionHeader(
                                title = businessForm.formName.takeIf { it.isNotBlank() } ?: tr.workflowFormSummaryTitle
                            )
                        }
                        if (businessForm.fields.isNotEmpty()) {
                            item(key = "wf-form-fields") {
                                SimplePointCard {
                                    businessForm.fields.forEachIndexed { idx, row ->
                                        val canDrill = row.drillThroughRelationId != null &&
                                            row.drillThroughTargetId != null &&
                                            detail.businessFormDescriptor != null &&
                                            onOpenReferenceDrillThrough != null
                                        if (row.isAttachment && row.attachments.isNotEmpty()) {
                                            AttachmentMetaRow(
                                                label = row.label,
                                                attachments = row.attachments,
                                                onDownload = onDownloadAttachment
                                            )
                                        } else {
                                            MetaRow(
                                                label = if (row.isLive) "${row.label} (实时)" else row.label,
                                                value = row.value.ifBlank { tr.emptyDash },
                                                isLink = canDrill,
                                                onValueClick = if (canDrill) {
                                                    {
                                                        onOpenReferenceDrillThrough?.invoke(
                                                            detail.businessFormDescriptor!!,
                                                            row.drillThroughRelationId!!,
                                                            row.drillThroughTargetId!!
                                                        )
                                                    }
                                                } else null
                                            )
                                        }
                                        if (idx < businessForm.fields.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                color = sp.outlineVariantColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        businessForm.details.forEach { section ->
                            item(key = "wf-detail-${section.detailId}") {
                                SimplePointCard {
                                    Text(
                                        text = "${section.label} (${section.rows.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    if (section.rows.isEmpty()) {
                                        Text(
                                            text = if (isEn) "No detail rows" else "暂无明细行",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = sp.onSurfaceVariantColor
                                        )
                                    } else {
                                        section.rows.forEachIndexed { rowIdx, cols ->
                                            if (rowIdx > 0) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(vertical = 8.dp),
                                                    color = sp.outlineVariantColor
                                                )
                                            }
                                            Text(
                                                text = "#${rowIdx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = sp.primaryColor,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            cols.forEach { (colLabel, colValue) ->
                                                MetaRow(label = colLabel, value = colValue.ifBlank { tr.emptyDash })
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (runtimeForm != null && (runtimeForm.values.isNotEmpty() || runtimeForm.formContract?.variables?.isNotEmpty() == true)) {
                        item(key = "wf-runtime-form-header") {
                            SimplePointSectionHeader(title = tr.workflowFormSummaryTitle)
                        }
                        item(key = "wf-runtime-form-card") {
                            val labelByName = runtimeForm.formContract?.variables
                                .orEmpty()
                                .associate { it.name to (it.label?.takeIf { l -> l.isNotBlank() } ?: it.name) }
                            val orderedKeys = buildList {
                                runtimeForm.formContract?.variables.orEmpty().forEach { add(it.name) }
                                runtimeForm.values.keys.forEach { if (it !in this) add(it) }
                            }
                            SimplePointCard {
                                orderedKeys.forEachIndexed { idx, key ->
                                    val isProtected = runtimeForm.protectedVariables.contains(key)
                                    val element = runtimeForm.values[key]
                                    val valueText = when {
                                        isProtected -> tr.workflowProtectedFieldValue
                                        element == null || element is JsonNull -> tr.emptyDash
                                        element is JsonPrimitive -> {
                                            when (element.booleanOrNull) {
                                                true -> if (isEn) "Yes" else "是"
                                                false -> if (isEn) "No" else "否"
                                                null -> element.contentOrNull?.takeIf { it.isNotBlank() } ?: tr.emptyDash
                                            }
                                        }
                                        else -> element.toString()
                                    }
                                    MetaRow(label = labelByName[key] ?: key, value = valueText)
                                    if (idx < orderedKeys.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            color = sp.outlineVariantColor
                                        )
                                    }
                                }
                            }
                        }
                    } else if (!detail.loading) {
                        item(key = "wf-form-empty") {
                            SimplePointCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = sp.onSurfaceVariantColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isEn) {
                                            "No business form snapshot is attached to this workflow instance. Switch to Diagram or History to inspect approval details."
                                        } else {
                                            "该流程事项暂无业务表单数据，可切换至“流程图”或“操作记录”查看审批进度。"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                        }
                    }
                }

                WorkflowDetailSectionTab.DIAGRAM -> {
                    item(key = "wf-diagram-header") {
                        SimplePointSectionHeader(
                            title = if (isEn) "Process Status Diagram" else "流程状态图"
                        )
                    }
                    if (detail.progress?.diagram?.historyTruncated == true) {
                        item(key = "wf-diagram-truncated") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = sp.cardShape,
                                color = Color(0xFFFFF7E6),
                                border = BorderStroke(1.dp, Color(0xFFFFD591))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = Color(0xFFD46B08),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isEn) {
                                            "Execution history is large; the diagram shows recent nodes. Tap any node to query complete records."
                                        } else {
                                            "该流程历史执行记录较多，点击节点可分页查看完整审批与处理记录。"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF874D00)
                                    )
                                }
                            }
                        }
                    }

                    val parsed = detail.parsedDiagram
                    if (parsed != null && parsed.nodes.isNotEmpty()) {
                        item(key = "wf-bpmn-canvas") {
                            BpmnDiagramCanvas(
                                diagram = parsed,
                                selectedNodeId = detail.selectedNodeId,
                                onSelectNode = { nodeId ->
                                    val isNodeActive = detail.progress?.diagram?.activeActivityIds?.contains(nodeId) == true
                                    onSelectNode(nodeId, isNodeActive, 0)
                                }
                            )
                        }
                    } else if (!detail.loading) {
                        item(key = "wf-diagram-empty") {
                            SimplePointCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.AccountTree,
                                        contentDescription = null,
                                        tint = sp.onSurfaceVariantColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isEn) "Diagram is not available for this instance." else "当前事项暂无可视化流程图数据",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                        }
                    }

                    // Selected Node Approval Execution History (PC ProgressDrawer node inspector)
                    val selectedNodeId = detail.selectedNodeId
                    if (!selectedNodeId.isNullOrBlank()) {
                        val selectedNodeLabel = parsed?.nodes?.firstOrNull { it.id == selectedNodeId }?.name
                            ?.takeIf { it.isNotBlank() } ?: selectedNodeId
                        item(key = "wf-node-history-header") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SimplePointSectionHeader(
                                    title = if (isEn) "Node Details: $selectedNodeLabel" else "节点审批信息 · $selectedNodeLabel"
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = detail.nodeHistoryActiveOnly,
                                        onClick = { onSelectNode(selectedNodeId, true, 0) },
                                        label = {
                                            Text(
                                                text = if (isEn) "Current Active" else "当前审批",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    )
                                    FilterChip(
                                        selected = !detail.nodeHistoryActiveOnly,
                                        onClick = { onSelectNode(selectedNodeId, false, 0) },
                                        label = {
                                            Text(
                                                text = if (isEn) "All Executions" else "全部执行记录",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    )
                                    Spacer(Modifier.weight(1f))
                                    if (detail.nodeHistoryTotal > 0) {
                                        Text(
                                            text = if (isEn) "${detail.nodeHistoryTotal} rows" else "共 ${detail.nodeHistoryTotal} 条",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor
                                        )
                                    }
                                }
                            }
                        }

                        if (detail.nodeHistoryLoading) {
                            item(key = "wf-node-loading") {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
                            }
                        } else if (detail.nodeHistory.isEmpty()) {
                            item(key = "wf-node-empty") {
                                SimplePointCard {
                                    Text(
                                        text = if (detail.nodeHistoryActiveOnly) {
                                            if (isEn) "No active approval on this node. Switch to All Executions to view past runs."
                                            else "该节点当前无进行中的审批任务，可切换至“全部执行记录”查看历史记录。"
                                        } else {
                                            if (isEn) "This node has not been executed yet."
                                            else "该节点尚未到达或暂无执行记录。"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                        } else {
                            items(detail.nodeHistory, key = { "node-exec-${it.id}" }) { exec ->
                                NodeExecutionCard(
                                    exec = exec,
                                    isEn = isEn,
                                    onOpenColleagueByName = onOpenColleagueByName
                                )
                            }
                            if (detail.nodeHistoryTotal > 20L) {
                                item(key = "wf-node-pagination") {
                                    val totalPages = ((detail.nodeHistoryTotal + 19L) / 20L).toInt().coerceAtLeast(1)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                onSelectNode(
                                                    selectedNodeId,
                                                    detail.nodeHistoryActiveOnly,
                                                    (detail.nodeHistoryPage - 1).coerceAtLeast(0)
                                                )
                                            },
                                            enabled = detail.nodeHistoryPage > 0,
                                            shape = sp.buttonShape
                                        ) {
                                            Text(if (isEn) "Prev" else "上一页")
                                        }
                                        Text(
                                            text = "${detail.nodeHistoryPage + 1} / $totalPages",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = sp.onSurfaceVariantColor
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                onSelectNode(
                                                    selectedNodeId,
                                                    detail.nodeHistoryActiveOnly,
                                                    detail.nodeHistoryPage + 1
                                                )
                                            },
                                            enabled = (detail.nodeHistoryPage + 1) < totalPages,
                                            shape = sp.buttonShape
                                        ) {
                                            Text(if (isEn) "Next" else "下一页")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                WorkflowDetailSectionTab.ACTIONS -> {
                    item(key = "wf-audit-header") {
                        SimplePointSectionHeader(title = tr.workflowAuditTrailTitle)
                    }
                    if (!detail.recordedFromStart) {
                        item(key = "wf-audit-partial") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = sp.cardShape,
                                color = sp.surfaceContainerColor,
                                border = BorderStroke(1.dp, sp.outlineVariantColor)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.History,
                                        contentDescription = null,
                                        tint = sp.onSurfaceVariantColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isEn) {
                                            "Platform audit logging started mid-process; earlier engine milestones can be viewed in the Diagram tab."
                                        } else {
                                            "部分早期节点记录可通过“流程图”页签查看。"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                        }
                    }
                    if (detail.auditEvents.isEmpty() && !detail.loading) {
                        item(key = "wf-audit-empty") {
                            SimplePointCard {
                                Text(
                                    text = tr.workflowAuditEmpty,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceVariantColor
                                )
                            }
                        }
                    } else {
                        items(detail.auditEvents, key = { "audit-${it.id}" }) { event: WorkflowAuditEvent ->
                            SimplePointCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = event.activityName?.takeIf { it.isNotBlank() }
                                            ?: tr.workflowStatusLabel(event.actionType),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SimplePointStatusBadge(
                                        label = tr.workflowStatusLabel(event.actionType),
                                        tone = SimplePointDesignSystem.statusTone(event.actionType)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                val actorName = event.actorName?.takeIf { it.isNotBlank() }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = tr.workflowActorPrefix,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                    Text(
                                        text = actorName ?: tr.workflowSystemActor,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (actorName != null && onOpenColleagueByName != null) FontWeight.Medium else FontWeight.Normal,
                                        color = if (actorName != null && onOpenColleagueByName != null) sp.primaryColor else sp.onSurfaceVariantColor,
                                        modifier = if (actorName != null && onOpenColleagueByName != null) {
                                            Modifier.clickable { onOpenColleagueByName(actorName) }
                                        } else Modifier
                                    )
                                    Text(
                                        text = " · ${TemporalFormatter.formatInstant(event.occurredAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                                event.comment?.takeIf { it.isNotBlank() }?.let { commentText ->
                                    Spacer(Modifier.height(6.dp))
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp),
                                        color = sp.surfaceContainerColor
                                    ) {
                                        Text(
                                            text = commentText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = sp.onSurfaceColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                                val eventActivityId = event.activityId?.takeIf { it.isNotBlank() }
                                if (eventActivityId != null) {
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                userPinnedSection = true
                                                activeSection = WorkflowDetailSectionTab.DIAGRAM
                                                onSelectNode(eventActivityId, false, 0)
                                            }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = if (isEn) "Inspect node on diagram" else "在流程图中定位该节点",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = sp.primaryColor
                                        )
                                        Icon(
                                            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = sp.primaryColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "wf-bottom-pad") { Spacer(Modifier.height(12.dp)) }
        }
    }

    // Approval / Reject / Withdraw / Cancel Confirmation Dialog
    val activeDialog = pendingDialog
    if (activeDialog != null) {
        val requiresReason = activeDialog != PendingWorkflowDialogAction.APPROVE
        val title = when (activeDialog) {
            PendingWorkflowDialogAction.APPROVE -> tr.workflowApproveDialogTitle
            PendingWorkflowDialogAction.REJECT -> tr.workflowRejectDialogTitle
            PendingWorkflowDialogAction.WITHDRAW -> tr.workflowWithdrawDialogTitle
            PendingWorkflowDialogAction.CANCEL -> if (isEn) "Terminate Workflow" else "终止流程"
        }
        val missingRequiredTaskVar = activeDialog == PendingWorkflowDialogAction.APPROVE &&
            editableTaskVars.any { it.required && taskVarDrafts[it.name].orEmpty().isBlank() }

        AlertDialog(
            onDismissRequest = { pendingDialog = null },
            shape = sp.modalShape,
            title = { Text(title) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeDialog == PendingWorkflowDialogAction.APPROVE && editableTaskVars.isNotEmpty()) {
                        Text(
                            text = if (isEn) "Task Form Variables" else "审批环节表单项",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = sp.onSurfaceColor
                        )
                        editableTaskVars.forEach { variable ->
                            WorkflowVariableInputField(
                                variable = variable,
                                value = taskVarDrafts[variable.name].orEmpty(),
                                onValueChange = { taskVarDrafts[variable.name] = it }
                            )
                        }
                        HorizontalDivider(color = sp.outlineVariantColor)
                    }
                    Text(
                        text = if (requiresReason) tr.workflowReasonRequiredHint else tr.workflowCommentOptionalHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor
                    )
                    val quickPhrases = when (activeDialog) {
                        PendingWorkflowDialogAction.APPROVE -> listOf(
                            tr.workflowQuickApprove1,
                            tr.workflowQuickApprove2,
                            tr.workflowQuickApprove3
                        )
                        PendingWorkflowDialogAction.REJECT -> listOf(
                            tr.workflowQuickReject1,
                            tr.workflowQuickReject2,
                            tr.workflowQuickReject3
                        )
                        else -> emptyList()
                    }
                    if (quickPhrases.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickPhrases.forEach { phrase ->
                                AssistChip(
                                    onClick = { dialogText = phrase },
                                    label = { Text(phrase, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = dialogText,
                        onValueChange = { dialogText = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        shape = sp.inputShape,
                        placeholder = { Text(if (requiresReason) tr.workflowReasonPlaceholder else tr.workflowApprovePlaceholder) }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (activeDialog) {
                            PendingWorkflowDialogAction.APPROVE -> {
                                val vars = buildWorkflowVariablesPayload(editableTaskVars, taskVarDrafts)
                                task?.let { onApprove(it.id, dialogText.takeIf { s -> s.isNotBlank() }, vars) }
                            }
                            PendingWorkflowDialogAction.REJECT -> {
                                task?.let { onReject(it.id, dialogText.trim()) }
                            }
                            PendingWorkflowDialogAction.WITHDRAW -> {
                                detail.activeInstanceId?.let { onWithdraw(it, dialogText.trim()) }
                            }
                            PendingWorkflowDialogAction.CANCEL -> {
                                detail.activeInstanceId?.let { onCancelInstance(it, dialogText.trim()) }
                            }
                        }
                        pendingDialog = null
                    },
                    enabled = (!requiresReason || dialogText.isNotBlank()) && !missingRequiredTaskVar,
                    shape = sp.buttonShape
                ) {
                    Text(tr.confirmSubmit)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDialog = null }) { Text(tr.cancel) }
            }
        )
    }
}

@Composable
private fun WorkflowDetailSectionBar(
    active: WorkflowDetailSectionTab,
    formCountLabel: String?,
    nodeCountLabel: String?,
    auditCountLabel: String?,
    onSelect: (WorkflowDetailSectionTab) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en")
    val tabs = listOf(
        Triple(
            WorkflowDetailSectionTab.FORM,
            if (isEn) "Form" else "业务表单",
            formCountLabel
        ),
        Triple(
            WorkflowDetailSectionTab.DIAGRAM,
            if (isEn) "Diagram" else "流程图",
            nodeCountLabel
        ),
        Triple(
            WorkflowDetailSectionTab.ACTIONS,
            if (isEn) "History" else "操作记录",
            auditCountLabel
        )
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = sp.surfaceContainerColor,
        border = BorderStroke(0.5.dp, sp.outlineVariantColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            tabs.forEach { (tab, label, count) ->
                val selected = active == tab
                val itemShape = RoundedCornerShape(8.dp)
                val fullLabel = if (count != null) "$label ($count)" else label
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(itemShape)
                        .clickable { onSelect(tab) },
                    shape = itemShape,
                    color = if (selected) sp.surfaceColor else Color.Transparent,
                    border = if (selected) BorderStroke(0.5.dp, sp.outlineVariantColor) else null
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = fullLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) sp.primaryColor else sp.onSurfaceVariantColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NodeExecutionCard(
    exec: WorkflowNodeExecution,
    isEn: Boolean,
    onOpenColleagueByName: ((String) -> Unit)?
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val assignee = exec.assigneeName?.takeIf { it.isNotBlank() }
    val actor = exec.actorName?.takeIf { it.isNotBlank() }
    val candUsers = exec.candidateUsers.mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } }
    val candRoles = exec.candidateRoles.mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } }
    val isPendingUnclaimed = !exec.assigned &&
        exec.status.uppercase() in setOf("ACTIVE", "RUNNING", "PENDING")

    SimplePointCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = exec.activityName?.takeIf { it.isNotBlank() }
                    ?: exec.activityId
                    ?: tr.workflowStatusLabel(exec.status),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val outcome = exec.outcome?.takeIf { it.isNotBlank() }
            if (outcome != null && !outcome.equals(exec.status, ignoreCase = true)) {
                SimplePointStatusBadge(
                    label = tr.workflowStatusLabel(outcome),
                    tone = SimplePointDesignSystem.statusTone(outcome)
                )
            }
            SimplePointStatusBadge(
                label = if (isPendingUnclaimed) (if (isEn) "Unclaimed" else "待认领") else tr.workflowStatusLabel(exec.status),
                tone = if (isPendingUnclaimed) SemanticStatusTone.WARNING else SimplePointDesignSystem.statusTone(exec.status)
            )
        }
        Spacer(Modifier.height(8.dp))
        if (assignee != null) {
            MetaRow(
                label = if (isEn) "Assignee" else "办理人",
                value = assignee,
                onValueClick = onOpenColleagueByName?.let { cb -> { cb(assignee) } }
            )
        } else if (isPendingUnclaimed) {
            MetaRow(
                label = if (isEn) "Assignee" else "办理人",
                value = if (isEn) "Unclaimed (Waiting for claim)" else "待认领"
            )
        }
        if (actor != null && actor != assignee) {
            MetaRow(
                label = if (isEn) "Handled By" else "实际操作人",
                value = actor,
                onValueClick = onOpenColleagueByName?.let { cb -> { cb(actor) } }
            )
        }
        if (candUsers.isNotEmpty()) {
            MetaRow(
                label = if (isEn) "Candidate Users" else "候选办理人",
                value = candUsers.joinToString("、")
            )
        }
        if (candRoles.isNotEmpty()) {
            MetaRow(
                label = if (isEn) "Candidate Roles" else "候选角色",
                value = candRoles.joinToString("、")
            )
        }
        exec.startedAt?.takeIf { it.isNotBlank() }?.let { ts ->
            MetaRow(
                label = if (isEn) "Arrived" else "到达时间",
                value = TemporalFormatter.formatInstant(ts).ifBlank { tr.emptyDash }
            )
        }
        exec.endedAt?.takeIf { it.isNotBlank() }?.let { ts ->
            MetaRow(
                label = if (isEn) "Handled" else "处理时间",
                value = TemporalFormatter.formatInstant(ts).ifBlank { tr.emptyDash }
            )
        }
        exec.comment?.takeIf { it.isNotBlank() }?.let { commentText ->
            Spacer(Modifier.height(6.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = sp.surfaceContainerColor
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(
                        text = if (isEn) "Comment" else "审批意见",
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = commentText,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceColor
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttachmentMetaRow(
    label: String,
    attachments: List<FormAttachmentItem>,
    onDownload: ((FormAttachmentItem) -> Unit)?
) {
    val sp = LocalSimplePointTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = sp.onSurfaceVariantColor
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            attachments.forEach { att ->
                Surface(
                    onClick = { onDownload?.invoke(att) },
                    enabled = onDownload != null,
                    shape = RoundedCornerShape(8.dp),
                    color = sp.surfaceContainerColor,
                    border = BorderStroke(0.8.dp, sp.outlineVariantColor)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = null,
                            tint = sp.primaryColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = att.name.ifBlank { att.id },
                            style = MaterialTheme.typography.labelSmall,
                            color = sp.onSurfaceColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (onDownload != null) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                tint = sp.primaryColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WorkflowVariableInputField(
    variable: WorkflowFormVariable,
    value: String,
    onValueChange: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val labelText = (variable.label?.takeIf { it.isNotBlank() } ?: variable.name) +
        if (variable.required) " *" else ""
    when (variable.type.uppercase()) {
        "BOOLEAN" -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceColor
                )
                Switch(
                    checked = value.equals("true", ignoreCase = true),
                    onCheckedChange = { onValueChange(if (it) "true" else "false") }
                )
            }
        }
        "NUMBER", "INTEGER", "DECIMAL" -> {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(labelText) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (variable.type.equals("INTEGER", true)) KeyboardType.Number else KeyboardType.Decimal
                ),
                shape = sp.inputShape,
                modifier = Modifier.fillMaxWidth()
            )
        }
        "TEXTAREA" -> {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(labelText) },
                minLines = 3,
                shape = sp.inputShape,
                modifier = Modifier.fillMaxWidth()
            )
        }
        else -> {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(labelText) },
                singleLine = true,
                shape = sp.inputShape,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

internal fun jsonElementToEditableString(element: JsonElement?): String = when (element) {
    null, is JsonNull -> ""
    is JsonPrimitive -> element.contentOrNull.orEmpty()
    else -> element.toString()
}

internal fun buildWorkflowVariablesPayload(
    variables: List<WorkflowFormVariable>,
    drafts: Map<String, String>
): Map<String, JsonElement> {
    if (variables.isEmpty()) return emptyMap()
    val out = linkedMapOf<String, JsonElement>()
    for (v in variables) {
        val raw = drafts[v.name]?.trim().orEmpty()
        if (raw.isEmpty()) {
            if (v.type.equals("BOOLEAN", ignoreCase = true)) {
                out[v.name] = JsonPrimitive(false)
            }
            continue
        }
        out[v.name] = when (v.type.uppercase()) {
            "BOOLEAN" -> JsonPrimitive(raw.equals("true", ignoreCase = true))
            "INTEGER" -> raw.toLongOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(raw)
            "NUMBER", "DECIMAL" -> raw.toDoubleOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(raw)
            else -> JsonPrimitive(raw)
        }
    }
    return out
}

@Composable
private fun MetaRow(
    label: String,
    value: String,
    isLink: Boolean = false,
    onValueClick: (() -> Unit)? = null
) {
    val sp = LocalSimplePointTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = sp.onSurfaceVariantColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(min = 72.dp, max = 122.dp)
        )
        Spacer(Modifier.width(12.dp))
        if (onValueClick != null) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onValueClick),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isLink) Icons.AutoMirrored.Outlined.OpenInNew else Icons.Outlined.PersonOutline,
                    contentDescription = null,
                    tint = sp.primaryColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.primaryColor,
                    textAlign = TextAlign.End
                )
            }
        } else {
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = sp.onSurfaceColor,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
