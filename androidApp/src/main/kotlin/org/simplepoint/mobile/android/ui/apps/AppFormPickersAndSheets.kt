package org.simplepoint.mobile.android.ui.apps

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.ui.common.PaginationListFooter
import org.simplepoint.mobile.android.theme.AuthenticatedImageLoader
import org.simplepoint.mobile.android.theme.LocalAuthenticatedImageScope
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.android.theme.UserAvatar
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.design.SimplePointDesignSystem
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.app.IdentitySearchUiState
import org.simplepoint.mobile.feature.app.PendingReferenceMappingUiState
import org.simplepoint.mobile.feature.app.RelatedRecordsTabState
import org.simplepoint.mobile.feature.app.WorkflowSubmissionSheetState
import org.simplepoint.mobile.form.ApplicationFormRecordView
import org.simplepoint.mobile.form.ApplicationFormRuntimeView
import org.simplepoint.mobile.form.DirectoryEntityOption
import org.simplepoint.mobile.form.FormRecordReferenceLabel
import org.simplepoint.mobile.form.FormRecordState
import org.simplepoint.mobile.form.FormWorkflowDefinitionSummary
import org.simplepoint.mobile.form.IdentityDirectoryKind
import org.simplepoint.mobile.form.MobileFormLayoutFlattener
import org.simplepoint.mobile.form.ScheduleRuleCodec
import org.simplepoint.mobile.form.ScheduleRuleValue
import org.simplepoint.mobile.form.SelectionOption
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Authenticated remote image loader using SimplePoint's zero-presigned-URL image proxy headers
 * (for both `display.image@1` and `field.attachment@1` thumbnails), with 401 refresh retry and
 * scope-isolated bitmap caching.
 */
