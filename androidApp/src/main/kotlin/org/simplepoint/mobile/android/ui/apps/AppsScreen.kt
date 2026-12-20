package org.simplepoint.mobile.android.ui.apps

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointEmptyState
import org.simplepoint.mobile.core.design.ResolvedThemeMode
import org.simplepoint.mobile.feature.content.ContentKind
import org.simplepoint.mobile.feature.workspace.MobileAppEntry
import org.simplepoint.mobile.feature.workspace.MobileAppMenuGroup
import org.simplepoint.mobile.feature.workspace.MobileAppSubGroup
import org.simplepoint.mobile.feature.workspace.MobileRouteFilter

private const val APPS_GRID_COLUMNS = 4

@Composable
fun AppsScreen(
    entries: List<MobileAppEntry>,
    pinnedAppPaths: List<String> = emptyList(),
    hasContentAccess: Boolean = false,
    hasAiAccess: Boolean = false,
    onOpenContentCenter: (ContentKind) -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onTogglePinApp: (String) -> Unit = {},
    onOpenPublishedPage: (applicationId: String, pageId: String) -> Unit,
    onOpenRoute: (String) -> Unit = {}
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    var keyword by remember { mutableStateOf("") }
    var editingPins by remember { mutableStateOf(false) }
    val pinnedSet = remember(pinnedAppPaths) { pinnedAppPaths.toSet() }

    val filteredEntries = remember(entries, keyword) {
        val kw = keyword.trim()
        if (kw.isEmpty()) {
            entries
        } else {
            entries.filter { entry ->
                entry.title.contains(kw, ignoreCase = true) ||
                    entry.menuHierarchy.any { it.contains(kw, ignoreCase = true) } ||
                    (entry.groupTitle?.contains(kw, ignoreCase = true) == true)
            }
        }
    }

    val menuGroups = remember(filteredEntries, tr.appsDefaultGroup) {
        MobileRouteFilter.groupByMenuHierarchy(filteredEntries, defaultGroupTitle = tr.appsDefaultGroup)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(sp.workspaceColor)
    ) {
        // Show quick search bar & pin-management trigger when user has business apps
        if (entries.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(sp.surfaceColor)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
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
                                        text = tr.appsSearchPlaceholder,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = keyword,
                                    onValueChange = { keyword = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = sp.onSurfaceColor),
                                    cursorBrush = SolidColor(sp.primaryColor),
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
                                        .clickable { keyword = "" }
                                )
                            }
                        }
                    }
                    TextButton(onClick = { editingPins = !editingPins }) {
                        Icon(
                            imageVector = if (editingPins) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (editingPins) tr.pinnedAppsDone else tr.pinnedAppsManage,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (editingPins) {
                    Text(
                        text = tr.pinnedAppsHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.primaryColor
                    )
                }
            }
            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if ((hasContentAccess || hasAiAccess) && keyword.isBlank()) {
                item(key = "apps-platform-quick-capabilities") {
                    val isEn = tr.locale.startsWith("en", ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (hasContentAccess) {
                            SimplePointCard(
                                onClick = { onOpenContentCenter(ContentKind.ANNOUNCEMENT) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Campaign,
                                        contentDescription = null,
                                        tint = sp.primaryColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Text(
                                            text = if (isEn) "Content Center" else "企业内容中心",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = sp.onSurfaceColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isEn) "Notices · Policies · News" else "公告 · 制度 · 新闻",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        if (hasAiAccess) {
                            SimplePointCard(
                                onClick = onOpenAiAssistant,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        tint = sp.primaryColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Text(
                                            text = if (isEn) "AI Assistant" else "AI 全局助手",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = sp.onSurfaceColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isEn) "Policies · Apps · DNA" else "制度问答 · 业务协作",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sp.onSurfaceVariantColor,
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
            if (entries.isEmpty()) {
                item {
                    SimplePointEmptyState(
                        title = tr.appsEmptyTitle,
                        subtitle = tr.appsEmptySubtitle,
                        icon = Icons.Outlined.Apps
                    )
                }
            } else if (menuGroups.isEmpty()) {
                item {
                    SimplePointEmptyState(
                        title = tr.appsNoMatchTitle,
                        subtitle = tr.appsNoMatchSubtitle,
                        icon = Icons.Outlined.Search
                    )
                }
            } else {
                items(menuGroups, key = { it.title }) { group ->
                    MenuHierarchyGroupCard(
                        group = group,
                        pinnedPaths = pinnedSet,
                        editingPins = editingPins,
                        onTogglePinApp = onTogglePinApp,
                        onOpenPublishedPage = onOpenPublishedPage,
                        onOpenRoute = onOpenRoute
                    )
                }
            }
        }
    }
}

/**
 * Renders one top-level menu group card, preserving nested sub-directory levels when present
 * and laying out each level's applications in a clean 4-column icon + title tiled grid.
 */
@Composable
private fun MenuHierarchyGroupCard(
    group: MobileAppMenuGroup,
    pinnedPaths: Set<String>,
    editingPins: Boolean,
    onTogglePinApp: (String) -> Unit,
    onOpenPublishedPage: (applicationId: String, pageId: String) -> Unit,
    onOpenRoute: (String) -> Unit = {}
) {
    val sp = LocalSimplePointTheme.current
    SimplePointCard {
        // Top-level menu header with left accent indicator and count
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                text = group.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${group.totalCount}",
                style = MaterialTheme.typography.labelSmall,
                color = sp.onSurfaceVariantColor
            )
        }

        Spacer(Modifier.height(12.dp))

        group.subGroups.forEachIndexed { subIdx, subGroup: MobileAppSubGroup ->
            if (subIdx > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = sp.outlineVariantColor,
                    thickness = 0.5.dp
                )
            }
            val subTitle = subGroup.title
            if (!subTitle.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = null,
                        tint = sp.onSurfaceVariantColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = subTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = sp.onSurfaceVariantColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 4-column Icon + Name tiled grid
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                subGroup.entries.chunked(APPS_GRID_COLUMNS).forEach { rowEntries ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowEntries.forEach { entry ->
                            AppIconGridTile(
                                entry = entry,
                                isPinned = entry.path in pinnedPaths,
                                showPinState = editingPins || entry.path in pinnedPaths,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                onClick = {
                                    if (editingPins) {
                                        onTogglePinApp(entry.path)
                                    } else {
                                        val appPair = entry.parseAppAndPageIds()
                                        if (appPair != null) {
                                            onOpenPublishedPage(appPair.first, appPair.second)
                                        } else {
                                            onOpenRoute(entry.path)
                                        }
                                    }
                                }
                            )
                        }
                        repeat(APPS_GRID_COLUMNS - rowEntries.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppIconGridTile(
    entry: MobileAppEntry,
    modifier: Modifier = Modifier,
    isPinned: Boolean = false,
    showPinState: Boolean = false,
    onClick: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val isDark = sp.resolvedMode == ResolvedThemeMode.DARK
    val visual = remember(entry.icon, entry.title, entry.id) {
        SimplePointAppIcons.resolve(
            iconName = entry.icon,
            title = entry.title,
            stableKey = entry.id.ifBlank { entry.path }
        )
    }
    val tileBg = if (isDark) visual.containerDark else visual.containerLight
    val iconTint = if (isDark) visual.tintDark else visual.tintLight

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tileBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = entry.title,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
            if (showPinState) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isPinned) sp.primaryColor else sp.surfaceContainerColor,
                    border = BorderStroke(1.dp, sp.surfaceColor),
                    modifier = Modifier.size(18.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = null,
                            tint = if (isPinned) sp.onPrimaryColor else sp.onSurfaceVariantColor,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = entry.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = sp.onSurfaceColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = MaterialTheme.typography.labelSmall.lineHeight
        )
    }
}
