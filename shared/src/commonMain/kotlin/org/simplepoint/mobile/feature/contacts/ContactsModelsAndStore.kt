package org.simplepoint.mobile.feature.contacts

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument

@Serializable
enum class FieldVisibility {
    VISIBLE,
    MASKED,
    HIDDEN
}

@Serializable
enum class ExternalContactScope {
    PERSONAL,
    SHARED
}

@Serializable
enum class FavoriteTargetType {
    MEMBER,
    EXTERNAL
}

enum class ContactsTabSection {
    ORGANIZATION,
    EXTERNAL,
    FAVORITES
}

@Serializable
data class ContactsCapabilitiesView(
    val scopeType: String = "",
    val tenantId: String? = null,
    val tenantName: String? = null,
    val tenantType: String? = null,
    val organizationDirectoryEnabled: Boolean = false,
    val externalContactsEnabled: Boolean = false,
    val sharedExternalContactsEnabled: Boolean = false,
    val canManageMemberProfiles: Boolean = false,
    val allowExportToDeviceContacts: Boolean = true,
    val currentUserId: String = "",
    val currentUserOrgId: String? = null
)

@Serializable
data class ContactOrgNodeView(
    val id: String,
    val name: String,
    val code: String = "",
    val parentId: String? = null,
    val type: String? = null,
    val description: String? = null,
    val sort: Int? = null,
    val leaderId: String? = null,
    val leaderName: String? = null,
    val directMemberCount: Long = 0L,
    val totalMemberCount: Long = 0L,
    val hasChildren: Boolean = false
)

@Serializable
data class OrgPathItem(
    val id: String,
    val name: String
)

@Serializable
data class ContactMemberView(
    val userId: String,
    val name: String,
    val nickname: String? = null,
    val avatarUrl: String? = null,
    val orgId: String? = null,
    val orgName: String? = null,
    val departmentLeader: Boolean = false,
    val jobTitle: String? = null,
    val employeeNo: String? = null,
    val workLocation: String? = null,
    val phone: String? = null,
    val phoneVisibility: FieldVisibility = FieldVisibility.VISIBLE,
    val phoneVisible: Boolean = false,
    val email: String? = null,
    val emailVisibility: FieldVisibility = FieldVisibility.VISIBLE,
    val emailVisible: Boolean = false,
    val self: Boolean = false,
    val favorite: Boolean = false,
    val userType: String? = null
)

@Serializable
data class ContactMemberDetailView(
    val userId: String,
    val name: String,
    val nickname: String? = null,
    val avatarUrl: String? = null,
    val orgId: String? = null,
    val orgName: String? = null,
    val orgPath: List<OrgPathItem> = emptyList(),
    val departmentLeader: Boolean = false,
    val departmentLeaderId: String? = null,
    val departmentLeaderName: String? = null,
    val jobTitle: String? = null,
    val employeeNo: String? = null,
    val workLocation: String? = null,
    val phone: String? = null,
    val phoneVisibility: FieldVisibility = FieldVisibility.VISIBLE,
    val phoneVisible: Boolean = false,
    val email: String? = null,
    val emailVisibility: FieldVisibility = FieldVisibility.VISIBLE,
    val emailVisible: Boolean = false,
    val self: Boolean = false,
    val favorite: Boolean = false,
    val canEditProfile: Boolean = false,
    val userType: String? = null
)

@Serializable
data class ContactMyProfileView(
    val userId: String,
    val name: String,
    val nickname: String? = null,
    val avatarUrl: String? = null,
    val orgId: String? = null,
    val orgName: String? = null,
    val accountPhone: String? = null,
    val accountEmail: String? = null,
    val jobTitle: String? = null,
    val employeeNo: String? = null,
    val workPhone: String? = null,
    val workEmail: String? = null,
    val workLocation: String? = null,
    val phoneVisibility: FieldVisibility = FieldVisibility.VISIBLE,
    val emailVisibility: FieldVisibility = FieldVisibility.VISIBLE
)

@Serializable
data class ContactProfileUpdateCommand(
    val jobTitle: String? = null,
    val employeeNo: String? = null,
    val workPhone: String? = null,
    val workEmail: String? = null,
    val workLocation: String? = null,
    val phoneVisibility: FieldVisibility? = null,
    val emailVisibility: FieldVisibility? = null
)