@Composable
fun AuthenticatedRemoteImage(
    rawUrl: String,
    imageUrlResolver: (String) -> String?,
    authHeadersProvider: suspend () -> Map<String, String>,
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
    contentScale: ContentScale = ContentScale.Fit
) {
    val sp = LocalSimplePointTheme.current
    val imageScope = LocalAuthenticatedImageScope.current
    val resolvedUrl = remember(rawUrl, imageUrlResolver, imageScope.scopeKey) {
        imageUrlResolver(rawUrl)
    }
    var bitmap by remember(resolvedUrl, imageScope.scopeKey) {
        mutableStateOf(resolvedUrl?.let { AuthenticatedImageLoader.get(imageScope.scopeKey, it) })
    }
    var loading by remember(resolvedUrl, imageScope.scopeKey) {
        mutableStateOf(bitmap == null && resolvedUrl != null)
    }

    LaunchedEffect(resolvedUrl, imageScope.scopeKey) {
        val urlStr = resolvedUrl ?: return@LaunchedEffect
        if (bitmap != null) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        val decoded = AuthenticatedImageLoader.fetchBitmap(
            urlStr = urlStr,
            scopeKey = imageScope.scopeKey,
            headersProvider = authHeadersProvider,
            refreshHeadersProvider = imageScope.refreshHeadersProvider
        )
        if (decoded != null) {
            bitmap = decoded
        }
        loading = false
    }

    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .background(sp.surfaceContainerColor),
        contentAlignment = Alignment.Center
    ) {
        val img = bitmap
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        } else if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = sp.primaryColor)
        } else {
            Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = null,
                tint = sp.onSurfaceVariantColor,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

/** Platform identity directory picker supporting USER, ROLE, ORGANIZATION (with tree drill-down), and TENANT. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IdentityPickerBottomSheet(
    pickerState: IdentitySearchUiState,
    initialSelectedIds: List<String>,
    resolvedLabels: Map<String, String>,
    imageUrlResolver: ((String) -> String?)? = null,
    authHeadersProvider: (suspend () -> Map<String, String>)? = null,
    onSearch: (keyword: String, parentOrgId: String?, breadcrumb: List<Pair<String, String>>) -> Unit,
    onConfirm: (selectedOptions: List<DirectoryEntityOption>) -> Unit,
    onDismiss: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    var searchKw by remember(pickerState.targetFieldId, pickerState.kind) { mutableStateOf(pickerState.keyword) }
    var hasUserTyped by remember(pickerState.targetFieldId, pickerState.kind) { mutableStateOf(false) }
    var selectedMap by remember(pickerState.targetFieldId, pickerState.kind) {
        mutableStateOf(
            initialSelectedIds.associateWith { id ->
                val lbl = resolvedLabels["${pickerState.kind.name}:$id"]
                    ?: resolvedLabels["${pickerState.kind.name}:${id.lowercase()}"]
                    ?: id
                DirectoryEntityOption(id = id, label = lbl)
            }
        )
    }

    LaunchedEffect(searchKw, hasUserTyped) {
        if (!hasUserTyped) return@LaunchedEffect
        delay(250L)
        onSearch(searchKw, null, emptyList())
    }

    val sheetTitle = when (pickerState.kind) {
        IdentityDirectoryKind.USER -> tr.formUserPlaceholder
        IdentityDirectoryKind.ROLE -> tr.formRolePlaceholder
        IdentityDirectoryKind.ORGANIZATION -> tr.formOrgPlaceholder
        IdentityDirectoryKind.TENANT -> tr.formTenantPlaceholder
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = sheetTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                if (pickerState.multiple) {
                    TextButton(
                        onClick = {
                            onConfirm(selectedMap.values.toList())
                            onDismiss()
                        }
                    ) {
                        Text("${tr.confirm} (${selectedMap.size})", fontWeight = FontWeight.SemiBold)
                    }
                } else if (selectedMap.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            onConfirm(emptyList())
                            onDismiss()
                        }
                    ) {
                        Text(tr.pickerClearSelection, color = sp.onSurfaceVariantColor)
                    }
                }
            }

            OutlinedTextField(
                value = searchKw,
                onValueChange = {
                    searchKw = it
                    hasUserTyped = true
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(tr.formIdentitySearchPlaceholder) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = if (searchKw.isNotEmpty()) {
                    {
                        IconButton(onClick = {
                            searchKw = ""
                            hasUserTyped = true
                        }) {
                            Icon(Icons.Outlined.Close, contentDescription = tr.clearSearch)
                        }
                    }
                } else null,
                singleLine = true,
                shape = sp.inputShape
            )

            // Organization tree breadcrumb navigation when drilling into child departments
            if (pickerState.kind == IdentityDirectoryKind.ORGANIZATION && pickerState.breadcrumb.isNotEmpty() && searchKw.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { onSearch("", null, emptyList()) },
                        label = { Text(tr.formOrgPlaceholder) }
                    )
                    pickerState.breadcrumb.forEachIndexed { idx, (orgId, orgName) ->
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = sp.onSurfaceVariantColor,
                            modifier = Modifier.size(16.dp)
                        )
                        FilterChip(
                            selected = idx == pickerState.breadcrumb.lastIndex,
                            onClick = {
                                val nextCrumb = pickerState.breadcrumb.take(idx + 1)
                                onSearch("", orgId, nextCrumb)
                            },
                            label = { Text(orgName, maxLines = 1) }
                        )
                    }
                }
            }

            // Selected multi-select chips
            if (pickerState.multiple && selectedMap.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    selectedMap.values.forEach { item ->
                        FilterChip(
                            selected = true,
                            onClick = { selectedMap = selectedMap - item.id },
                            label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingIcon = {
                                Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        )
                    }
                }
            }

            if (pickerState.loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            }
            pickerState.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                SimplePointErrorBanner(message = err)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!pickerState.loading && pickerState.options.isEmpty() && pickerState.errorMessage.isNullOrBlank()) {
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
                pickerState.options.forEach { opt ->
                    val isSelected = selectedMap.containsKey(opt.id)
                    Surface(
                        onClick = {
                            if (pickerState.multiple) {
                                selectedMap = if (isSelected) selectedMap - opt.id else selectedMap + (opt.id to opt)
                            } else {
                                onConfirm(listOf(opt))
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = sp.inputShape,
                        color = if (isSelected) sp.selectedColor.copy(alpha = 0.55f) else sp.surfaceContainerColor,
                        border = if (isSelected) BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.45f)) else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (pickerState.kind == IdentityDirectoryKind.USER &&
                                imageUrlResolver != null &&
                                authHeadersProvider != null
                            ) {
                                UserAvatar(
                                    name = opt.label,
                                    avatarUrl = opt.avatarUrl,
                                    imageUrlResolver = imageUrlResolver,
                                    authHeadersProvider = authHeadersProvider,
                                    size = 34.dp
                                )
                            } else {
                                Icon(
                                    imageVector = when (pickerState.kind) {
                                        IdentityDirectoryKind.USER -> Icons.Outlined.Person
                                        IdentityDirectoryKind.ORGANIZATION -> Icons.Outlined.AccountTree
                                        else -> Icons.Outlined.Folder
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) sp.primaryColor else sp.onSurfaceVariantColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = opt.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = sp.onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val optSub = opt.subtitle
                                if (!optSub.isNullOrBlank()) {
                                    Text(
                                        text = optSub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (pickerState.kind == IdentityDirectoryKind.ORGANIZATION && opt.hasChildren && searchKw.isBlank()) {
                                IconButton(
                                    onClick = {
                                        val nextCrumb = pickerState.breadcrumb + (opt.id to opt.label)
                                        onSearch("", opt.id, nextCrumb)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = sp.primaryColor
                                    )
                                }
                            } else if (isSelected) {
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
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** Step-by-step hierarchical tree picker for `field.cascader@1`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CascaderPickerBottomSheet(
    title: String,
    options: List<SelectionOption>,
    initialPath: List<String>,
    onConfirm: (pathKeys: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    var selectedPath by remember(options, initialPath) {
        val resolved = mutableListOf<SelectionOption>()
        var current = options
        for (key in initialPath) {
            val found = current.firstOrNull { it.value == key } ?: break
            resolved.add(found)
            current = found.children
        }
        mutableStateOf(resolved.toList())
    }
    var browsingLevel by remember { mutableIntStateOf(0) }

    val currentOptions = remember(options, selectedPath, browsingLevel) {
        var list = options
        for (i in 0 until browsingLevel.coerceAtMost(selectedPath.size)) {
            list = selectedPath[i].children
        }
        list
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
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title.ifBlank { tr.formCascaderTitle },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                if (selectedPath.isNotEmpty()) {
                    TextButton(onClick = {
                        onConfirm(selectedPath.map { it.value })
                        onDismiss()
                    }) {
                        Text(tr.confirm, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Breadcrumb bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = browsingLevel == 0,
                    onClick = { browsingLevel = 0 },
                    label = { Text(selectedPath.firstOrNull()?.label ?: tr.formSelectPlaceholder) }
                )
                selectedPath.forEachIndexed { idx, opt ->
                    if (opt.children.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = sp.onSurfaceVariantColor,
                            modifier = Modifier.size(16.dp)
                        )
                        val nextSelected = selectedPath.getOrNull(idx + 1)
                        FilterChip(
                            selected = browsingLevel == idx + 1,
                            onClick = { browsingLevel = idx + 1 },
                            label = { Text(nextSelected?.label ?: tr.formSelectPlaceholder) }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                currentOptions.forEach { opt ->
                    val isSelected = selectedPath.getOrNull(browsingLevel)?.value == opt.value
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) sp.selectedColor.copy(alpha = 0.55f) else Color.Transparent)
                            .clickable {
                                val nextPath = selectedPath.take(browsingLevel) + opt
                                selectedPath = nextPath
                                if (opt.children.isNotEmpty()) {
                                    browsingLevel += 1
                                } else {
                                    onConfirm(nextPath.map { it.value })
                                    onDismiss()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = opt.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) sp.primaryColor else sp.onSurfaceColor,
                            modifier = Modifier.weight(1f)
                        )
                        if (opt.children.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = sp.onSurfaceVariantColor,
                                modifier = Modifier.size(18.dp)
                            )
                        } else if (isSelected) {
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

/** Searchable multi-select checklist sheet for `field.transfer@1`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferMultiPickerBottomSheet(
    title: String,
    options: List<SelectionOption>,
    initialSelectedKeys: List<String>,
    onConfirm: (keys: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    var searchKw by remember { mutableStateOf("") }
    var selected by remember(initialSelectedKeys) { mutableStateOf(initialSelectedKeys.toSet()) }
    val filtered = remember(options, searchKw) {
        val kw = searchKw.trim()
        if (kw.isEmpty()) options
        else options.filter { it.label.contains(kw, ignoreCase = true) || it.value.contains(kw, ignoreCase = true) }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title.ifBlank { tr.formTransferTitle },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                TextButton(onClick = {
                    val ordered = options.map { it.value }.filter { it in selected } +
                        selected.filter { k -> options.none { it.value == k } }
                    onConfirm(ordered)
                    onDismiss()
                }) {
                    Text("${tr.confirm} (${selected.size})", fontWeight = FontWeight.SemiBold)
                }
            }

            OutlinedTextField(
                value = searchKw,
                onValueChange = { searchKw = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(tr.formReferenceSearchPlaceholder) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = sp.inputShape
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                filtered.forEach { opt ->
                    val checked = opt.value in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                selected = if (checked) selected - opt.value else selected + opt.value
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                selected = if (it) selected + opt.value else selected - opt.value
                            }
                        )
                        Text(
                            text = opt.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = sp.onSurfaceColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** Visual mobile editor for `field.schedule-rule@1` matching Web `ScheduleRule/Widget.tsx`. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleRuleEditorBottomSheet(
    title: String,
    initialRule: ScheduleRuleValue?,
    defaultTimeZone: String = "Asia/Shanghai",
    onConfirm: (ScheduleRuleValue) -> Unit,
    onDismiss: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val base = initialRule ?: ScheduleRuleValue(timeZone = defaultTimeZone)
    var mode by remember { mutableStateOf(base.mode) }
    var cronExpression by remember { mutableStateOf(base.cronExpression ?: "0 9 * * *") }
    var fireAt by remember { mutableStateOf(base.fireAt.orEmpty()) }
    var intervalMinutes by remember { mutableStateOf(((base.intervalSeconds ?: 300) / 60).coerceAtLeast(1).toString()) }
    var timeZone by remember { mutableStateOf(base.timeZone.ifBlank { defaultTimeZone }) }
    val timeZones = listOf("Asia/Shanghai", "UTC", "Asia/Tokyo", "Asia/Singapore", "Europe/London", "America/New_York")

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "CRON" to tr.formScheduleModeCron,
                    "INTERVAL" to tr.formScheduleModeInterval,
                    "ONCE" to tr.formScheduleModeOnce
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = mode == key,
                        onClick = { mode = key },
                        label = { Text(label) }
                    )
                }
            }
            when (mode) {
                "ONCE" -> {
                    OutlinedTextField(
                        value = fireAt,
                        onValueChange = { fireAt = it },
                        label = { Text("ISO-8601 (e.g. 2026-12-31T09:00:00Z)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = sp.inputShape
                    )
                }
                "INTERVAL" -> {
                    OutlinedTextField(
                        value = intervalMinutes,
                        onValueChange = { intervalMinutes = it.filter { ch -> ch.isDigit() } },
                        label = { Text("间隔（分钟）") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        shape = sp.inputShape
                    )
                }
                else -> {
                    OutlinedTextField(
                        value = cronExpression,
                        onValueChange = { cronExpression = it },
                        label = { Text("Cron (min hour dom mon dow)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = sp.inputShape
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "0 9 * * *" to "每日 09:00",
                            "0 9 * * 1" to "每周一 09:00",
                            "0 9 1 * *" to "每月1日 09:00"
                        ).forEach { (expr, label) ->
                            FilterChip(
                                selected = cronExpression.trim() == expr,
                                onClick = { cronExpression = expr },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                timeZones.forEach { tz ->
                    FilterChip(
                        selected = timeZone == tz,
                        onClick = { timeZone = tz },
                        label = { Text(tz) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = sp.buttonShape,
                    modifier = Modifier.weight(1f)
                ) { Text(tr.cancel) }
                Button(
                    onClick = {
                        val rule = ScheduleRuleValue(
                            mode = mode,
                            fireAt = if (mode == "ONCE") fireAt.trim().takeIf { it.isNotEmpty() } else null,
                            cronExpression = if (mode == "CRON") cronExpression.trim().ifEmpty { "0 9 * * *" } else null,
                            intervalSeconds = if (mode == "INTERVAL") ((intervalMinutes.toIntOrNull() ?: 5).coerceAtLeast(1) * 60) else null,
                            timeZone = timeZone
                        )
                        onConfirm(rule)
                        onDismiss()
                    },
                    shape = sp.buttonShape,
                    modifier = Modifier.weight(1f)
                ) { Text(tr.confirm) }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/** Reference mapping confirmation dialog matching PC Web `useMappingEditor.tsx`. */
@Composable
fun ReferenceMappingConfirmDialog(
    pending: PendingReferenceMappingUiState,
    onConfirm: (selectedDefaultIds: Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    var checkedDefaults by remember(pending) {
        mutableStateOf(pending.reviewItems.filter { !it.isSnapshot }.map { it.mappingId }.toSet())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr.formReferenceMappingTitle, fontWeight = FontWeight.SemiBold)
                Text(
                    text = tr.formReferenceMappingSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pending.reviewItems.forEach { row ->
                    val currentStr = row.currentDisplay.takeIf { it.isNotBlank() }
                        ?: (row.currentValue as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: tr.emptyDash
                    val nextStr = row.suggestedDisplay.takeIf { it.isNotBlank() }
                        ?: (row.suggestedValue as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: tr.emptyDash
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = sp.surfaceContainerColor,
                        border = BorderStroke(1.dp, sp.outlineVariantColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!row.isSnapshot) {
                                Checkbox(
                                    checked = row.mappingId in checkedDefaults,
                                    onCheckedChange = { checked ->
                                        checkedDefaults = if (checked) checkedDefaults + row.mappingId else checkedDefaults - row.mappingId
                                    }
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = row.destinationLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor
                                    )
                                    SimplePointStatusBadge(
                                        label = if (row.isSnapshot) tr.formReferenceMappingSnapshotBadge else tr.formReferenceMappingDefaultBadge,
                                        tone = if (row.isSnapshot) SemanticStatusTone.INFO else SemanticStatusTone.PRIMARY
                                    )
                                }
                                Text(
                                    text = "$currentStr  →  $nextStr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceVariantColor
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(checkedDefaults) },
                shape = sp.buttonShape
            ) { Text(tr.formReferenceMappingApply) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr.cancel) }
        }
    )
}

/** Workflow approval submission sheet matching PC Web `ApplicationWorkflow/SubmissionDialog.tsx`. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkflowSubmissionBottomSheet(
    sheetState: WorkflowSubmissionSheetState,
    resolvedIdentityLabels: Map<String, String> = emptyMap(),
    onSelectDefinition: (FormWorkflowDefinitionSummary) -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateVariable: (String, JsonElement?) -> Unit = { _, _ -> },
    onUpdateCcUsers: (List<String>) -> Unit = {},
    onPickCcUsers: (() -> Unit)? = null,
    onSubmit: () -> Unit,
    onGoToWorkflows: () -> Unit,
    onDismiss: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current

    ModalBottomSheet(
        onDismissRequest = { if (!sheetState.submitting) onDismiss() },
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
                text = tr.workflowStartTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            if (sheetState.loading || sheetState.submitting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            }
            sheetState.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                SimplePointErrorBanner(message = err)
            }

            val acceptedSubmission = sheetState.accepted
            if (acceptedSubmission != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = sp.cardShape,
                    color = sp.selectedColor.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = sp.primaryColor)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr.workflowStartAcceptedTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceColor
                            )
                            Text(
                                text = acceptedSubmission.id,
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = sp.buttonShape,
                        modifier = Modifier.weight(1f)
                    ) { Text(tr.formActionClose) }
                    Button(
                        onClick = {
                            onDismiss()
                            onGoToWorkflows()
                        },
                        shape = sp.buttonShape,
                        modifier = Modifier.weight(1.3f)
                    ) { Text(tr.workflowStartGoToApprovals) }
                }
            } else if (sheetState.preparation != null) {
                sheetState.selectedDefinition?.let { def ->
                    SimplePointStatusBadge(
                        label = "${def.name.ifBlank { def.id }} · v${def.version}",
                        tone = SemanticStatusTone.PRIMARY
                    )
                }
                OutlinedTextField(
                    value = sheetState.title,
                    onValueChange = onUpdateTitle,
                    label = { Text(tr.workflowStartTitleLabel) },
                    singleLine = true,
                    enabled = !sheetState.submitting,
                    modifier = Modifier.fillMaxWidth(),
                    shape = sp.inputShape
                )

                val prep = sheetState.preparation
                val prepVars = prep?.variables.orEmpty()
                if (prepVars.isNotEmpty()) {
                    Text(
                        text = tr.workflowStartVariablesTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceVariantColor
                    )
                    prepVars.forEach { variable ->
                        val vLabel = variable.label.ifBlank { variable.name } + if (variable.required) " *" else ""
                        val curVal = sheetState.variables[variable.name]
                        val curText = (curVal as? JsonPrimitive)?.contentOrNull.orEmpty()
                        when (variable.type.uppercase()) {
                            "BOOLEAN" -> {
                                val checked = (curVal as? JsonPrimitive)?.booleanOrNull
                                    ?: curText.equals("true", ignoreCase = true)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(vLabel, style = MaterialTheme.typography.bodyMedium, color = sp.onSurfaceColor)
                                    Switch(
                                        checked = checked,
                                        enabled = !sheetState.submitting,
                                        onCheckedChange = { onUpdateVariable(variable.name, JsonPrimitive(it)) }
                                    )
                                }
                            }
                            else -> {
                                val isNum = variable.type.uppercase() in setOf("INTEGER", "INT", "INT32", "INT64", "LONG", "NUMBER", "DECIMAL", "DOUBLE")
                                OutlinedTextField(
                                    value = curText,
                                    onValueChange = { raw ->
                                        onUpdateVariable(variable.name, if (raw.isEmpty()) null else JsonPrimitive(raw))
                                    },
                                    label = { Text(vLabel) },
                                    singleLine = true,
                                    enabled = !sheetState.submitting,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = if (isNum) KeyboardType.Decimal else KeyboardType.Text
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = sp.inputShape
                                )
                            }
                        }
                    }
                }

                if (onPickCcUsers != null || sheetState.ccUserIds.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr.workflowCcUsersLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = sp.onSurfaceVariantColor
                        )
                        if (onPickCcUsers != null && !sheetState.submitting) {
                            TextButton(onClick = onPickCcUsers) {
                                Text("+ ${tr.formUserPlaceholder}")
                            }
                        }
                    }
                    if (sheetState.ccUserIds.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            sheetState.ccUserIds.forEach { uid ->
                                val lbl = resolvedIdentityLabels["USER:$uid"]
                                    ?: resolvedIdentityLabels["USER:${uid.lowercase()}"]
                                    ?: uid
                                FilterChip(
                                    selected = true,
                                    enabled = !sheetState.submitting,
                                    onClick = { onUpdateCcUsers(sheetState.ccUserIds.filterNot { it == uid }) },
                                    label = { Text(lbl, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    trailingIcon = {
                                        Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                    }
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !sheetState.submitting,
                        shape = sp.buttonShape,
                        modifier = Modifier.weight(1f)
                    ) { Text(tr.cancel) }
                    Button(
                        onClick = onSubmit,
                        enabled = !sheetState.submitting && sheetState.title.isNotBlank(),
                        shape = sp.buttonShape,
                        modifier = Modifier.weight(1.35f)
                    ) { Text(tr.workflowStartSubmitButton) }
                }
            } else if (!sheetState.loading) {
                if (sheetState.definitions.isEmpty()) {
                    Text(
                        text = tr.workflowStartNoProcess,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor
                    )
                } else {
                    Text(
                        text = tr.workflowStartSelectProcess,
                        style = MaterialTheme.typography.labelMedium,
                        color = sp.onSurfaceVariantColor
                    )
                    sheetState.definitions.forEach { def ->
                        Surface(
                            onClick = { onSelectDefinition(def) },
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
                                    text = "${def.name.ifBlank { def.id }} · v${def.version}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = sp.onSurfaceColor
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = sp.onSurfaceVariantColor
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

/** System audit metadata section matching PC Web `FormRuntime/RecordMetadata.tsx`. */
@Composable
fun RecordSystemMetadataCard(
    systemValues: Map<String, JsonElement?>,
    systemLabels: Map<String, FormRecordReferenceLabel>
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val entries = listOf(
        "tenantId" to tr.formMetaTenant,
        "createOrgDeptId" to tr.formMetaDept,
        "createdBy" to tr.formMetaCreator,
        "createdAt" to tr.formMetaCreatedAt,
        "updatedBy" to tr.formMetaUpdater,
        "updatedAt" to tr.formMetaUpdatedAt
    ).mapNotNull { (key, label) ->
        if (!systemValues.containsKey(key) && !systemLabels.containsKey(key)) return@mapNotNull null
        val lbl = systemLabels[key]?.label?.takeIf { it.isNotBlank() }
        val raw = (systemValues[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        val display = when {
            lbl != null -> lbl
            raw == null -> return@mapNotNull null
            key.endsWith("At") -> TemporalFormatter.formatInstant(raw).ifBlank { raw }
            else -> raw
        }
        label to display
    }
    if (entries.isEmpty()) return

    SimplePointCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(15.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(sp.onSurfaceVariantColor)
            )
            Text(
                text = tr.formSystemMetadataTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            entries.forEach { (k, v) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = k,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor,
                        modifier = Modifier.weight(0.38f)
                    )
                    Text(
                        text = v,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceColor,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.62f)
                    )
                }
            }
        }
    }
}

