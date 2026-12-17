package org.simplepoint.mobile.android.ui.apps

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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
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
import org.simplepoint.mobile.feature.app.AppFormRuntimeUiState
import org.simplepoint.mobile.form.ApplicationFormRecordView
import org.simplepoint.mobile.form.FormRecordState
import org.simplepoint.mobile.form.FormWorkflowDefinitionSummary
import org.simplepoint.mobile.form.IdentityDirectoryKind
import org.simplepoint.mobile.form.MobileFormLayoutFlattener

/**
 * Standard published low-code business resource list screen with full PC parity:
 * - Hydrated reference labels, identity names, formatted dates, attachment/location/cascader summaries (zero raw UUIDs/JSON)
 * - Permission-derived record actions (Detail, Edit, Start Approval, Delete with confirmation) using icon + text row appearance
 * - Pagination ("Load More" when `records.size < total`)
 * - Embedded workflow approval submission sheet (`canStartProcess`)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRuntimeListScreen(
    runtimeState: AppFormRuntimeUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSearch: (String) -> Unit,
    onLoadMore: () -> Unit = {},
    onCreateNew: () -> Unit,
    onOpenRecord: (ApplicationFormRecordView, Boolean) -> Unit,
    onDeleteRecord: (ApplicationFormRecordView) -> Unit = {},
    onStartApproval: (ApplicationFormRecordView) -> Unit = {},
    onSelectWorkflowDefinition: (FormWorkflowDefinitionSummary) -> Unit = {},
    onUpdateWorkflowTitle: (String) -> Unit = {},
    onUpdateWorkflowVariable: (String, JsonElement?) -> Unit = { _, _ -> },
    onUpdateWorkflowCcUsers: (List<String>) -> Unit = {},
    onOpenIdentitySearch: (IdentityDirectoryKind, String, String, Boolean, String?, Boolean, String?, Int?, String?, List<Pair<String, String>>) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onCacheIdentityLabels: (IdentityDirectoryKind, Map<String, String>) -> Unit = { _, _ -> },
    onCloseIdentityPicker: () -> Unit = {},
    imageUrlResolver: ((String) -> String?)? = null,
    authHeadersProvider: (suspend () -> Map<String, String>)? = null,
    onSubmitWorkflowApproval: () -> Unit = {},
    onCloseSubmissionSheet: () -> Unit = {},
    onGoToWorkflows: () -> Unit = {},
    onScanSearchCode: (((String) -> Unit) -> Unit)? = null
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val descriptor = runtimeState.descriptor
    var keyword by remember(runtimeState.keyword) { mutableStateOf(runtimeState.keyword) }
    var hasUserTyped by remember { mutableStateOf(false) }
    var pendingDeleteRecord by remember { mutableStateOf<ApplicationFormRecordView?>(null) }

    LaunchedEffect(keyword) {
        if (!hasUserTyped) return@LaunchedEffect
        delay(280L)
        onSearch(keyword.trim())
    }

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = descriptor?.pageName?.ifBlank { descriptor.formName } ?: tr.recordsFallbackTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (runtimeState.total > 0) {
                                Text(
                                    text = String.format(tr.recordsTotalFormat, runtimeState.total),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceVariantColor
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
        },
        floatingActionButton = {
            if (descriptor?.capabilities?.canCreate == true) {
                ExtendedFloatingActionButton(
                    onClick = onCreateNew,
                    containerColor = sp.primaryColor,
                    contentColor = sp.onPrimaryColor,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.navigationBarsPadding(),
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { Text(tr.recordsCreateButton, fontWeight = FontWeight.SemiBold) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Compact Search Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(sp.surfaceColor)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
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
                                    text = tr.recordsSearchPlaceholder,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceVariantColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = keyword,
                                onValueChange = {
                                    hasUserTyped = true
                                    keyword = it
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = sp.onSurfaceColor),
                                cursorBrush = SolidColor(sp.primaryColor),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { onSearch(keyword.trim()) }),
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
                                        hasUserTyped = false
                                        keyword = ""
                                        onSearch("")
                                    }
                            )
                        }
                        if (onScanSearchCode != null) {
                            Icon(
                                imageVector = Icons.Outlined.QrCodeScanner,
                                contentDescription = tr.scanQrAction,
                                tint = sp.primaryColor,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable {
                                        onScanSearchCode { scanned ->
                                            val clean = scanned.trim()
                                            if (clean.isNotEmpty()) {
                                                hasUserTyped = false
                                                keyword = clean
                                                onSearch(clean)
                                            }
                                        }
                                    }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)

            if (runtimeState.loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            }

            val listState = rememberLazyListState()
            LaunchedEffect(descriptor?.pageId, runtimeState.keyword) {
                if (listState.firstVisibleItemIndex > 0) {
                    listState.scrollToItem(0)
                }
            }
            InfiniteScrollEffect(
                listState = listState,
                hasMore = runtimeState.hasMore,
                isLoading = runtimeState.loading || runtimeState.loadingMore,
                hasError = !runtimeState.loadMoreError.isNullOrBlank(),
                prefetchDistance = 4,
                onLoadMore = onLoadMore
            )

            PullToRefreshBox(
                isRefreshing = runtimeState.loading,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                runtimeState.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                    item { SimplePointErrorBanner(message = err) }
                }

                if (runtimeState.records.isEmpty() && !runtimeState.loading) {
                    item {
                        SimplePointEmptyState(
                            title = tr.recordsEmptyTitle,
                            subtitle = if (descriptor?.capabilities?.canCreate == true) {
                                tr.recordsEmptyCreateHint
                            } else {
                                tr.recordsEmptyReadOnlyHint
                            },
                            icon = Icons.Outlined.Description
                        )
                    }
                } else {
                    val doc = descriptor?.document
                    val cardConfig = runtimeState.cardConfig
                    val canEdit = descriptor?.capabilities?.canEdit == true
                    val canDelete = descriptor?.capabilities?.canDelete == true
                    val canStartProcess = descriptor?.capabilities?.canStartProcess == true

                    items(runtimeState.records, key = { it.id }) { record ->
                        val titleField = cardConfig.titleFieldId?.let { doc?.fieldById(it) }
                        val titleText = if (titleField != null) {
                            MobileFormLayoutFlattener.formatRecordFieldDisplay(
                                record = record,
                                field = titleField,
                                locale = tr.locale,
                                document = doc,
                                resolvedReferenceLabels = runtimeState.resolvedReferenceLabels,
                                resolvedIdentityLabels = runtimeState.resolvedIdentityLabels,
                                resolvedLiveValues = runtimeState.resolvedLiveValues
                            )
                        } else {
                            record.id
                        }
                        val isSubmitted = record.state == FormRecordState.SUBMITTED
                        val accentBarColor = if (isSubmitted) {
                            sp.primaryColor
                        } else {
                            Color(sp.colors.tones.getValue(SemanticStatusTone.WARNING).foreground)
                        }
                        val updatedRaw = (record.systemValues["updatedAt"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                            ?: (record.systemValues["createdAt"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                        val timestampText = TemporalFormatter.formatInstant(updatedRaw)
                        val creatorName = record.systemLabels["createdBy"]?.label?.takeIf { it.isNotBlank() }

                        SimplePointCard(onClick = { onOpenRecord(record, true) }) {
                            // Header: Left status stripe + Record Title + State Pill + Arrow
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .height(18.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(accentBarColor)
                                )
                                Text(
                                    text = titleText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = sp.onSurfaceColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                SimplePointStatusBadge(
                                    label = if (isSubmitted) tr.recordStateSubmitted else tr.recordStateDraft,
                                    tone = SimplePointDesignSystem.statusTone(
                                        if (isSubmitted) "PUBLISHED" else "DRAFT"
                                    )
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = sp.onSurfaceVariantColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            // Structured Summary Inset Strip (fully hydrated — zero raw UUIDs or JSON!)
                            if (doc != null && cardConfig.summaryFieldIds.isNotEmpty()) {
                                val summaryPairs = cardConfig.summaryFieldIds.mapNotNull { fid ->
                                    val field = doc.fieldById(fid) ?: return@mapNotNull null
                                    val formatted = MobileFormLayoutFlattener.formatRecordFieldDisplay(
                                        record = record,
                                        field = field,
                                        locale = tr.locale,
                                        document = doc,
                                        resolvedReferenceLabels = runtimeState.resolvedReferenceLabels,
                                        resolvedIdentityLabels = runtimeState.resolvedIdentityLabels,
                                        resolvedLiveValues = runtimeState.resolvedLiveValues
                                    )
                                    field.localizedLabel(tr.locale) to formatted
                                }
                                if (summaryPairs.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(sp.surfaceContainerColor)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        summaryPairs.forEach { (fieldLabel, fieldValue) ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Text(
                                                    text = fieldLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = sp.onSurfaceVariantColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(0.4f)
                                                )
                                                Text(
                                                    text = fieldValue,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = sp.onSurfaceColor,
                                                    textAlign = TextAlign.End,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(0.6f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Footer Metadata (Creator + Timestamp)
                            if (!creatorName.isNullOrBlank() || timestampText.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = creatorName.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (timestampText.isNotBlank()) {
                                        Text(
                                            text = timestampText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            // Permission-Derived Record Actions Row (platform TableActions icon + text style, no boxed chrome)
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RecordInlineAction(
                                    icon = Icons.Outlined.Visibility,
                                    label = tr.recordActionView,
                                    tint = sp.onSurfaceVariantColor,
                                    onClick = { onOpenRecord(record, true) }
                                )
                                if (canEdit) {
                                    Spacer(Modifier.width(14.dp))
                                    RecordInlineAction(
                                        icon = Icons.Outlined.Edit,
                                        label = tr.edit,
                                        tint = sp.primaryColor,
                                        onClick = { onOpenRecord(record, false) }
                                    )
                                }
                                if (canStartProcess && record.state == FormRecordState.DRAFT) {
                                    Spacer(Modifier.width(14.dp))
                                    RecordInlineAction(
                                        icon = Icons.AutoMirrored.Outlined.Send,
                                        label = tr.recordActionStartApproval,
                                        tint = sp.primaryColor,
                                        onClick = { onStartApproval(record) }
                                    )
                                }
                                if (canDelete) {
                                    Spacer(Modifier.width(14.dp))
                                    RecordInlineAction(
                                        icon = Icons.Outlined.DeleteOutline,
                                        label = tr.recordActionDelete,
                                        tint = Color(sp.colors.error),
                                        onClick = { pendingDeleteRecord = record }
                                    )
                                }
                            }
                        }
                    }

                    // Automatic infinite-scroll pagination footer with loading, error retry, and end-of-list summary
                    if (runtimeState.records.isNotEmpty()) {
                        item(key = "load-more-footer") {
                            PaginationListFooter(
                                loadedCount = runtimeState.records.size,
                                totalCount = runtimeState.total,
                                hasMore = runtimeState.hasMore,
                                loadingMore = runtimeState.loadingMore,
                                errorMessage = runtimeState.loadMoreError,
                                onLoadMore = onLoadMore
                            )
                        }
                    }
                }
            }
            }
        }
    }

    // Delete Confirmation Dialog
    pendingDeleteRecord?.let { rec ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRecord = null },
            title = { Text(tr.recordDeleteConfirmTitle, fontWeight = FontWeight.SemiBold) },
            text = { Text(tr.recordDeleteConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteRecord = null
                        onDeleteRecord(rec)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(sp.colors.error)),
                    shape = sp.buttonShape
                ) { Text(tr.delete) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRecord = null }) { Text(tr.cancel) }
            }
        )
    }

    // Workflow Approval Submission Sheet
    runtimeState.submissionSheet?.let { sheet ->
        WorkflowSubmissionBottomSheet(
            sheetState = sheet,
            resolvedIdentityLabels = runtimeState.resolvedIdentityLabels,
            onSelectDefinition = onSelectWorkflowDefinition,
            onUpdateTitle = onUpdateWorkflowTitle,
            onUpdateVariable = onUpdateWorkflowVariable,
            onUpdateCcUsers = onUpdateWorkflowCcUsers,
            onPickCcUsers = {
                onOpenIdentitySearch(
                    IdentityDirectoryKind.USER,
                    "__workflow_cc__",
                    "",
                    true,
                    null,
                    true,
                    null,
                    null,
                    null,
                    emptyList()
                )
            },
            onSubmit = onSubmitWorkflowApproval,
            onGoToWorkflows = onGoToWorkflows,
            onDismiss = onCloseSubmissionSheet
        )
    }

    // CC User Picker Sheet triggered from WorkflowSubmissionBottomSheet
    val ccPicker = runtimeState.identityPicker
    if (ccPicker != null && ccPicker.targetFieldId == "__workflow_cc__") {
        val initialCcIds = runtimeState.submissionSheet?.ccUserIds.orEmpty()
        IdentityPickerBottomSheet(
            pickerState = ccPicker,
            initialSelectedIds = initialCcIds,
            resolvedLabels = runtimeState.resolvedIdentityLabels,
            imageUrlResolver = imageUrlResolver,
            authHeadersProvider = authHeadersProvider,
            onSearch = { kw, parentOrgId, crumb ->
                onOpenIdentitySearch(
                    ccPicker.kind,
                    ccPicker.targetFieldId,
                    kw,
                    true,
                    ccPicker.directory,
                    ccPicker.excludeAdminRoles,
                    null,
                    null,
                    parentOrgId,
                    crumb
                )
            },
            onConfirm = { chosen ->
                onCacheIdentityLabels(IdentityDirectoryKind.USER, chosen.associate { it.id to it.label })
                onUpdateWorkflowCcUsers(chosen.map { it.id })
            },
            onDismiss = onCloseIdentityPicker
        )
    }
}

@Composable
private fun RecordInlineAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = tint
        )
    }
}
