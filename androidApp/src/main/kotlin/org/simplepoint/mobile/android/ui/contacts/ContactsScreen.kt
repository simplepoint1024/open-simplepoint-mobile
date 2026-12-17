package org.simplepoint.mobile.android.ui.contacts

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContactPage
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.android.theme.TenantMarkBadge
import org.simplepoint.mobile.android.theme.UserAvatar
import org.simplepoint.mobile.android.ui.common.InfiniteScrollEffect
import org.simplepoint.mobile.android.ui.common.PaginationListFooter
import org.simplepoint.mobile.feature.contacts.ContactFavoriteItemView
import org.simplepoint.mobile.feature.contacts.ContactMemberDetailView
import org.simplepoint.mobile.feature.contacts.ContactMemberView
import org.simplepoint.mobile.feature.contacts.ContactMyProfileView
import org.simplepoint.mobile.feature.contacts.ContactOrgNodeView
import org.simplepoint.mobile.feature.contacts.ContactProfileUpdateCommand
import org.simplepoint.mobile.feature.contacts.ContactsTabSection
import org.simplepoint.mobile.feature.contacts.ContactsUiState
import org.simplepoint.mobile.feature.contacts.ExternalContactInput
import org.simplepoint.mobile.feature.contacts.ExternalContactScope
import org.simplepoint.mobile.feature.contacts.ExternalContactView
import org.simplepoint.mobile.feature.contacts.FavoriteTargetType
import org.simplepoint.mobile.feature.contacts.FieldVisibility
import org.simplepoint.mobile.feature.workspace.CurrentTenant
import java.text.Collator
import java.util.Locale

data class ContactAvatarLoaderConfig(
    val imageUrlResolver: ((String) -> String?)? = null,
    val authHeadersProvider: (suspend () -> Map<String, String>)? = null
)

private val LocalContactAvatarLoader = staticCompositionLocalOf { ContactAvatarLoaderConfig() }

private enum class ContactsViewMode {
    HOME,
    ORG_DIRECTORY,
    EXTERNAL,
    FAVORITES
}

