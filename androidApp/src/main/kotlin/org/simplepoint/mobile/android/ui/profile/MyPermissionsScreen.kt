package org.simplepoint.mobile.android.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VerifiedUser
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMessageCatalog
import org.simplepoint.mobile.android.i18n.LocalMessageCatalogVersion
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.ui.common.InfiniteScrollEffect
import org.simplepoint.mobile.android.ui.common.PaginationListFooter
import org.simplepoint.mobile.android.i18n.resolveServerI18nLabel
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointEmptyState
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.android.ui.apps.SimplePointAppIcons
import org.simplepoint.mobile.core.auth.WorkspaceScopeType
import org.simplepoint.mobile.core.design.ResolvedThemeMode
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.feature.profile.ProfilePageAccessDetailView
import org.simplepoint.mobile.feature.profile.ProfileResourceAccessView
import org.simplepoint.mobile.feature.profile.UserProfileUiState
import org.simplepoint.mobile.feature.workspace.WorkspaceUiState

/**
 * My Permissions Explorer aligned 1:1 with PC Web `ProfileAccessSection`:
 * - Effective workspace permissions vs individual tenant role selector
 * - Live search by page name or code
 * - Paginated page cards showing directory path and effective badge
 * - Bottom-sheet Page Detail inspecting operation permissions, data-scope, and field policies
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyPermissionsScreen(
    state: UserProfileUiState,
    workspaceState: WorkspaceUiState,
    onBack: () -> Unit,
    onSelectRole: (roleId: String?) -> Unit,
    onSearchKeyword: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenPageDetail: (code: String) -> Unit,
    onClosePageDetail: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isPlatform = workspaceState.workspaceContext?.scopeType == WorkspaceScopeType.PLATFORM ||
        workspaceState.workspaceContext?.scopeType == WorkspaceScopeType.SYSTEM
    var query by remember(state.accessKeyword) { mutableStateOf(state.accessKeyword) }

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(tr.myPermissionsTitle, maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back)
                        }
                    },
                    actions = {
                        IconButton(onClick = onRefresh, enabled = !state.loadingAccess) {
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
                .navigationBarsPadding()
        ) {
            // Role View Tabs + Capsule Search Bar
            Surface(
                color = sp.surfaceColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = state.accessRoleId == null,
                            onClick = { onSelectRole(null) },
                            label = { Text(tr.myPermissionsEffectiveTab) }
                        )
                        if (!isPlatform) {
                            workspaceState.roles.forEach { role ->
                                val roleLabel = resolveServerI18nLabel(role.displayName, tr.myPermissionsNameUnavailable)
                                FilterChip(
                                    selected = state.accessRoleId == role.resolvedRoleId,
                                    onClick = { onSelectRole(role.resolvedRoleId) },
                                    label = { Text(roleLabel) }
                                )
                            }
                        }
                    }

                    // Capsule Search Input
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = sp.surfaceContainerColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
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
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) {
                                    Text(
                                        text = tr.myPermissionsSearchPlaceholder,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = query,
                                    onValueChange = {
                                        query = it
                                        onSearchKeyword(it)
                                    },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = sp.onSurfaceColor),
                                    cursorBrush = SolidColor(sp.primaryColor),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (query.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = tr.clearSearch,
                                    tint = sp.onSurfaceVariantColor,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            query = ""
                                            onSearchKeyword("")
                                        }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (state.accessRoleId == null) {
                                tr.myPermissionsEffectiveHint
                            } else {
                                tr.myPermissionsRoleHint
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = sp.onSurfaceVariantColor,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        SimplePointStatusBadge(
                            label = String.format(tr.myPermissionsTotalCountFormat, state.accessTotal),
                            tone = SemanticStatusTone.PRIMARY
                        )
                    }
                }
            }
            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)

            if (state.loadingAccess) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = sp.primaryColor
                )
            }

            val permListState = rememberLazyListState()
            InfiniteScrollEffect(
                listState = permListState,
                hasMore = state.accessHasNext,
                isLoading = state.loadingAccess,
                hasError = !state.errorMessage.isNullOrBlank(),
                prefetchDistance = 4,
                onLoadMore = onLoadMore
            )

            LazyColumn(
                state = permListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                state.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                    item { SimplePointErrorBanner(message = err) }
                }

                if (!state.loadingAccess && state.accessItems.isEmpty()) {
                    item {
                        SimplePointEmptyState(
                            title = tr.myPermissionsEmptyTitle,
                            subtitle = tr.myPermissionsEmptySubtitle,
                            icon = Icons.Outlined.VerifiedUser
                        )
                    }
                } else {
                    items(
                        items = state.accessItems,
                        key = { item -> item.code ?: "${item.label}-${item.path}" }
                    ) { item ->
                        PermissionPageCard(
                            item = item,
                            showEffectiveStatus = state.accessRoleId != null,
                            onClick = {
                                item.code?.takeIf { it.isNotBlank() }?.let(onOpenPageDetail)
                            }
                        )
                    }

                    if (state.accessItems.isNotEmpty()) {
                        item(key = "perm-footer") {
                            PaginationListFooter(
                                loadedCount = state.accessItems.size,
                                totalCount = null,
                                hasMore = state.accessHasNext,
                                loadingMore = state.loadingAccess && state.accessItems.isNotEmpty(),
                                onLoadMore = onLoadMore
                            )
                        }
                    }
                }
            }
        }
    }

    // Page Permission Detail Modal Bottom Sheet
    if (state.selectedPageDetail != null || state.loadingPageDetail) {
        ModalBottomSheet(
            onDismissRequest = onClosePageDetail,
            containerColor = sp.surfaceColor,
            shape = sp.modalShape
        ) {
            val detail = state.selectedPageDetail
            if (state.loadingPageDetail && detail == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = sp.primaryColor)
                }
            } else if (detail != null) {
                PagePermissionDetailSheet(
                    detail = detail,
                    showEffectiveStatus = state.accessRoleId != null
                )
            }
        }
    }
}

@Composable
private fun PermissionPageCard(
    item: ProfileResourceAccessView,
    showEffectiveStatus: Boolean,
    onClick: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val title = resolveDisplayLabel(item, tr.myPermissionsNameUnavailable)
    val dirPath = resolveDirectoryLabel(item.directory, tr.myPermissionsRootDirectory, tr.myPermissionsNameUnavailable)
    val visual = remember(item.icon, title, item.code) {
        SimplePointAppIcons.resolve(item.icon, title, item.code ?: title)
    }
    val isDark = sp.resolvedMode == ResolvedThemeMode.DARK

    Surface(
        onClick = onClick,
        enabled = !item.code.isNullOrBlank(),
        shape = sp.cardShape,
        color = sp.surfaceColor,
        border = BorderStroke(0.6.dp, sp.outlineVariantColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isDark) visual.containerDark else visual.containerLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    tint = if (isDark) visual.tintDark else visual.tintLight,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = sp.onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showEffectiveStatus) {
                        SimplePointStatusBadge(
                            label = if (item.effective) tr.myPermissionsActiveBadge else tr.myPermissionsInactiveBadge,
                            tone = if (item.effective) SemanticStatusTone.SUCCESS else SemanticStatusTone.DEFAULT
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = sp.onSurfaceVariantColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = dirPath,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = sp.onSurfaceVariantColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PagePermissionDetailSheet(
    detail: ProfilePageAccessDetailView,
    showEffectiveStatus: Boolean
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val pageTitle = resolveDisplayLabel(detail.page, tr.myPermissionsNameUnavailable)
    val dirPath = resolveDirectoryLabel(detail.page.directory, tr.myPermissionsRootDirectory, tr.myPermissionsNameUnavailable)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = pageTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = sp.onSurfaceColor
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = sp.onSurfaceVariantColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = dirPath,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            }
        }

        // Operation Permissions List
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = tr.myPermissionsOperationsSection,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            SimplePointStatusBadge(
                label = detail.operations.size.toString(),
                tone = SemanticStatusTone.PRIMARY
            )
        }

        if (detail.operations.isEmpty()) {
            SimplePointCard {
                Text(
                    text = tr.myPermissionsNoOperations,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            }
        } else {
            Surface(
                shape = sp.cardShape,
                color = sp.surfaceContainerColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    detail.operations.forEachIndexed { idx, op ->
                        val opTitle = resolveDisplayLabel(op, tr.myPermissionsNameUnavailable)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = opTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = sp.onSurfaceColor,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SimplePointStatusBadge(
                                    label = tr.permissionResourceTypeLabel(op.type),
                                    tone = SemanticStatusTone.INFO
                                )
                                if (showEffectiveStatus) {
                                    SimplePointStatusBadge(
                                        label = if (op.effective) tr.myPermissionsActiveBadge else tr.myPermissionsInactiveBadge,
                                        tone = if (op.effective) SemanticStatusTone.SUCCESS else SemanticStatusTone.DEFAULT
                                    )
                                }
                            }
                        }
                        if (idx < detail.operations.lastIndex) {
                            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                        }
                    }
                }
            }
        }

        // Data & Field Permission Capabilities
        SimplePointCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr.myPermissionsDataSection,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = sp.onSurfaceColor
                    )
                    SimplePointStatusBadge(
                        label = if (detail.dataPermissionSupported) {
                            tr.myPermissionsPolicySupported
                        } else {
                            tr.myPermissionsPolicyPending
                        },
                        tone = if (detail.dataPermissionSupported) {
                            SemanticStatusTone.SUCCESS
                        } else {
                            SemanticStatusTone.DEFAULT
                        }
                    )
                }
                HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr.myPermissionsFieldsSection,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = sp.onSurfaceColor
                    )
                    SimplePointStatusBadge(
                        label = if (detail.fieldPermissionSupported) {
                            tr.myPermissionsPolicySupported
                        } else {
                            tr.myPermissionsPolicyPending
                        },
                        tone = if (detail.fieldPermissionSupported) {
                            SemanticStatusTone.SUCCESS
                        } else {
                            SemanticStatusTone.DEFAULT
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun resolveDisplayLabel(
    item: ProfileResourceAccessView,
    unavailableLabel: String
): String {
    val rawLabel = item.label?.trim().orEmpty()
    val code = item.code?.trim().orEmpty()
    if (rawLabel.isNotEmpty() && rawLabel != code) {
        val resolved = resolveServerI18nLabel(rawLabel, "")
        if (resolved.isNotEmpty() && !resolved.startsWith("i18n:")) {
            return resolved
        }
    }
    if (code.isNotEmpty()) {
        // Subscribe to catalog updates; only accept an actual catalog translation for code so raw
        // permission codes (e.g. `users.view`) are never leaked when display metadata is unavailable.
        LocalMessageCatalogVersion.current
        val catalog = LocalMessageCatalog.current
        val codeKey = code.removePrefix("i18n:").trim()
        val translatedCode = catalog?.lookup(codeKey)
        if (!translatedCode.isNullOrBlank() && translatedCode != codeKey && !translatedCode.startsWith("i18n:")) {
            return translatedCode
        }
    }
    return unavailableLabel
}

@Composable
private fun resolveDirectoryLabel(
    directory: List<String>,
    rootLabel: String,
    unavailableLabel: String
): String {
    val resolvedSegments = directory
        .map { entry -> resolveServerI18nLabel(entry, unavailableLabel) }
        .filter { it.isNotBlank() }
    return if (resolvedSegments.isEmpty()) rootLabel else resolvedSegments.joinToString(" / ")
}
