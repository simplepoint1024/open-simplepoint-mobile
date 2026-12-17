package org.simplepoint.mobile.android.ui.invoice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.android.ui.common.InfiniteScrollEffect
import org.simplepoint.mobile.android.ui.common.PaginationListFooter
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.feature.invoice.BudgetBasis
import org.simplepoint.mobile.feature.invoice.InvoiceAllocationPreviewItem
import org.simplepoint.mobile.feature.invoice.InvoiceComponentConfig
import org.simplepoint.mobile.feature.invoice.InvoiceFieldAllocationEntry
import org.simplepoint.mobile.feature.invoice.InvoiceFieldAllocationSnapshot
import org.simplepoint.mobile.feature.invoice.InvoiceFieldSelectionPayload
import org.simplepoint.mobile.feature.invoice.InvoiceFieldTotals
import org.simplepoint.mobile.feature.invoice.InvoiceFieldValueCodec
import org.simplepoint.mobile.feature.invoice.InvoiceItemView
import org.simplepoint.mobile.feature.invoice.InvoiceMoneyFormatter
import org.simplepoint.mobile.feature.invoice.InvoiceUiState
import org.simplepoint.mobile.feature.invoice.InvoiceWalletScope
import org.simplepoint.mobile.feature.invoice.SplitMode

/** Per-invoice split configuration held inside the picker sheet while editing a form field. */
private data class SelectedInvoiceSplitDraft(
    val invoice: InvoiceItemView,
    val splitMode: SplitMode = SplitMode.FULL,
    val selectedLineIds: Set<String> = emptySet(),
    val partialAmountText: String = InvoiceMoneyFormatter.format(invoice.availableGross)
) {
    fun toPreviewItems(): List<InvoiceAllocationPreviewItem> = when (splitMode) {
        SplitMode.FULL -> listOf(
            InvoiceAllocationPreviewItem(
                invoiceId = invoice.id,
                splitMode = SplitMode.FULL,
                requestedGross = invoice.availableGross
            )
        )
        SplitMode.BY_LINE -> {
            val chosenLines = invoice.lines.filter { it.id in selectedLineIds && it.availableGross > 0.0 }
            if (chosenLines.isEmpty()) {
                emptyList()
            } else {
                chosenLines.map { line ->
                    InvoiceAllocationPreviewItem(
                        invoiceId = invoice.id,
                        invoiceLineId = line.id,
                        splitMode = SplitMode.BY_LINE,
                        requestedGross = line.availableGross
                    )
                }
            }
        }
        SplitMode.BY_AMOUNT -> {
            val amount = partialAmountText.trim().toDoubleOrNull()?.coerceIn(0.0, invoice.availableGross) ?: 0.0
            if (amount <= 0.0) {
                emptyList()
            } else {
                listOf(
                    InvoiceAllocationPreviewItem(
                        invoiceId = invoice.id,
                        splitMode = SplitMode.BY_AMOUNT,
                        requestedGross = amount
                    )
                )
            }
        }
    }
}

