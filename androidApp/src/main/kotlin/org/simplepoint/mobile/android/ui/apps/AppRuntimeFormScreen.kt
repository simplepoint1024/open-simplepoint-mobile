package org.simplepoint.mobile.android.ui.apps

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import org.simplepoint.mobile.android.ui.media.ImagePreviewDialog
import org.simplepoint.mobile.android.ui.media.SignaturePadSheet
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.ui.common.InfiniteScrollEffect
import org.simplepoint.mobile.android.ui.common.PaginationListFooter
import org.simplepoint.mobile.android.ui.invoice.InvoicePickerSheet
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.design.SimplePointDesignSystem
import org.simplepoint.mobile.core.location.GeoCoordinateMath
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.app.AppRecordEditorState
import org.simplepoint.mobile.feature.app.AppRecordSubmissionRow
import org.simplepoint.mobile.feature.app.DrillThroughFrame
import org.simplepoint.mobile.feature.app.IdentitySearchUiState
import org.simplepoint.mobile.feature.app.PendingReferenceMappingUiState
import org.simplepoint.mobile.feature.app.ReferenceSearchUiState
import org.simplepoint.mobile.feature.invoice.BudgetBasis
import org.simplepoint.mobile.feature.invoice.InvoiceAllocationPreviewItem
import org.simplepoint.mobile.feature.invoice.InvoiceCategory
import org.simplepoint.mobile.feature.invoice.InvoiceComponentConfig
import org.simplepoint.mobile.feature.invoice.InvoiceFieldSelectionPayload
import org.simplepoint.mobile.feature.invoice.InvoiceFieldValueCodec
import org.simplepoint.mobile.feature.invoice.InvoiceUiState
import org.simplepoint.mobile.feature.invoice.InvoiceWalletScope
import org.simplepoint.mobile.form.ApplicationFormRecordView
import org.simplepoint.mobile.form.ApplicationFormRuntimeDetailDefinition
import org.simplepoint.mobile.form.ApplicationFormRuntimeDocument
import org.simplepoint.mobile.form.ApplicationFormRuntimeFieldDefinition
import org.simplepoint.mobile.form.ApplicationFormRuntimeView
import org.simplepoint.mobile.form.DirectoryEntityOption
import org.simplepoint.mobile.form.FormAttachmentCodec
import org.simplepoint.mobile.form.FormAttachmentItem
import org.simplepoint.mobile.form.FormChoiceOption
import org.simplepoint.mobile.form.FormComponentDefinition
import org.simplepoint.mobile.form.FormDetailRow
import org.simplepoint.mobile.form.FormFieldType
import org.simplepoint.mobile.form.FormRecordState
import org.simplepoint.mobile.form.FormReferenceOption
import org.simplepoint.mobile.form.FormReferenceSnapshot
import org.simplepoint.mobile.form.FormValueCodec
import org.simplepoint.mobile.form.IdentityDirectoryCodec
import org.simplepoint.mobile.form.IdentityDirectoryKind
import org.simplepoint.mobile.form.MobileFormLayoutFlattener
import org.simplepoint.mobile.form.MobileRenderItem
import org.simplepoint.mobile.form.ScheduleRuleCodec
import org.simplepoint.mobile.form.ScheduleRuleValue
import org.simplepoint.mobile.form.SelectionOption
import org.simplepoint.mobile.form.SelectionOptionCodec
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private sealed interface FormCanvasBlock {
    val key: String

    data class SectionCard(
        override val key: String,
        val title: String?,
        val description: String?,
        val items: List<MobileRenderItem>
    ) : FormCanvasBlock

    data class Standalone(
        override val key: String,
        val item: MobileRenderItem
    ) : FormCanvasBlock
}

/**
 * Groups consecutive field/display/action items into crisp enterprise section cards while keeping
 * tabs, matrix containers, and detail tables standalone — mirroring PC Web's 390px phone preview.
 */
private fun groupRenderItemsIntoBlocks(items: List<MobileRenderItem>): List<FormCanvasBlock> {
    val blocks = mutableListOf<FormCanvasBlock>()
    var currentTitle: String? = null
    var currentDescription: String? = null
    var currentKey = "section-0"
    var sectionIndex = 0
    val buffer = mutableListOf<MobileRenderItem>()

    fun flushBuffer() {
        if (buffer.isNotEmpty()) {
            blocks.add(
                FormCanvasBlock.SectionCard(
                    key = currentKey,
                    title = currentTitle,
                    description = currentDescription,
                    items = buffer.toList()
                )
            )
            buffer.clear()
        }
        currentTitle = null
        currentDescription = null
    }

    for (item in items) {
        when (item) {
            is MobileRenderItem.GroupHeader -> {
                flushBuffer()
                sectionIndex++
                currentKey = "section-${item.key}-$sectionIndex"
                currentTitle = item.title
                currentDescription = item.description
            }
            is MobileRenderItem.TabBar,
            is MobileRenderItem.DetailTableItem,
            is MobileRenderItem.MatrixContainer -> {
                flushBuffer()
                blocks.add(FormCanvasBlock.Standalone(item.key, item))
            }
            else -> {
                if (buffer.isEmpty() && currentTitle == null) {
                    sectionIndex++
                    currentKey = "section-auto-$sectionIndex"
                }
                buffer.add(item)
            }
        }
    }
    flushBuffer()
    return blocks
}

private data class ChoicePickerRequest(
    val fieldId: String,
    val title: String,
    val selectedValue: String,
    val choices: List<FormChoiceOption>,
    val onSelect: (FormChoiceOption) -> Unit
)

private data class DateTimePickerRequest(
    val title: String,
    val mode: PickerMode,
    val currentValue: String,
    val onPicked: (String) -> Unit
) {
    enum class PickerMode { DATE, TIME, DATETIME }
}

private data class CascaderPickerRequest(
    val title: String,
    val options: List<SelectionOption>,
    val currentKeys: List<String>,
    val onConfirm: (List<String>) -> Unit
)

private data class TransferPickerRequest(
    val title: String,
    val options: List<SelectionOption>,
    val currentKeys: List<String>,
    val onConfirm: (List<String>) -> Unit
)

private data class SchedulePickerRequest(
    val title: String,
    val currentRule: ScheduleRuleValue?,
    val defaultTimeZone: String,
    val onConfirm: (ScheduleRuleValue) -> Unit
)

/**
 * Full PC-parity native Jetpack Compose low-code form viewer & editor:
 * - Matches PC Web's 390px phone preview (`SceneForm` + `SceneLayout` + `FormComponents`)
 * - Real `{id, version, values}` detail envelopes edited on the single owning parent form buffer
 * - Hydrated business reference names, drill-through jumps, mapping confirmation dialog, and live values
 * - Platform identity pickers (`USER`, `ROLE`, `ORGANIZATION` tree, `TENANT`) with single & multi-select
 * - Real `field.attachment@1` file upload, live camera capture (`captureOnly` + `watermarkPolicy`), thumbnails & download/open
 * - `field.cascader@1`, `field.transfer@1`, `field.rating@1` dynamic count, `field.schedule-rule@1`, `display.image@1`, `display.icon@1`
 * - Secondary DIALOG / DRAWER scenes (`action.open-dialog` / `action.open-drawer` / `action.apply` / `action.close`)
 * - System audit metadata & inverse/collection related records with recursive record jumps
 */
private data class InvoicePickerRequest(
    val title: String,
    val fieldId: String,
    val component: FormComponentDefinition?,
    val config: InvoiceComponentConfig,
    val initialPayload: InvoiceFieldSelectionPayload?,
    val detailId: String? = null,
    val detailRowIndex: Int? = null
)

private data class FormEnhancementCallbacks(
    val onRequestSignature: ((fieldId: String, onUploaded: (FormAttachmentItem) -> Unit) -> Unit)? = null,
    val onScanFieldBarcode: (((String) -> Unit) -> Unit)? = null,
    val onPreviewImage: ((title: String, rawImageUrl: String, onDownloadOpen: () -> Unit) -> Unit)? = null,
    val onOpenColleagueById: ((String) -> Unit)? = null,
    val onOpenInvoicePicker: ((InvoicePickerRequest) -> Unit)? = null,
    val onClearInvoiceField: ((fieldId: String, component: FormComponentDefinition?, detailId: String?, detailRowIndex: Int?) -> Unit)? = null,
    val hasInvoiceCapability: Boolean = true
)