/**
 * Feishu / DingTalk-inspired enterprise Contacts experience featuring:
 * - Sticky capsule search bar across colleagues & external contacts
 * - Enterprise hero card with tenant logo + indented quick entries (Org Structure, My Dept,
 *   Starred, External Contacts, My Card & Privacy)
 * - Horizontal frequent/starred contact strip & inline top-level departments
 * - Breadcrumb department drill-down with grouped cards, inset hairline dividers & A-Z index rail
 * - 4-column Feishu/DingTalk colleague card with privacy enforcement & native phone export
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    state: ContactsUiState,
    activeTenant: CurrentTenant? = null,
    imageUrlResolver: ((String) -> String?)? = null,
    authHeadersProvider: (suspend () -> Map<String, String>)? = null,
    onRefresh: () -> Unit,
    onSelectSection: (ContactsTabSection) -> Unit,
    onDrillIntoOrg: (ContactOrgNodeView) -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit,
    onJumpMyDepartment: () -> Unit,
    onSearchMembers: (String) -> Unit,
    onToggleMemberFavoritesOnly: () -> Unit,
    onToggleIncludeSubOrgs: () -> Unit,
    onLoadMoreMembers: () -> Unit,
    onOpenMemberDetail: (String) -> Unit,
    onCloseMemberDetail: () -> Unit,
    onOpenMyProfile: () -> Unit,
    onCloseMyProfile: () -> Unit,
    onSaveMyProfile: (ContactProfileUpdateCommand) -> Unit,
    onSearchExternal: (String) -> Unit,
    onSelectExternalGroup: (String?) -> Unit,
    onSelectExternalScope: (ExternalContactScope?) -> Unit,
    onToggleExternalFavoritesOnly: () -> Unit,
    onLoadMoreExternal: () -> Unit,
    onSaveExternalContact: (String?, ExternalContactInput) -> Unit,
    onDeleteExternalContact: (String) -> Unit,
    onToggleFavorite: (FavoriteTargetType, String, Boolean) -> Unit,
    onClearFeedback: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val context = LocalContext.current

    val caps = state.capabilities
    val orgEnabled = caps?.organizationDirectoryEnabled == true
    val sharedEnabled = caps?.sharedExternalContactsEnabled == true
    val allowExport = caps?.allowExportToDeviceContacts != false

    var viewMode by remember(caps?.tenantId, orgEnabled) {
        mutableStateOf(if (orgEnabled) ContactsViewMode.HOME else ContactsViewMode.EXTERNAL)
    }
    var unifiedQuery by remember { mutableStateOf("") }
    var showMyProfileSheet by remember { mutableStateOf(false) }
    var selectedExternalDetail by remember { mutableStateOf<ExternalContactView?>(null) }
    var externalEditorTarget by remember { mutableStateOf<ExternalContactView?>(null) }
    var showExternalEditor by remember { mutableStateOf(false) }
    var pendingDeleteExternal by remember { mutableStateOf<ExternalContactView?>(null) }

    // Synchronize external jump requests (e.g. Global Search -> External Contact)
    LaunchedEffect(state.activeSection, state.externalKeyword) {
        if (state.activeSection == ContactsTabSection.EXTERNAL && state.externalKeyword.isNotBlank()) {
            viewMode = ContactsViewMode.EXTERNAL
        }
    }

    LaunchedEffect(state.statusMessage) {
        val code = state.statusMessage ?: return@LaunchedEffect
        val text = when (code) {
            "profile_saved" -> tr.save
            "external_created", "external_updated" -> tr.save
            "external_deleted" -> tr.delete
            "favorite_added" -> tr.contactsStarAction
            "favorite_removed" -> tr.contactsUnstarAction
            else -> code
        }
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        onClearFeedback()
    }

    val avatarLoader = remember(imageUrlResolver, authHeadersProvider) {
        ContactAvatarLoaderConfig(imageUrlResolver, authHeadersProvider)
    }

    CompositionLocalProvider(LocalContactAvatarLoader provides avatarLoader) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(sp.workspaceColor)
        ) {
            // Sticky Top Bar: Sub-view navigation header (when drilled in) + Capsule Search Bar
            Surface(
                color = sp.surfaceColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (viewMode != ContactsViewMode.HOME && orgEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (viewMode == ContactsViewMode.ORG_DIRECTORY && state.orgBreadcrumb.isNotEmpty()) {
                                            onNavigateBreadcrumb(state.orgBreadcrumb.lastIndex - 1)
                                        } else {
                                            unifiedQuery = ""
                                            if (state.memberKeyword.isNotEmpty()) onSearchMembers("")
                                            if (state.externalKeyword.isNotEmpty()) onSearchExternal("")
                                            viewMode = ContactsViewMode.HOME
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = tr.back,
                                    tint = sp.onSurfaceColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when (viewMode) {
                                        ContactsViewMode.ORG_DIRECTORY -> state.orgBreadcrumb.lastOrNull()?.name
                                            ?: tr.contactsOrgStructureEntry
                                        ContactsViewMode.EXTERNAL -> tr.contactsTabExternal
                                        ContactsViewMode.FAVORITES -> tr.contactsStarredEntryTitle
                                        ContactsViewMode.HOME -> tr.contactsTitle
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = sp.onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (viewMode == ContactsViewMode.EXTERNAL) {
                                IconButton(
                                    onClick = {
                                        externalEditorTarget = null
                                        showExternalEditor = true
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = tr.contactsNewExternal,
                                        tint = sp.primaryColor
                                    )
                                }
                            }
                        }
                    }

                    // Capsule Search Bar (Feishu / DingTalk signature)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CapsuleSearchBar(
                            value = unifiedQuery,
                            placeholder = tr.contactsSearchAllPlaceholder,
                            onValueChange = { next ->
                                unifiedQuery = next
                                if (orgEnabled) onSearchMembers(next)
                                onSearchExternal(next)
                            },
                            onClear = {
                                unifiedQuery = ""
                                if (orgEnabled) onSearchMembers("")
                                onSearchExternal("")
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (viewMode == ContactsViewMode.HOME || !orgEnabled) {
                            Surface(
                                onClick = {
                                    externalEditorTarget = null
                                    showExternalEditor = true
                                },
                                shape = CircleShape,
                                color = sp.surfaceContainerColor,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.PersonAddAlt1,
                                        contentDescription = tr.contactsNewExternal,
                                        tint = sp.primaryColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)

            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearFeedback) { Text(tr.close) }
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = state.loading,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    unifiedQuery.isNotBlank() -> UnifiedSearchResultsContent(
                        state = state,
                        orgEnabled = orgEnabled,
                        onOpenMember = onOpenMemberDetail,
                        onCallPhone = { launchDialer(context, it) },
                        onToggleMemberFavorite = { m ->
                            onToggleFavorite(FavoriteTargetType.MEMBER, m.userId, m.favorite)
                        },
                        onOpenExternal = { selectedExternalDetail = it },
                        onToggleExternalFavorite = { e ->
                            onToggleFavorite(FavoriteTargetType.EXTERNAL, e.id, e.favorite)
                        }
                    )

                    viewMode == ContactsViewMode.HOME && orgEnabled -> ContactsFeishuHomeContent(
                        state = state,
                        activeTenant = activeTenant,
                        imageUrlResolver = imageUrlResolver,
                        authHeadersProvider = authHeadersProvider,
                        onOpenOrgStructure = {
                            onSelectSection(ContactsTabSection.ORGANIZATION)
                            if (state.orgBreadcrumb.isNotEmpty()) onNavigateBreadcrumb(-1)
                            viewMode = ContactsViewMode.ORG_DIRECTORY
                        },
                        onOpenMyDepartment = {
                            onSelectSection(ContactsTabSection.ORGANIZATION)
                            onJumpMyDepartment()
                            viewMode = ContactsViewMode.ORG_DIRECTORY
                        },
                        onOpenFavorites = {
                            onSelectSection(ContactsTabSection.FAVORITES)
                            viewMode = ContactsViewMode.FAVORITES
                        },
                        onOpenExternal = {
                            onSelectSection(ContactsTabSection.EXTERNAL)
                            viewMode = ContactsViewMode.EXTERNAL
                        },
                        onOpenMyCard = {
                            showMyProfileSheet = true
                            onOpenMyProfile()
                        },
                        onDrillIntoOrg = { org ->
                            onSelectSection(ContactsTabSection.ORGANIZATION)
                            onDrillIntoOrg(org)
                            viewMode = ContactsViewMode.ORG_DIRECTORY
                        },
                        onOpenFavoriteItem = { fav ->
                            if (fav.targetType == FavoriteTargetType.MEMBER) {
                                onOpenMemberDetail(fav.targetId)
                            } else {
                                val matched = state.externalContacts.firstOrNull { it.id == fav.targetId }
                                if (matched != null) {
                                    selectedExternalDetail = matched
                                } else {
                                    onSelectSection(ContactsTabSection.EXTERNAL)
                                    viewMode = ContactsViewMode.EXTERNAL
                                }
                            }
                        }
                    )

                    viewMode == ContactsViewMode.ORG_DIRECTORY && orgEnabled -> OrganizationDrillDownContent(
                        state = state,
                        enterpriseName = state.capabilities?.tenantName
                            ?.takeIf { it.isNotBlank() }
                            ?: activeTenant?.tenantName
                            ?: tr.contactsAllMembers,
                        onDrillIntoOrg = onDrillIntoOrg,
                        onNavigateBreadcrumb = onNavigateBreadcrumb,
                        onJumpMyDepartment = onJumpMyDepartment,
                        onToggleFavoritesOnly = onToggleMemberFavoritesOnly,
                        onToggleIncludeSubOrgs = onToggleIncludeSubOrgs,
                        onLoadMore = onLoadMoreMembers,
                        onOpenMember = onOpenMemberDetail,
                        onCallPhone = { launchDialer(context, it) },
                        onToggleFavorite = { member ->
                            onToggleFavorite(FavoriteTargetType.MEMBER, member.userId, member.favorite)
                        }
                    )

                    viewMode == ContactsViewMode.EXTERNAL -> ExternalContactsDirectoryContent(
                        state = state,
                        sharedEnabled = sharedEnabled,
                        orgEnabled = orgEnabled,
                        onSelectGroup = onSelectExternalGroup,
                        onSelectScope = onSelectExternalScope,
                        onToggleFavoritesOnly = onToggleExternalFavoritesOnly,
                        onLoadMore = onLoadMoreExternal,
                        onOpenDetail = { selectedExternalDetail = it },
                        onCallPhone = { launchDialer(context, it) },
                        onToggleFavorite = { ext ->
                            onToggleFavorite(FavoriteTargetType.EXTERNAL, ext.id, ext.favorite)
                        },
                        onOpenFavoritesView = {
                            onSelectSection(ContactsTabSection.FAVORITES)
                            viewMode = ContactsViewMode.FAVORITES
                        }
                    )

                    else -> FavoritesDirectoryContent(
                        state = state,
                        onOpenItem = { item ->
                            if (item.targetType == FavoriteTargetType.MEMBER) {
                                onOpenMemberDetail(item.targetId)
                            } else {
                                val matched = state.externalContacts.firstOrNull { it.id == item.targetId }
                                if (matched != null) {
                                    selectedExternalDetail = matched
                                } else {
                                    onSelectSection(ContactsTabSection.EXTERNAL)
                                    viewMode = ContactsViewMode.EXTERNAL
                                }
                            }
                        },
                        onCallPhone = { launchDialer(context, it) },
                        onUnstar = { item ->
                            onToggleFavorite(item.targetType, item.targetId, true)
                        }
                    )
                }
            }
        }

        // Organization Member Detail Modal Sheet (Feishu/DingTalk Card)
        if (state.selectedMemberDetail != null || state.detailLoading) {
            ModalBottomSheet(
                onDismissRequest = onCloseMemberDetail,
                containerColor = sp.surfaceColor,
                shape = sp.modalShape
            ) {
                val detail = state.selectedMemberDetail
                if (state.detailLoading && detail == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = sp.primaryColor)
                    }
                } else if (detail != null) {
                    MemberDetailSheetContent(
                        detail = detail,
                        allowExport = allowExport,
                        submitting = state.submitting,
                        onToggleFavorite = {
                            onToggleFavorite(FavoriteTargetType.MEMBER, detail.userId, detail.favorite)
                        },
                        onEditMyCard = {
                            onCloseMemberDetail()
                            showMyProfileSheet = true
                            onOpenMyProfile()
                        },
                        onCall = { launchDialer(context, it) },
                        onSms = { launchSms(context, it) },
                        onEmail = { launchEmail(context, it) },
                        onCopy = { copyToClipboard(context, it, tr.contactsCopiedToast) },
                        onExportToPhone = {
                            exportContactToPhone(
                                context = context,
                                name = detail.name,
                                phone = if (detail.phoneVisible) detail.phone else null,
                                email = if (detail.emailVisible) detail.email else null,
                                company = caps?.tenantName ?: activeTenant?.tenantName,
                                jobTitle = detail.jobTitle
                            )
                        }
                    )
                }
            }
        }

        // External Contact Detail Modal Sheet
        selectedExternalDetail?.let { detail ->
            val live = state.externalContacts.firstOrNull { it.id == detail.id } ?: detail
            ModalBottomSheet(
                onDismissRequest = { selectedExternalDetail = null },
                containerColor = sp.surfaceColor,
                shape = sp.modalShape
            ) {
                ExternalDetailSheetContent(
                    contact = live,
                    allowExport = allowExport,
                    onToggleFavorite = {
                        onToggleFavorite(FavoriteTargetType.EXTERNAL, live.id, live.favorite)
                    },
                    onEdit = {
                        selectedExternalDetail = null
                        externalEditorTarget = live
                        showExternalEditor = true
                    },
                    onDelete = {
                        selectedExternalDetail = null
                        pendingDeleteExternal = live
                    },
                    onCall = { launchDialer(context, it) },
                    onSms = { launchSms(context, it) },
                    onEmail = { launchEmail(context, it) },
                    onCopy = { copyToClipboard(context, it, tr.contactsCopiedToast) },
                    onExportToPhone = {
                        exportContactToPhone(
                            context = context,
                            name = live.name,
                            phone = live.phone,
                            email = live.email,
                            company = live.company,
                            jobTitle = live.jobTitle
                        )
                    }
                )
            }
        }

        // My Contact Profile & Privacy Sheet
        if (showMyProfileSheet) {
            ModalBottomSheet(
                onDismissRequest = {
                    showMyProfileSheet = false
                    onCloseMyProfile()
                },
                containerColor = sp.surfaceColor,
                shape = sp.modalShape
            ) {
                MyProfilePrivacySheetContent(
                    profile = state.myProfile,
                    loading = state.myProfileLoading,
                    submitting = state.submitting,
                    onCancel = {
                        showMyProfileSheet = false
                        onCloseMyProfile()
                    },
                    onSave = { command ->
                        onSaveMyProfile(command)
                        showMyProfileSheet = false
                    }
                )
            }
        }

        // External Contact Editor Sheet
        if (showExternalEditor) {
            ModalBottomSheet(
                onDismissRequest = {
                    showExternalEditor = false
                    externalEditorTarget = null
                },
                containerColor = sp.surfaceColor,
                shape = sp.modalShape
            ) {
                ExternalContactEditorSheetContent(
                    editing = externalEditorTarget,
                    sharedSupported = sharedEnabled,
                    submitting = state.submitting,
                    onCancel = {
                        showExternalEditor = false
                        externalEditorTarget = null
                    },
                    onSave = { input ->
                        onSaveExternalContact(externalEditorTarget?.id, input)
                        showExternalEditor = false
                        externalEditorTarget = null
                    }
                )
            }
        }

        // Confirm delete external contact
        pendingDeleteExternal?.let { target ->
            AlertDialog(
                onDismissRequest = { pendingDeleteExternal = null },
                title = { Text(tr.contactsDeleteConfirmTitle) },
                text = { Text("${tr.contactsDeleteConfirmBody} (${target.name})") },
                confirmButton = {
                    Button(
                        onClick = {
                            onDeleteExternalContact(target.id)
                            pendingDeleteExternal = null
                        }
                    ) { Text(tr.delete) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteExternal = null }) { Text(tr.cancel) }
                }
            )
        }
    }
}

@Composable
private fun CapsuleSearchBar(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = sp.surfaceContainerColor,
        modifier = modifier.height(40.dp)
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
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = sp.onSurfaceVariantColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = sp.onSurfaceColor),
                    cursorBrush = SolidColor(sp.primaryColor),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Outlined.Clear,
                    contentDescription = tr.clearSearch,
                    tint = sp.onSurfaceVariantColor,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClear)
                )
            }
        }
    }
}

/**
 * Feishu / DingTalk Contacts Landing Hub:
 * Enterprise Hero Card with indented quick entries + Starred frequent strip + Direct top-level departments.
 */