/**
 * Embedded `field.invoice@1` bottom sheet triggered inside `AppRuntimeFormScreen`.
 * Supports 3 wallet scopes (`我的票夹`/`同事共享`/`企业池`), quick file/camera upload,
 * per-invoice split mode (`整票报销` / `按明细行勾选` / `仅报销部分金额`), real-time server
 * `allocations/preview` calculation, and canonical `InvoiceFieldSelectionPayload` confirmation.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InvoicePickerSheet(
    title: String,
    invoiceState: InvoiceUiState,
    config: InvoiceComponentConfig,
    initialPayload: InvoiceFieldSelectionPayload?,
    onLoadWallet: (InvoiceWalletScope, String) -> Unit,
    onLoadMoreWallet: () -> Unit,
    onImportInvoiceFile: () -> Unit,
    onCaptureInvoicePhoto: () -> Unit,
    onPreviewSplit: (List<InvoiceAllocationPreviewItem>, BudgetBasis?, String?) -> Unit,
    onClearPreview: () -> Unit,
    onConfirm: (InvoiceFieldSelectionPayload) -> Unit,
    onDismiss: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val listState = rememberLazyListState()

    val availableScopes = remember(config.allowCrossUserShared) {
        if (config.allowCrossUserShared) {
            listOf(InvoiceWalletScope.MINE, InvoiceWalletScope.SHARED, InvoiceWalletScope.POOL)
        } else {
            listOf(InvoiceWalletScope.MINE)
        }
    }
    var activeScope by remember { mutableStateOf(InvoiceWalletScope.MINE) }
    var searchKeyword by remember { mutableStateOf("") }
    var hasTypedSearch by remember { mutableStateOf(false) }

    val selectedDrafts = remember { mutableStateMapOf<String, SelectedInvoiceSplitDraft>() }
    val invoiceCache = remember { mutableStateMapOf<String, InvoiceItemView>() }

    // Seed wallet on sheet open
    LaunchedEffect(Unit) {
        onClearPreview()
        onLoadWallet(InvoiceWalletScope.MINE, "")
    }

    // Keep local invoice cache updated across tab switches and pre-hydrate initialPayload selections
    LaunchedEffect(invoiceState.items, initialPayload) {
        invoiceState.items.forEach { inv ->
            invoiceCache[inv.id] = inv
        }
        if (selectedDrafts.isEmpty() && initialPayload != null && initialPayload.allocations.isNotEmpty()) {
            val grouped = initialPayload.allocations.groupBy { it.invoiceId }
            grouped.forEach { (invId, allocs) ->
                val inv = invoiceCache[invId] ?: return@forEach
                val first = allocs.first()
                val mode = SplitMode.entries.firstOrNull { it.name.equals(first.splitMode, true) } ?: SplitMode.FULL
                val lineIds = allocs.mapNotNull { it.invoiceLineId }.toSet()
                val amountStr = first.allocatedGross.takeIf { it.isNotBlank() }
                    ?: InvoiceMoneyFormatter.format(inv.availableGross)
                selectedDrafts[invId] = SelectedInvoiceSplitDraft(
                    invoice = inv,
                    splitMode = mode,
                    selectedLineIds = lineIds,
                    partialAmountText = amountStr
                )
            }
        }
    }

    // Debounced search
    LaunchedEffect(searchKeyword, hasTypedSearch, activeScope) {
        if (!hasTypedSearch) return@LaunchedEffect
        delay(260L)
        onLoadWallet(activeScope, searchKeyword)
    }

    // Live split preview whenever selection or split parameters change
    val previewItems = selectedDrafts.values.flatMap { it.toPreviewItems() }
    val previewFingerprint = previewItems.joinToString("|") {
        "${it.invoiceId}:${it.invoiceLineId.orEmpty()}:${it.splitMode.name}:${it.requestedGross?.let(InvoiceMoneyFormatter::format).orEmpty()}"
    }
    LaunchedEffect(previewFingerprint) {
        if (previewItems.isEmpty()) {
            onClearPreview()
            return@LaunchedEffect
        }
        delay(220L)
        onPreviewSplit(previewItems, config.budgetBasisOverride, config.requireVerifiedOverride)
    }

    InfiniteScrollEffect(
        listState = listState,
        hasMore = invoiceState.hasMore,
        isLoading = invoiceState.loading || invoiceState.loadingMore,
        hasError = !invoiceState.loadMoreError.isNullOrBlank(),
        onLoadMore = onLoadMoreWallet
    )

    ModalBottomSheet(
        onDismissRequest = {
            onClearPreview()
            onDismiss()
        },
        containerColor = sp.surfaceColor,
        shape = sp.modalShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header + Quick Upload
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.ifBlank { tr.invoicePickerTitle },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (config.allowMultiple) "支持多选及一票按行/按金额拆分" else "单票模式",
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = onImportInvoiceFile,
                        enabled = !invoiceState.uploading,
                        shape = sp.buttonShape,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("传票", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onCaptureInvoicePhoto,
                        enabled = !invoiceState.uploading,
                        shape = sp.buttonShape,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("拍照", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (invoiceState.uploading || invoiceState.loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            }

            // 3 Scope Tabs
            val tabIdx = availableScopes.indexOf(activeScope).coerceAtLeast(0)
            TabRow(
                selectedTabIndex = tabIdx,
                containerColor = sp.surfaceColor,
                contentColor = sp.primaryColor
            ) {
                availableScopes.forEachIndexed { idx, scope ->
                    val label = when (scope) {
                        InvoiceWalletScope.MINE -> tr.invoiceTabMine
                        InvoiceWalletScope.SHARED -> tr.invoiceTabShared
                        else -> tr.invoiceTabPool
                    }
                    Tab(
                        selected = tabIdx == idx,
                        onClick = {
                            if (activeScope != scope) {
                                activeScope = scope
                                hasTypedSearch = false
                                onLoadWallet(scope, searchKeyword)
                            }
                        },
                        text = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            // Search box
            OutlinedTextField(
                value = searchKeyword,
                onValueChange = {
                    searchKeyword = it
                    hasTypedSearch = true
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(tr.invoiceSearchPlaceholder) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (searchKeyword.isNotEmpty()) {
                    {
                        IconButton(onClick = {
                            searchKeyword = ""
                            hasTypedSearch = true
                        }) {
                            Icon(Icons.Outlined.Close, contentDescription = tr.clearSearch, modifier = Modifier.size(18.dp))
                        }
                    }
                } else null,
                singleLine = true,
                shape = sp.inputShape
            )

            invoiceState.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                SimplePointErrorBanner(message = err)
            }

            // Scrollable invoice cards with inline split controls
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 330.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!invoiceState.loading && invoiceState.items.isEmpty()) {
                    item(key = "picker-empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tr.invoiceEmptyTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                } else {
                    items(invoiceState.items, key = { it.id }) { inv ->
                        val draft = selectedDrafts[inv.id]
                        val isSelected = draft != null
                        val selectable = inv.hasAvailableQuota

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) sp.selectedColor.copy(alpha = 0.45f) else sp.surfaceContainerColor,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) sp.primaryColor else sp.outlineVariantColor
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = selectable || isSelected) {
                                            if (isSelected) {
                                                selectedDrafts.remove(inv.id)
                                            } else {
                                                if (!config.allowMultiple) {
                                                    selectedDrafts.clear()
                                                }
                                                selectedDrafts[inv.id] = SelectedInvoiceSplitDraft(
                                                    invoice = inv,
                                                    splitMode = SplitMode.FULL,
                                                    selectedLineIds = inv.lines.filter { it.availableGross > 0.0 }.map { it.id }.toSet(),
                                                    partialAmountText = InvoiceMoneyFormatter.format(inv.availableGross)
                                                )
                                            }
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = when {
                                            isSelected -> sp.primaryColor
                                            selectable -> sp.onSurfaceVariantColor
                                            else -> sp.outlineVariantColor
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = inv.sellerName?.takeIf { it.isNotBlank() } ?: inv.invoiceNo,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selectable || isSelected) sp.onSurfaceColor else sp.onSurfaceVariantColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${inv.invoiceCategory.displayLabel(tr.locale)} · ${inv.invoiceNo}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "余 ${InvoiceMoneyFormatter.formatCurrency(inv.availableGross)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selectable) sp.primaryColor else sp.onSurfaceVariantColor
                                        )
                                        val (vLbl, vTone) = invoiceVerifyLamp(inv.verifyStatus, tr.locale)
                                        SimplePointStatusBadge(label = vLbl, tone = vTone)
                                    }
                                }

                                // Split controls for selected invoice
                                if (draft != null && config.allowPartialSplit) {
                                    HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FilterChip(
                                            selected = draft.splitMode == SplitMode.FULL,
                                            onClick = {
                                                selectedDrafts[inv.id] = draft.copy(splitMode = SplitMode.FULL)
                                            },
                                            label = { Text(tr.invoiceSplitFull, style = MaterialTheme.typography.labelSmall) }
                                        )
                                        if (inv.lines.isNotEmpty()) {
                                            FilterChip(
                                                selected = draft.splitMode == SplitMode.BY_LINE,
                                                onClick = {
                                                    val seeded = draft.selectedLineIds.ifEmpty {
                                                        inv.lines.filter { it.availableGross > 0.0 }.map { it.id }.toSet()
                                                    }
                                                    selectedDrafts[inv.id] = draft.copy(
                                                        splitMode = SplitMode.BY_LINE,
                                                        selectedLineIds = seeded
                                                    )
                                                },
                                                label = { Text(tr.invoiceSplitByLine, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                        FilterChip(
                                            selected = draft.splitMode == SplitMode.BY_AMOUNT,
                                            onClick = {
                                                selectedDrafts[inv.id] = draft.copy(splitMode = SplitMode.BY_AMOUNT)
                                            },
                                            label = { Text(tr.invoiceSplitByAmount, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }

                                    when (draft.splitMode) {
                                        SplitMode.BY_LINE -> {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                inv.lines.forEach { line ->
                                                    val checked = line.id in draft.selectedLineIds
                                                    val lineEnabled = line.availableGross > 0.0
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable(enabled = lineEnabled) {
                                                                val next = if (checked) draft.selectedLineIds - line.id else draft.selectedLineIds + line.id
                                                                selectedDrafts[inv.id] = draft.copy(selectedLineIds = next)
                                                            },
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Checkbox(
                                                            checked = checked,
                                                            enabled = lineEnabled,
                                                            onCheckedChange = { c ->
                                                                val next = if (c) draft.selectedLineIds + line.id else draft.selectedLineIds - line.id
                                                                selectedDrafts[inv.id] = draft.copy(selectedLineIds = next)
                                                            },
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = line.goodsName.ifBlank { "明细 #${line.lineNo}" },
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = sp.onSurfaceColor,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            val ratePct = (line.taxRate * 100).toInt()
                                                            val dedTxt = if (line.deductibleDefault) "可抵扣进项" else "不可抵扣"
                                                            Text(
                                                                text = "税率 $ratePct% · $dedTxt",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = sp.onSurfaceVariantColor
                                                            )
                                                        }
                                                        Text(
                                                            text = InvoiceMoneyFormatter.formatCurrency(line.availableGross),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = sp.primaryColor
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        SplitMode.BY_AMOUNT -> {
                                            OutlinedTextField(
                                                value = draft.partialAmountText,
                                                onValueChange = { txt ->
                                                    selectedDrafts[inv.id] = draft.copy(partialAmountText = txt)
                                                },
                                                label = { Text("本次报销金额（≤ ${InvoiceMoneyFormatter.format(inv.availableGross)}）") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = sp.inputShape
                                            )
                                        }
                                        SplitMode.FULL -> Unit
                                    }
                                }
                            }
                        }
                    }
                    item(key = "picker-footer") {
                        PaginationListFooter(
                            loadedCount = invoiceState.items.size,
                            totalCount = invoiceState.totalElements,
                            hasMore = invoiceState.hasMore,
                            loadingMore = invoiceState.loadingMore,
                            errorMessage = invoiceState.loadMoreError,
                            onLoadMore = onLoadMoreWallet
                        )
                    }
                }
            }

            // Live Preview Summary Panel
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = sp.surfaceContainerColor,
                border = BorderStroke(1.dp, sp.outlineVariantColor)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val preview = invoiceState.lastPreview
                    val fallbackGross = previewItems.sumOf { it.requestedGross ?: 0.0 }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "已选 ${previewItems.size} 项 · 含税 ${InvoiceMoneyFormatter.formatCurrency(preview?.grossTotal ?: fallbackGross)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = sp.onSurfaceColor
                        )
                        if (invoiceState.previewLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        }
                    }
                    if (preview != null) {
                        Text(
                            text = "计入费用/预算 ${InvoiceMoneyFormatter.formatCurrency(preview.expenseBookTotal)} · 可抵扣进项税 ${InvoiceMoneyFormatter.formatCurrency(preview.deductibleTaxTotal)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = sp.primaryColor
                        )
                        val warnItems = preview.complianceReport?.items.orEmpty()
                            .filter { !it.level.equals("PASS", ignoreCase = true) }
                        if (warnItems.isNotEmpty() || preview.blocked) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = if (preview.blocked) Color(sp.colors.error) else Color(0xFFD97706),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = warnItems.firstOrNull()?.message
                                        ?: if (preview.blocked) "合规校验未通过，无法使用所选发票" else "存在合规提示",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (preview.blocked) Color(sp.colors.error) else Color(0xFFD97706)
                                )
                            }
                        }
                    } else {
                        invoiceState.previewError?.takeIf { it.isNotBlank() }?.let { previewErr ->
                            Text(
                                text = previewErr,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(sp.colors.error)
                            )
                        }
                    }
                }
            }

            // Bottom confirm / cancel actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onClearPreview()
                        onDismiss()
                    },
                    shape = sp.buttonShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(tr.cancel)
                }
                val isBlocked = invoiceState.lastPreview?.blocked == true
                Button(
                    onClick = {
                        val preview = invoiceState.lastPreview
                        val payload = if (preview != null && preview.items.isNotEmpty()) {
                            InvoiceFieldValueCodec.buildFromPreview(preview, invoiceCache)
                        } else {
                            buildFallbackSelectionPayload(previewItems, invoiceCache, config.budgetBasisOverride)
                        }
                        onClearPreview()
                        onConfirm(payload)
                    },
                    enabled = previewItems.isNotEmpty() && !invoiceState.previewLoading && !isBlocked,
                    shape = sp.buttonShape,
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text(tr.confirm, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

private fun buildFallbackSelectionPayload(
    previewItems: List<InvoiceAllocationPreviewItem>,
    invoicesById: Map<String, InvoiceItemView>,
    budgetBasisOverride: BudgetBasis?
): InvoiceFieldSelectionPayload {
    var grossSum = 0.0
    var netSum = 0.0
    var taxSum = 0.0
    var dedTaxSum = 0.0
    var bookSum = 0.0
    val basis = budgetBasisOverride ?: BudgetBasis.GROSS

    val entries = previewItems.map { item ->
        val inv = invoicesById[item.invoiceId]
        val line = item.invoiceLineId?.let { lid -> inv?.lines?.firstOrNull { it.id == lid } }
        val gross = item.requestedGross ?: line?.availableGross ?: inv?.availableGross ?: 0.0
        val ratio = if (inv != null && inv.totalAmount > 0.0) (gross / inv.totalAmount).coerceIn(0.0, 1.0) else 1.0
        val net = line?.availableNet ?: ((inv?.amountExclTax ?: gross) * ratio)
        val tax = (gross - net).coerceAtLeast(0.0)
        val deductible = item.taxDeductibleOverride ?: line?.deductibleDefault ?: false
        val dedTax = if (deductible) tax else 0.0
        val book = if (basis == BudgetBasis.EXCL_DEDUCTIBLE_TAX && deductible) net else gross

        grossSum += gross
        netSum += net
        taxSum += tax
        dedTaxSum += dedTax
        bookSum += book

        InvoiceFieldAllocationEntry(
            invoiceId = item.invoiceId,
            invoiceLineId = item.invoiceLineId,
            splitMode = item.splitMode.name,
            allocatedGross = InvoiceMoneyFormatter.format(gross),
            allocatedNet = InvoiceMoneyFormatter.format(net),
            allocatedTax = InvoiceMoneyFormatter.format(tax),
            taxDeductible = deductible,
            deductibleTaxAmount = InvoiceMoneyFormatter.format(dedTax),
            budgetBasis = basis.name,
            expenseBookAmount = InvoiceMoneyFormatter.format(book),
            snapshot = inv?.let {
                InvoiceFieldAllocationSnapshot(
                    invoiceNo = it.invoiceNo,
                    invoiceCategory = it.invoiceCategory.name,
                    sellerName = it.sellerName,
                    issueDate = it.issueDate,
                    goodsSummary = line?.goodsName ?: it.sellerName,
                    verifyStatus = it.verifyStatus.name,
                    totalAmount = InvoiceMoneyFormatter.format(it.totalAmount),
                    sharedMultiClaim = gross + 0.005 < it.totalAmount
                )
            }
        )
    }
    val payload = InvoiceFieldSelectionPayload(
        schemaVersion = 1,
        allocations = entries,
        totals = InvoiceFieldTotals(
            count = entries.size,
            grossTotal = InvoiceMoneyFormatter.format(grossSum),
            netTotal = InvoiceMoneyFormatter.format(netSum),
            taxTotal = InvoiceMoneyFormatter.format(taxSum),
            deductibleTaxTotal = InvoiceMoneyFormatter.format(dedTaxSum),
            expenseBookTotal = InvoiceMoneyFormatter.format(bookSum)
        )
    )
    return payload.copy(fallbackSummary = InvoiceFieldValueCodec.formatPayloadSummary(payload, "zh-CN"))
}