private val LocalFormEnhancementCallbacks = staticCompositionLocalOf { FormEnhancementCallbacks() }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppRuntimeFormScreen(
    descriptor: ApplicationFormRuntimeView,
    editor: AppRecordEditorState,
    resolvedReferenceLabels: Map<String, String>,
    drillThroughFlags: Map<String, Boolean>,
    resolvedIdentityLabels: Map<String, String>,
    referencePicker: ReferenceSearchUiState?,
    identityPicker: IdentitySearchUiState?,
    imageUrlResolver: (String) -> String?,
    authHeadersProvider: suspend () -> Map<String, String>,
    onBack: () -> Unit,
    onSwitchToEdit: () -> Unit = {},
    onStartApprovalForCurrent: () -> Unit = {},
    onUpdateField: (fieldId: String, value: JsonElement?, displayLabel: String?) -> Unit,
    onUpsertDetailRow: (detailId: String, rowIndex: Int?, row: Map<String, JsonElement?>) -> Unit,
    onRemoveDetailRow: (detailId: String, rowIndex: Int) -> Unit,
    onOpenReferenceSearch: (relationId: String, fieldId: String, keyword: String, detailId: String?, detailRowIndex: Int?) -> Unit,
    onLoadMoreReferences: () -> Unit = {},
    onSelectReferenceOption: (relationId: String, fieldId: String, option: FormReferenceOption?, detailId: String?, detailRowIndex: Int?) -> Unit,
    onRefreshReferenceMapping: (relationId: String, fieldId: String, targetId: String?, targetLabel: String?, detailId: String?, detailRowIndex: Int?) -> Unit = { _, _, _, _, _, _ -> },
    onConfirmReferenceMapping: (PendingReferenceMappingUiState, Set<String>) -> Unit = { _, _ -> },
    onDismissReferenceMapping: () -> Unit = {},
    onCloseReferencePicker: () -> Unit,
    onOpenReferenceDetail: (relationId: String, recordId: String) -> Unit = { _, _ -> },
    onOpenIdentitySearch: (
        kind: IdentityDirectoryKind,
        fieldId: String,
        keyword: String,
        multiple: Boolean,
        directory: String?,
        excludeAdminRoles: Boolean,
        detailId: String?,
        detailRowIndex: Int?,
        parentOrgId: String?,
        breadcrumb: List<Pair<String, String>>
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onCacheIdentityLabels: (IdentityDirectoryKind, Map<String, String>) -> Unit = { _, _ -> },
    onCloseIdentityPicker: () -> Unit = {},
    onPickAttachmentFile: (fieldId: String, onUploaded: (FormAttachmentItem) -> Unit) -> Unit = { _, _ -> },
    onCaptureAttachmentPhoto: (fieldId: String, watermarkPolicy: String?, onUploaded: (FormAttachmentItem) -> Unit) -> Unit = { _, _, _ -> },
    onUploadSignature: (fieldId: String, pngBytes: ByteArray, onUploaded: (FormAttachmentItem) -> Unit) -> Unit = { _, _, _ -> },
    onScanFieldBarcode: (((String) -> Unit) -> Unit)? = null,
    onOpenColleagueById: ((String) -> Unit)? = null,
    onDownloadOpenAttachment: (FormAttachmentItem) -> Unit = {},
    onCaptureLocation: (fieldId: String) -> Unit = {},
    onOpenScene: (sceneId: String) -> Unit = {},
    onApplyTopScene: () -> Unit = {},
    onDismissTopScene: () -> Unit = {},
    onResetForm: () -> Unit = {},
    onSelectRelatedTab: (String) -> Unit = {},
    onLoadMoreRelatedTab: (String) -> Unit = {},
    onOpenRelatedRecord: (ApplicationFormRuntimeView, ApplicationFormRecordView) -> Unit = { _, _ -> },
    onOpenWorkflowProgress: ((String) -> Unit)? = null,
    onRetrySubmission: ((String) -> Unit)? = null,
    hasInvoiceAccess: Boolean = false,
    invoiceState: InvoiceUiState = InvoiceUiState(),
    onLoadInvoiceWallet: (InvoiceWalletScope, String) -> Unit = { _, _ -> },
    onLoadMoreInvoiceWallet: () -> Unit = {},
    onImportInvoiceFile: () -> Unit = {},
    onCaptureInvoicePhoto: () -> Unit = {},
    onPreviewInvoiceSplit: (List<InvoiceAllocationPreviewItem>, BudgetBasis?, String?) -> Unit = { _, _, _ -> },
    onClearInvoicePreview: () -> Unit = {},
    onApplyInvoiceSelection: (fieldId: String, payload: InvoiceFieldSelectionPayload?, component: FormComponentDefinition?, detailId: String?, detailRowIndex: Int?) -> Unit = { _, _, _, _, _ -> },
    onPreviewCalculation: () -> Unit,
    onSaveDraft: () -> Unit,
    onSubmit: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val formDisplayTitle = descriptor.formName.ifBlank { descriptor.pageName }

    // Active detail row editing pointer — edits directly on the single owning parent buffer!
    var activeDetailPointer by remember { mutableStateOf<Pair<ApplicationFormRuntimeDetailDefinition, Int>?>(null) }
    var activeChoicePicker by remember { mutableStateOf<ChoicePickerRequest?>(null) }
    var activeDateTimePicker by remember { mutableStateOf<DateTimePickerRequest?>(null) }
    var activeCascaderPicker by remember { mutableStateOf<CascaderPickerRequest?>(null) }
    var activeTransferPicker by remember { mutableStateOf<TransferPickerRequest?>(null) }
    var activeSchedulePicker by remember { mutableStateOf<SchedulePickerRequest?>(null) }
    var activeSignatureRequest by remember { mutableStateOf<Pair<String, (FormAttachmentItem) -> Unit>?>(null) }
    var activeImagePreview by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }
    var activeInvoicePicker by remember { mutableStateOf<InvoicePickerRequest?>(null) }

    val enhancementCallbacks = remember(onScanFieldBarcode, onOpenColleagueById, hasInvoiceAccess, onApplyInvoiceSelection) {
        FormEnhancementCallbacks(
            onRequestSignature = { fId, cb -> activeSignatureRequest = fId to cb },
            onScanFieldBarcode = onScanFieldBarcode,
            onPreviewImage = { title, url, dl -> activeImagePreview = Triple(title, url, dl) },
            onOpenColleagueById = onOpenColleagueById,
            onOpenInvoicePicker = { req -> activeInvoicePicker = req },
            onClearInvoiceField = { fId, comp, dId, rIdx -> onApplyInvoiceSelection(fId, null, comp, dId, rIdx) },
            hasInvoiceCapability = hasInvoiceAccess
        )
    }

    val hasAutoCalc = remember(descriptor.document) { FormValueCodec.hasPreviewFields(descriptor.document) }
    val editableFingerprint = remember(editor.values, editor.detailRows, descriptor.document) {
        if (!hasAutoCalc || editor.readOnlyView) "" else buildEditableInputFingerprint(descriptor.document, editor)
    }
    var lastPreviewedFingerprint by remember(editor.recordId, descriptor.formVersion) { mutableStateOf(editableFingerprint) }

    // Automatic debounced formula preview on editable input changes (matching Web `useCalculationPreview`)
    LaunchedEffect(editableFingerprint) {
        if (!hasAutoCalc || editor.readOnlyView || editor.loading || editor.submitting) return@LaunchedEffect
        if (editableFingerprint.isEmpty() || editableFingerprint == lastPreviewedFingerprint) return@LaunchedEffect
        delay(450L)
        lastPreviewedFingerprint = editableFingerprint
        onPreviewCalculation()
    }

    val canvasBlocks = remember(editor.renderItems) {
        groupRenderItemsIntoBlocks(editor.renderItems)
    }
    val displayValues = remember(editor.values, editor.mappingDrafts) { editor.displayValues() }

    CompositionLocalProvider(LocalFormEnhancementCallbacks provides enhancementCallbacks) {
    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        val modeTitle = when {
                            editor.readOnlyView -> tr.formViewTitle
                            editor.recordId == null -> "${tr.formCreatePrefix}$formDisplayTitle"
                            else -> "${tr.formEditPrefix}$formDisplayTitle"
                        }
                        Text(
                            text = modeTitle,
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
                        if (editor.readOnlyView && editor.recordId != null) {
                            if (descriptor.capabilities.canStartProcess && editor.currentState == FormRecordState.DRAFT) {
                                IconButton(onClick = onStartApprovalForCurrent) {
                                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = tr.recordActionStartApproval)
                                }
                            }
                            if (descriptor.capabilities.canEdit) {
                                IconButton(onClick = onSwitchToEdit) {
                                    Icon(Icons.Outlined.Edit, contentDescription = tr.edit)
                                }
                            }
                        } else if (!editor.readOnlyView && hasAutoCalc) {
                            IconButton(onClick = onPreviewCalculation, enabled = !editor.previewing) {
                                Icon(Icons.Outlined.Calculate, contentDescription = tr.formPreviewFormulaCd)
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
        },
        bottomBar = {
            if (!editor.readOnlyView) {
                Surface(color = sp.surfaceColor, shadowElevation = 2.dp) {
                    Column {
                        HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (editor.currentState != FormRecordState.SUBMITTED) {
                                OutlinedButton(
                                    onClick = onSaveDraft,
                                    enabled = !editor.submitting,
                                    shape = sp.buttonShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                ) {
                                    Text(tr.formSaveDraftButton, fontWeight = FontWeight.Medium)
                                }
                            }
                            Button(
                                onClick = onSubmit,
                                enabled = !editor.submitting,
                                shape = sp.buttonShape,
                                modifier = Modifier
                                    .weight(1.35f)
                                    .height(44.dp)
                            ) {
                                if (editor.submitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = sp.onPrimaryColor
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(tr.formSubmittingLabel, fontWeight = FontWeight.SemiBold)
                                } else {
                                    Text(tr.formSubmitButton, fontWeight = FontWeight.SemiBold)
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
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (editor.loading || editor.previewing || editor.submitting) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor) }
            }

            // Form Header Banner Card
            item(key = "form-header-banner") {
                SimplePointCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formDisplayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!editor.readOnlyView) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = tr.formRequiredMarkerHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceVariantColor
                                )
                            }
                        }
                        val (stateLabel, stateTone) = when {
                            editor.readOnlyView -> tr.formReadOnlyBadge to SemanticStatusTone.DEFAULT
                            editor.currentState == FormRecordState.SUBMITTED -> tr.recordStateSubmitted to SemanticStatusTone.SUCCESS
                            else -> tr.recordStateDraft to SemanticStatusTone.PRIMARY
                        }
                        SimplePointStatusBadge(label = stateLabel, tone = stateTone)
                    }
                }
            }

            if (editor.restoredFromOfflineDraft) {
                item(key = "offline-draft-banner") {
                    SimplePointCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SimplePointStatusBadge(label = tr.formOfflineDraftBadge, tone = SemanticStatusTone.INFO)
                            Text(
                                text = tr.formOfflineDraftHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (editor.validationIssues.isNotEmpty()) {
                item(key = "validation-summary") {
                    SimplePointErrorBanner(
                        message = String.format(tr.formValidationSummaryFormat, editor.validationIssues.size)
                    )
                }
            }

            editor.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                item(key = "editor-error") { SimplePointErrorBanner(message = err) }
            }

            // Render Canvas Blocks (Sections, Matrix Grids, Tabs, Detail Tables)
            items(canvasBlocks, key = { it.key }) { block ->
                RenderFormCanvasBlock(
                    block = block,
                    document = descriptor.document,
                    readOnlyView = editor.readOnlyView,
                    values = displayValues,
                    detailRows = editor.detailRows,
                    valueLabels = editor.valueLabels,
                    referenceSnapshots = editor.referenceSnapshots,
                    resolvedReferenceLabels = resolvedReferenceLabels,
                    drillThroughFlags = drillThroughFlags,
                    resolvedIdentityLabels = resolvedIdentityLabels,
                    validationIssues = editor.validationIssues,
                    uploadingAttachmentFieldId = editor.uploadingAttachmentFieldId,
                    imageUrlResolver = imageUrlResolver,
                    authHeadersProvider = authHeadersProvider,
                    onUpdateField = onUpdateField,
                    onOpenChoicePicker = { activeChoicePicker = it },
                    onOpenDateTimePicker = { activeDateTimePicker = it },
                    onOpenCascaderPicker = { activeCascaderPicker = it },
                    onOpenTransferPicker = { activeTransferPicker = it },
                    onOpenSchedulePicker = { activeSchedulePicker = it },
                    onOpenReferenceSearch = { relId, fId -> onOpenReferenceSearch(relId, fId, "", null, null) },
                    onRefreshReferenceMapping = { relId, fId, targetId, label ->
                        onRefreshReferenceMapping(relId, fId, targetId, label, null, null)
                    },
                    onOpenReferenceDetail = onOpenReferenceDetail,
                    onOpenIdentitySearch = { kind, fId, multi, dir, excludeAdmin ->
                        onOpenIdentitySearch(kind, fId, "", multi, dir, excludeAdmin, null, null, null, emptyList())
                    },
                    onPickAttachmentFile = onPickAttachmentFile,
                    onCaptureAttachmentPhoto = onCaptureAttachmentPhoto,
                    onDownloadOpenAttachment = onDownloadOpenAttachment,
                    onCaptureLocation = onCaptureLocation,
                    onAddDetailRow = { detailDef ->
                        val nextIdx = editor.detailRows[detailDef.detailId].orEmpty().size
                        val seedValues = buildMap<String, JsonElement?> {
                            detailDef.fields.forEach { df ->
                                df.defaultValue?.let { def ->
                                    FormValueCodec.toJsonElement(df, def)?.let { put(df.fieldId, it) }
                                }
                            }
                        }
                        onUpsertDetailRow(detailDef.detailId, null, seedValues)
                        activeDetailPointer = detailDef to nextIdx
                    },
                    onEditDetailRow = { detailDef, idx -> activeDetailPointer = detailDef to idx },
                    onRemoveDetailRow = onRemoveDetailRow,
                    onInvokeAction = { actionItem ->
                        when (actionItem.component.componentType) {
                            "action.open-dialog", "action.open-drawer" -> {
                                actionItem.component.targetSceneId?.let(onOpenScene)
                            }
                            "action.reset" -> onResetForm()
                            "action.save" -> onSaveDraft()
                            "action.submit" -> onSubmit()
                            "action.apply" -> onApplyTopScene()
                            "action.close" -> onBack()
                        }
                    }
                )
            }

            // Record Approval & Workflow Submission History (only for workflow-bound forms or historical evidence)
            if (editor.recordId != null &&
                descriptor.capabilities.supportsApprovalHistory &&
                (editor.submissionsLoading || editor.submissions.isNotEmpty())
            ) {
                item(key = "record-submissions") {
                    RecordSubmissionsSection(
                        submissions = editor.submissions,
                        loading = editor.submissionsLoading,
                        onOpenWorkflowProgress = onOpenWorkflowProgress,
                        onRetrySubmission = onRetrySubmission
                    )
                }
            }

            // Read-Only System Audit Metadata & Inverse/Collection Related Records
            if (editor.readOnlyView) {
                item(key = "system-metadata") {
                    RecordSystemMetadataCard(
                        systemValues = editor.systemValues,
                        systemLabels = editor.systemLabels
                    )
                }
                if (editor.relatedTabs.isNotEmpty()) {
                    item(key = "related-records") {
                        RelatedRecordsSection(
                            tabs = editor.relatedTabs,
                            onSelectTab = onSelectRelatedTab,
                            onLoadMoreTab = onLoadMoreRelatedTab,
                            onOpenRelatedRecord = onOpenRelatedRecord
                        )
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding()) }
            }
        }
    }

    // Secondary Scene Modal Stack (`action.open-dialog` / `action.open-drawer`)
    val topScene = editor.sceneStack.lastOrNull()
    if (topScene != null) {
        val sceneBlocks = remember(topScene.renderItems) { groupRenderItemsIntoBlocks(topScene.renderItems) }
        ModalBottomSheet(
            onDismissRequest = onDismissTopScene,
            containerColor = sp.workspaceColor,
            shape = sp.modalShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = topScene.sceneName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor
                    )
                    IconButton(onClick = onDismissTopScene) {
                        Icon(Icons.Outlined.Close, contentDescription = tr.formActionClose)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    sceneBlocks.forEach { block ->
                        RenderFormCanvasBlock(
                            block = block,
                            document = descriptor.document,
                            readOnlyView = editor.readOnlyView,
                            values = displayValues,
                            detailRows = editor.detailRows,
                            valueLabels = editor.valueLabels,
                            referenceSnapshots = editor.referenceSnapshots,
                            resolvedReferenceLabels = resolvedReferenceLabels,
                            drillThroughFlags = drillThroughFlags,
                            resolvedIdentityLabels = resolvedIdentityLabels,
                            validationIssues = editor.validationIssues,
                            uploadingAttachmentFieldId = editor.uploadingAttachmentFieldId,
                            imageUrlResolver = imageUrlResolver,
                            authHeadersProvider = authHeadersProvider,
                            onUpdateField = onUpdateField,
                            onOpenChoicePicker = { activeChoicePicker = it },
                            onOpenDateTimePicker = { activeDateTimePicker = it },
                            onOpenCascaderPicker = { activeCascaderPicker = it },
                            onOpenTransferPicker = { activeTransferPicker = it },
                            onOpenSchedulePicker = { activeSchedulePicker = it },
                            onOpenReferenceSearch = { relId, fId -> onOpenReferenceSearch(relId, fId, "", null, null) },
                            onRefreshReferenceMapping = { relId, fId, targetId, label ->
                                onRefreshReferenceMapping(relId, fId, targetId, label, null, null)
                            },
                            onOpenReferenceDetail = onOpenReferenceDetail,
                            onOpenIdentitySearch = { kind, fId, multi, dir, excludeAdmin ->
                                onOpenIdentitySearch(kind, fId, "", multi, dir, excludeAdmin, null, null, null, emptyList())
                            },
                            onPickAttachmentFile = onPickAttachmentFile,
                            onCaptureAttachmentPhoto = onCaptureAttachmentPhoto,
                            onDownloadOpenAttachment = onDownloadOpenAttachment,
                            onCaptureLocation = onCaptureLocation,
                            onAddDetailRow = { detailDef ->
                                val nextIdx = editor.detailRows[detailDef.detailId].orEmpty().size
                                onUpsertDetailRow(detailDef.detailId, null, emptyMap())
                                activeDetailPointer = detailDef to nextIdx
                            },
                            onEditDetailRow = { detailDef, idx -> activeDetailPointer = detailDef to idx },
                            onRemoveDetailRow = onRemoveDetailRow,
                            onInvokeAction = { actionItem ->
                                when (actionItem.component.componentType) {
                                    "action.open-dialog", "action.open-drawer" -> actionItem.component.targetSceneId?.let(onOpenScene)
                                    "action.apply" -> onApplyTopScene()
                                    "action.close" -> onDismissTopScene()
                                    "action.save" -> onSaveDraft()
                                    "action.submit" -> onSubmit()
                                    "action.reset" -> onResetForm()
                                }
                            }
                        )
                    }
                }
                if (!editor.readOnlyView) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismissTopScene,
                            shape = sp.buttonShape,
                            modifier = Modifier.weight(1f)
                        ) { Text(tr.cancel) }
                        Button(
                            onClick = onApplyTopScene,
                            shape = sp.buttonShape,
                            modifier = Modifier.weight(1f)
                        ) { Text(tr.formActionApply) }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // Native Material 3 Date / Time / DateTime Picker Dialog
    activeDateTimePicker?.let { req ->
        FormDateTimePickerDialog(request = req, onDismiss = { activeDateTimePicker = null })
    }

    // Searchable Choice Picker ModalBottomSheet
    activeChoicePicker?.let { req ->
        ChoicePickerBottomSheet(request = req, onDismiss = { activeChoicePicker = null })
    }

    // Cascader Tree Picker Sheet
    activeCascaderPicker?.let { req ->
        CascaderPickerBottomSheet(
            title = req.title,
            options = req.options,
            initialPath = req.currentKeys,
            onConfirm = req.onConfirm,
            onDismiss = { activeCascaderPicker = null }
        )
    }

    // Transfer Multi-Select Sheet
    activeTransferPicker?.let { req ->
        TransferMultiPickerBottomSheet(
            title = req.title,
            options = req.options,
            initialSelectedKeys = req.currentKeys,
            onConfirm = req.onConfirm,
            onDismiss = { activeTransferPicker = null }
        )
    }

    // Schedule Rule Visual Editor Sheet
    activeSchedulePicker?.let { req ->
        ScheduleRuleEditorBottomSheet(
            title = req.title,
            initialRule = req.currentRule,
            defaultTimeZone = req.defaultTimeZone,
            onConfirm = req.onConfirm,
            onDismiss = { activeSchedulePicker = null }
        )
    }

    // Owned Detail-Table Row Editor Sheet (operates directly on the single owning parent form buffer!)
    val detailPtr = activeDetailPointer
    if (detailPtr != null) {
        val (detailDef, rowIndex) = detailPtr
        val currentRowObj = editor.detailRows[detailDef.detailId]?.getOrNull(rowIndex)
        if (currentRowObj == null) {
            activeDetailPointer = null
        } else {
            val rowValues = currentRowObj.values
            val rowState = if (currentRowObj.id == null) null else editor.currentState
            ModalBottomSheet(
                onDismissRequest = { activeDetailPointer = null },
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "${detailDef.localizedLabel(tr.locale)} · ${String.format(tr.formDetailRowIndexFormat, rowIndex + 1)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor
                    )
                    detailDef.fields.forEach { df ->
                        val currentEl = rowValues[df.fieldId]
                        val currentText = (currentEl as? JsonPrimitive)?.contentOrNull.orEmpty()
                        val locked = detailDef.readOnlyFieldIds.contains(df.fieldId) ||
                            editor.readOnlyView ||
                            !FormValueCodec.isFieldWriteAllowed(df, rowState)
                        val dfLabel = df.localizedLabel(tr.locale) + if (df.submitRequired && !locked) " *" else ""

                        val dfRef = df.reference
                        when {
                            dfRef != null -> {
                                val relId = dfRef.relationId
                                val resolvedName = resolveReferenceDisplayName(
                                    relationId = relId,
                                    targetId = currentText,
                                    detailId = detailDef.detailId,
                                    snapshots = editor.referenceSnapshots,
                                    resolvedReferenceLabels = resolvedReferenceLabels,
                                    fallbackLabel = null
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(dfLabel, style = MaterialTheme.typography.labelMedium, color = sp.onSurfaceVariantColor)
                                    FormPickerTriggerBox(
                                        valueText = resolvedName,
                                        placeholder = tr.formReferencePlaceholder,
                                        leadingIcon = Icons.Outlined.Link,
                                        enabled = !locked && dfRef.searchable != false,
                                        onClick = {
                                            onOpenReferenceSearch(relId, df.fieldId, "", detailDef.detailId, rowIndex)
                                        },
                                        onClear = if (!locked && currentText.isNotBlank()) {
                                            {
                                                onSelectReferenceOption(relId, df.fieldId, null, detailDef.detailId, rowIndex)
                                            }
                                        } else null
                                    )
                                }
                            }
                            df.type == FormFieldType.BOOLEAN -> {
                                val checked = (currentEl as? JsonPrimitive)?.booleanOrNull
                                    ?: currentText.equals("true", ignoreCase = true)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(dfLabel, style = MaterialTheme.typography.bodyMedium, color = sp.onSurfaceColor)
                                    Switch(
                                        checked = checked,
                                        enabled = !locked,
                                        onCheckedChange = {
                                            onUpsertDetailRow(detailDef.detailId, rowIndex, rowValues + (df.fieldId to JsonPrimitive(it)))
                                        }
                                    )
                                }
                            }
                            df.choices.isNotEmpty() -> {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(dfLabel, style = MaterialTheme.typography.labelMedium, color = sp.onSurfaceVariantColor)
                                    if (df.choices.size <= 4) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            df.choices.forEach { opt ->
                                                FilterChip(
                                                    selected = currentText == opt.value,
                                                    enabled = !locked,
                                                    onClick = {
                                                        val typed = FormValueCodec.typedChoiceElement(df.type, opt.value)
                                                        onUpsertDetailRow(detailDef.detailId, rowIndex, rowValues + (df.fieldId to typed))
                                                    },
                                                    label = { Text(opt.localizedLabel(tr.locale)) }
                                                )
                                            }
                                        }
                                    } else {
                                        val selectedLabel = df.choices.firstOrNull { it.value == currentText }?.localizedLabel(tr.locale) ?: currentText
                                        FormPickerTriggerBox(
                                            valueText = selectedLabel,
                                            placeholder = tr.formSelectPlaceholder,
                                            leadingIcon = null,
                                            enabled = !locked,
                                            onClick = {
                                                activeChoicePicker = ChoicePickerRequest(
                                                    fieldId = "${detailDef.detailId}.${df.fieldId}",
                                                    title = df.localizedLabel(tr.locale),
                                                    selectedValue = currentText,
                                                    choices = df.choices,
                                                    onSelect = { opt ->
                                                        val typed = FormValueCodec.typedChoiceElement(df.type, opt.value)
                                                        onUpsertDetailRow(detailDef.detailId, rowIndex, rowValues + (df.fieldId to typed))
                                                    }
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                            df.type == FormFieldType.DATE || df.type == FormFieldType.TIME || df.type == FormFieldType.DATETIME -> {
                                val mode = when (df.type) {
                                    FormFieldType.DATE -> DateTimePickerRequest.PickerMode.DATE
                                    FormFieldType.TIME -> DateTimePickerRequest.PickerMode.TIME
                                    else -> DateTimePickerRequest.PickerMode.DATETIME
                                }
                                val displayTemporal = when (mode) {
                                    DateTimePickerRequest.PickerMode.DATE -> TemporalFormatter.formatCalendarDate(currentText)
                                    DateTimePickerRequest.PickerMode.TIME -> TemporalFormatter.formatCivilTime(currentText)
                                    DateTimePickerRequest.PickerMode.DATETIME -> TemporalFormatter.formatInstant(currentText)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(dfLabel, style = MaterialTheme.typography.labelMedium, color = sp.onSurfaceVariantColor)
                                    FormPickerTriggerBox(
                                        valueText = displayTemporal,
                                        placeholder = when (mode) {
                                            DateTimePickerRequest.PickerMode.DATE -> tr.formDatePlaceholder
                                            DateTimePickerRequest.PickerMode.TIME -> tr.formTimePlaceholder
                                            DateTimePickerRequest.PickerMode.DATETIME -> tr.formDateTimePlaceholder
                                        },
                                        leadingIcon = if (mode == DateTimePickerRequest.PickerMode.TIME) {
                                            Icons.Outlined.Schedule
                                        } else {
                                            Icons.Outlined.CalendarMonth
                                        },
                                        enabled = !locked,
                                        onClick = {
                                            activeDateTimePicker = DateTimePickerRequest(
                                                title = df.localizedLabel(tr.locale),
                                                mode = mode,
                                                currentValue = currentText,
                                                onPicked = { picked ->
                                                    onUpsertDetailRow(detailDef.detailId, rowIndex, rowValues + (df.fieldId to JsonPrimitive(picked)))
                                                }
                                            )
                                        },
                                        onClear = if (!locked && currentText.isNotBlank()) {
                                            { onUpsertDetailRow(detailDef.detailId, rowIndex, rowValues + (df.fieldId to null)) }
                                        } else null
                                    )
                                }
                            }
                            df.type == FormFieldType.JSON &&
                                (df.fieldId.contains("invoice", ignoreCase = true) ||
                                    InvoiceFieldValueCodec.looksLikeInvoiceFieldJson(currentEl)) -> {
                                val parsedInv = InvoiceFieldValueCodec.parse(currentEl)
                                val summaryText = parsedInv?.let { InvoiceFieldValueCodec.formatPayloadSummary(it, tr.locale) }.orEmpty()
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(dfLabel, style = MaterialTheme.typography.labelMedium, color = sp.onSurfaceVariantColor)
                                    FormPickerTriggerBox(
                                        valueText = summaryText,
                                        placeholder = tr.invoicePickerPlaceholder,
                                        leadingIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
                                        enabled = !locked && hasInvoiceAccess,
                                        onClick = {
                                            activeInvoicePicker = InvoicePickerRequest(
                                                title = df.localizedLabel(tr.locale),
                                                fieldId = df.fieldId,
                                                component = null,
                                                config = InvoiceComponentConfig(),
                                                initialPayload = parsedInv,
                                                detailId = detailDef.detailId,
                                                detailRowIndex = rowIndex
                                            )
                                        },
                                        onClear = if (!locked && parsedInv != null) {
                                            { onApplyInvoiceSelection(df.fieldId, null, null, detailDef.detailId, rowIndex) }
                                        } else null
                                    )
                                }
                            }
                            else -> {
                                val numeric = df.type == FormFieldType.INT32 ||
                                    df.type == FormFieldType.INT64 ||
                                    df.type == FormFieldType.DECIMAL
                                OutlinedTextField(
                                    value = currentText,
                                    onValueChange = { v ->
                                        val nextEl = if (v.isEmpty()) null else if (df.type == FormFieldType.INT32) {
                                            v.toIntOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(v)
                                        } else JsonPrimitive(v)
                                        onUpsertDetailRow(detailDef.detailId, rowIndex, rowValues + (df.fieldId to nextEl))
                                    },
                                    enabled = !locked,
                                    label = { Text(dfLabel) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = sp.inputShape,
                                    singleLine = df.type != FormFieldType.TEXT,
                                    minLines = if (df.type == FormFieldType.TEXT) 2 else 1,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text
                                    )
                                )
                            }
                        }
                    }
                    Button(
                        onClick = { activeDetailPointer = null },
                        shape = sp.buttonShape,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr.confirm) }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    // Reference Search ModalBottomSheet (works for both parent fields AND detail-row reference columns!)
    if (referencePicker != null) {
        var searchKw by remember(referencePicker.relationId, referencePicker.targetFieldId, referencePicker.detailId, referencePicker.detailRowIndex) {
            mutableStateOf(referencePicker.keyword)
        }
        var hasUserTypedRef by remember(referencePicker.relationId, referencePicker.targetFieldId, referencePicker.detailId, referencePicker.detailRowIndex) {
            mutableStateOf(false)
        }
        LaunchedEffect(searchKw, hasUserTypedRef) {
            if (!hasUserTypedRef) return@LaunchedEffect
            delay(250L)
            onOpenReferenceSearch(
                referencePicker.relationId,
                referencePicker.targetFieldId,
                searchKw,
                referencePicker.detailId,
                referencePicker.detailRowIndex
            )
        }
        ModalBottomSheet(
            onDismissRequest = onCloseReferencePicker,
            containerColor = sp.surfaceColor,
            shape = sp.modalShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr.formReferenceSheetTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                OutlinedTextField(
                    value = searchKw,
                    onValueChange = {
                        searchKw = it
                        hasUserTypedRef = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(tr.formReferenceSearchPlaceholder) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = if (searchKw.isNotEmpty()) {
                        {
                            IconButton(onClick = {
                                searchKw = ""
                                hasUserTypedRef = true
                            }) {
                                Icon(Icons.Outlined.Close, contentDescription = tr.clearSearch)
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = sp.inputShape
                )
                if (referencePicker.loading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
                }
                referencePicker.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                    SimplePointErrorBanner(message = err)
                }
                val refListState = rememberLazyListState()
                InfiniteScrollEffect(
                    listState = refListState,
                    hasMore = referencePicker.hasMore,
                    isLoading = referencePicker.loading || referencePicker.loadingMore,
                    hasError = !referencePicker.loadMoreError.isNullOrBlank(),
                    prefetchDistance = 4,
                    onLoadMore = onLoadMoreReferences
                )
                LazyColumn(
                    state = refListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!referencePicker.loading && referencePicker.options.isEmpty() && referencePicker.errorMessage.isNullOrBlank()) {
                        item(key = "ref-empty") {
                            Text(
                                text = tr.pickerNoResults,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp)
                            )
                        }
                    }
                    items(referencePicker.options, key = { it.id }) { opt ->
                        Surface(
                            onClick = {
                                onSelectReferenceOption(
                                    referencePicker.relationId,
                                    referencePicker.targetFieldId,
                                    opt,
                                    referencePicker.detailId,
                                    referencePicker.detailRowIndex
                                )
                                onCloseReferencePicker()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = sp.inputShape,
                            color = sp.surfaceContainerColor
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = opt.label.ifBlank { opt.id },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = sp.onSurfaceColor,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = sp.onSurfaceVariantColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (referencePicker.options.isNotEmpty()) {
                        item(key = "ref-load-more") {
                            PaginationListFooter(
                                loadedCount = referencePicker.options.size,
                                totalCount = referencePicker.total,
                                hasMore = referencePicker.hasMore,
                                loadingMore = referencePicker.loadingMore,
                                errorMessage = referencePicker.loadMoreError,
                                onLoadMore = onLoadMoreReferences
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Platform Identity Directory Picker Sheet (`USER`, `ROLE`, `ORGANIZATION`, `TENANT`)
    if (identityPicker != null) {
        val pickerDetailId = identityPicker.detailId
        val pickerDetailRowIdx = identityPicker.detailRowIndex
        val currentEl = if (pickerDetailId != null && pickerDetailRowIdx != null) {
            editor.detailRows[pickerDetailId]?.getOrNull(pickerDetailRowIdx)?.values?.get(identityPicker.targetFieldId)
        } else {
            editor.values[identityPicker.targetFieldId]
        }
        val initialIds = remember(identityPicker.targetFieldId, currentEl) {
            IdentityDirectoryCodec.parseIds(currentEl, identityPicker.multiple)
        }
        IdentityPickerBottomSheet(
            pickerState = identityPicker,
            initialSelectedIds = initialIds,
            resolvedLabels = resolvedIdentityLabels,
            imageUrlResolver = imageUrlResolver,
            authHeadersProvider = authHeadersProvider,
            onSearch = { kw, parentOrgId, crumb ->
                onOpenIdentitySearch(
                    identityPicker.kind,
                    identityPicker.targetFieldId,
                    kw,
                    identityPicker.multiple,
                    identityPicker.directory,
                    identityPicker.excludeAdminRoles,
                    pickerDetailId,
                    pickerDetailRowIdx,
                    parentOrgId,
                    crumb
                )
            },
            onConfirm = { chosen ->
                onCacheIdentityLabels(identityPicker.kind, chosen.associate { it.id to it.label })
                val encoded = IdentityDirectoryCodec.encodeIds(chosen.map { it.id }, identityPicker.multiple)
                val displayLbl = chosen.joinToString("、") { it.label }.takeIf { it.isNotBlank() }
                if (pickerDetailId != null && pickerDetailRowIdx != null) {
                    val existing = editor.detailRows[pickerDetailId]?.getOrNull(pickerDetailRowIdx)?.values.orEmpty()
                    onUpsertDetailRow(pickerDetailId, pickerDetailRowIdx, existing + (identityPicker.targetFieldId to encoded))
                } else {
                    onUpdateField(identityPicker.targetFieldId, encoded, displayLbl)
                }
            },
            onDismiss = onCloseIdentityPicker
        )
    }

    // Reference Mapping Confirmation Dialog
    editor.pendingMapping?.let { pending ->
        ReferenceMappingConfirmDialog(
            pending = pending,
            onConfirm = { selectedIds -> onConfirmReferenceMapping(pending, selectedIds) },
            onDismiss = onDismissReferenceMapping
        )
    }

    // Handwritten Signature Pad Sheet
    activeSignatureRequest?.let { (sigFieldId, onUploaded) ->
        SignaturePadSheet(
            onDismiss = { activeSignatureRequest = null },
            onConfirmPngBytes = { pngBytes ->
                activeSignatureRequest = null
                onUploadSignature(sigFieldId, pngBytes, onUploaded)
            }
        )
    }

    // Full-screen Pinch-to-Zoom Image Attachment Preview
    activeImagePreview?.let { (imgTitle, imgUrl, onDl) ->
        ImagePreviewDialog(
            title = imgTitle,
            rawImageUrl = imgUrl,
            imageUrlResolver = imageUrlResolver,
            authHeadersProvider = authHeadersProvider,
            onDownloadOpen = onDl,
            onDismiss = { activeImagePreview = null }
        )
    }

    // Embedded `field.invoice@1` Wallet Picker & Split Preview Sheet
    activeInvoicePicker?.let { req ->
        InvoicePickerSheet(
            title = req.title,
            invoiceState = invoiceState,
            config = req.config,
            initialPayload = req.initialPayload,
            onLoadWallet = onLoadInvoiceWallet,
            onLoadMoreWallet = onLoadMoreInvoiceWallet,
            onImportInvoiceFile = onImportInvoiceFile,
            onCaptureInvoicePhoto = onCaptureInvoicePhoto,
            onPreviewSplit = onPreviewInvoiceSplit,
            onClearPreview = onClearInvoicePreview,
            onConfirm = { payload ->
                activeInvoicePicker = null
                onApplyInvoiceSelection(req.fieldId, payload, req.component, req.detailId, req.detailRowIndex)
            },
            onDismiss = { activeInvoicePicker = null }
        )
    }
    }
}

/**
 * Full-screen read-only drill-through record viewer supporting recursive reference jumps and
 * inverse/collection related records navigation (mirrors PC Web `ReferencePage.tsx`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrillThroughRecordScreen(
    frame: DrillThroughFrame,
    depth: Int,
    imageUrlResolver: (String) -> String?,
    authHeadersProvider: suspend () -> Map<String, String>,
    onBack: () -> Unit,
    onOpenReferenceDetail: (relationId: String, recordId: String) -> Unit,
    onDownloadOpenAttachment: (FormAttachmentItem) -> Unit,
    onSelectRelatedTab: (String) -> Unit,
    onLoadMoreRelatedTab: (String) -> Unit = {},
    onOpenRelatedRecord: (ApplicationFormRuntimeView, ApplicationFormRecordView) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val canvasBlocks = remember(frame.renderItems) { groupRenderItemsIntoBlocks(frame.renderItems) }
    var activeDrillImagePreview by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }
    val drillEnhancementCallbacks = remember {
        FormEnhancementCallbacks(
            onPreviewImage = { title, url, dl -> activeDrillImagePreview = Triple(title, url, dl) }
        )
    }

    CompositionLocalProvider(LocalFormEnhancementCallbacks provides drillEnhancementCallbacks) {
    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = frame.title.ifBlank { tr.formViewTitle },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = frame.descriptor.formName.ifBlank { frame.descriptor.pageName } +
                                    if (depth > 1) " · #$depth" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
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
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(canvasBlocks, key = { it.key }) { block ->
                RenderFormCanvasBlock(
                    block = block,
                    document = frame.descriptor.document,
                    readOnlyView = true,
                    values = frame.values,
                    detailRows = frame.detailRows,
                    valueLabels = frame.valueLabels.ifEmpty {
                        frame.record.valueLabels.mapValues { it.value.label.orEmpty() }
                    },
                    referenceSnapshots = frame.record.referenceSnapshots,
                    resolvedReferenceLabels = frame.resolvedReferenceLabels,
                    drillThroughFlags = frame.drillThroughFlags,
                    resolvedIdentityLabels = frame.resolvedIdentityLabels,
                    validationIssues = emptyList(),
                    uploadingAttachmentFieldId = null,
                    imageUrlResolver = imageUrlResolver,
                    authHeadersProvider = authHeadersProvider,
                    onUpdateField = { _, _, _ -> },
                    onOpenChoicePicker = {},
                    onOpenDateTimePicker = {},
                    onOpenCascaderPicker = {},
                    onOpenTransferPicker = {},
                    onOpenSchedulePicker = {},
                    onOpenReferenceSearch = { _, _ -> },
                    onRefreshReferenceMapping = { _, _, _, _ -> },
                    onOpenReferenceDetail = onOpenReferenceDetail,
                    onOpenIdentitySearch = { _, _, _, _, _ -> },
                    onPickAttachmentFile = { _, _ -> },
                    onCaptureAttachmentPhoto = { _, _, _ -> },
                    onDownloadOpenAttachment = onDownloadOpenAttachment,
                    onCaptureLocation = {},
                    onAddDetailRow = {},
                    onEditDetailRow = { _, _ -> },
                    onRemoveDetailRow = { _, _ -> },
                    onInvokeAction = {}
                )
            }
            item(key = "drill-metadata") {
                RecordSystemMetadataCard(
                    systemValues = frame.record.systemValues.toMap(),
                    systemLabels = frame.record.systemLabels
                )
            }
            if (frame.relatedTabs.isNotEmpty()) {
                item(key = "drill-related") {
                    RelatedRecordsSection(
                        tabs = frame.relatedTabs,
                        onSelectTab = onSelectRelatedTab,
                        onLoadMoreTab = onLoadMoreRelatedTab,
                        onOpenRelatedRecord = onOpenRelatedRecord
                    )
                }
            }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
    }
    activeDrillImagePreview?.let { (imgTitle, imgUrl, onDl) ->
        ImagePreviewDialog(
            title = imgTitle,
            rawImageUrl = imgUrl,
            imageUrlResolver = imageUrlResolver,
            authHeadersProvider = authHeadersProvider,
            onDownloadOpen = onDl,
            onDismiss = { activeDrillImagePreview = null }
        )
    }
    }
}

@Composable
private fun RenderFormCanvasBlock(
    block: FormCanvasBlock,
    document: ApplicationFormRuntimeDocument,
    readOnlyView: Boolean,
    values: Map<String, JsonElement?>,
    detailRows: Map<String, List<FormDetailRow>>,
    valueLabels: Map<String, String>,
    referenceSnapshots: List<FormReferenceSnapshot>,
    resolvedReferenceLabels: Map<String, String>,
    drillThroughFlags: Map<String, Boolean>,
    resolvedIdentityLabels: Map<String, String>,
    validationIssues: List<org.simplepoint.mobile.form.FormValidationIssue>,
    uploadingAttachmentFieldId: String?,
    imageUrlResolver: (String) -> String?,
    authHeadersProvider: suspend () -> Map<String, String>,
    onUpdateField: (String, JsonElement?, String?) -> Unit,
    onOpenChoicePicker: (ChoicePickerRequest) -> Unit,
    onOpenDateTimePicker: (DateTimePickerRequest) -> Unit,
    onOpenCascaderPicker: (CascaderPickerRequest) -> Unit,
    onOpenTransferPicker: (TransferPickerRequest) -> Unit,
    onOpenSchedulePicker: (SchedulePickerRequest) -> Unit,
    onOpenReferenceSearch: (String, String) -> Unit,
    onRefreshReferenceMapping: (String, String, String?, String?) -> Unit,
    onOpenReferenceDetail: (String, String) -> Unit,
    onOpenIdentitySearch: (IdentityDirectoryKind, String, Boolean, String?, Boolean) -> Unit,
    onPickAttachmentFile: (String, (FormAttachmentItem) -> Unit) -> Unit,
    onCaptureAttachmentPhoto: (String, String?, (FormAttachmentItem) -> Unit) -> Unit,
    onDownloadOpenAttachment: (FormAttachmentItem) -> Unit,
    onCaptureLocation: (String) -> Unit,
    onAddDetailRow: (ApplicationFormRuntimeDetailDefinition) -> Unit,
    onEditDetailRow: (ApplicationFormRuntimeDetailDefinition, Int) -> Unit,
    onRemoveDetailRow: (String, Int) -> Unit,
    onInvokeAction: (MobileRenderItem.ActionItem) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    when (block) {
        is FormCanvasBlock.SectionCard -> {
            SimplePointCard {
                if (!block.title.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(15.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(sp.primaryColor)
                        )
                        Text(
                            text = block.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = sp.onSurfaceColor
                        )
                    }
                    if (!block.description.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = block.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = sp.onSurfaceVariantColor
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = sp.outlineVariantColor,
                        thickness = 0.5.dp
                    )
                }

                block.items.forEachIndexed { idx, item ->
                    if (idx > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = sp.outlineVariantColor,
                            thickness = 0.5.dp
                        )
                    }
                    RenderSectionItem(
                        item = item,
                        readOnlyView = readOnlyView,
                        values = values,
                        valueLabels = valueLabels,
                        referenceSnapshots = referenceSnapshots,
                        resolvedReferenceLabels = resolvedReferenceLabels,
                        drillThroughFlags = drillThroughFlags,
                        resolvedIdentityLabels = resolvedIdentityLabels,
                        validationIssues = validationIssues,
                        uploadingAttachmentFieldId = uploadingAttachmentFieldId,
                        imageUrlResolver = imageUrlResolver,
                        authHeadersProvider = authHeadersProvider,
                        onUpdateField = onUpdateField,
                        onOpenChoicePicker = onOpenChoicePicker,
                        onOpenDateTimePicker = onOpenDateTimePicker,
                        onOpenCascaderPicker = onOpenCascaderPicker,
                        onOpenTransferPicker = onOpenTransferPicker,
                        onOpenSchedulePicker = onOpenSchedulePicker,
                        onOpenReferenceSearch = onOpenReferenceSearch,
                        onRefreshReferenceMapping = onRefreshReferenceMapping,
                        onOpenReferenceDetail = onOpenReferenceDetail,
                        onOpenIdentitySearch = onOpenIdentitySearch,
                        onPickAttachmentFile = onPickAttachmentFile,
                        onCaptureAttachmentPhoto = onCaptureAttachmentPhoto,
                        onDownloadOpenAttachment = onDownloadOpenAttachment,
                        onCaptureLocation = onCaptureLocation,
                        onInvokeAction = onInvokeAction
                    )
                }
            }
        }

        is FormCanvasBlock.Standalone -> {
            when (val item = block.item) {
                is MobileRenderItem.MatrixContainer -> {
                    SimplePointCard {
                        val matrixTitle = item.title
                        if (!matrixTitle.isNullOrBlank()) {
                            Text(
                                text = matrixTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceColor
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        // Match PC Web 390px preview: bordered grid cells (cap 2 columns per row on phone for comfortable legibility)
                        val visualCols = item.columns.coerceIn(1, 2)
                        val rows = item.cells.chunked(visualCols)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { rowCells ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowCells.forEach { cellItems ->
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                            shape = RoundedCornerShape(8.dp),
                                            color = sp.surfaceColor,
                                            border = BorderStroke(1.dp, sp.outlineVariantColor)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                cellItems.forEach { cellChild ->
                                                    RenderSectionItem(
                                                        item = cellChild,
                                                        readOnlyView = readOnlyView,
                                                        values = values,
                                                        valueLabels = valueLabels,
                                                        referenceSnapshots = referenceSnapshots,
                                                        resolvedReferenceLabels = resolvedReferenceLabels,
                                                        drillThroughFlags = drillThroughFlags,
                                                        resolvedIdentityLabels = resolvedIdentityLabels,
                                                        validationIssues = validationIssues,
                                                        uploadingAttachmentFieldId = uploadingAttachmentFieldId,
                                                        imageUrlResolver = imageUrlResolver,
                                                        authHeadersProvider = authHeadersProvider,
                                                        onUpdateField = onUpdateField,
                                                        onOpenChoicePicker = onOpenChoicePicker,
                                                        onOpenDateTimePicker = onOpenDateTimePicker,
                                                        onOpenCascaderPicker = onOpenCascaderPicker,
                                                        onOpenTransferPicker = onOpenTransferPicker,
                                                        onOpenSchedulePicker = onOpenSchedulePicker,
                                                        onOpenReferenceSearch = onOpenReferenceSearch,
                                                        onRefreshReferenceMapping = onRefreshReferenceMapping,
                                                        onOpenReferenceDetail = onOpenReferenceDetail,
                                                        onOpenIdentitySearch = onOpenIdentitySearch,
                                                        onPickAttachmentFile = onPickAttachmentFile,
                                                        onCaptureAttachmentPhoto = onCaptureAttachmentPhoto,
                                                        onDownloadOpenAttachment = onDownloadOpenAttachment,
                                                        onCaptureLocation = onCaptureLocation,
                                                        onInvokeAction = onInvokeAction
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    repeat(visualCols - rowCells.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                is MobileRenderItem.TabBar -> {
                    var selectedIdx by remember(item.key) { mutableIntStateOf(0) }
                    val errorFieldIds = remember(validationIssues) { validationIssues.map { it.targetId }.toSet() }
                    LaunchedEffect(errorFieldIds) {
                        if (errorFieldIds.isNotEmpty()) {
                            val errTab = item.tabs.indexOfFirst { pane ->
                                pane.items.any { it is MobileRenderItem.FieldItem && it.field.fieldId in errorFieldIds }
                            }
                            if (errTab >= 0) selectedIdx = errTab
                        }
                    }
                    val safeIdx = selectedIdx.coerceIn(0, (item.tabs.size - 1).coerceAtLeast(0))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = sp.cardShape,
                            color = sp.surfaceColor,
                            border = BorderStroke(1.dp, sp.outlineVariantColor)
                        ) {
                            ScrollableTabRow(
                                selectedTabIndex = safeIdx,
                                containerColor = sp.surfaceColor,
                                edgePadding = 8.dp
                            ) {
                                item.tabs.forEachIndexed { idx, pane ->
                                    val hasError = pane.items.any { it is MobileRenderItem.FieldItem && it.field.fieldId in errorFieldIds }
                                    Tab(
                                        selected = idx == safeIdx,
                                        onClick = { selectedIdx = idx },
                                        text = {
                                            Text(
                                                text = if (hasError) "${pane.title} •" else pane.title,
                                                color = if (hasError) Color(sp.colors.error) else Color.Unspecified,
                                                fontWeight = if (idx == safeIdx) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        }
                                    )
                                }
                            }
                        }
                        val paneItems = item.tabs.getOrNull(safeIdx)?.items.orEmpty()
                        if (paneItems.isNotEmpty()) {
                            val paneBlocks = remember(paneItems) { groupRenderItemsIntoBlocks(paneItems) }
                            paneBlocks.forEach { paneBlock ->
                                RenderFormCanvasBlock(
                                    block = paneBlock,
                                    document = document,
                                    readOnlyView = readOnlyView,
                                    values = values,
                                    detailRows = detailRows,
                                    valueLabels = valueLabels,
                                    referenceSnapshots = referenceSnapshots,
                                    resolvedReferenceLabels = resolvedReferenceLabels,
                                    drillThroughFlags = drillThroughFlags,
                                    resolvedIdentityLabels = resolvedIdentityLabels,
                                    validationIssues = validationIssues,
                                    uploadingAttachmentFieldId = uploadingAttachmentFieldId,
                                    imageUrlResolver = imageUrlResolver,
                                    authHeadersProvider = authHeadersProvider,
                                    onUpdateField = onUpdateField,
                                    onOpenChoicePicker = onOpenChoicePicker,
                                    onOpenDateTimePicker = onOpenDateTimePicker,
                                    onOpenCascaderPicker = onOpenCascaderPicker,
                                    onOpenTransferPicker = onOpenTransferPicker,
                                    onOpenSchedulePicker = onOpenSchedulePicker,
                                    onOpenReferenceSearch = onOpenReferenceSearch,
                                    onRefreshReferenceMapping = onRefreshReferenceMapping,
                                    onOpenReferenceDetail = onOpenReferenceDetail,
                                    onOpenIdentitySearch = onOpenIdentitySearch,
                                    onPickAttachmentFile = onPickAttachmentFile,
                                    onCaptureAttachmentPhoto = onCaptureAttachmentPhoto,
                                    onDownloadOpenAttachment = onDownloadOpenAttachment,
                                    onCaptureLocation = onCaptureLocation,
                                    onAddDetailRow = onAddDetailRow,
                                    onEditDetailRow = onEditDetailRow,
                                    onRemoveDetailRow = onRemoveDetailRow,
                                    onInvokeAction = onInvokeAction
                                )
                            }
                        }
                    }
                }

                is MobileRenderItem.DetailTableItem -> {
                    DetailTableCard(
                        item = item,
                        rows = detailRows[item.detail.detailId].orEmpty(),
                        referenceSnapshots = referenceSnapshots,
                        resolvedReferenceLabels = resolvedReferenceLabels,
                        drillThroughFlags = drillThroughFlags,
                        resolvedIdentityLabels = resolvedIdentityLabels,
                        onAddRow = { onAddDetailRow(item.detail) },
                        onEditRow = { idx -> onEditDetailRow(item.detail, idx) },
                        onRemoveRow = { idx -> onRemoveDetailRow(item.detail.detailId, idx) },
                        onOpenReferenceDetail = onOpenReferenceDetail
                    )
                }

                else -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RenderSectionItem(
    item: MobileRenderItem,
    readOnlyView: Boolean,
    values: Map<String, JsonElement?>,
    valueLabels: Map<String, String>,
    referenceSnapshots: List<FormReferenceSnapshot>,
    resolvedReferenceLabels: Map<String, String>,
    drillThroughFlags: Map<String, Boolean>,
    resolvedIdentityLabels: Map<String, String>,
    validationIssues: List<org.simplepoint.mobile.form.FormValidationIssue>,
    uploadingAttachmentFieldId: String?,
    imageUrlResolver: (String) -> String?,
    authHeadersProvider: suspend () -> Map<String, String>,
    onUpdateField: (String, JsonElement?, String?) -> Unit,
    onOpenChoicePicker: (ChoicePickerRequest) -> Unit,
    onOpenDateTimePicker: (DateTimePickerRequest) -> Unit,
    onOpenCascaderPicker: (CascaderPickerRequest) -> Unit,
    onOpenTransferPicker: (TransferPickerRequest) -> Unit,
    onOpenSchedulePicker: (SchedulePickerRequest) -> Unit,
    onOpenReferenceSearch: (String, String) -> Unit,
    onRefreshReferenceMapping: (String, String, String?, String?) -> Unit,
    onOpenReferenceDetail: (String, String) -> Unit,
    onOpenIdentitySearch: (IdentityDirectoryKind, String, Boolean, String?, Boolean) -> Unit,
    onPickAttachmentFile: (String, (FormAttachmentItem) -> Unit) -> Unit,
    onCaptureAttachmentPhoto: (String, String?, (FormAttachmentItem) -> Unit) -> Unit,
    onDownloadOpenAttachment: (FormAttachmentItem) -> Unit,
    onCaptureLocation: (String) -> Unit,
    onInvokeAction: (MobileRenderItem.ActionItem) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current

    when (item) {
        is MobileRenderItem.ActionItem -> {
            val actionType = item.component.componentType
            val defaultLabel = when (actionType) {
                "action.open-dialog" -> tr.formActionOpenDialog
                "action.open-drawer" -> tr.formActionOpenDrawer
                "action.reset" -> tr.formActionReset
                "action.apply" -> tr.formActionApply
                "action.close" -> tr.formActionClose
                "action.submit" -> tr.formSubmitButton
                else -> tr.formSaveDraftButton
            }
            val label = item.component.localizedLabel(tr.locale).ifBlank { defaultLabel }
            val isPrimary = actionType == "action.submit" || actionType == "action.apply"
            if (isPrimary) {
                Button(
                    onClick = { onInvokeAction(item) },
                    enabled = item.enabled,
                    shape = sp.buttonShape,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(label, fontWeight = FontWeight.SemiBold) }
            } else {
                OutlinedButton(
                    onClick = { onInvokeAction(item) },
                    enabled = item.enabled,
                    shape = sp.buttonShape,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(label, fontWeight = FontWeight.Medium) }
            }
        }

        is MobileRenderItem.DisplayItem -> {
            when (item.component.componentType) {
                "display.divider" -> {
                    val label = item.component.localizedLabel(tr.locale)
                    if (label.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceVariantColor
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f), color = sp.outlineVariantColor)
                        }
                    } else {
                        HorizontalDivider(color = sp.outlineVariantColor)
                    }
                }
                "display.alert" -> {
                    val severity = item.component.properties["severity"]?.value
                        ?: item.component.properties["type"]?.value
                        ?: "info"
                    val tone = SimplePointDesignSystem.statusTone(severity)
                    val title = item.component.localizedLabel(tr.locale)
                    val desc = item.component.properties["text"]?.value
                        ?: item.component.description
                        ?: item.component.properties["content"]?.value
                        ?: ""
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(sp.surfaceContainerColor)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SimplePointStatusBadge(label = title.ifBlank { severity.uppercase() }, tone = tone)
                        if (desc.isNotBlank()) {
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                "display.progress" -> {
                    val rawPct = item.component.properties["percent"]?.value?.toFloatOrNull() ?: 0f
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.component.localizedLabel(tr.locale),
                                style = MaterialTheme.typography.labelMedium,
                                color = sp.onSurfaceVariantColor
                            )
                            Text(
                                text = "${rawPct.toInt().coerceIn(0, 100)}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.primaryColor
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (rawPct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = sp.primaryColor
                        )
                    }
                }
                "display.image" -> {
                    val url = item.safeUrl.orEmpty()
                    val heightDp = (item.component.properties["height"]?.value?.toIntOrNull() ?: 180).coerceIn(80, 320).dp
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val lbl = item.component.localizedLabel(tr.locale)
                        if (lbl.isNotBlank()) {
                            Text(lbl, style = MaterialTheme.typography.labelMedium, color = sp.onSurfaceVariantColor)
                        }
                        if (url.isNotBlank()) {
                            AuthenticatedRemoteImage(
                                rawUrl = url,
                                imageUrlResolver = imageUrlResolver,
                                authHeadersProvider = authHeadersProvider,
                                height = heightDp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                "display.icon" -> {
                    val iconName = item.component.properties["icon"]?.value ?: "InfoCircleOutlined"
                    val sizeDp = (item.component.properties["size"]?.value?.toIntOrNull() ?: 24).coerceIn(16, 64).dp
                    val visual = SimplePointAppIcons.resolve(iconName, item.component.label.orEmpty(), item.key)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = visual.icon,
                            contentDescription = item.component.label,
                            tint = sp.primaryColor,
                            modifier = Modifier.size(sizeDp)
                        )
                        item.component.localizedLabel(tr.locale).takeIf { it.isNotBlank() }?.let { lbl ->
                            Text(lbl, style = MaterialTheme.typography.bodyMedium, color = sp.onSurfaceColor)
                        }
                    }
                }
                "display.markdown" -> {
                    Text(
                        text = item.safeMarkdownText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceColor
                    )
                }
                else -> {
                    val heading = item.component.localizedLabel(tr.locale)
                    val body = item.component.description ?: item.component.properties["text"]?.value.orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (heading.isNotBlank()) {
                            Text(
                                text = heading,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceColor
                            )
                        }
                        if (body.isNotBlank()) {
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
            }
        }

        is MobileRenderItem.FieldItem -> {
            val field = item.field
            val comp = item.component
            val policy = item.policy
            val rawEl = values[field.fieldId]
            val rawStr = (rawEl as? JsonPrimitive)?.contentOrNull.orEmpty()
            val localizedFieldLabel = comp.localizedLabel(tr.locale).ifBlank { field.localizedLabel(tr.locale) }
            val fieldIssue = validationIssues.firstOrNull { it.targetId == field.fieldId }
            val isReadOnly = readOnlyView || !policy.writable
            val identityKind = IdentityDirectoryCodec.kindForComponent(comp.componentType)
            val isAttachment = comp.componentType == "field.attachment"
            val isLocation = comp.componentType == "field.location"
            val isSerial = comp.componentType == "field.serial-number" || field.generatedSerialNumber == true

            // Scannable Read-Only Mode for scalar, reference, identity, choice, cascader, transfer, rating, schedule fields
            if (isReadOnly && !isAttachment && !isLocation && !isSerial) {
                val relId = field.reference?.relationId
                val canDrill = !relId.isNullOrBlank() && rawStr.isNotBlank() && rawStr != "***" &&
                    (drillThroughFlags["$relId:$rawStr"] == true ||
                        drillThroughFlags["$relId:${rawStr.lowercase()}"] == true ||
                        field.reference?.allowDrillThrough == true)
                val resolvedDisplay = if (!relId.isNullOrBlank()) {
                    resolveReferenceDisplayName(
                        relationId = relId,
                        targetId = rawStr,
                        detailId = null,
                        snapshots = referenceSnapshots,
                        resolvedReferenceLabels = resolvedReferenceLabels,
                        fallbackLabel = valueLabels[field.fieldId]
                    )
                } else {
                    MobileFormLayoutFlattener.formatFieldValueForDisplay(
                        field = field,
                        raw = rawEl,
                        component = comp,
                        valueLabel = valueLabels[field.fieldId],
                        resolvedReferenceLabels = resolvedReferenceLabels,
                        resolvedIdentityLabels = resolvedIdentityLabels,
                        locale = tr.locale
                    )
                }
                ReadOnlyFieldRow(
                    label = localizedFieldLabel,
                    showLock = !readOnlyView && !policy.writable,
                    systemBadge = when {
                        field.calculated == true -> tr.formCalculatedAutoBadge
                        field.referenceValueMode == "LIVE" -> tr.formLiveReferenceBadge
                        else -> null
                    },
                    component = comp,
                    rawEl = rawEl,
                    rawStr = rawStr,
                    displayValue = resolvedDisplay,
                    onDrillThrough = relId?.takeIf { canDrill }?.let { targetRel ->
                        { onOpenReferenceDetail(targetRel, rawStr) }
                    }
                )
                return
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (comp.componentType != "field.switch" && !isSerial) {
                    FieldLabelHeader(
                        label = localizedFieldLabel,
                        required = policy.required,
                        description = comp.description
                    )
                }

                when {
                    isSerial -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.Tag, contentDescription = null, tint = sp.onSurfaceVariantColor, modifier = Modifier.size(16.dp))
                                Text(
                                    text = localizedFieldLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = sp.onSurfaceVariantColor
                                )
                            }
                            SimplePointStatusBadge(
                                label = rawStr.ifBlank { tr.formSerialAutoBadge },
                                tone = SemanticStatusTone.INFO
                            )
                        }
                    }

                    field.reference != null || comp.componentType == "field.reference" -> {
                        val ref = field.reference
                        val relId = ref?.relationId
                        val display = if (!relId.isNullOrBlank()) {
                            resolveReferenceDisplayName(
                                relationId = relId,
                                targetId = rawStr,
                                detailId = null,
                                snapshots = referenceSnapshots,
                                resolvedReferenceLabels = resolvedReferenceLabels,
                                fallbackLabel = valueLabels[field.fieldId]
                            )
                        } else rawStr
                        val canDrill = !relId.isNullOrBlank() && rawStr.isNotBlank() && rawStr != "***" &&
                            (drillThroughFlags["$relId:$rawStr"] == true ||
                                drillThroughFlags["$relId:${rawStr.lowercase()}"] == true ||
                                ref?.allowDrillThrough == true)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                FormPickerTriggerBox(
                                    valueText = display,
                                    placeholder = comp.placeholder?.takeIf { it.isNotBlank() } ?: tr.formReferencePlaceholder,
                                    leadingIcon = Icons.Outlined.Link,
                                    enabled = policy.writable && !relId.isNullOrBlank() && ref?.searchable != false && ref?.mappingWritable != false,
                                    isError = fieldIssue != null,
                                    onClick = {
                                        if (!relId.isNullOrBlank()) onOpenReferenceSearch(relId, field.fieldId)
                                    },
                                    onClear = if (policy.writable && !policy.required && rawStr.isNotBlank() && !relId.isNullOrBlank()) {
                                        {
                                            if (ref?.hasWritableMappings() == true) {
                                                onRefreshReferenceMapping(relId, field.fieldId, null, null)
                                            } else {
                                                onUpdateField(field.fieldId, null, null)
                                            }
                                        }
                                    } else null
                                )
                            }
                            if (policy.writable && ref != null && ref.hasWritableMappings() && rawStr.isNotBlank() && !relId.isNullOrBlank()) {
                                IconButton(
                                    onClick = { onRefreshReferenceMapping(relId, field.fieldId, rawStr, display) },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Outlined.Sync, contentDescription = tr.formReferenceRefreshMapping, tint = sp.primaryColor)
                                }
                            }
                            relId?.takeIf { canDrill }?.let { targetRel ->
                                IconButton(
                                    onClick = { onOpenReferenceDetail(targetRel, rawStr) },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = tr.formReferenceDrillThrough,
                                        tint = sp.primaryColor
                                    )
                                }
                            }
                        }
                    }

                    identityKind != null -> {
                        val multiple = IdentityDirectoryCodec.isMultiple(field, comp)
                        val selectedIds = IdentityDirectoryCodec.parseIds(rawEl, multiple)
                        val dir = comp.properties["directory"]?.value
                        val excludeAdmin = comp.properties["excludeAdminRoles"]?.value != "false"
                        val display = MobileFormLayoutFlattener.formatFieldValueForDisplay(
                            field = field,
                            raw = rawEl,
                            component = comp,
                            valueLabel = valueLabels[field.fieldId],
                            resolvedIdentityLabels = resolvedIdentityLabels,
                            locale = tr.locale
                        ).takeIf { it != "—" }.orEmpty()
                        val placeholder = comp.placeholder?.takeIf { it.isNotBlank() } ?: when (identityKind) {
                            IdentityDirectoryKind.USER -> tr.formUserPlaceholder
                            IdentityDirectoryKind.ROLE -> tr.formRolePlaceholder
                            IdentityDirectoryKind.ORGANIZATION -> tr.formOrgPlaceholder
                            IdentityDirectoryKind.TENANT -> tr.formTenantPlaceholder
                        }
                        val enh = LocalFormEnhancementCallbacks.current
                        val canOpenColleagueCard = !policy.writable &&
                            identityKind == IdentityDirectoryKind.USER &&
                            selectedIds.size == 1 &&
                            enh.onOpenColleagueById != null
                        FormPickerTriggerBox(
                            valueText = display,
                            placeholder = placeholder,
                            leadingIcon = when (identityKind) {
                                IdentityDirectoryKind.USER -> Icons.Outlined.Person
                                IdentityDirectoryKind.ORGANIZATION -> Icons.Outlined.AccountTree
                                else -> Icons.Outlined.Link
                            },
                            enabled = policy.writable || canOpenColleagueCard,
                            isError = fieldIssue != null,
                            onClick = {
                                if (canOpenColleagueCard) {
                                    enh.onOpenColleagueById?.invoke(selectedIds.first())
                                } else {
                                    onOpenIdentitySearch(identityKind, field.fieldId, multiple, dir, excludeAdmin)
                                }
                            },
                            onClear = if (policy.writable && !policy.required && selectedIds.isNotEmpty()) {
                                { onUpdateField(field.fieldId, null, null) }
                            } else null
                        )
                    }

                    comp.componentType == "field.cascader" -> {
                        val options = remember(comp.properties["options"]?.value) {
                            SelectionOptionCodec.parseOptions(comp.properties["options"]?.value)
                        }
                        val keys = SelectionOptionCodec.parseSelectedKeys(rawEl)
                        val display = SelectionOptionCodec.formatPath(options, keys)
                        FormPickerTriggerBox(
                            valueText = display,
                            placeholder = comp.placeholder?.takeIf { it.isNotBlank() } ?: tr.formCascaderTitle,
                            leadingIcon = Icons.Outlined.AccountTree,
                            enabled = policy.writable && options.isNotEmpty(),
                            isError = fieldIssue != null,
                            onClick = {
                                onOpenCascaderPicker(
                                    CascaderPickerRequest(
                                        title = localizedFieldLabel,
                                        options = options,
                                        currentKeys = keys,
                                        onConfirm = { picked ->
                                            val encoded = SelectionOptionCodec.encodeSelectedKeys(picked)
                                            onUpdateField(field.fieldId, encoded, SelectionOptionCodec.formatPath(options, picked))
                                        }
                                    )
                                )
                            },
                            onClear = if (policy.writable && keys.isNotEmpty()) {
                                { onUpdateField(field.fieldId, null, null) }
                            } else null
                        )
                    }

                    comp.componentType == "field.transfer" -> {
                        val options = remember(comp.properties["options"]?.value) {
                            SelectionOptionCodec.parseOptions(comp.properties["options"]?.value)
                        }
                        val keys = SelectionOptionCodec.parseSelectedKeys(rawEl)
                        val display = SelectionOptionCodec.formatMultiple(options, keys)
                        FormPickerTriggerBox(
                            valueText = display,
                            placeholder = comp.placeholder?.takeIf { it.isNotBlank() } ?: tr.formTransferTitle,
                            leadingIcon = null,
                            enabled = policy.writable && options.isNotEmpty(),
                            isError = fieldIssue != null,
                            onClick = {
                                onOpenTransferPicker(
                                    TransferPickerRequest(
                                        title = localizedFieldLabel,
                                        options = options,
                                        currentKeys = keys,
                                        onConfirm = { picked ->
                                            val encoded = SelectionOptionCodec.encodeSelectedKeys(picked)
                                            onUpdateField(field.fieldId, encoded, SelectionOptionCodec.formatMultiple(options, picked))
                                        }
                                    )
                                )
                            },
                            onClear = if (policy.writable && keys.isNotEmpty()) {
                                { onUpdateField(field.fieldId, null, null) }
                            } else null
                        )
                    }

                    comp.componentType == "field.switch" -> {
                        val checked = (rawEl as? JsonPrimitive)?.booleanOrNull
                            ?: rawStr.equals("true", ignoreCase = true)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                FieldLabelHeader(
                                    label = localizedFieldLabel,
                                    required = policy.required,
                                    description = comp.description
                                )
                            }
                            Switch(
                                checked = checked,
                                enabled = policy.writable,
                                onCheckedChange = { onUpdateField(field.fieldId, JsonPrimitive(it), null) }
                            )
                        }
                    }

                    comp.componentType == "field.select" || field.choices.isNotEmpty() -> {
                        if (field.choices.size <= 4) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                field.choices.forEach { opt ->
                                    val selected = rawStr == opt.value
                                    FilterChip(
                                        selected = selected,
                                        enabled = policy.writable,
                                        onClick = {
                                            val typed = FormValueCodec.typedChoiceElement(field.type, opt.value)
                                            onUpdateField(field.fieldId, typed, opt.localizedLabel(tr.locale))
                                        },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                        } else null,
                                        label = { Text(opt.localizedLabel(tr.locale)) }
                                    )
                                }
                            }
                        } else {
                            val selectedLabel = field.choices
                                .firstOrNull { it.value == rawStr }
                                ?.localizedLabel(tr.locale)
                                ?: valueLabels[field.fieldId]
                                ?: rawStr
                            FormPickerTriggerBox(
                                valueText = selectedLabel,
                                placeholder = comp.placeholder?.takeIf { it.isNotBlank() } ?: tr.formSelectPlaceholder,
                                leadingIcon = null,
                                enabled = policy.writable,
                                isError = fieldIssue != null,
                                onClick = {
                                    onOpenChoicePicker(
                                        ChoicePickerRequest(
                                            fieldId = field.fieldId,
                                            title = localizedFieldLabel,
                                            selectedValue = rawStr,
                                            choices = field.choices,
                                            onSelect = { opt ->
                                                val typed = FormValueCodec.typedChoiceElement(field.type, opt.value)
                                                onUpdateField(field.fieldId, typed, opt.localizedLabel(tr.locale))
                                            }
                                        )
                                    )
                                },
                                onClear = if (policy.writable && !policy.required && rawStr.isNotBlank()) {
                                    { onUpdateField(field.fieldId, null, null) }
                                } else null
                            )
                        }
                    }

                    comp.componentType in setOf("field.date", "field.time", "field.datetime") -> {
                        val pickerMode = when (comp.componentType) {
                            "field.date" -> DateTimePickerRequest.PickerMode.DATE
                            "field.time" -> DateTimePickerRequest.PickerMode.TIME
                            else -> DateTimePickerRequest.PickerMode.DATETIME
                        }
                        val formattedDisplay = when (pickerMode) {
                            DateTimePickerRequest.PickerMode.DATE -> TemporalFormatter.formatCalendarDate(rawStr)
                            DateTimePickerRequest.PickerMode.TIME -> TemporalFormatter.formatCivilTime(rawStr)
                            DateTimePickerRequest.PickerMode.DATETIME -> TemporalFormatter.formatInstant(rawStr)
                        }
                        FormPickerTriggerBox(
                            valueText = formattedDisplay,
                            placeholder = when (pickerMode) {
                                DateTimePickerRequest.PickerMode.DATE -> tr.formDatePlaceholder
                                DateTimePickerRequest.PickerMode.TIME -> tr.formTimePlaceholder
                                DateTimePickerRequest.PickerMode.DATETIME -> tr.formDateTimePlaceholder
                            },
                            leadingIcon = if (pickerMode == DateTimePickerRequest.PickerMode.TIME) {
                                Icons.Outlined.Schedule
                            } else {
                                Icons.Outlined.CalendarMonth
                            },
                            enabled = policy.writable,
                            isError = fieldIssue != null,
                            onClick = {
                                onOpenDateTimePicker(
                                    DateTimePickerRequest(
                                        title = localizedFieldLabel,
                                        mode = pickerMode,
                                        currentValue = rawStr,
                                        onPicked = { picked -> onUpdateField(field.fieldId, JsonPrimitive(picked), null) }
                                    )
                                )
                            },
                            onClear = if (policy.writable && rawStr.isNotBlank()) {
                                { onUpdateField(field.fieldId, null, null) }
                            } else null
                        )
                    }

                    comp.componentType == "field.rating" -> {
                        val maxStars = comp.properties["count"]?.value?.toIntOrNull()?.coerceIn(1, 10) ?: 5
                        val rating = rawStr.toIntOrNull()?.coerceIn(0, maxStars) ?: 0
                        FlowRow(
                            verticalArrangement = Arrangement.Center,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            for (star in 1..maxStars) {
                                IconButton(
                                    onClick = {
                                        if (policy.writable) {
                                            val next = if (star == rating) 0 else star
                                            val valueEl = if (field.type == FormFieldType.INT32) JsonPrimitive(next) else JsonPrimitive(next.toString())
                                            onUpdateField(field.fieldId, valueEl, null)
                                        }
                                    },
                                    enabled = policy.writable,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (star <= rating) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                        contentDescription = "$star",
                                        tint = if (star <= rating) Color(0xFFF59E0B) else sp.onSurfaceVariantColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            if (rating > 0) {
                                Text(
                                    text = "$rating / $maxStars",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = sp.onSurfaceVariantColor,
                                    modifier = Modifier.padding(start = 6.dp, top = 8.dp)
                                )
                            }
                        }
                    }

                    isLocation -> {
                        val fix = GeoCoordinateMath.parseFieldLocationJson(rawEl)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = sp.inputShape,
                            color = sp.surfaceContainerColor,
                            border = BorderStroke(1.dp, sp.outlineVariantColor)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    if (fix != null) {
                                        Text(
                                            text = fix.poiName ?: fix.address
                                                ?: String.format(Locale.US, "%.5f, %.5f", fix.latitude, fix.longitude),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = sp.onSurfaceColor
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            SimplePointStatusBadge(
                                                label = "${fix.coordinateSystem.name} · ±${fix.accuracyMeters.toInt()}m",
                                                tone = SemanticStatusTone.INFO
                                            )
                                            if (fix.isMockDetected) {
                                                SimplePointStatusBadge(
                                                    label = tr.formLocationMockBadge,
                                                    tone = SemanticStatusTone.DANGER
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = tr.formLocationHint,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = sp.onSurfaceVariantColor
                                        )
                                    }
                                }
                                if (policy.writable) {
                                    OutlinedButton(
                                        onClick = { onCaptureLocation(field.fieldId) },
                                        shape = sp.buttonShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (fix == null) tr.formLocationCapture else tr.formLocationRelocate,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    isAttachment -> {
                        val files = FormAttachmentCodec.parse(rawEl)
                        val captureOnly = comp.properties["captureOnly"]?.value?.equals("true", ignoreCase = true) == true
                        val watermark = comp.properties["watermarkPolicy"]?.value?.takeIf {
                            it.isNotBlank() && !it.equals("NONE", ignoreCase = true)
                        }
                        val isUploading = uploadingAttachmentFieldId == field.fieldId

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (captureOnly || watermark != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (captureOnly) {
                                        SimplePointStatusBadge(label = tr.formAttachmentCaptureOnly, tone = SemanticStatusTone.WARNING)
                                    }
                                    if (watermark != null) {
                                        SimplePointStatusBadge(
                                            label = "${tr.formAttachmentWatermarkPrefix}$watermark",
                                            tone = SemanticStatusTone.INFO
                                        )
                                    }
                                }
                            }
                            val enh = LocalFormEnhancementCallbacks.current
                            if (policy.writable && files.size < FormAttachmentCodec.MAX_FILES) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!captureOnly) {
                                        OutlinedButton(
                                            onClick = {
                                                onPickAttachmentFile(field.fieldId) { uploaded ->
                                                    val updated = files + uploaded
                                                    onUpdateField(field.fieldId, FormAttachmentCodec.encode(updated), null)
                                                }
                                            },
                                            enabled = !isUploading,
                                            shape = sp.buttonShape,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isUploading) tr.formAttachmentUploading else tr.formAttachmentUploadFile, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onCaptureAttachmentPhoto(field.fieldId, watermark) { uploaded ->
                                                val updated = files + uploaded
                                                onUpdateField(field.fieldId, FormAttachmentCodec.encode(updated), null)
                                            }
                                        },
                                        enabled = !isUploading,
                                        shape = sp.buttonShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr.formAttachmentTakePhoto, style = MaterialTheme.typography.labelMedium)
                                    }
                                    if (!captureOnly && enh.onRequestSignature != null) {
                                        OutlinedButton(
                                            onClick = {
                                                enh.onRequestSignature.invoke(field.fieldId) { uploaded ->
                                                    val updated = files + uploaded
                                                    onUpdateField(field.fieldId, FormAttachmentCodec.encode(updated), null)
                                                }
                                            },
                                            enabled = !isUploading,
                                            shape = sp.buttonShape,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Icon(Icons.Outlined.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(tr.formSignatureAction, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                            if (files.isEmpty()) {
                                Text(
                                    text = tr.formAttachmentEmpty,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceVariantColor
                                )
                            } else {
                                files.forEach { file ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = sp.surfaceContainerColor,
                                        border = BorderStroke(1.dp, sp.outlineVariantColor)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (FormAttachmentCodec.isImageFileName(file.name) && enh.onPreviewImage != null) {
                                                        enh.onPreviewImage.invoke(
                                                            file.name,
                                                            "/common/object-storage/images/${file.id}?w=512"
                                                        ) { onDownloadOpenAttachment(file) }
                                                    } else {
                                                        onDownloadOpenAttachment(file)
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            if (FormAttachmentCodec.isImageFileName(file.name)) {
                                                AuthenticatedRemoteImage(
                                                    rawUrl = "/common/object-storage/images/${file.id}?w=128",
                                                    imageUrlResolver = imageUrlResolver,
                                                    authHeadersProvider = authHeadersProvider,
                                                    height = 44.dp,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.width(44.dp)
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Outlined.AttachFile,
                                                    contentDescription = null,
                                                    tint = sp.primaryColor,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = file.name,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = sp.onSurfaceColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = FormAttachmentCodec.formatSize(file.size),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = sp.onSurfaceVariantColor
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDownloadOpenAttachment(file) },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Download,
                                                    contentDescription = tr.formAttachmentDownloadOpen,
                                                    tint = sp.primaryColor,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            if (policy.writable) {
                                                IconButton(
                                                    onClick = {
                                                        val remaining = files.filterNot { it.id == file.id }
                                                        onUpdateField(field.fieldId, FormAttachmentCodec.encode(remaining), null)
                                                    },
                                                    modifier = Modifier.size(34.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.DeleteOutline,
                                                        contentDescription = tr.delete,
                                                        tint = Color(sp.colors.error),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    comp.componentType == "field.schedule-rule" -> {
                        val parsedRule = ScheduleRuleCodec.parse(rawEl)
                        val summary = ScheduleRuleCodec.formatSummary(rawEl, tr.locale).takeIf { it != "—" }.orEmpty()
                        FormPickerTriggerBox(
                            valueText = summary,
                            placeholder = tr.formScheduleEditButton,
                            leadingIcon = Icons.Outlined.Schedule,
                            enabled = policy.writable,
                            isError = fieldIssue != null,
                            onClick = {
                                onOpenSchedulePicker(
                                    SchedulePickerRequest(
                                        title = localizedFieldLabel,
                                        currentRule = parsedRule,
                                        defaultTimeZone = comp.properties["defaultTimeZone"]?.value ?: "Asia/Shanghai",
                                        onConfirm = { rule ->
                                            onUpdateField(field.fieldId, ScheduleRuleCodec.encode(rule), null)
                                        }
                                    )
                                )
                            },
                            onClear = if (policy.writable && parsedRule != null) {
                                { onUpdateField(field.fieldId, null, null) }
                            } else null
                        )
                    }

                    comp.componentType == "field.invoice" -> {
                        val enh = LocalFormEnhancementCallbacks.current
                        val parsedInvoice = remember(rawEl) { InvoiceFieldValueCodec.parse(rawEl) }
                        val invConfig = remember(comp) { InvoiceFieldValueCodec.extractConfig(comp) }
                        val summaryText = parsedInvoice?.let {
                            InvoiceFieldValueCodec.formatPayloadSummary(it, tr.locale)
                        }.orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FormPickerTriggerBox(
                                valueText = summaryText,
                                placeholder = tr.invoicePickerPlaceholder,
                                leadingIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
                                enabled = policy.writable && enh.hasInvoiceCapability,
                                isError = fieldIssue != null,
                                onClick = {
                                    enh.onOpenInvoicePicker?.invoke(
                                        InvoicePickerRequest(
                                            title = localizedFieldLabel,
                                            fieldId = field.fieldId,
                                            component = comp,
                                            config = invConfig,
                                            initialPayload = parsedInvoice
                                        )
                                    )
                                },
                                onClear = if (policy.writable && parsedInvoice != null && parsedInvoice.allocations.isNotEmpty()) {
                                    { enh.onClearInvoiceField?.invoke(field.fieldId, comp, null, null) }
                                } else null
                            )
                            if (parsedInvoice != null && parsedInvoice.allocations.isNotEmpty()) {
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
                                        parsedInvoice.allocations.forEach { alloc ->
                                            val cat = InvoiceCategory.fromRaw(alloc.snapshot?.invoiceCategory).displayLabel(tr.locale)
                                            val seller = alloc.snapshot?.sellerName?.takeIf { it.isNotBlank() }
                                                ?: alloc.snapshot?.invoiceNo
                                                ?: alloc.invoiceId
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "$cat · $seller",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = sp.onSurfaceColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "¥${alloc.allocatedGross}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = sp.primaryColor
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                                        Text(
                                            text = "含税 ¥${parsedInvoice.totals.grossTotal} · 计入费用 ¥${parsedInvoice.totals.expenseBookTotal} · 可抵扣税 ¥${parsedInvoice.totals.deductibleTaxTotal}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor
                                        )
                                    }
                                }
                            }
                        }
                    }

                    comp.componentType == "field.json" -> {
                        OutlinedTextField(
                            value = rawStr,
                            onValueChange = { onUpdateField(field.fieldId, if (it.isEmpty()) null else JsonPrimitive(it), null) },
                            enabled = policy.writable,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            minLines = 3,
                            isError = fieldIssue != null,
                            modifier = Modifier.fillMaxWidth(),
                            shape = sp.inputShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = sp.surfaceContainerColor,
                                focusedContainerColor = sp.surfaceColor,
                                unfocusedBorderColor = sp.outlineVariantColor
                            )
                        )
                    }

                    comp.componentType == "field.phone" -> {
                        val placeholderText = comp.placeholder.orEmpty()
                        OutlinedTextField(
                            value = rawStr,
                            onValueChange = { text ->
                                val clean = text.take(32)
                                onUpdateField(field.fieldId, if (clean.isEmpty()) null else JsonPrimitive(clean), null)
                            },
                            enabled = policy.writable,
                            placeholder = if (placeholderText.isNotBlank()) ({ Text(placeholderText) }) else null,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Phone,
                                    contentDescription = null,
                                    tint = sp.onSurfaceVariantColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            isError = fieldIssue != null,
                            modifier = Modifier.fillMaxWidth(),
                            shape = sp.inputShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = sp.surfaceContainerColor,
                                focusedContainerColor = sp.surfaceColor,
                                unfocusedBorderColor = sp.outlineVariantColor
                            )
                        )
                    }

                    else -> {
                        val isNumeric = comp.componentType == "field.number" ||
                            field.type in setOf(FormFieldType.INT32, FormFieldType.INT64, FormFieldType.DECIMAL)
                        val isMultiline = comp.componentType == "field.textarea" || field.type == FormFieldType.TEXT
                        val placeholderText = comp.placeholder.orEmpty()
                        val enh = LocalFormEnhancementCallbacks.current
                        OutlinedTextField(
                            value = rawStr,
                            onValueChange = { text ->
                                val nextEl = if (text.isEmpty()) null else if (field.type == FormFieldType.INT32) {
                                    text.toIntOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(text)
                                } else JsonPrimitive(text)
                                onUpdateField(field.fieldId, nextEl, null)
                            },
                            enabled = policy.writable,
                            placeholder = if (placeholderText.isNotBlank()) ({ Text(placeholderText) }) else null,
                            trailingIcon = if (policy.writable && !isMultiline && !isNumeric && enh.onScanFieldBarcode != null) {
                                {
                                    IconButton(
                                        onClick = {
                                            enh.onScanFieldBarcode.invoke { scanned ->
                                                val clean = scanned.trim()
                                                if (clean.isNotEmpty()) {
                                                    onUpdateField(field.fieldId, JsonPrimitive(clean), null)
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.QrCodeScanner,
                                            contentDescription = tr.formScanFieldCd,
                                            tint = sp.primaryColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            } else null,
                            singleLine = !isMultiline,
                            minLines = if (isMultiline) 3 else 1,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (isNumeric) KeyboardType.Decimal else KeyboardType.Text
                            ),
                            isError = fieldIssue != null,
                            modifier = Modifier.fillMaxWidth(),
                            shape = sp.inputShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = sp.surfaceContainerColor,
                                focusedContainerColor = sp.surfaceColor,
                                unfocusedBorderColor = sp.outlineVariantColor
                            )
                        )
                    }
                }

                if (fieldIssue != null) {
                    Text(
                        text = fieldIssue.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(sp.colors.error)
                    )
                }
            }
        }

        is MobileRenderItem.UnsupportedFallback -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(sp.surfaceContainerColor)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Info, contentDescription = null, tint = sp.onSurfaceVariantColor, modifier = Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.label, style = MaterialTheme.typography.titleSmall, color = sp.onSurfaceColor)
                    Text(
                        text = String.format(tr.formUnsupportedNoticeFormat, item.component.fullTypeId),
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
            }
        }

        else -> Unit
    }
}

@Composable
private fun FieldLabelHeader(
    label: String,
    required: Boolean,
    description: String? = null
) {
    val sp = LocalSimplePointTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (required) {
                Text(
                    text = "*",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(sp.colors.error)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
        }
        if (!description.isNullOrBlank()) {
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = sp.onSurfaceVariantColor
            )
        }
    }
}

@Composable
private fun ReadOnlyFieldRow(
    label: String,
    showLock: Boolean,
    systemBadge: String?,
    component: FormComponentDefinition,
    rawEl: JsonElement?,
    rawStr: String,
    displayValue: String,
    onDrillThrough: (() -> Unit)? = null
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = sp.onSurfaceVariantColor
            )
            if (showLock) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = sp.onSurfaceVariantColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            if (!systemBadge.isNullOrBlank()) {
                SimplePointStatusBadge(label = systemBadge, tone = SemanticStatusTone.INFO)
            }
        }
        when (component.componentType) {
            "field.switch" -> {
                val checked = (rawEl as? JsonPrimitive)?.booleanOrNull
                    ?: rawStr.equals("true", ignoreCase = true)
                SimplePointStatusBadge(
                    label = if (checked) tr.yesLabel else tr.noLabel,
                    tone = if (checked) SemanticStatusTone.SUCCESS else SemanticStatusTone.DEFAULT
                )
            }
            "field.rating" -> {
                val maxStars = component.properties["count"]?.value?.toIntOrNull()?.coerceIn(1, 10) ?: 5
                val rating = rawStr.toIntOrNull()?.coerceIn(0, maxStars) ?: 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (star in 1..maxStars) {
                        Icon(
                            imageVector = if (star <= rating) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                            contentDescription = null,
                            tint = if (star <= rating) Color(0xFFF59E0B) else sp.onSurfaceVariantColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "$rating / $maxStars",
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
            }
            else -> {
                val resolved = displayValue.ifBlank { tr.emptyDash }
                if (onDrillThrough != null && resolved != tr.emptyDash) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onDrillThrough)
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = resolved,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = sp.primaryColor
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = tr.formReferenceDrillThrough,
                            tint = sp.primaryColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                } else {
                    Text(
                        text = resolved,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (resolved == tr.emptyDash) sp.onSurfaceVariantColor else sp.onSurfaceColor
                    )
                }
            }
        }
    }
}

@Composable
private fun FormPickerTriggerBox(
    valueText: String,
    placeholder: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector?,
    enabled: Boolean,
    isError: Boolean = false,
    onClick: () -> Unit,
    onClear: (() -> Unit)? = null
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(sp.inputShape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        shape = sp.inputShape,
        color = sp.surfaceContainerColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (isError) Color(sp.colors.error) else sp.outlineVariantColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (valueText.isNotBlank()) sp.primaryColor else sp.onSurfaceVariantColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = valueText.ifBlank { placeholder },
                style = MaterialTheme.typography.bodyMedium,
                color = if (valueText.isNotBlank()) sp.onSurfaceColor else sp.onSurfaceVariantColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onClear != null && valueText.isNotBlank()) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = tr.clearSearch,
                    tint = sp.onSurfaceVariantColor,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onClear)
                )
            } else if (enabled) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = sp.onSurfaceVariantColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun DetailTableCard(
    item: MobileRenderItem.DetailTableItem,
    rows: List<FormDetailRow>,
    referenceSnapshots: List<FormReferenceSnapshot>,
    resolvedReferenceLabels: Map<String, String>,
    drillThroughFlags: Map<String, Boolean>,
    resolvedIdentityLabels: Map<String, String>,
    onAddRow: () -> Unit,
    onEditRow: (Int) -> Unit,
    onRemoveRow: (Int) -> Unit,
    onOpenReferenceDetail: (String, String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val detail = item.detail

    SimplePointCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(15.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(sp.primaryColor)
            )
            Text(
                text = detail.localizedLabel(tr.locale),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor,
                modifier = Modifier.weight(1f)
            )
            SimplePointStatusBadge(
                label = String.format(tr.formDetailRowCountFormat, rows.size),
                tone = SemanticStatusTone.PRIMARY
            )
            if (item.editable) {
                OutlinedButton(
                    onClick = onAddRow,
                    shape = sp.buttonShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(tr.formDetailAddRow, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (rows.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = tr.formDetailEmpty,
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor
            )
        } else {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEachIndexed { idx, row ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = sp.surfaceContainerColor,
                        border = BorderStroke(1.dp, sp.outlineVariantColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = String.format(tr.formDetailRowIndexFormat, idx + 1),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = sp.primaryColor
                                )
                                if (item.editable) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { onEditRow(idx) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = tr.edit,
                                                tint = sp.primaryColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRemoveRow(idx) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = tr.delete,
                                                tint = Color(sp.colors.error),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                            detail.fields.forEach { df ->
                                val rawCell = row.values[df.fieldId]
                                val rawStr = (rawCell as? JsonPrimitive)?.contentOrNull.orEmpty()
                                val relId = df.reference?.relationId
                                val canDrill = !relId.isNullOrBlank() && rawStr.isNotBlank() && rawStr != "***" &&
                                    (drillThroughFlags["$relId:$rawStr"] == true ||
                                        drillThroughFlags["$relId:${rawStr.lowercase()}"] == true ||
                                        df.reference?.allowDrillThrough == true)
                                val display = if (!relId.isNullOrBlank()) {
                                    resolveReferenceDisplayName(
                                        relationId = relId,
                                        targetId = rawStr,
                                        detailId = detail.detailId,
                                        snapshots = referenceSnapshots,
                                        resolvedReferenceLabels = resolvedReferenceLabels,
                                        fallbackLabel = null
                                    ).ifBlank { tr.emptyDash }
                                } else {
                                    MobileFormLayoutFlattener.formatFieldValueForDisplay(
                                        field = df,
                                        raw = rawCell,
                                        resolvedReferenceLabels = resolvedReferenceLabels,
                                        resolvedIdentityLabels = resolvedIdentityLabels,
                                        locale = tr.locale
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = df.localizedLabel(tr.locale),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor,
                                        modifier = Modifier.weight(0.4f)
                                    )
                                    val drillRelId = relId?.takeIf { canDrill && display != tr.emptyDash }
                                    if (drillRelId != null) {
                                        Row(
                                            modifier = Modifier
                                                .weight(0.6f)
                                                .clickable { onOpenReferenceDetail(drillRelId, rawStr) },
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = display,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = sp.primaryColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                                contentDescription = tr.formReferenceDrillThrough,
                                                tint = sp.primaryColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = display,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (display == tr.emptyDash) sp.onSurfaceVariantColor else sp.onSurfaceColor,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.6f)
                                        )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoicePickerBottomSheet(
    request: ChoicePickerRequest,
    onDismiss: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    var choiceSearch by remember(request.fieldId) { mutableStateOf("") }
    val filtered = remember(request.choices, choiceSearch, tr.locale) {
        val kw = choiceSearch.trim()
        if (kw.isEmpty()) request.choices
        else request.choices.filter {
            it.localizedLabel(tr.locale).contains(kw, ignoreCase = true) ||
                it.value.contains(kw, ignoreCase = true)
        }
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
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = request.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            if (request.choices.size > 6) {
                OutlinedTextField(
                    value = choiceSearch,
                    onValueChange = { choiceSearch = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(tr.formReferenceSearchPlaceholder) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = sp.inputShape
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                filtered.forEach { opt ->
                    val isSelected = opt.value == request.selectedValue
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) sp.selectedColor.copy(alpha = 0.55f) else Color.Transparent)
                            .clickable {
                                request.onSelect(opt)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = opt.localizedLabel(tr.locale),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) sp.primaryColor else sp.onSurfaceColor,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = sp.primaryColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormDateTimePickerDialog(
    request: DateTimePickerRequest,
    onDismiss: () -> Unit
) {
    val tr = LocalMobileStrings.current
    val initialLocalDateTime = remember(request.currentValue, request.mode) {
        if (request.mode == DateTimePickerRequest.PickerMode.DATETIME) {
            runCatching {
                Instant.parse(request.currentValue.trim())
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDateTime()
            }.getOrNull()
        } else null
    }
    val initialDateMillis = remember(request.currentValue, initialLocalDateTime) {
        val localDate = initialLocalDateTime?.toLocalDate()
            ?: runCatching {
                LocalDate.parse(request.currentValue.substringBefore('T').trim(), DateTimeFormatter.ISO_LOCAL_DATE)
            }.getOrNull()
        localDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
    }
    val initialHourMinute = remember(request.currentValue, initialLocalDateTime) {
        if (initialLocalDateTime != null) {
            initialLocalDateTime.hour to initialLocalDateTime.minute
        } else {
            val timePart = if (request.currentValue.contains('T')) {
                request.currentValue.substringAfter('T').substringBefore('Z').substringBefore('+')
            } else {
                request.currentValue
            }.trim()
            val parts = timePart.split(':')
            val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
            val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            h to m
        }
    }

    var step by remember(request) {
        mutableStateOf(
            if (request.mode == DateTimePickerRequest.PickerMode.TIME) "TIME" else "DATE"
        )
    }
    var pickedDateIso by remember(request) {
        mutableStateOf(
            initialLocalDateTime?.toLocalDate()?.format(DateTimeFormatter.ISO_LOCAL_DATE)
                ?: request.currentValue.substringBefore('T').takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
                ?: LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        )
    }

    if (step == "DATE") {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = initialDateMillis)
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = dateState.selectedDateMillis
                        if (millis != null) {
                            pickedDateIso = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .format(DateTimeFormatter.ISO_LOCAL_DATE)
                        }
                        if (request.mode == DateTimePickerRequest.PickerMode.DATE) {
                            request.onPicked(pickedDateIso)
                            onDismiss()
                        } else {
                            step = "TIME"
                        }
                    }
                ) { Text(tr.confirm) }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(tr.cancel) }
            }
        ) {
            DatePicker(state = dateState)
        }
    } else {
        val timeState = rememberTimePickerState(
            initialHour = initialHourMinute.first,
            initialMinute = initialHourMinute.second,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(request.title, fontWeight = FontWeight.SemiBold) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timeState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val hh = timeState.hour.toString().padStart(2, '0')
                        val mm = timeState.minute.toString().padStart(2, '0')
                        val result = if (request.mode == DateTimePickerRequest.PickerMode.TIME) {
                            "$hh:$mm:00"
                        } else {
                            val local = java.time.LocalDateTime.of(
                                LocalDate.parse(pickedDateIso, DateTimeFormatter.ISO_LOCAL_DATE),
                                java.time.LocalTime.of(timeState.hour, timeState.minute)
                            )
                            local.atZone(java.time.ZoneId.systemDefault()).toInstant().toString()
                        }
                        request.onPicked(result)
                        onDismiss()
                    }
                ) { Text(tr.confirm) }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(tr.cancel) }
            }
        )
    }
}

private fun resolveReferenceDisplayName(
    relationId: String,
    targetId: String,
    detailId: String?,
    snapshots: List<FormReferenceSnapshot>,
    resolvedReferenceLabels: Map<String, String>,
    fallbackLabel: String?
): String {
    if (targetId.isBlank()) return ""
    if (targetId == "***") return "***"
    snapshots.firstOrNull {
        it.relationId == relationId &&
            it.targetRecordId.equals(targetId, ignoreCase = true) &&
            (detailId == null || it.detailId == detailId)
    }?.label?.takeIf { it.isNotBlank() }?.let { return it }
    resolvedReferenceLabels["$relationId:$targetId"]?.takeIf { it.isNotBlank() }?.let { return it }
    resolvedReferenceLabels["$relationId:${targetId.lowercase()}"]?.takeIf { it.isNotBlank() }?.let { return it }
    fallbackLabel?.takeIf { it.isNotBlank() }?.let { return it }
    return targetId
}

private fun buildEditableInputFingerprint(
    document: ApplicationFormRuntimeDocument,
    editor: AppRecordEditorState
): String {
    val sb = StringBuilder()
    for (field in document.fields) {
        if (!FormValueCodec.isFieldWriteAllowed(field, editor.currentState)) continue
        sb.append(field.fieldId).append('=').append(editor.values[field.fieldId]?.toString() ?: "null").append(';')
    }
    for (detail in document.details) {
        sb.append('#').append(detail.detailId).append('[')
        editor.detailRows[detail.detailId].orEmpty().forEach { row ->
            val rowState = if (row.id == null) null else editor.currentState
            sb.append('{')
            for (df in detail.fields) {
                if (df.fieldId in detail.readOnlyFieldIds || !FormValueCodec.isFieldWriteAllowed(df, rowState)) continue
                sb.append(df.fieldId).append('=').append(row.values[df.fieldId]?.toString() ?: "null").append(',')
            }
            sb.append('}')
        }
        sb.append(']')
    }
    return sb.toString()
}

@Composable
private fun RecordSubmissionsSection(
    submissions: List<AppRecordSubmissionRow>,
    loading: Boolean,
    onOpenWorkflowProgress: ((String) -> Unit)?,
    onRetrySubmission: ((String) -> Unit)?
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en")

    SimplePointCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.AccountTree,
                contentDescription = null,
                tint = sp.primaryColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (isEn) "Approval & Workflow History (${submissions.size})" else "审批记录与流程进度 (${submissions.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor,
                modifier = Modifier.weight(1f)
            )
        }
        if (loading) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
        }
        if (submissions.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            submissions.forEachIndexed { idx, sub ->
                if (idx > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = sp.outlineVariantColor
                    )
                }
                val displayStatus = sub.processStatus?.takeIf { it.isNotBlank() }
                    ?: sub.status.takeIf { it.isNotBlank() }
                    ?: sub.receiptStatus.orEmpty()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sub.title.ifBlank { if (isEn) "Approval Submission" else "审批提交记录" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = sp.onSurfaceColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(
                            sub.createdAt?.let { TemporalFormatter.formatInstant(it) }?.takeIf { it.isNotBlank() },
                            sub.externalStatus?.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        if (meta.isNotEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                        sub.externalReason?.takeIf { it.isNotBlank() }?.let { reason ->
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(sp.colors.error)
                            )
                        }
                    }
                    if (displayStatus.isNotBlank()) {
                        SimplePointStatusBadge(
                            label = tr.workflowStatusLabel(displayStatus),
                            tone = SimplePointDesignSystem.statusTone(displayStatus)
                        )
                    }
                }
                val instanceId = sub.processInstanceId?.takeIf { it.isNotBlank() }
                val canOpen = instanceId != null && (sub.canProgress || sub.canSnapshot) && onOpenWorkflowProgress != null
                val canRetry = sub.canRetry && onRetrySubmission != null
                if (canOpen || canRetry) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canOpen) {
                            OutlinedButton(
                                onClick = { onOpenWorkflowProgress?.invoke(instanceId!!) },
                                shape = sp.buttonShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Outlined.AccountTree,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isEn) "Diagram & Progress" else "查看流程图与进度")
                            }
                        }
                        if (canRetry) {
                            Button(
                                onClick = { onRetrySubmission?.invoke(sub.id) },
                                shape = sp.buttonShape
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isEn) "Retry" else "重试")
                            }
                        }
                    }
                }
            }
        }
    }
}