/** Inverse-relation & collection tabs beneath a persisted record detail view (`InverseRecords` + `CollectionRecords`). */
@Composable
fun RelatedRecordsSection(
    tabs: List<RelatedRecordsTabState>,
    onSelectTab: (String) -> Unit,
    onLoadMoreTab: (String) -> Unit = {},
    onOpenRelatedRecord: (ApplicationFormRuntimeView, ApplicationFormRecordView) -> Unit
) {
    if (tabs.isEmpty()) return
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    var selectedIdx by remember(tabs.map { it.key }) { mutableIntStateOf(0) }
    val safeIdx = selectedIdx.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    val activeTab = tabs[safeIdx]

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SimplePointCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Link, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(18.dp))
                Text(
                    text = tr.formRelatedRecordsTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
            }
            Spacer(Modifier.height(8.dp))
            ScrollableTabRow(
                selectedTabIndex = safeIdx,
                containerColor = sp.surfaceColor,
                edgePadding = 0.dp
            ) {
                tabs.forEachIndexed { idx, tab ->
                    Tab(
                        selected = idx == safeIdx,
                        onClick = {
                            selectedIdx = idx
                            if (tab.records.isEmpty() && !tab.loading) {
                                onSelectTab(tab.key)
                            }
                        },
                        text = {
                            Text(
                                text = if (tab.total > 0) "${tab.label} (${tab.total})" else tab.label,
                                fontWeight = if (idx == safeIdx) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            val tabError = activeTab.errorMessage
            if (activeTab.loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            } else if (!tabError.isNullOrBlank()) {
                SimplePointErrorBanner(message = tabError)
            } else if (activeTab.records.isEmpty()) {
                Text(
                    text = tr.formRelatedRecordsEmpty,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                val targetDesc = activeTab.runtime?.source
                val cardCfg = targetDesc?.let { MobileFormLayoutFlattener.deriveRecordCardConfig(it.document) }
                val titleFieldId = cardCfg?.titleFieldId
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeTab.records.forEach { rec ->
                        val titleText = if (targetDesc != null && titleFieldId != null) {
                            val titleField = targetDesc.document.fieldById(titleFieldId)
                            if (titleField != null) {
                                MobileFormLayoutFlattener.formatRecordFieldDisplay(
                                    record = rec,
                                    field = titleField,
                                    locale = tr.locale,
                                    document = targetDesc.document,
                                    resolvedReferenceLabels = activeTab.resolvedReferenceLabels,
                                    resolvedIdentityLabels = activeTab.resolvedIdentityLabels,
                                    resolvedLiveValues = activeTab.resolvedLiveValues
                                )
                            } else rec.id
                        } else {
                            val uuidPattern = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
                            rec.values.entries.firstNotNullOfOrNull { (key, el) ->
                                val rawText = (el as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                                if (rawText.isEmpty() || rawText == "***") return@firstNotNullOfOrNull null
                                rec.valueLabels[key]?.label?.takeIf { it.isNotBlank() }
                                    ?: rec.referenceSnapshots.firstOrNull {
                                        it.fieldId == key && it.targetRecordId.equals(rawText, ignoreCase = true)
                                    }?.label?.takeIf { it.isNotBlank() }
                                    ?: rawText.takeUnless { uuidPattern.matches(it) }
                            } ?: rec.values.entries.firstOrNull { (it.value as? JsonPrimitive)?.contentOrNull?.isNotBlank() == true }
                                ?.let { (it.value as? JsonPrimitive)?.contentOrNull } ?: rec.id
                        }
                        Surface(
                            onClick = {
                                if (targetDesc != null) {
                                    onOpenRelatedRecord(targetDesc, rec)
                                }
                            },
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
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = titleText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val isSubmitted = rec.state == FormRecordState.SUBMITTED
                                    SimplePointStatusBadge(
                                        label = if (isSubmitted) tr.recordStateSubmitted else tr.recordStateDraft,
                                        tone = SimplePointDesignSystem.statusTone(if (isSubmitted) "PUBLISHED" else "DRAFT")
                                    )
                                }
                                if (targetDesc != null) {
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
                    if (activeTab.hasMore || activeTab.loadingMore || !activeTab.loadMoreError.isNullOrBlank()) {
                        PaginationListFooter(
                            loadedCount = activeTab.records.size,
                            totalCount = activeTab.total,
                            hasMore = activeTab.hasMore,
                            loadingMore = activeTab.loadingMore,
                            errorMessage = activeTab.loadMoreError,
                            onLoadMore = { onLoadMoreTab(activeTab.key) }
                        )
                    }
                }
            }
        }
    }
}
