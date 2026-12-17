package org.simplepoint.mobile.android.ui.invoice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointEmptyState
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointMetricTile
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.android.ui.common.InfiniteScrollEffect
import org.simplepoint.mobile.android.ui.common.PaginationListFooter
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.invoice.AllocationStatus
import org.simplepoint.mobile.feature.invoice.CreateManualInvoiceCommand
import org.simplepoint.mobile.feature.invoice.InvoiceCategory
import org.simplepoint.mobile.feature.invoice.InvoiceItemView
import org.simplepoint.mobile.feature.invoice.InvoiceMoneyFormatter
import org.simplepoint.mobile.feature.invoice.InvoiceShareGrantItem
import org.simplepoint.mobile.feature.invoice.InvoiceTraceabilityItem
import org.simplepoint.mobile.feature.invoice.InvoiceUiState
import org.simplepoint.mobile.feature.invoice.InvoiceUsageStatus
import org.simplepoint.mobile.feature.invoice.InvoiceVerifyStatus
import org.simplepoint.mobile.feature.invoice.InvoiceWalletScope
import org.simplepoint.mobile.feature.invoice.ShareTargetType

/**
 * Full-screen Mobile Invoice Wallet implementing:
 * - Summary header (available count, remaining reimbursable total, shared with me);
 * - 3 scope tabs (`MINE`, `SHARED`, `POOL`) + keyword search + compact infinite scroll (`size = 20`);
 * - Quick upload (PDF/XML/OFD/image file picker + system camera capture) & manual invoice entry;
 * - Invoice cards with remaining quota progress bar, 3-lamp badges (`真伪`/`抬头`/`复用`),
 *   1-click colleague share bottom sheet, live verification, and full cross-workflow traceability sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InvoiceWalletScreen(
    state: InvoiceUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSelectScopeAndSearch: (InvoiceWalletScope, String) -> Unit,
    onLoadMore: () -> Unit,
    onImportInvoiceFile: () -> Unit,
    onCaptureInvoicePhoto: () -> Unit,
    onCreateManualInvoice: (CreateManualInvoiceCommand, () -> Unit) -> Unit,
    onVerifyInvoice: (String) -> Unit,
    onOpenShares: (String) -> Unit,
    onCloseShares: () -> Unit,
    onCreateShare: (invoiceId: String, targetType: ShareTargetType, targetId: String?, targetName: String?, maxShareGross: Double?) -> Unit,
    onRevokeShare: (invoiceId: String, grantId: String) -> Unit,
    onOpenTrace: (String) -> Unit,
    onCloseTrace: () -> Unit,
    onClearFeedback: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val listState = rememberLazyListState()

    var searchKeyword by remember { mutableStateOf(state.keyword) }
    var hasUserTypedSearch by remember { mutableStateOf(false) }
    var showUploadChooser by remember { mutableStateOf(false) }
    var showManualEntrySheet by remember { mutableStateOf(false) }
    var sharingInvoice by remember { mutableStateOf<InvoiceItemView?>(null) }
    var tracingInvoice by remember { mutableStateOf<InvoiceItemView?>(null) }

    LaunchedEffect(searchKeyword, hasUserTypedSearch) {
        if (!hasUserTypedSearch) return@LaunchedEffect
        delay(280L)
        onSelectScopeAndSearch(state.activeScope, searchKeyword)
    }

    InfiniteScrollEffect(
        listState = listState,
        hasMore = state.hasMore,
        isLoading = state.loading || state.loadingMore,
        hasError = !state.loadMoreError.isNullOrBlank(),
        onLoadMore = onLoadMore
    )

    val walletScopes = remember {
        listOf(InvoiceWalletScope.MINE, InvoiceWalletScope.SHARED, InvoiceWalletScope.POOL)
    }

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = tr.invoiceWalletTitle,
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
                        IconButton(onClick = onRefresh, enabled = !state.loading) {
                            Icon(Icons.Outlined.Refresh, contentDescription = tr.refresh, tint = sp.onSurfaceVariantColor)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = sp.surfaceColor,
                        titleContentColor = sp.onSurfaceColor
                    )
                )
                // Top quick-action bar: "导入文件/拍照" + "手工录票"
                Surface(color = sp.surfaceColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showUploadChooser = true },
                            enabled = !state.uploading,
                            shape = sp.buttonShape,
                            modifier = Modifier.weight(1.25f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            if (state.uploading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = sp.onPrimaryColor
                                )
                            } else {
                                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = tr.invoiceActionUploadOrPhoto,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { showManualEntrySheet = true },
                            enabled = !state.submitting,
                            shape = sp.buttonShape,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = tr.invoiceActionManualEntry,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                // 3 Scope Tabs: 我的票夹 / 同事共享 / 企业池
                val selectedTabIdx = walletScopes.indexOf(state.activeScope).coerceAtLeast(0)
                TabRow(
                    selectedTabIndex = selectedTabIdx,
                    containerColor = sp.surfaceColor,
                    contentColor = sp.primaryColor
                ) {
                    walletScopes.forEachIndexed { idx, scope ->
                        val title = when (scope) {
                            InvoiceWalletScope.MINE -> tr.invoiceTabMine
                            InvoiceWalletScope.SHARED -> tr.invoiceTabShared
                            else -> tr.invoiceTabPool
                        }
                        Tab(
                            selected = selectedTabIdx == idx,
                            onClick = {
                                if (state.activeScope != scope) {
                                    onSelectScopeAndSearch(scope, searchKeyword)
                                }
                            },
                            text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
                HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.loading,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.loading || state.uploading || state.submitting) {
                    item(key = "inv-progress") {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
                    }
                }

                // Summary header metrics (可用票数 / 剩余可报销总额 / 他人共享)
                item(key = "inv-summary") {
                    val sum = state.summary
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SimplePointMetricTile(
                                label = tr.invoiceSummaryAvailableCount,
                                value = (sum?.availableCount ?: state.totalElements).toString(),
                                tone = SemanticStatusTone.PRIMARY,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            SimplePointMetricTile(
                                label = tr.invoiceSummaryAvailableGross,
                                value = InvoiceMoneyFormatter.formatCurrency(sum?.ownAvailableGross ?: 0.0),
                                tone = SemanticStatusTone.SUCCESS,
                                modifier = Modifier
                                    .weight(1.45f)
                                    .fillMaxHeight()
                            )
                            SimplePointMetricTile(
                                label = tr.invoiceSummarySharedWithMe,
                                value = (sum?.sharedWithMeCount ?: 0L).toString(),
                                tone = SemanticStatusTone.INFO,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        if ((sum?.openRiskAlertCount ?: 0L) > 0L) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = sp.cardShape,
                                color = Color(0xFFFFF2F0),
                                border = BorderStroke(1.dp, Color(0xFFFFCCC7))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = Color(0xFFCF1322),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "当前租户有 ${sum?.openRiskAlertCount} 条待处理发票风险预警（红冲/作废/异常）",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFA8071A)
                                    )
                                }
                            }
                        }
                    }
                }

                // Upload / duplicateReusable / action feedback banner
                state.statusMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                    item(key = "inv-status") {
                        val isDup = state.lastUploadResult?.duplicateReusable == true
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = sp.cardShape,
                            color = if (isDup) Color(0xFFE6F4FF) else Color(0xFFF6FFED),
                            border = BorderStroke(1.dp, if (isDup) Color(0xFF91CAFF) else Color(0xFFB7EB8F))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isDup) sp.primaryColor else Color(0xFF389E0D),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceColor,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onClearFeedback, modifier = Modifier.size(24.dp)) {
                                    Icon(Icons.Outlined.Close, contentDescription = tr.close, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                state.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                    item(key = "inv-error") {
                        SimplePointErrorBanner(message = err)
                    }
                }

                // Search bar
                item(key = "inv-search") {
                    OutlinedTextField(
                        value = searchKeyword,
                        onValueChange = {
                            searchKeyword = it
                            hasUserTypedSearch = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(tr.invoiceSearchPlaceholder) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = if (searchKeyword.isNotEmpty()) {
                            {
                                IconButton(onClick = {
                                    searchKeyword = ""
                                    hasUserTypedSearch = true
                                }) {
                                    Icon(Icons.Outlined.Close, contentDescription = tr.clearSearch)
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = sp.inputShape
                    )
                }

                // Invoice list or empty state
                if (!state.loading && state.items.isEmpty()) {
                    item(key = "inv-empty") {
                        SimplePointEmptyState(
                            title = tr.invoiceEmptyTitle,
                            subtitle = tr.invoiceEmptySubtitle,
                            icon = Icons.AutoMirrored.Outlined.ReceiptLong
                        )
                    }
                } else {
                    items(state.items, key = { it.id }) { invoice ->
                        InvoiceWalletCard(
                            invoice = invoice,
                            verifying = state.verifyingInvoiceId == invoice.id,
                            locale = tr.locale,
                            onVerify = { onVerifyInvoice(invoice.id) },
                            onShare = {
                                sharingInvoice = invoice
                                onOpenShares(invoice.id)
                            },
                            onTrace = {
                                tracingInvoice = invoice
                                onOpenTrace(invoice.id)
                            }
                        )
                    }
                    item(key = "inv-footer") {
                        PaginationListFooter(
                            loadedCount = state.items.size,
                            totalCount = state.totalElements,
                            hasMore = state.hasMore,
                            loadingMore = state.loadingMore,
                            errorMessage = state.loadMoreError,
                            onLoadMore = onLoadMore
                        )
                    }
                }
            }
        }
    }

    // Import File / Camera Capture Chooser Sheet
    if (showUploadChooser) {
        ModalBottomSheet(
            onDismissRequest = { showUploadChooser = false },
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
                Text(
                    text = tr.invoiceActionUploadOrPhoto,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                Text(
                    text = "支持数电发票 .xml / .ofd / .pdf 原件零成本毫秒解析，以及纸质票拍照识别与四级查重",
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
                Button(
                    onClick = {
                        showUploadChooser = false
                        onImportInvoiceFile()
                    },
                    shape = sp.buttonShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr.invoiceActionImportFile)
                }
                OutlinedButton(
                    onClick = {
                        showUploadChooser = false
                        onCaptureInvoicePhoto()
                    },
                    shape = sp.buttonShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr.invoiceActionTakePhoto)
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Manual Invoice Entry Sheet
    if (showManualEntrySheet) {
        ManualInvoiceEntrySheet(
            submitting = state.submitting,
            locale = tr.locale,
            onDismiss = { showManualEntrySheet = false },
            onSubmit = { cmd ->
                onCreateManualInvoice(cmd) {
                    showManualEntrySheet = false
                }
            }
        )
    }

    // 1-Click Share to Colleague / Department / Enterprise Pool Sheet
    sharingInvoice?.let { inv ->
        InvoiceShareBottomSheet(
            invoice = inv,
            shares = state.shares,
            loading = state.sharesLoading,
            submitting = state.submitting,
            onDismiss = {
                sharingInvoice = null
                onCloseShares()
            },
            onShare = { targetType, targetId, targetName, maxShare ->
                onCreateShare(inv.id, targetType, targetId, targetName, maxShare)
            },
            onRevoke = { grantId ->
                onRevokeShare(inv.id, grantId)
            }
        )
    }

    // Cross-Workflow Allocation Traceability Sheet
    tracingInvoice?.let { inv ->
        InvoiceTraceabilityBottomSheet(
            invoice = inv,
            trace = state.activeTrace,
            loading = state.traceLoading,
            onDismiss = {
                tracingInvoice = null
                onCloseTrace()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InvoiceWalletCard(
    invoice: InvoiceItemView,
    verifying: Boolean,
    locale: String,
    onVerify: () -> Unit,
    onShare: () -> Unit,
    onTrace: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current

    val (verifyLabel, verifyTone) = invoiceVerifyLamp(invoice.verifyStatus, locale)
    val (buyerLabel, buyerTone) = invoiceBuyerLamp(invoice.buyerCheckLevel, locale)
    val (reuseLabel, reuseTone) = invoiceReuseLamp(invoice, locale)

    val progressColor = when {
        invoice.isRiskyVerifyStatus -> Color(sp.colors.error)
        invoice.usageStatus == InvoiceUsageStatus.FULLY_USED -> sp.onSurfaceVariantColor
        invoice.usageStatus == InvoiceUsageStatus.PARTIALLY_USED -> Color(0xFFD97706)
        else -> sp.primaryColor
    }

    SimplePointCard {
        // Header: Category + Seller + Gross/Available
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SimplePointStatusBadge(
                        label = invoice.invoiceCategory.displayLabel(locale),
                        tone = SemanticStatusTone.PRIMARY
                    )
                    if (invoice.activeShareCount > 0) {
                        SimplePointStatusBadge(
                            label = "已共享 ${invoice.activeShareCount}",
                            tone = SemanticStatusTone.INFO
                        )
                    }
                }
                Text(
                    text = invoice.sellerName?.takeIf { it.isNotBlank() }
                        ?: invoice.invoiceNo.ifBlank { invoice.id },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val metaParts = buildList {
                    if (invoice.invoiceNo.isNotBlank()) add("票号 ${invoice.invoiceNo}")
                    invoice.issueDate?.takeIf { it.isNotBlank() }?.let { add(TemporalFormatter.formatCalendarDate(it)) }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = InvoiceMoneyFormatter.formatCurrency(invoice.totalAmount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = sp.onSurfaceColor
                )
                Text(
                    text = "剩余 ${InvoiceMoneyFormatter.formatCurrency(invoice.availableGross)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (invoice.availableGross > 0.0) sp.primaryColor else sp.onSurfaceVariantColor
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Remaining quota progress bar
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(
                progress = { invoice.remainingFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = progressColor,
                trackColor = sp.surfaceContainerHighColor
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "已用/预占 ${InvoiceMoneyFormatter.formatCurrency(invoice.usedGross)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor
                )
                val lineNote = if (invoice.lines.size > 1) "${invoice.lines.size} 条明细行" else "税额 ${InvoiceMoneyFormatter.formatCurrency(invoice.taxAmount)}"
                Text(
                    text = lineNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // 3-Lamp Compliance & Reuse Badges: 真伪 / 抬头 / 复用
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SimplePointStatusBadge(label = "真伪:$verifyLabel", tone = verifyTone)
            SimplePointStatusBadge(label = "抬头:$buyerLabel", tone = buyerTone)
            SimplePointStatusBadge(label = "复用:$reuseLabel", tone = reuseTone)
        }

        Spacer(Modifier.height(6.dp))
        HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)

        // Action row: 验真 / 分享给同事 / 整票去向溯源
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onVerify,
                enabled = !verifying,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
            ) {
                if (verifying) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text(tr.invoiceActionVerify, style = MaterialTheme.typography.labelMedium)
            }
            if (invoice.canShare) {
                TextButton(
                    onClick = onShare,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr.invoiceActionShare, style = MaterialTheme.typography.labelMedium)
                }
            }
            TextButton(
                onClick = onTrace,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(tr.invoiceActionTrace, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ManualInvoiceEntrySheet(
    submitting: Boolean,
    locale: String,
    onDismiss: () -> Unit,
    onSubmit: (CreateManualInvoiceCommand) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    var category by remember { mutableStateOf(InvoiceCategory.DIGITAL_VAT_NORMAL) }
    var invoiceNo by remember { mutableStateOf("") }
    var sellerName by remember { mutableStateOf("") }
    var buyerName by remember { mutableStateOf("") }
    var issueDate by remember { mutableStateOf("") }
    var totalAmountText by remember { mutableStateOf("") }
    var taxAmountText by remember { mutableStateOf("") }
    var remark by remember { mutableStateOf("") }
    var autoVerify by remember { mutableStateOf(true) }

    val quickCategories = remember {
        listOf(
            InvoiceCategory.DIGITAL_VAT_SPECIAL,
            InvoiceCategory.DIGITAL_VAT_NORMAL,
            InvoiceCategory.RAIL,
            InvoiceCategory.AIR,
            InvoiceCategory.QUOTA,
            InvoiceCategory.OTHER
        )
    }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = tr.invoiceManualSheetTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickCategories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.displayLabel(locale), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            OutlinedTextField(
                value = invoiceNo,
                onValueChange = { invoiceNo = it },
                label = { Text("发票号码 *") },
                placeholder = { Text("20位全电票号或8位传统票号") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = sp.inputShape
            )
            OutlinedTextField(
                value = totalAmountText,
                onValueChange = { totalAmountText = it },
                label = { Text("价税合计（元）*") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = sp.inputShape
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = taxAmountText,
                    onValueChange = { taxAmountText = it },
                    label = { Text("税额（可选）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = sp.inputShape
                )
                OutlinedTextField(
                    value = issueDate,
                    onValueChange = { issueDate = it },
                    label = { Text("开票日期") },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = sp.inputShape
                )
            }
            OutlinedTextField(
                value = sellerName,
                onValueChange = { sellerName = it },
                label = { Text("销方名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = sp.inputShape
            )
            OutlinedTextField(
                value = buyerName,
                onValueChange = { buyerName = it },
                label = { Text("购方抬头（可选）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = sp.inputShape
            )
            OutlinedTextField(
                value = remark,
                onValueChange = { remark = it },
                label = { Text("备注") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = sp.inputShape
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("入夹后自动触发真伪查验", style = MaterialTheme.typography.bodySmall, color = sp.onSurfaceColor)
                Switch(checked = autoVerify, onCheckedChange = { autoVerify = it })
            }
            val parsedGross = totalAmountText.trim().toDoubleOrNull()
            val canSubmit = !submitting && invoiceNo.trim().isNotEmpty() && parsedGross != null && parsedGross > 0.0
            Button(
                onClick = {
                    val gross = parsedGross ?: return@Button
                    val tax = taxAmountText.trim().toDoubleOrNull()
                    val net = if (tax != null && tax >= 0.0 && tax <= gross) gross - tax else null
                    onSubmit(
                        CreateManualInvoiceCommand(
                            invoiceCategory = category,
                            invoiceNo = invoiceNo.trim(),
                            issueDate = issueDate.trim().takeIf { it.isNotEmpty() },
                            buyerName = buyerName.trim().takeIf { it.isNotEmpty() },
                            sellerName = sellerName.trim().takeIf { it.isNotEmpty() },
                            totalAmount = gross,
                            amountExclTax = net,
                            taxAmount = tax,
                            remark = remark.trim().takeIf { it.isNotEmpty() },
                            autoVerify = autoVerify
                        )
                    )
                },
                enabled = canSubmit,
                shape = sp.buttonShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (submitting) "提交中…" else tr.confirm)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InvoiceShareBottomSheet(
    invoice: InvoiceItemView,
    shares: List<InvoiceShareGrantItem>,
    loading: Boolean,
    submitting: Boolean,
    onDismiss: () -> Unit,
    onShare: (ShareTargetType, String?, String?, Double?) -> Unit,
    onRevoke: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    var targetType by remember { mutableStateOf(ShareTargetType.USER) }
    var targetId by remember { mutableStateOf("") }
    var targetName by remember { mutableStateOf("") }
    var maxShareText by remember { mutableStateOf("") }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = tr.invoiceShareSheetTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            Text(
                text = "${invoice.sellerName ?: invoice.invoiceNo} · 剩余可共享 ${InvoiceMoneyFormatter.formatCurrency(invoice.availableGross)}",
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = targetType == ShareTargetType.USER,
                    onClick = { targetType = ShareTargetType.USER },
                    label = { Text("指定同事") }
                )
                FilterChip(
                    selected = targetType == ShareTargetType.DEPARTMENT,
                    onClick = { targetType = ShareTargetType.DEPARTMENT },
                    label = { Text("指定部门") }
                )
                FilterChip(
                    selected = targetType == ShareTargetType.TENANT_POOL,
                    onClick = { targetType = ShareTargetType.TENANT_POOL },
                    label = { Text("企业公共池") }
                )
            }
            if (targetType != ShareTargetType.TENANT_POOL) {
                OutlinedTextField(
                    value = targetId,
                    onValueChange = { targetId = it },
                    label = { Text(if (targetType == ShareTargetType.USER) "同事账号 / 用户ID *" else "部门ID *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = sp.inputShape
                )
                OutlinedTextField(
                    value = targetName,
                    onValueChange = { targetName = it },
                    label = { Text("显示名称（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = sp.inputShape
                )
            }
            OutlinedTextField(
                value = maxShareText,
                onValueChange = { maxShareText = it },
                label = { Text("共享额度上限（可选，留空表示全部剩余额度）") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = sp.inputShape
            )
            val canShareNow = !submitting && (targetType == ShareTargetType.TENANT_POOL || targetId.trim().isNotEmpty())
            Button(
                onClick = {
                    val maxGross = maxShareText.trim().toDoubleOrNull()
                    onShare(
                        targetType,
                        if (targetType == ShareTargetType.TENANT_POOL) null else targetId.trim(),
                        targetName.trim().takeIf { it.isNotEmpty() },
                        maxGross
                    )
                    targetId = ""
                    targetName = ""
                    maxShareText = ""
                },
                enabled = canShareNow,
                shape = sp.buttonShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (submitting) "共享中…" else "确认分享")
            }

            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
            Text(
                text = "当前共享授权记录",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            if (loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            } else if (shares.isEmpty()) {
                Text(
                    text = "暂未分享给其他同事或部门",
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            } else {
                shares.forEach { grant ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = sp.surfaceContainerColor,
                        border = BorderStroke(1.dp, sp.outlineVariantColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = grant.grantTargetName?.takeIf { it.isNotBlank() }
                                        ?: grant.grantTargetId?.takeIf { it.isNotBlank() }
                                        ?: "企业公共收票池",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = sp.onSurfaceColor
                                )
                                val capText = grant.maxShareGross?.let { "上限 ${InvoiceMoneyFormatter.formatCurrency(it)}" } ?: "共享全部剩余额度"
                                Text(
                                    text = "${grant.grantTargetType.name} · $capText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceVariantColor
                                )
                            }
                            SimplePointStatusBadge(
                                label = if (grant.isActive) "生效中" else "已撤回",
                                tone = if (grant.isActive) SemanticStatusTone.SUCCESS else SemanticStatusTone.DEFAULT
                            )
                            if (grant.isActive) {
                                IconButton(
                                    onClick = { onRevoke(grant.id) },
                                    enabled = !submitting,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "撤回共享",
                                        tint = Color(sp.colors.error),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InvoiceTraceabilityBottomSheet(
    invoice: InvoiceItemView,
    trace: InvoiceTraceabilityItem?,
    loading: Boolean,
    onDismiss: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sp.surfaceColor,
        shape = sp.modalShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr.invoiceTraceSheetTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                if (trace != null) {
                    SimplePointStatusBadge(
                        label = if (trace.balanced) "账目守恒" else "存在差异",
                        tone = if (trace.balanced) SemanticStatusTone.SUCCESS else SemanticStatusTone.DANGER
                    )
                }
            }
            Text(
                text = "${invoice.sellerName ?: invoice.invoiceNo} · 票面总额 ${InvoiceMoneyFormatter.formatCurrency(invoice.totalAmount)}",
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor
            )
            if (loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            } else if (trace != null) {
                if (trace.balanceSummary.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = sp.selectedColor.copy(alpha = 0.45f)
                    ) {
                        Text(
                            text = trace.balanceSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = sp.onSurfaceColor,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SimplePointMetricTile(
                        label = "已核销",
                        value = InvoiceMoneyFormatter.formatCurrency(trace.consumedTotal),
                        tone = SemanticStatusTone.SUCCESS,
                        modifier = Modifier.weight(1f)
                    )
                    SimplePointMetricTile(
                        label = "审批预占",
                        value = InvoiceMoneyFormatter.formatCurrency(trace.reservedTotal),
                        tone = SemanticStatusTone.WARNING,
                        modifier = Modifier.weight(1f)
                    )
                    SimplePointMetricTile(
                        label = "剩余可用",
                        value = InvoiceMoneyFormatter.formatCurrency(trace.availableTotal),
                        tone = SemanticStatusTone.PRIMARY,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "关联业务单据与分摊明细 (${trace.allocations.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                if (trace.allocations.isEmpty()) {
                    Text(
                        text = "该发票尚未被任何报销单或付款单引用",
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor
                    )
                } else {
                    trace.allocations.forEach { alloc ->
                        val (stLabel, stTone) = when (alloc.allocationStatus) {
                            AllocationStatus.RESERVED -> "审批预占" to SemanticStatusTone.WARNING
                            AllocationStatus.CONSUMED -> "已核销" to SemanticStatusTone.SUCCESS
                            AllocationStatus.RELEASED -> "已释放" to SemanticStatusTone.DEFAULT
                            AllocationStatus.RISK_FLAGGED -> "风险冻结" to SemanticStatusTone.DANGER
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = sp.surfaceContainerColor,
                            border = BorderStroke(1.dp, sp.outlineVariantColor)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "单据 ${alloc.sourceRecordId ?: alloc.id}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor
                                    )
                                    SimplePointStatusBadge(label = stLabel, tone = stTone)
                                }
                                Text(
                                    text = "分摊含税 ${InvoiceMoneyFormatter.formatCurrency(alloc.allocatedGross)} · 计入费用 ${InvoiceMoneyFormatter.formatCurrency(alloc.expenseBookAmount)} · 进项税 ${InvoiceMoneyFormatter.formatCurrency(alloc.deductibleTaxAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceVariantColor
                                )
                                alloc.claimantUserId?.takeIf { it.isNotBlank() }?.let { claimant ->
                                    Text(
                                        text = "报销人: $claimant · 模式: ${alloc.splitMode.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                        }
                    }
                }

                if (trace.events.isNotEmpty()) {
                    Text(
                        text = "不可变账本流水 (${trace.events.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor
                    )
                    trace.events.forEach { ev ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${ev.eventType} · ${ev.reason ?: ev.afterStatus.orEmpty()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = sp.onSurfaceColor
                                )
                                ev.createdAt?.takeIf { it.isNotBlank() }?.let { ts ->
                                    Text(
                                        text = TemporalFormatter.formatInstant(ts),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                            Text(
                                text = InvoiceMoneyFormatter.formatCurrency(ev.deltaGross),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.primaryColor
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

internal fun invoiceVerifyLamp(status: InvoiceVerifyStatus, locale: String): Pair<String, SemanticStatusTone> {
    val isEn = locale.startsWith("en", ignoreCase = true)
    return when (status) {
        InvoiceVerifyStatus.VERIFIED -> (if (isEn) "Verified" else "已验真") to SemanticStatusTone.SUCCESS
        InvoiceVerifyStatus.SANDBOX_VERIFIED -> (if (isEn) "Sandbox OK" else "沙箱已验") to SemanticStatusTone.SUCCESS
        InvoiceVerifyStatus.UNVERIFIED -> (if (isEn) "Unverified" else "未验真") to SemanticStatusTone.WARNING
        InvoiceVerifyStatus.RED_FLUSHED -> (if (isEn) "Red Flushed" else "已红冲") to SemanticStatusTone.DANGER
        InvoiceVerifyStatus.PARTIAL_RED_FLUSHED -> (if (isEn) "Part Red" else "部分红冲") to SemanticStatusTone.DANGER
        InvoiceVerifyStatus.VOIDED -> (if (isEn) "Voided" else "已作废") to SemanticStatusTone.DANGER
        InvoiceVerifyStatus.FAILED -> (if (isEn) "Failed" else "查验失败") to SemanticStatusTone.DANGER
        InvoiceVerifyStatus.ABNORMAL -> (if (isEn) "Abnormal" else "状态异常") to SemanticStatusTone.DANGER
    }
}

internal fun invoiceBuyerLamp(level: String, locale: String): Pair<String, SemanticStatusTone> {
    val isEn = locale.startsWith("en", ignoreCase = true)
    return when (level.uppercase()) {
        "BLOCK", "BLOCKED", "ERROR" -> (if (isEn) "Mismatch" else "抬头不符") to SemanticStatusTone.DANGER
        "WARN", "WARNING" -> (if (isEn) "Check" else "待核对") to SemanticStatusTone.WARNING
        else -> (if (isEn) "Matched" else "匹配") to SemanticStatusTone.SUCCESS
    }
}

internal fun invoiceReuseLamp(invoice: InvoiceItemView, locale: String): Pair<String, SemanticStatusTone> {
    val isEn = locale.startsWith("en", ignoreCase = true)
    return when {
        invoice.isRiskyVerifyStatus -> (if (isEn) "Frozen" else "已冻结") to SemanticStatusTone.DANGER
        invoice.usageStatus == InvoiceUsageStatus.FULLY_USED || invoice.availableGross <= 0.0 ->
            (if (isEn) "Exhausted" else "已用完") to SemanticStatusTone.DEFAULT
        invoice.usageStatus == InvoiceUsageStatus.PARTIALLY_USED ->
            (if (isEn) "Split Reusable" else "剩余可拆") to SemanticStatusTone.INFO
        else -> (if (isEn) "Available" else "可报销") to SemanticStatusTone.SUCCESS
    }
}