@Serializable
data class ExternalContactView(
    val id: String,
    val scopeType: ExternalContactScope = ExternalContactScope.PERSONAL,
    val ownerUserId: String = "",
    val name: String,
    val company: String? = null,
    val department: String? = null,
    val jobTitle: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val groupName: String? = null,
    val address: String? = null,
    val remark: String? = null,
    val favorite: Boolean = false,
    val editable: Boolean = true,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

@Serializable
data class ExternalContactInput(
    val scopeType: ExternalContactScope = ExternalContactScope.PERSONAL,
    val name: String,
    val company: String? = null,
    val department: String? = null,
    val jobTitle: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val groupName: String? = null,
    val address: String? = null,
    val remark: String? = null
)

@Serializable
data class ContactFavoriteItemView(
    val targetType: FavoriteTargetType,
    val targetId: String,
    val name: String,
    val subtitle: String? = null,
    val avatarUrl: String? = null,
    val phone: String? = null,
    val phoneVisible: Boolean = false,
    val email: String? = null,
    val emailVisible: Boolean = false,
    val favoritedAt: String? = null
)

@Serializable
data class ContactsPagedResult<T>(
    val content: List<T> = emptyList(),
    val page: Int = 0,
    val size: Int = 50,
    val totalElements: Long = 0L,
    val totalPages: Int = 0,
    val hasNext: Boolean = false
)

data class ContactsUiState(
    val loading: Boolean = false,
    val submitting: Boolean = false,
    val capabilities: ContactsCapabilitiesView? = null,
    val activeSection: ContactsTabSection = ContactsTabSection.ORGANIZATION,
    val orgBreadcrumb: List<OrgPathItem> = emptyList(),
    val childOrgs: List<ContactOrgNodeView> = emptyList(),
    val members: List<ContactMemberView> = emptyList(),
    val memberTotal: Long = 0L,
    val memberPage: Int = 0,
    val memberHasNext: Boolean = false,
    val memberKeyword: String = "",
    val memberFavoritesOnly: Boolean = false,
    val includeSubOrgs: Boolean = true,
    val selectedMemberDetail: ContactMemberDetailView? = null,
    val detailLoading: Boolean = false,
    val myProfile: ContactMyProfileView? = null,
    val myProfileLoading: Boolean = false,
    val externalContacts: List<ExternalContactView> = emptyList(),
    val externalTotal: Long = 0L,
    val externalPage: Int = 0,
    val externalHasNext: Boolean = false,
    val externalGroups: List<String> = emptyList(),
    val selectedExternalGroup: String? = null,
    val selectedExternalScope: ExternalContactScope? = null,
    val externalKeyword: String = "",
    val externalFavoritesOnly: Boolean = false,
    val favorites: List<ContactFavoriteItemView> = emptyList(),
    val favoritesPage: Int = 0,
    val favoritesHasNext: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
) {
    val activeOrgId: String? get() = orgBreadcrumb.lastOrNull()?.id
}

/**
 * Shared KMP contacts store supporting enterprise organization drill-down, privacy-aware member
 * cards, self-service profile & privacy preferences, favorites, and personal/shared external
 * contacts. Strictly clears all cached data on workspace, role, or server change.
 */
class ContactsStore(
    private val api: SimplePointHttpClient
) {
    private val _state = MutableStateFlow(ContactsUiState())
    val state: StateFlow<ContactsUiState> = _state.asStateFlow()

    /** Resets every field immediately when switching tenant, role, server, or signing out. */
    fun clearForScopeChange() {
        _state.value = ContactsUiState()
    }

    fun clearFeedback() {
        _state.value = _state.value.copy(errorMessage = null, statusMessage = null)
    }

    /** Restores tenant-scoped offline favorite contacts when network is unavailable. */
    fun applyOfflineFavoritesSnapshot(items: List<ContactFavoriteItemView>) {
        if (_state.value.favorites.isEmpty() && items.isNotEmpty()) {
            _state.value = _state.value.copy(favorites = items)
        }
    }

    /**
     * Looks up a colleague in the active organization directory by display name or username and
     * opens their privacy-respecting member card (used for cross-module links from Workflow/Forms).
     */
    suspend fun openMemberByName(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        displayName: String
    ): Boolean {
        val clean = displayName.trim()
        if (clean.isEmpty() || !discovery.capabilities.contacts) return false
        val root = contactsBasePath(discovery)
        val matched = runCatching {
            api.get(
                discovery = discovery,
                path = "$root/members",
                deserializer = ContactsPagedResult.serializer(ContactMemberView.serializer()),
                workspace = workspace,
                queryParams = mapOf(
                    "keyword" to clean,
                    "includeSubOrgs" to "true",
                    "page" to "0",
                    "size" to "5"
                )
            ).content
        }.getOrDefault(emptyList())
        val target = matched.firstOrNull {
            it.name.equals(clean, ignoreCase = true) || it.nickname.equals(clean, ignoreCase = true)
        } ?: matched.firstOrNull() ?: return false
        openMemberDetail(discovery, workspace, target.userId)
        return true
    }

    /** Bootstraps workspace contacts capabilities and initial active tab data. */
    suspend fun loadInitial(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        val root = contactsBasePath(discovery)
        _state.value = _state.value.copy(loading = true, errorMessage = null)
        try {
            val caps = api.get(
                discovery = discovery,
                path = "$root/capabilities",
                deserializer = ContactsCapabilitiesView.serializer(),
                workspace = workspace
            )
            val initialSection = if (caps.organizationDirectoryEnabled) {
                ContactsTabSection.ORGANIZATION
            } else {
                ContactsTabSection.EXTERNAL
            }
            _state.value = _state.value.copy(
                capabilities = caps,
                activeSection = initialSection,
                orgBreadcrumb = emptyList(),
                errorMessage = null
            )
            when (initialSection) {
                ContactsTabSection.ORGANIZATION -> {
                    loadOrgAndMembers(discovery, workspace, resetPage = true)
                    preloadFavoritesSilently(discovery, workspace)
                }
                ContactsTabSection.EXTERNAL -> {
                    loadExternal(discovery, workspace, resetPage = true)
                    preloadFavoritesSilently(discovery, workspace)
                }
                ContactsTabSection.FAVORITES -> {
                    loadFavorites(discovery, workspace, resetPage = true)
                }
            }
        } catch (ex: Exception) {
            _state.value = _state.value.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    private suspend fun preloadFavoritesSilently(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        val root = contactsBasePath(discovery)
        runCatching {
            val page = api.get(
                discovery = discovery,
                path = "$root/favorites",
                deserializer = ContactsPagedResult.serializer(ContactFavoriteItemView.serializer()),
                workspace = workspace,
                queryParams = mapOf("page" to "0", "size" to "50")
            )
            _state.value = _state.value.copy(
                favorites = page.content,
                favoritesPage = page.page,
                favoritesHasNext = page.hasNext
            )
        }
    }

    suspend fun selectSection(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        section: ContactsTabSection
    ) {
        val caps = _state.value.capabilities
        if (section == ContactsTabSection.ORGANIZATION && caps?.organizationDirectoryEnabled == false) {
            return
        }
        _state.value = _state.value.copy(activeSection = section, errorMessage = null)
        when (section) {
            ContactsTabSection.ORGANIZATION -> loadOrgAndMembers(discovery, workspace, resetPage = true)
            ContactsTabSection.EXTERNAL -> loadExternal(discovery, workspace, resetPage = true)
            ContactsTabSection.FAVORITES -> loadFavorites(discovery, workspace, resetPage = true)
        }
    }

    suspend fun drillIntoOrg(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        org: ContactOrgNodeView
    ) {
        val nextTrail = _state.value.orgBreadcrumb + OrgPathItem(id = org.id, name = org.name)
        _state.value = _state.value.copy(orgBreadcrumb = nextTrail, memberPage = 0, errorMessage = null)
        loadOrgAndMembers(discovery, workspace, resetPage = true)
    }

    /** Navigates back to root (`index < 0`) or a specific breadcrumb level (`0..size-1`). */
    suspend fun navigateBreadcrumb(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        index: Int
    ) {
        val nextTrail = if (index < 0) emptyList() else _state.value.orgBreadcrumb.take(index + 1)
        _state.value = _state.value.copy(orgBreadcrumb = nextTrail, memberPage = 0, errorMessage = null)
        loadOrgAndMembers(discovery, workspace, resetPage = true)
    }

    suspend fun jumpToMyDepartment(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        val caps = _state.value.capabilities ?: return
        val myOrgId = caps.currentUserOrgId?.takeIf { it.isNotBlank() } ?: return
        val myDetail = runCatching {
            api.get(
                discovery = discovery,
                path = "${contactsBasePath(discovery)}/members/${caps.currentUserId}",
                deserializer = ContactMemberDetailView.serializer(),
                workspace = workspace
            )
        }.getOrNull()
        val trail = myDetail?.orgPath?.takeIf { it.isNotEmpty() }
            ?: listOf(OrgPathItem(id = myOrgId, name = myDetail?.orgName ?: myOrgId))
        _state.value = _state.value.copy(
            activeSection = ContactsTabSection.ORGANIZATION,
            orgBreadcrumb = trail,
            memberKeyword = "",
            memberFavoritesOnly = false,
            memberPage = 0,
            errorMessage = null
        )
        loadOrgAndMembers(discovery, workspace, resetPage = true)
    }

    suspend fun searchMembers(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        keyword: String
    ) {
        _state.value = _state.value.copy(memberKeyword = keyword, memberPage = 0)
        loadOrgAndMembers(discovery, workspace, resetPage = true)
    }

    suspend fun toggleMemberFavoritesOnly(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        _state.value = _state.value.copy(
            memberFavoritesOnly = !_state.value.memberFavoritesOnly,
            memberPage = 0
        )
        loadOrgAndMembers(discovery, workspace, resetPage = true)
    }

    suspend fun toggleIncludeSubOrgs(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        _state.value = _state.value.copy(
            includeSubOrgs = !_state.value.includeSubOrgs,
            memberPage = 0
        )
        loadOrgAndMembers(discovery, workspace, resetPage = true)
    }

    suspend fun loadMoreMembers(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        if (!_state.value.memberHasNext || _state.value.loading) return
        loadOrgAndMembers(discovery, workspace, resetPage = false)
    }

    suspend fun loadOrgAndMembers(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        resetPage: Boolean
    ) {
        val root = contactsBasePath(discovery)
        val current = _state.value
        val nextPage = if (resetPage) 0 else current.memberPage + 1
        _state.value = current.copy(loading = true, errorMessage = null)
        try {
            val orgId = current.activeOrgId
            val keyword = current.memberKeyword.trim()
            val childOrgs = if (resetPage && keyword.isEmpty() && !current.memberFavoritesOnly) {
                api.get(
                    discovery = discovery,
                    path = "$root/tree",
                    deserializer = ContactsPagedResult.serializer(ContactOrgNodeView.serializer()),
                    workspace = workspace,
                    queryParams = buildMap {
                        if (!orgId.isNullOrBlank()) put("parentId", orgId)
                        put("page", "0")
                        put("size", "200")
                    }
                ).content
            } else if (resetPage) {
                emptyList()
            } else {
                current.childOrgs
            }

            val page = api.get(
                discovery = discovery,
                path = "$root/members",
                deserializer = ContactsPagedResult.serializer(ContactMemberView.serializer()),
                workspace = workspace,
                queryParams = buildMap {
                    if (!orgId.isNullOrBlank()) put("orgId", orgId)
                    put("includeSubOrgs", current.includeSubOrgs.toString())
                    if (keyword.isNotEmpty()) put("keyword", keyword)
                    put("favoritesOnly", current.memberFavoritesOnly.toString())
                    put("page", nextPage.toString())
                    put("size", "50")
                }
            )
            val merged = if (resetPage) page.content else (current.members + page.content).distinctBy { it.userId }
            _state.value = _state.value.copy(
                loading = false,
                childOrgs = childOrgs,
                members = merged,
                memberTotal = page.totalElements,
                memberPage = page.page,
                memberHasNext = page.hasNext,
                errorMessage = null
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    suspend fun openMemberDetail(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        userId: String
    ) {
        _state.value = _state.value.copy(detailLoading = true, errorMessage = null)
        try {
            val detail = api.get(
                discovery = discovery,
                path = "${contactsBasePath(discovery)}/members/$userId",
                deserializer = ContactMemberDetailView.serializer(),
                workspace = workspace
            )
            _state.value = _state.value.copy(
                detailLoading = false,
                selectedMemberDetail = detail,
                errorMessage = null
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(detailLoading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    fun closeMemberDetail() {
        _state.value = _state.value.copy(selectedMemberDetail = null, detailLoading = false)
    }

    suspend fun loadMyProfile(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        _state.value = _state.value.copy(myProfileLoading = true, errorMessage = null)
        try {
            val profile = api.get(
                discovery = discovery,
                path = "${contactsBasePath(discovery)}/me/profile",
                deserializer = ContactMyProfileView.serializer(),
                workspace = workspace
            )
            _state.value = _state.value.copy(myProfileLoading = false, myProfile = profile)
        } catch (ex: Exception) {
            _state.value = _state.value.copy(myProfileLoading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    fun closeMyProfile() {
        _state.value = _state.value.copy(myProfile = null, myProfileLoading = false)
    }

    suspend fun updateMyProfile(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        command: ContactProfileUpdateCommand
    ): Boolean {
        _state.value = _state.value.copy(submitting = true, errorMessage = null)
        return try {
            val updated = api.put(
                discovery = discovery,
                path = "${contactsBasePath(discovery)}/me/profile",
                body = command,
                serializer = ContactProfileUpdateCommand.serializer(),
                deserializer = ContactMyProfileView.serializer(),
                workspace = workspace
            )
            _state.value = _state.value.copy(
                submitting = false,
                myProfile = updated,
                statusMessage = "profile_saved"
            )
            if (_state.value.capabilities?.organizationDirectoryEnabled == true) {
                loadOrgAndMembers(discovery, workspace, resetPage = true)
            }
            true
        } catch (ex: Exception) {
            _state.value = _state.value.copy(submitting = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            false
        }
    }

    suspend fun searchExternal(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        keyword: String
    ) {
        _state.value = _state.value.copy(externalKeyword = keyword, externalPage = 0)
        loadExternal(discovery, workspace, resetPage = true)
    }

    suspend fun selectExternalGroup(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        groupName: String?
    ) {
        _state.value = _state.value.copy(selectedExternalGroup = groupName, externalPage = 0)
        loadExternal(discovery, workspace, resetPage = true)
    }

    suspend fun selectExternalScope(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        scope: ExternalContactScope?
    ) {
        _state.value = _state.value.copy(selectedExternalScope = scope, externalPage = 0)
        loadExternal(discovery, workspace, resetPage = true)
    }

    suspend fun toggleExternalFavoritesOnly(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        _state.value = _state.value.copy(
            externalFavoritesOnly = !_state.value.externalFavoritesOnly,
            externalPage = 0
        )
        loadExternal(discovery, workspace, resetPage = true)
    }

    suspend fun loadMoreExternal(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext
    ) {
        if (!_state.value.externalHasNext || _state.value.loading) return
        loadExternal(discovery, workspace, resetPage = false)
    }

    suspend fun loadExternal(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        resetPage: Boolean
    ) {
        val root = contactsBasePath(discovery)
        val current = _state.value
        val nextPage = if (resetPage) 0 else current.externalPage + 1
        _state.value = current.copy(loading = true, errorMessage = null)
        try {
            val page = api.get(
                discovery = discovery,
                path = "$root/external",
                deserializer = ContactsPagedResult.serializer(ExternalContactView.serializer()),
                workspace = workspace,
                queryParams = buildMap {
                    val kw = current.externalKeyword.trim()
                    if (kw.isNotEmpty()) put("keyword", kw)
                    current.selectedExternalGroup?.takeIf { it.isNotBlank() }?.let { put("groupName", it) }
                    current.selectedExternalScope?.let { put("scope", it.name) }
                    put("favoritesOnly", current.externalFavoritesOnly.toString())
                    put("page", nextPage.toString())
                    put("size", "50")
                }
            )
            val groups = if (resetPage) {
                runCatching {
                    api.get(
                        discovery = discovery,
                        path = "$root/external/groups",
                        deserializer = ListSerializer(String.serializer()),
                        workspace = workspace
                    )
                }.getOrDefault(current.externalGroups)
            } else {
                current.externalGroups
            }
            val merged = if (resetPage) page.content else (current.externalContacts + page.content).distinctBy { it.id }
            _state.value = _state.value.copy(
                loading = false,
                externalContacts = merged,
                externalTotal = page.totalElements,
                externalPage = page.page,
                externalHasNext = page.hasNext,
                externalGroups = groups,
                errorMessage = null
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    suspend fun saveExternalContact(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        editingId: String?,
        input: ExternalContactInput
    ): Boolean {
        val root = contactsBasePath(discovery)
        _state.value = _state.value.copy(submitting = true, errorMessage = null)
        return try {
            if (editingId.isNullOrBlank()) {
                api.post(
                    discovery = discovery,
                    path = "$root/external",
                    body = input,
                    serializer = ExternalContactInput.serializer(),
                    deserializer = ExternalContactView.serializer(),
                    workspace = workspace
                )
            } else {
                api.put(
                    discovery = discovery,
                    path = "$root/external/$editingId",
                    body = input,
                    serializer = ExternalContactInput.serializer(),
                    deserializer = ExternalContactView.serializer(),
                    workspace = workspace
                )
            }
            _state.value = _state.value.copy(
                submitting = false,
                statusMessage = if (editingId.isNullOrBlank()) "external_created" else "external_updated"
            )
            loadExternal(discovery, workspace, resetPage = true)
            true
        } catch (ex: Exception) {
            _state.value = _state.value.copy(submitting = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            false
        }
    }

    suspend fun deleteExternalContact(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        id: String
    ): Boolean {
        val root = contactsBasePath(discovery)
        _state.value = _state.value.copy(submitting = true, errorMessage = null)
        return try {
            api.delete(
                discovery = discovery,
                path = "$root/external/$id",
                workspace = workspace
            )
            _state.value = _state.value.copy(
                submitting = false,
                statusMessage = "external_deleted"
            )
            loadExternal(discovery, workspace, resetPage = true)
            true
        } catch (ex: Exception) {
            _state.value = _state.value.copy(submitting = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
            false
        }
    }

    suspend fun loadFavorites(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        resetPage: Boolean
    ) {
        val root = contactsBasePath(discovery)
        val current = _state.value
        val nextPage = if (resetPage) 0 else current.favoritesPage + 1
        _state.value = current.copy(loading = true, errorMessage = null)
        try {
            val page = api.get(
                discovery = discovery,
                path = "$root/favorites",
                deserializer = ContactsPagedResult.serializer(ContactFavoriteItemView.serializer()),
                workspace = workspace,
                queryParams = mapOf("page" to nextPage.toString(), "size" to "50")
            )
            val merged = if (resetPage) page.content else {
                (current.favorites + page.content).distinctBy { "${it.targetType}:${it.targetId}" }
            }
            _state.value = _state.value.copy(
                loading = false,
                favorites = merged,
                favoritesPage = page.page,
                favoritesHasNext = page.hasNext,
                errorMessage = null
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    suspend fun toggleFavorite(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        targetType: FavoriteTargetType,
        targetId: String,
        currentlyFavorite: Boolean
    ) {
        val root = contactsBasePath(discovery)
        _state.value = _state.value.copy(submitting = true, errorMessage = null)
        try {
            val path = "$root/favorites/${targetType.name}/$targetId"
            if (currentlyFavorite) {
                api.delete(discovery = discovery, path = path, workspace = workspace)
            } else {
                api.putEmpty(discovery = discovery, path = path, workspace = workspace)
            }
            val nextFav = !currentlyFavorite
            val current = _state.value
            val updatedMembers = if (targetType == FavoriteTargetType.MEMBER) {
                current.members.map { if (it.userId == targetId) it.copy(favorite = nextFav) else it }
            } else {
                current.members
            }
            val updatedDetail = current.selectedMemberDetail?.let { detail ->
                if (targetType == FavoriteTargetType.MEMBER && detail.userId == targetId) {
                    detail.copy(favorite = nextFav)
                } else {
                    detail
                }
            }
            val updatedExternals = if (targetType == FavoriteTargetType.EXTERNAL) {
                current.externalContacts.map { if (it.id == targetId) it.copy(favorite = nextFav) else it }
            } else {
                current.externalContacts
            }
            _state.value = current.copy(
                submitting = false,
                members = updatedMembers,
                selectedMemberDetail = updatedDetail,
                externalContacts = updatedExternals,
                statusMessage = if (nextFav) "favorite_added" else "favorite_removed"
            )
            if (current.activeSection == ContactsTabSection.FAVORITES) {
                loadFavorites(discovery, workspace, resetPage = true)
            }
        } catch (ex: Exception) {
            _state.value = _state.value.copy(submitting = false, errorMessage = api.formatError(ex, MobileErrorContext.SUBMIT))
        }
    }

    private fun contactsBasePath(discovery: MobileDiscoveryDocument): String =
        discovery.endpoints.contacts.trimEnd('/').ifBlank { "/common/contacts" }
}