@Composable
private fun ContactsFeishuHomeContent(
    state: ContactsUiState,
    activeTenant: CurrentTenant?,
    imageUrlResolver: ((String) -> String?)?,
    authHeadersProvider: (suspend () -> Map<String, String>)?,
    onOpenOrgStructure: () -> Unit,
    onOpenMyDepartment: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenExternal: () -> Unit,
    onOpenMyCard: () -> Unit,
    onDrillIntoOrg: (ContactOrgNodeView) -> Unit,
    onOpenFavoriteItem: (ContactFavoriteItemView) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val caps = state.capabilities
    val enterpriseTitle = caps?.tenantName?.takeIf { it.isNotBlank() }
        ?: activeTenant?.let { tr.tenantDisplayName(it) }
        ?: tr.contactsTabOrg
    val rootDepts = remember(state.childOrgs, state.orgBreadcrumb) {
        if (state.orgBreadcrumb.isEmpty()) state.childOrgs else emptyList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Enterprise Organization Hero Card (Feishu / DingTalk hallmark)
        item {
            Surface(
                shape = sp.cardShape,
                color = sp.surfaceColor,
                border = BorderStroke(0.6.dp, sp.outlineVariantColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Enterprise Header Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenOrgStructure)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TenantMarkBadge(
                            tenantType = activeTenant?.tenantType ?: caps?.tenantType ?: "ORGANIZATION",
                            tenantLogo = activeTenant?.tenantLogo,
                            size = 40.dp,
                            imageUrlResolver = imageUrlResolver,
                            authHeadersProvider = authHeadersProvider
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = enterpriseTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SimplePointStatusBadge(
                                    label = tr.tenantTypeLabel(activeTenant?.tenantType ?: caps?.tenantType),
                                    tone = org.simplepoint.mobile.core.design.SemanticStatusTone.PRIMARY
                                )
                                if (state.memberTotal > 0L) {
                                    Text(
                                        text = "${state.memberTotal}${tr.contactsMemberCountSuffix}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = sp.onSurfaceVariantColor
                        )
                    }

                    HorizontalDivider(
                        color = sp.outlineVariantColor,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    // Indented Organization Entries (like Feishu/DingTalk tree under company name)
                    FeishuEntryRow(
                        icon = Icons.Outlined.AccountTree,
                        iconBg = Color(0xFF3370FF).copy(alpha = 0.12f),
                        iconTint = Color(0xFF3370FF),
                        title = tr.contactsOrgStructureEntry,
                        subtitle = tr.contactsOrgStructureSubtitle,
                        indented = true,
                        onClick = onOpenOrgStructure
                    )

                    if (!caps?.currentUserOrgId.isNullOrBlank()) {
                        HorizontalDivider(
                            color = sp.outlineVariantColor,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 76.dp, end = 16.dp)
                        )
                        FeishuEntryRow(
                            icon = Icons.Outlined.Groups,
                            iconBg = Color(0xFF0891B2).copy(alpha = 0.12f),
                            iconTint = Color(0xFF0891B2),
                            title = tr.contactsMyDepartment,
                            subtitle = tr.contactsMyDepartmentSubtitle,
                            indented = true,
                            onClick = onOpenMyDepartment
                        )
                    }

                    HorizontalDivider(
                        color = sp.outlineVariantColor,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 76.dp, end = 16.dp)
                    )
                    FeishuEntryRow(
                        icon = Icons.Outlined.Badge,
                        iconBg = Color(0xFF722ED1).copy(alpha = 0.12f),
                        iconTint = Color(0xFF722ED1),
                        title = tr.contactsMyProfileButton,
                        subtitle = tr.contactsMyCardSubtitle,
                        indented = true,
                        onClick = onOpenMyCard
                    )
                }
            }
        }

        // 2. External Contacts & Starred Contacts Card
        item {
            Surface(
                shape = sp.cardShape,
                color = sp.surfaceColor,
                border = BorderStroke(0.6.dp, sp.outlineVariantColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    FeishuEntryRow(
                        icon = Icons.Outlined.Star,
                        iconBg = Color(0xFFFAAD14).copy(alpha = 0.14f),
                        iconTint = Color(0xFFD48806),
                        title = tr.contactsStarredEntryTitle,
                        subtitle = tr.contactsStarredEntrySubtitle,
                        trailingCount = state.favorites.size.takeIf { it > 0 },
                        onClick = onOpenFavorites
                    )
                    HorizontalDivider(
                        color = sp.outlineVariantColor,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                    )
                    FeishuEntryRow(
                        icon = Icons.Outlined.ContactPage,
                        iconBg = Color(0xFF0F9D58).copy(alpha = 0.12f),
                        iconTint = Color(0xFF0F9D58),
                        title = tr.contactsTabExternal,
                        subtitle = tr.contactsExternalEntrySubtitle,
                        trailingCount = state.externalTotal.toInt().takeIf { it > 0 },
                        onClick = onOpenExternal
                    )
                }
            }
        }

        // 3. Frequent / Starred Colleagues Strip (1-tap quick access)
        if (state.favorites.isNotEmpty()) {
            item {
                Surface(
                    shape = sp.cardShape,
                    color = sp.surfaceColor,
                    border = BorderStroke(0.6.dp, sp.outlineVariantColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tr.contactsFrequentTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceColor
                            )
                            Text(
                                text = "${state.favorites.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            state.favorites.take(12).forEach { fav ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(58.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenFavoriteItem(fav) }
                                        .padding(vertical = 4.dp)
                                ) {
                                    ContactAvatar(name = fav.name, avatarUrl = fav.avatarUrl, size = 44.dp)
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = fav.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Direct Top-Level Departments Preview Card (immediate 1-tap drill-down like DingTalk/Feishu)
        if (rootDepts.isNotEmpty()) {
            item {
                Text(
                    text = tr.contactsTopDepartmentsTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceVariantColor,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
            item {
                GroupedDepartmentCard(
                    departments = rootDepts,
                    onDrillIntoOrg = onDrillIntoOrg
                )
            }
        }
    }
}

@Composable
private fun FeishuEntryRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    trailingCount: Int? = null,
    indented: Boolean = false,
    onClick: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                start = if (indented) 26.dp else 16.dp,
                end = 14.dp,
                top = 12.dp,
                bottom = 12.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = sp.onSurfaceColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingCount != null) {
            Text(
                text = trailingCount.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = sp.onSurfaceVariantColor
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = sp.onSurfaceVariantColor,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun GroupedDepartmentCard(
    departments: List<ContactOrgNodeView>,
    onDrillIntoOrg: (ContactOrgNodeView) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    Surface(
        shape = sp.cardShape,
        color = sp.surfaceColor,
        border = BorderStroke(0.6.dp, sp.outlineVariantColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            departments.forEachIndexed { idx, org ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDrillIntoOrg(org) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(sp.selectedColor.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Apartment,
                            contentDescription = null,
                            tint = sp.primaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = org.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = sp.onSurfaceColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        org.leaderName?.takeIf { it.isNotBlank() }?.let { leader ->
                            Text(
                                text = "${tr.contactsLeaderBadge}：$leader",
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "${org.totalMemberCount}${tr.contactsMemberCountSuffix}",
                        style = MaterialTheme.typography.labelMedium,
                        color = sp.onSurfaceVariantColor
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = sp.onSurfaceVariantColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (idx < departments.lastIndex) {
                    HorizontalDivider(
                        color = sp.outlineVariantColor,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OrganizationDrillDownContent(
    state: ContactsUiState,
    enterpriseName: String,
    onDrillIntoOrg: (ContactOrgNodeView) -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit,
    onJumpMyDepartment: () -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onToggleIncludeSubOrgs: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenMember: (String) -> Unit,
    onCallPhone: (String) -> Unit,
    onToggleFavorite: (ContactMemberView) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val showIndexRail = state.childOrgs.isEmpty() && state.members.size >= 6
    val memberSectionOffsets = remember(state.members, showIndexRail) {
        if (!showIndexRail) emptyMap()
        else buildLetterIndexMap(state.members.map { it.name }, baseIndex = 2)
    }

    InfiniteScrollEffect(
        listState = listState,
        hasMore = state.memberHasNext,
        isLoading = state.loading,
        hasError = !state.errorMessage.isNullOrBlank(),
        onLoadMore = onLoadMore
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = if (showIndexRail) 28.dp else 14.dp,
                top = 12.dp,
                bottom = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Feishu/DingTalk Horizontal Breadcrumb Strip
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = sp.surfaceColor,
                    border = BorderStroke(0.6.dp, sp.outlineVariantColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val atRoot = state.orgBreadcrumb.isEmpty()
                        Text(
                            text = enterpriseName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (atRoot) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (atRoot) sp.onSurfaceColor else sp.primaryColor,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = !atRoot) { onNavigateBreadcrumb(-1) }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        state.orgBreadcrumb.forEachIndexed { idx, crumb ->
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = sp.onSurfaceVariantColor,
                                modifier = Modifier.size(16.dp)
                            )
                            val isLast = idx == state.orgBreadcrumb.lastIndex
                            Text(
                                text = crumb.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isLast) sp.onSurfaceColor else sp.primaryColor,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = !isLast) { onNavigateBreadcrumb(idx) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Filter Pills
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!state.capabilities?.currentUserOrgId.isNullOrBlank()) {
                        FilterChip(
                            selected = state.activeOrgId == state.capabilities?.currentUserOrgId,
                            onClick = onJumpMyDepartment,
                            label = { Text(tr.contactsMyDepartment) }
                        )
                    }
                    FilterChip(
                        selected = state.memberFavoritesOnly,
                        onClick = onToggleFavoritesOnly,
                        label = { Text(tr.contactsFavoritesOnly) }
                    )
                    if (state.orgBreadcrumb.isNotEmpty()) {
                        FilterChip(
                            selected = state.includeSubOrgs,
                            onClick = onToggleIncludeSubOrgs,
                            label = { Text(tr.contactsIncludeSubOrgs) }
                        )
                    }
                }
            }

            // Sub-Departments Grouped Card
            if (state.childOrgs.isNotEmpty() && !state.memberFavoritesOnly) {
                item {
                    Text(
                        text = "${tr.contactsSubDepartments} (${state.childOrgs.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceVariantColor,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                item {
                    GroupedDepartmentCard(
                        departments = state.childOrgs,
                        onDrillIntoOrg = onDrillIntoOrg
                    )
                }
            }

            // Members List
            if (state.loading && state.members.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = sp.primaryColor)
                    }
                }
            } else if (state.members.isEmpty() && state.childOrgs.isEmpty()) {
                item { EmptyPlaceholder(message = tr.contactsEmptyMembers) }
            } else if (state.members.isNotEmpty()) {
                item {
                    Text(
                        text = "${tr.contactsTabOrg} (${state.memberTotal.coerceAtLeast(state.members.size.toLong())})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceVariantColor,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                itemsIndexed(state.members, key = { _, m -> "member:${m.userId}" }) { index, member ->
                    val isFirst = index == 0
                    val isLast = index == state.members.lastIndex
                    GroupedMemberRow(
                        member = member,
                        isFirst = isFirst,
                        isLast = isLast,
                        onClick = { onOpenMember(member.userId) },
                        onCallPhone = onCallPhone,
                        onToggleFavorite = { onToggleFavorite(member) }
                    )
                }
                item(key = "org_members_pagination_footer") {
                    PaginationListFooter(
                        loadedCount = state.members.size,
                        totalCount = state.memberTotal.coerceAtLeast(state.members.size.toLong()),
                        hasMore = state.memberHasNext,
                        loadingMore = state.loading && state.members.isNotEmpty(),
                        errorMessage = null,
                        onLoadMore = onLoadMore
                    )
                }
            }
        }

        if (showIndexRail && memberSectionOffsets.isNotEmpty()) {
            AlphabetIndexRail(
                availableLetters = memberSectionOffsets.keys,
                onSelectLetter = { letter ->
                    memberSectionOffsets[letter]?.let { idx ->
                        coroutineScope.launch { listState.scrollToItem(idx) }
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 3.dp)
            )
        }
    }
}

@Composable
private fun ExternalContactsDirectoryContent(
    state: ContactsUiState,
    sharedEnabled: Boolean,
    orgEnabled: Boolean,
    onSelectGroup: (String?) -> Unit,
    onSelectScope: (ExternalContactScope?) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenDetail: (ExternalContactView) -> Unit,
    onCallPhone: (String) -> Unit,
    onToggleFavorite: (ExternalContactView) -> Unit,
    onOpenFavoritesView: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val showIndexRail = state.externalContacts.size >= 6
    val offsets = remember(state.externalContacts, showIndexRail) {
        if (!showIndexRail) emptyMap()
        else buildLetterIndexMap(state.externalContacts.map { it.name }, baseIndex = 2)
    }

    InfiniteScrollEffect(
        listState = listState,
        hasMore = state.externalHasNext,
        isLoading = state.loading,
        hasError = !state.errorMessage.isNullOrBlank(),
        onLoadMore = onLoadMore
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = if (showIndexRail) 28.dp else 14.dp,
                top = 12.dp,
                bottom = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!orgEnabled && state.favorites.isNotEmpty()) {
                item {
                    Surface(
                        shape = sp.cardShape,
                        color = sp.surfaceColor,
                        border = BorderStroke(0.6.dp, sp.outlineVariantColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FeishuEntryRow(
                            icon = Icons.Outlined.Star,
                            iconBg = Color(0xFFFAAD14).copy(alpha = 0.14f),
                            iconTint = Color(0xFFD48806),
                            title = tr.contactsStarredEntryTitle,
                            subtitle = tr.contactsStarredEntrySubtitle,
                            trailingCount = state.favorites.size,
                            onClick = onOpenFavoritesView
                        )
                    }
                }
            }

            // Scope & Group Filters
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (sharedEnabled) {
                        FilterChip(
                            selected = state.selectedExternalScope == null,
                            onClick = { onSelectScope(null) },
                            label = { Text(tr.contactsScopeAll) }
                        )
                        FilterChip(
                            selected = state.selectedExternalScope == ExternalContactScope.PERSONAL,
                            onClick = { onSelectScope(ExternalContactScope.PERSONAL) },
                            label = { Text(tr.contactsScopePersonal) }
                        )
                        FilterChip(
                            selected = state.selectedExternalScope == ExternalContactScope.SHARED,
                            onClick = { onSelectScope(ExternalContactScope.SHARED) },
                            label = { Text(tr.contactsScopeShared) }
                        )
                    }
                    FilterChip(
                        selected = state.externalFavoritesOnly,
                        onClick = onToggleFavoritesOnly,
                        label = { Text(tr.contactsFavoritesOnly) }
                    )
                    state.externalGroups.forEach { grp ->
                        FilterChip(
                            selected = state.selectedExternalGroup == grp,
                            onClick = {
                                onSelectGroup(if (state.selectedExternalGroup == grp) null else grp)
                            },
                            label = { Text(grp) }
                        )
                    }
                }
            }

            if (state.loading && state.externalContacts.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = sp.primaryColor)
                    }
                }
            } else if (state.externalContacts.isEmpty()) {
                item { EmptyPlaceholder(message = tr.contactsEmptyExternal) }
            } else {
                itemsIndexed(state.externalContacts, key = { _, c -> "ext:${c.id}" }) { index, contact ->
                    GroupedExternalRow(
                        contact = contact,
                        isFirst = index == 0,
                        isLast = index == state.externalContacts.lastIndex,
                        onClick = { onOpenDetail(contact) },
                        onCallPhone = onCallPhone,
                        onToggleFavorite = { onToggleFavorite(contact) }
                    )
                }
                item(key = "external_contacts_pagination_footer") {
                    PaginationListFooter(
                        loadedCount = state.externalContacts.size,
                        totalCount = state.externalTotal.coerceAtLeast(state.externalContacts.size.toLong()),
                        hasMore = state.externalHasNext,
                        loadingMore = state.loading && state.externalContacts.isNotEmpty(),
                        errorMessage = null,
                        onLoadMore = onLoadMore
                    )
                }
            }
        }

        if (showIndexRail && offsets.isNotEmpty()) {
            AlphabetIndexRail(
                availableLetters = offsets.keys,
                onSelectLetter = { letter ->
                    offsets[letter]?.let { idx ->
                        coroutineScope.launch { listState.scrollToItem(idx) }
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 3.dp)
            )
        }
    }
}

@Composable
private fun FavoritesDirectoryContent(
    state: ContactsUiState,
    onOpenItem: (ContactFavoriteItemView) -> Unit,
    onCallPhone: (String) -> Unit,
    onUnstar: (ContactFavoriteItemView) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val showIndexRail = state.favorites.size >= 6
    val offsets = remember(state.favorites, showIndexRail) {
        if (!showIndexRail) emptyMap()
        else buildLetterIndexMap(state.favorites.map { it.name }, baseIndex = 0)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = if (showIndexRail) 28.dp else 14.dp,
                top = 12.dp,
                bottom = 20.dp
            )
        ) {
            if (state.loading && state.favorites.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = sp.primaryColor)
                    }
                }
            } else if (state.favorites.isEmpty()) {
                item { EmptyPlaceholder(message = tr.contactsEmptyFavorites) }
            } else {
                itemsIndexed(state.favorites, key = { _, f -> "${f.targetType}:${f.targetId}" }) { index, item ->
                    val shape = groupedRowShape(index == 0, index == state.favorites.lastIndex)
                    Surface(
                        onClick = { onOpenItem(item) },
                        shape = shape,
                        color = sp.surfaceColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ContactAvatar(name = item.name, avatarUrl = item.avatarUrl, size = 44.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = sp.onSurfaceColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        SimplePointStatusBadge(
                                            label = if (item.targetType == FavoriteTargetType.MEMBER) {
                                                tr.contactsTabOrg
                                            } else {
                                                tr.contactsTabExternal
                                            },
                                            tone = if (item.targetType == FavoriteTargetType.MEMBER) {
                                                org.simplepoint.mobile.core.design.SemanticStatusTone.PRIMARY
                                            } else {
                                                org.simplepoint.mobile.core.design.SemanticStatusTone.INFO
                                            }
                                        )
                                    }
                                    val sub = item.subtitle?.takeIf { it.isNotBlank() }
                                        ?: item.phone?.takeIf { item.phoneVisible && it.isNotBlank() }
                                    if (!sub.isNullOrBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = sp.onSurfaceVariantColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (item.phoneVisible && !item.phone.isNullOrBlank()) {
                                    IconButton(
                                        onClick = { onCallPhone(item.phone!!) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Phone,
                                            contentDescription = tr.contactsCallAction,
                                            tint = sp.primaryColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onUnstar(item) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Star,
                                        contentDescription = tr.contactsUnstarAction,
                                        tint = Color(0xFFFAAD14),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (index < state.favorites.lastIndex) {
                                HorizontalDivider(
                                    color = sp.outlineVariantColor,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(start = 70.dp, end = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showIndexRail && offsets.isNotEmpty()) {
            AlphabetIndexRail(
                availableLetters = offsets.keys,
                onSelectLetter = { letter ->
                    offsets[letter]?.let { idx ->
                        coroutineScope.launch { listState.scrollToItem(idx) }
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 3.dp)
            )
        }
    }
}

@Composable
private fun UnifiedSearchResultsContent(
    state: ContactsUiState,
    orgEnabled: Boolean,
    onOpenMember: (String) -> Unit,
    onCallPhone: (String) -> Unit,
    onToggleMemberFavorite: (ContactMemberView) -> Unit,
    onOpenExternal: (ExternalContactView) -> Unit,
    onToggleExternalFavorite: (ExternalContactView) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val hasMembers = orgEnabled && state.members.isNotEmpty()
    val hasExternal = state.externalContacts.isNotEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.loading && !hasMembers && !hasExternal) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = sp.primaryColor)
                }
            }
        } else if (!hasMembers && !hasExternal) {
            item { EmptyPlaceholder(message = tr.contactsEmptyMembers) }
        } else {
            if (hasMembers) {
                item {
                    Text(
                        text = "${tr.contactsTabOrg} (${state.members.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceVariantColor,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                itemsIndexed(state.members, key = { _, m -> "s-member:${m.userId}" }) { idx, member ->
                    GroupedMemberRow(
                        member = member,
                        isFirst = idx == 0,
                        isLast = idx == state.members.lastIndex,
                        onClick = { onOpenMember(member.userId) },
                        onCallPhone = onCallPhone,
                        onToggleFavorite = { onToggleMemberFavorite(member) }
                    )
                }
            }
            if (hasExternal) {
                item {
                    Text(
                        text = "${tr.contactsTabExternal} (${state.externalContacts.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceVariantColor,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                itemsIndexed(state.externalContacts, key = { _, c -> "s-ext:${c.id}" }) { idx, ext ->
                    GroupedExternalRow(
                        contact = ext,
                        isFirst = idx == 0,
                        isLast = idx == state.externalContacts.lastIndex,
                        onClick = { onOpenExternal(ext) },
                        onCallPhone = onCallPhone,
                        onToggleFavorite = { onToggleExternalFavorite(ext) }
                    )
                }
            }
        }
    }
}

private fun groupedRowShape(isFirst: Boolean, isLast: Boolean): RoundedCornerShape = when {
    isFirst && isLast -> RoundedCornerShape(14.dp)
    isFirst -> RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
    isLast -> RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)
    else -> RoundedCornerShape(0.dp)
}

@Composable
private fun GroupedMemberRow(
    member: ContactMemberView,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    onCallPhone: (String) -> Unit,
    onToggleFavorite: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    Surface(
        onClick = onClick,
        shape = groupedRowShape(isFirst, isLast),
        color = sp.surfaceColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ContactAvatar(name = member.name, avatarUrl = member.avatarUrl, size = 44.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = sp.onSurfaceColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (member.self) {
                            SimplePointStatusBadge(
                                label = tr.contactsSelfBadge,
                                tone = org.simplepoint.mobile.core.design.SemanticStatusTone.PRIMARY
                            )
                        }
                        if (member.departmentLeader) {
                            SimplePointStatusBadge(
                                label = tr.contactsLeaderBadge,
                                tone = org.simplepoint.mobile.core.design.SemanticStatusTone.WARNING
                            )
                        }
                    }
                    val subtitle = listOfNotNull(
                        member.jobTitle?.takeIf { it.isNotBlank() },
                        member.orgName?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = sp.onSurfaceVariantColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (member.phoneVisible && !member.phone.isNullOrBlank()) {
                    IconButton(
                        onClick = { onCallPhone(member.phone!!) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Phone,
                            contentDescription = tr.contactsCallAction,
                            tint = sp.primaryColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (member.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (member.favorite) tr.contactsUnstarAction else tr.contactsStarAction,
                        tint = if (member.favorite) Color(0xFFFAAD14) else sp.onSurfaceVariantColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (!isLast) {
                HorizontalDivider(
                    color = sp.outlineVariantColor,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 70.dp, end = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun GroupedExternalRow(
    contact: ExternalContactView,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    onCallPhone: (String) -> Unit,
    onToggleFavorite: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    Surface(
        onClick = onClick,
        shape = groupedRowShape(isFirst, isLast),
        color = sp.surfaceColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ContactAvatar(name = contact.name, size = 44.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = sp.onSurfaceColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (contact.scopeType == ExternalContactScope.SHARED) {
                            SimplePointStatusBadge(
                                label = tr.contactsScopeShared,
                                tone = org.simplepoint.mobile.core.design.SemanticStatusTone.INFO
                            )
                        }
                    }
                    val subtitle = listOfNotNull(
                        contact.company?.takeIf { it.isNotBlank() },
                        contact.jobTitle?.takeIf { it.isNotBlank() },
                        contact.groupName?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = sp.onSurfaceVariantColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!contact.phone.isNullOrBlank()) {
                    IconButton(
                        onClick = { onCallPhone(contact.phone!!) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Phone,
                            contentDescription = tr.contactsCallAction,
                            tint = sp.primaryColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (contact.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (contact.favorite) tr.contactsUnstarAction else tr.contactsStarAction,
                        tint = if (contact.favorite) Color(0xFFFAAD14) else sp.onSurfaceVariantColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (!isLast) {
                HorizontalDivider(
                    color = sp.outlineVariantColor,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 70.dp, end = 14.dp)
                )
            }
        }
    }
}

/**
 * Feishu / DingTalk style colleague card sheet with large avatar hero, equal-width 4-column
 * quick action bar, and grouped copyable information rows.
 */
@Composable
private fun MemberDetailSheetContent(
    detail: ContactMemberDetailView,
    allowExport: Boolean,
    submitting: Boolean,
    onToggleFavorite: () -> Unit,
    onEditMyCard: () -> Unit,
    onCall: (String) -> Unit,
    onSms: (String) -> Unit,
    onEmail: (String) -> Unit,
    onCopy: (String) -> Unit,
    onExportToPhone: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val phone = detail.phone?.takeIf { it.isNotBlank() }
    val email = detail.email?.takeIf { it.isNotBlank() }
    val canCall = detail.phoneVisible && phone != null
    val canEmail = detail.emailVisible && email != null
    val canExport = allowExport && (canCall || canEmail)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Feishu-style Hero Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ContactAvatar(name = detail.name, avatarUrl = detail.avatarUrl, size = 62.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = detail.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = sp.onSurfaceColor
                    )
                    if (detail.self) {
                        SimplePointStatusBadge(
                            label = tr.contactsSelfBadge,
                            tone = org.simplepoint.mobile.core.design.SemanticStatusTone.PRIMARY
                        )
                    }
                    if (detail.departmentLeader) {
                        SimplePointStatusBadge(
                            label = tr.contactsLeaderBadge,
                            tone = org.simplepoint.mobile.core.design.SemanticStatusTone.WARNING
                        )
                    }
                }
                detail.jobTitle?.takeIf { it.isNotBlank() }?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium, color = sp.onSurfaceVariantColor)
                }
                val pathText = detail.orgPath.joinToString(" / ") { it.name }.ifBlank { detail.orgName.orEmpty() }
                if (pathText.isNotBlank()) {
                    Text(text = pathText, style = MaterialTheme.typography.bodySmall, color = sp.onSurfaceVariantColor)
                }
            }
            IconButton(onClick = onToggleFavorite, enabled = !submitting) {
                Icon(
                    imageVector = if (detail.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (detail.favorite) tr.contactsUnstarAction else tr.contactsStarAction,
                    tint = if (detail.favorite) Color(0xFFFAAD14) else sp.onSurfaceVariantColor
                )
            }
        }

        // Feishu / DingTalk 4-Column Quick Action Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            FeishuActionCircle(
                icon = Icons.Outlined.Phone,
                label = tr.contactsCallAction,
                enabled = canCall,
                tint = Color(0xFF3370FF),
                modifier = Modifier.weight(1f),
                onClick = { phone?.let(onCall) }
            )
            FeishuActionCircle(
                icon = Icons.Outlined.Sms,
                label = tr.contactsSmsAction,
                enabled = canCall,
                tint = Color(0xFF00B365),
                modifier = Modifier.weight(1f),
                onClick = { phone?.let(onSms) }
            )
            FeishuActionCircle(
                icon = Icons.Outlined.Email,
                label = tr.contactsEmailAction,
                enabled = canEmail,
                tint = Color(0xFF5B5CE6),
                modifier = Modifier.weight(1f),
                onClick = { email?.let(onEmail) }
            )
            if (detail.self) {
                FeishuActionCircle(
                    icon = Icons.Outlined.Edit,
                    label = tr.contactsMyProfileButton,
                    enabled = true,
                    tint = Color(0xFF722ED1),
                    modifier = Modifier.weight(1f),
                    onClick = onEditMyCard
                )
            } else {
                FeishuActionCircle(
                    icon = Icons.Outlined.PersonAddAlt1,
                    label = tr.contactsSaveToPhoneAction,
                    enabled = canExport,
                    tint = Color(0xFFEA8C00),
                    modifier = Modifier.weight(1f),
                    onClick = onExportToPhone
                )
            }
        }

        // Grouped Structured Info Card with copy buttons
        Surface(
            shape = sp.cardShape,
            color = sp.surfaceContainerColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                DetailInfoRow(
                    label = tr.contactsPhoneLabel,
                    value = phone ?: if (detail.phoneVisibility == FieldVisibility.HIDDEN) tr.contactsHiddenValue else tr.emptyDash,
                    badge = if (detail.phoneVisibility == FieldVisibility.MASKED) tr.contactsMaskedBadge else null,
                    onCopy = if (canCall) { { onCopy(phone!!) } } else null
                )
                HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                DetailInfoRow(
                    label = tr.contactsEmailLabel,
                    value = email ?: if (detail.emailVisibility == FieldVisibility.HIDDEN) tr.contactsHiddenValue else tr.emptyDash,
                    badge = if (detail.emailVisibility == FieldVisibility.MASKED) tr.contactsMaskedBadge else null,
                    onCopy = if (canEmail) { { onCopy(email!!) } } else null
                )
                HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                DetailInfoRow(
                    label = tr.contactsDepartmentLabel,
                    value = detail.orgPath.joinToString(" / ") { it.name }.ifBlank { detail.orgName ?: tr.emptyDash }
                )
                detail.departmentLeaderName?.takeIf { it.isNotBlank() }?.let {
                    HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                    DetailInfoRow(label = tr.contactsLeaderLabel, value = it)
                }
                detail.employeeNo?.takeIf { it.isNotBlank() }?.let { empNo ->
                    HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                    DetailInfoRow(label = tr.contactsEmployeeNoLabel, value = empNo, onCopy = { onCopy(empNo) })
                }
                detail.workLocation?.takeIf { it.isNotBlank() }?.let { loc ->
                    HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                    DetailInfoRow(label = tr.contactsWorkLocationLabel, value = loc)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ExternalDetailSheetContent(
    contact: ExternalContactView,
    allowExport: Boolean,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCall: (String) -> Unit,
    onSms: (String) -> Unit,
    onEmail: (String) -> Unit,
    onCopy: (String) -> Unit,
    onExportToPhone: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val phone = contact.phone?.takeIf { it.isNotBlank() }
    val email = contact.email?.takeIf { it.isNotBlank() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ContactAvatar(name = contact.name, size = 62.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = sp.onSurfaceColor
                )
                val sub = listOfNotNull(
                    contact.company?.takeIf { it.isNotBlank() },
                    contact.department?.takeIf { it.isNotBlank() },
                    contact.jobTitle?.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                if (sub.isNotBlank()) {
                    Text(text = sub, style = MaterialTheme.typography.bodySmall, color = sp.onSurfaceVariantColor)
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (contact.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (contact.favorite) tr.contactsUnstarAction else tr.contactsStarAction,
                    tint = if (contact.favorite) Color(0xFFFAAD14) else sp.onSurfaceVariantColor
                )
            }
        }

        // 4-Column Feishu Action Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            FeishuActionCircle(
                icon = Icons.Outlined.Phone,
                label = tr.contactsCallAction,
                enabled = phone != null,
                tint = Color(0xFF3370FF),
                modifier = Modifier.weight(1f),
                onClick = { phone?.let(onCall) }
            )
            FeishuActionCircle(
                icon = Icons.Outlined.Sms,
                label = tr.contactsSmsAction,
                enabled = phone != null,
                tint = Color(0xFF00B365),
                modifier = Modifier.weight(1f),
                onClick = { phone?.let(onSms) }
            )
            FeishuActionCircle(
                icon = Icons.Outlined.Email,
                label = tr.contactsEmailAction,
                enabled = email != null,
                tint = Color(0xFF5B5CE6),
                modifier = Modifier.weight(1f),
                onClick = { email?.let(onEmail) }
            )
            FeishuActionCircle(
                icon = Icons.Outlined.PersonAddAlt1,
                label = tr.contactsSaveToPhoneAction,
                enabled = allowExport && (phone != null || email != null),
                tint = Color(0xFFEA8C00),
                modifier = Modifier.weight(1f),
                onClick = onExportToPhone
            )
        }

        Surface(
            shape = sp.cardShape,
            color = sp.surfaceContainerColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                DetailInfoRow(
                    label = tr.contactsPhoneLabel,
                    value = phone ?: tr.emptyDash,
                    onCopy = phone?.let { { onCopy(it) } }
                )
                HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                DetailInfoRow(
                    label = tr.contactsEmailLabel,
                    value = email ?: tr.emptyDash,
                    onCopy = email?.let { { onCopy(it) } }
                )
                contact.company?.takeIf { it.isNotBlank() }?.let {
                    HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                    DetailInfoRow(label = tr.contactsCompanyLabel, value = it)
                }
                contact.groupName?.takeIf { it.isNotBlank() }?.let {
                    HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                    DetailInfoRow(label = tr.contactsGroupLabel, value = it)
                }
                contact.address?.takeIf { it.isNotBlank() }?.let {
                    HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                    DetailInfoRow(label = tr.contactsAddressLabel, value = it)
                }
                contact.remark?.takeIf { it.isNotBlank() }?.let {
                    HorizontalDivider(color = sp.outlineVariantColor, thickness = 0.5.dp)
                    DetailInfoRow(label = tr.contactsRemarkLabel, value = it)
                }
            }
        }

        if (contact.editable) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = sp.buttonShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr.edit)
                }
                OutlinedButton(
                    onClick = onDelete,
                    shape = sp.buttonShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = Color(sp.colors.error),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(tr.delete, color = Color(sp.colors.error))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun FeishuActionCircle(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val effectiveTint = if (enabled) tint else sp.onSurfaceVariantColor.copy(alpha = 0.35f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    if (enabled) tint.copy(alpha = 0.12f)
                    else sp.surfaceContainerColor
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = effectiveTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) sp.onSurfaceColor else sp.onSurfaceVariantColor.copy(alpha = 0.45f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String,
    badge: String? = null,
    onCopy: (() -> Unit)? = null
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = sp.onSurfaceVariantColor
        )
        Spacer(Modifier.width(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = sp.onSurfaceColor,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                SimplePointStatusBadge(
                    label = badge,
                    tone = org.simplepoint.mobile.core.design.SemanticStatusTone.WARNING
                )
            }
            if (onCopy != null) {
                IconButton(onClick = onCopy, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = tr.contactsCopyAction,
                        tint = sp.primaryColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactAvatar(
    name: String,
    avatarUrl: String? = null,
    size: androidx.compose.ui.unit.Dp = 44.dp
) {
    val loader = LocalContactAvatarLoader.current
    UserAvatar(
        name = name,
        avatarUrl = avatarUrl,
        size = size,
        imageUrlResolver = loader.imageUrlResolver,
        authHeadersProvider = loader.authHeadersProvider
    )
}

@Composable
private fun AlphabetIndexRail(
    availableLetters: Set<Char>,
    onSelectLetter: (Char) -> Unit,
    modifier: Modifier = Modifier
) {
    val sp = LocalSimplePointTheme.current
    val letters = remember { ('A'..'Z').toList() + '#' }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(sp.surfaceColor.copy(alpha = 0.78f))
            .padding(vertical = 4.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        letters.forEach { letter ->
            val enabled = availableLetters.contains(letter)
            Text(
                text = letter.toString(),
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal,
                color = if (enabled) sp.primaryColor else sp.onSurfaceVariantColor.copy(alpha = 0.35f),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = enabled) { onSelectLetter(letter) }
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            )
        }
    }
}

private val PINYIN_BOUNDARIES: List<Pair<Char, String>> = listOf(
    'A' to "啊", 'B' to "芭", 'C' to "擦", 'D' to "搭", 'E' to "蛾", 'F' to "发",
    'G' to "噶", 'H' to "哈", 'J' to "击", 'K' to "喀", 'L' to "垃", 'M' to "妈",
    'N' to "拿", 'O' to "哦", 'P' to "啪", 'Q' to "期", 'R' to "然", 'S' to "撒",
    'T' to "塌", 'W' to "挖", 'X' to "昔", 'Y' to "压", 'Z' to "匝"
)

internal fun resolveAlphabetBucket(rawName: String): Char {
    val clean = rawName.trim()
    if (clean.isEmpty()) return '#'
    val first = clean.first()
    if (first in 'a'..'z' || first in 'A'..'Z') return first.uppercaseChar()
    val code = first.code
    if (code in 0x4E00..0x9FFF) {
        val collator = Collator.getInstance(Locale.CHINA)
        val single = first.toString()
        var matched = '#'
        for ((letter, boundary) in PINYIN_BOUNDARIES) {
            if (collator.compare(single, boundary) >= 0) {
                matched = letter
            } else {
                break
            }
        }
        return matched
    }
    return '#'
}

private fun buildLetterIndexMap(names: List<String>, baseIndex: Int): Map<Char, Int> {
    val result = linkedMapOf<Char, Int>()
    names.forEachIndexed { idx, name ->
        val bucket = resolveAlphabetBucket(name)
        result.putIfAbsent(bucket, baseIndex + idx)
    }
    return result
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MyProfilePrivacySheetContent(
    profile: ContactMyProfileView?,
    loading: Boolean,
    submitting: Boolean,
    onCancel: () -> Unit,
    onSave: (ContactProfileUpdateCommand) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current

    var jobTitle by remember(profile) { mutableStateOf(profile?.jobTitle.orEmpty()) }
    var employeeNo by remember(profile) { mutableStateOf(profile?.employeeNo.orEmpty()) }
    var workPhone by remember(profile) { mutableStateOf(profile?.workPhone.orEmpty()) }
    var workEmail by remember(profile) { mutableStateOf(profile?.workEmail.orEmpty()) }
    var workLocation by remember(profile) { mutableStateOf(profile?.workLocation.orEmpty()) }
    var phoneVis by remember(profile) { mutableStateOf(profile?.phoneVisibility ?: FieldVisibility.VISIBLE) }
    var emailVis by remember(profile) { mutableStateOf(profile?.emailVisibility ?: FieldVisibility.VISIBLE) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = tr.contactsMyProfileTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = sp.onSurfaceColor
        )
        Text(
            text = tr.contactsPrivacyHint,
            style = MaterialTheme.typography.bodySmall,
            color = sp.onSurfaceVariantColor
        )
        if (loading && profile == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = sp.primaryColor)
            }
        } else {
            Text(
                text = tr.contactsPhoneVisibilityLabel,
                style = MaterialTheme.typography.labelLarge,
                color = sp.onSurfaceColor
            )
            VisibilitySelector(selected = phoneVis, onSelect = { phoneVis = it })

            Text(
                text = tr.contactsEmailVisibilityLabel,
                style = MaterialTheme.typography.labelLarge,
                color = sp.onSurfaceColor
            )
            VisibilitySelector(selected = emailVis, onSelect = { emailVis = it })

            OutlinedTextField(
                value = jobTitle,
                onValueChange = { jobTitle = it },
                label = { Text(tr.contactsJobTitleLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = employeeNo,
                onValueChange = { employeeNo = it },
                label = { Text(tr.contactsEmployeeNoLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = workPhone,
                onValueChange = { workPhone = it },
                label = { Text(tr.contactsWorkPhoneLabel) },
                placeholder = { profile?.accountPhone?.let { Text(it) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = workEmail,
                onValueChange = { workEmail = it },
                label = { Text(tr.contactsWorkEmailLabel) },
                placeholder = { profile?.accountEmail?.let { Text(it) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = workLocation,
                onValueChange = { workLocation = it },
                label = { Text(tr.contactsWorkLocationLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    enabled = !submitting,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(tr.cancel)
                }
                Button(
                    onClick = {
                        onSave(
                            ContactProfileUpdateCommand(
                                jobTitle = jobTitle.trim().ifEmpty { null },
                                employeeNo = employeeNo.trim().ifEmpty { null },
                                workPhone = workPhone.trim().ifEmpty { null },
                                workEmail = workEmail.trim().ifEmpty { null },
                                workLocation = workLocation.trim().ifEmpty { null },
                                phoneVisibility = phoneVis,
                                emailVisibility = emailVis
                            )
                        )
                    },
                    enabled = !submitting,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(tr.save)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VisibilitySelector(
    selected: FieldVisibility,
    onSelect: (FieldVisibility) -> Unit
) {
    val tr = LocalMobileStrings.current
    val options = listOf(
        FieldVisibility.VISIBLE to tr.contactsVisibilityVisible,
        FieldVisibility.MASKED to tr.contactsVisibilityMasked,
        FieldVisibility.HIDDEN to tr.contactsVisibilityHidden
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { idx, (vis, label) ->
            SegmentedButton(
                selected = selected == vis,
                onClick = { onSelect(vis) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size)
            ) {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExternalContactEditorSheetContent(
    editing: ExternalContactView?,
    sharedSupported: Boolean,
    submitting: Boolean,
    onCancel: () -> Unit,
    onSave: (ExternalContactInput) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current

    var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
    var scopeType by remember(editing) {
        mutableStateOf(editing?.scopeType ?: ExternalContactScope.PERSONAL)
    }
    var company by remember(editing) { mutableStateOf(editing?.company.orEmpty()) }
    var department by remember(editing) { mutableStateOf(editing?.department.orEmpty()) }
    var jobTitle by remember(editing) { mutableStateOf(editing?.jobTitle.orEmpty()) }
    var phone by remember(editing) { mutableStateOf(editing?.phone.orEmpty()) }
    var email by remember(editing) { mutableStateOf(editing?.email.orEmpty()) }
    var groupName by remember(editing) { mutableStateOf(editing?.groupName.orEmpty()) }
    var address by remember(editing) { mutableStateOf(editing?.address.orEmpty()) }
    var remark by remember(editing) { mutableStateOf(editing?.remark.orEmpty()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (editing != null) tr.contactsEditExternal else tr.contactsNewExternal,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = sp.onSurfaceColor
        )

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("${tr.contactsNameLabel} *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (sharedSupported) {
            Text(
                text = tr.contactsScopeLabel,
                style = MaterialTheme.typography.labelLarge,
                color = sp.onSurfaceColor
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val scopes = listOf(
                    ExternalContactScope.PERSONAL to tr.contactsScopePersonal,
                    ExternalContactScope.SHARED to tr.contactsScopeShared
                )
                scopes.forEachIndexed { idx, (sc, label) ->
                    SegmentedButton(
                        selected = scopeType == sc,
                        onClick = { scopeType = sc },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = scopes.size)
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text(tr.contactsPhoneLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text(tr.contactsEmailLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = company,
            onValueChange = { company = it },
            label = { Text(tr.contactsCompanyLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = department,
                onValueChange = { department = it },
                label = { Text(tr.contactsDepartmentLabel) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = jobTitle,
                onValueChange = { jobTitle = it },
                label = { Text(tr.contactsJobTitleLabel) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = groupName,
            onValueChange = { groupName = it },
            label = { Text(tr.contactsGroupLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text(tr.contactsAddressLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = remark,
            onValueChange = { remark = it },
            label = { Text(tr.contactsRemarkLabel) },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                enabled = !submitting,
                modifier = Modifier.weight(1f)
            ) {
                Text(tr.cancel)
            }
            Button(
                onClick = {
                    onSave(
                        ExternalContactInput(
                            scopeType = if (sharedSupported) scopeType else ExternalContactScope.PERSONAL,
                            name = name.trim(),
                            company = company.trim().ifEmpty { null },
                            department = department.trim().ifEmpty { null },
                            jobTitle = jobTitle.trim().ifEmpty { null },
                            phone = phone.trim().ifEmpty { null },
                            email = email.trim().ifEmpty { null },
                            groupName = groupName.trim().ifEmpty { null },
                            address = address.trim().ifEmpty { null },
                            remark = remark.trim().ifEmpty { null }
                        )
                    )
                },
                enabled = !submitting && name.trim().isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Text(tr.save)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

/**
 * Reusable colleague contact card modal sheet hosted from MainShellScreen so Workflow Detail,
 * Form Read-Only User fields, and Global Search can open any colleague's privacy-aware card directly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactMemberDetailModal(
    detail: ContactMemberDetailView?,
    loading: Boolean,
    submitting: Boolean,
    tenantName: String?,
    allowExport: Boolean = true,
    imageUrlResolver: ((String) -> String?)? = null,
    authHeadersProvider: (suspend () -> Map<String, String>)? = null,
    onDismiss: () -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit
) {
    if (detail == null && !loading) return
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val context = LocalContext.current
    val avatarLoader = remember(imageUrlResolver, authHeadersProvider) {
        ContactAvatarLoaderConfig(imageUrlResolver, authHeadersProvider)
    }

    CompositionLocalProvider(LocalContactAvatarLoader provides avatarLoader) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            containerColor = sp.surfaceColor,
            shape = sp.modalShape
        ) {
            if (loading && detail == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = sp.primaryColor)
                }
            } else if (detail != null) {
                MemberDetailSheetContent(
                    detail = detail,
                    allowExport = allowExport,
                    submitting = submitting,
                    onToggleFavorite = { onToggleFavorite(detail.userId, detail.favorite) },
                    onEditMyCard = onDismiss,
                    onCall = { launchDialer(context, it) },
                    onSms = { launchSms(context, it) },
                    onEmail = { launchEmail(context, it) },
                    onCopy = { copyToClipboard(context, it, tr.contactsCopiedToast) },
                    onExportToPhone = {
                        exportContactToPhone(
                            context = context,
                            name = detail.name,
                            phone = if (detail.phoneVisible) detail.phone else null,
                            email = if (detail.emailVisible) detail.email else null,
                            company = tenantName,
                            jobTitle = detail.jobTitle
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun EmptyPlaceholder(message: String) {
    val sp = LocalSimplePointTheme.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = sp.onSurfaceVariantColor
        )
    }
}

private fun launchDialer(context: Context, phone: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")))
    }
}

private fun launchSms(context: Context, phone: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}")))
    }
}

private fun launchEmail(context: Context, email: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(email)}")))
    }
}

private fun copyToClipboard(context: Context, value: String, toastMessage: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("SimplePoint Contact", value))
    Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
}

private fun exportContactToPhone(
    context: Context,
    name: String,
    phone: String?,
    email: String?,
    company: String?,
    jobTitle: String?
) {
    val intent = Intent(Intent.ACTION_INSERT).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
        putExtra(ContactsContract.Intents.Insert.NAME, name)
        if (!phone.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, phone)
        if (!email.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.EMAIL, email)
        if (!company.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.COMPANY, company)
        if (!jobTitle.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.JOB_TITLE, jobTitle)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Unable to open Contacts app", Toast.LENGTH_SHORT).show()
    }
}
