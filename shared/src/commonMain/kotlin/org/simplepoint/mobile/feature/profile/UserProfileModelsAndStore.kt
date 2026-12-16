package org.simplepoint.mobile.feature.profile

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.core.network.SimplePointApiException
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument

@Serializable
data class CurrentUserProfileView(
    val id: String? = null,
    val name: String? = null,
    val nickname: String? = null,
    val username: String? = null,
    val email: String? = null,
    val emailVerified: Boolean? = null,
    val phoneNumber: String? = null,
    val phoneNumberVerified: Boolean? = null,
    val picture: String? = null,
    val address: String? = null,
    val birthdate: String? = null,
    val familyName: String? = null,
    val givenName: String? = null,
    val middleName: String? = null,
    val gender: String? = null,
    val profile: String? = null,
    val website: String? = null,
    val locale: String? = null,
    val zoneinfo: String? = null,
    val twoFactorEnabled: Boolean = false,
    val createdAt: String? = null,
    val updatedAt: String? = null
) {
    val displayName: String
        get() = nickname?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: username?.takeIf { it.isNotBlank() }
            ?: email?.takeIf { it.isNotBlank() }
            ?: id.orEmpty()
}

@Serializable
data class UserProfileUpdateRequest(
    val name: String? = null,
    val nickname: String? = null,
    val email: String? = null,
    val phoneNumber: String? = null,
    val picture: String? = null,
    val address: String? = null,
    val birthdate: String? = null,
    val familyName: String? = null,
    val givenName: String? = null,
    val middleName: String? = null,
    val gender: String? = null,
    val profile: String? = null,
    val website: String? = null,
    val locale: String? = null,
    val zoneinfo: String? = null
)

@Serializable
data class UserPictureUpdateRequest(
    val picture: String?
)

@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String,
    val confirmPassword: String
)

@Serializable
data class EmailVerificationStatusView(
    val email: String? = null,
    val emailVerified: Boolean = false,
    val mailConfigured: Boolean = false
)

@Serializable
data class SendEmailVerificationResult(
    val maskedEmail: String? = null,
    val expiresInSeconds: Long = 300L,
    val cooldownSeconds: Long = 60L
)

@Serializable
data class ConfirmEmailVerificationRequest(
    val code: String
)

@Serializable
private data class UploadedAvatarObjectView(
    val id: String
)

@Serializable
data class ProfileResourceAccessView(
    val code: String? = null,
    val label: String? = null,
    val type: String? = null,
    val path: String? = null,
    val icon: String? = null,
    val effective: Boolean = false,
    val available: Boolean = false,
    val directory: List<String> = emptyList()
)

@Serializable
data class ProfilePageAccessDetailView(
    val page: ProfileResourceAccessView,
    val operations: List<ProfileResourceAccessView> = emptyList(),
    val dataPermissionSupported: Boolean = false,
    val fieldPermissionSupported: Boolean = false
)

@Serializable
data class ProfileOrganizationView(
    val id: String? = null,
    val name: String? = null,
    val path: List<String> = emptyList()
)

@Serializable
private data class SpringPageMetadata(
    val size: Int = 24,
    val number: Int = 0,
    val totalElements: Long = 0L,
    val totalPages: Int = 0
)

@Serializable
private data class SpringAccessPageResponse(
    val content: List<ProfileResourceAccessView> = emptyList(),
    val page: SpringPageMetadata? = null,
    val number: Int? = null,
    val size: Int? = null,
    val totalElements: Long? = null,
    val totalPages: Int? = null,
    val last: Boolean? = null
) {
    val resolvedPage: Int get() = page?.number ?: number ?: 0
    val resolvedTotal: Long get() = page?.totalElements ?: totalElements ?: content.size.toLong()
    val resolvedTotalPages: Int get() = page?.totalPages ?: totalPages ?: 1
    val hasNext: Boolean
        get() = last?.not() ?: (resolvedPage + 1 < resolvedTotalPages)
}

data class UserProfileUiState(
    val loadingProfile: Boolean = false,
    val loadingOrganization: Boolean = false,
    val savingProfile: Boolean = false,
    val uploadingAvatar: Boolean = false,
    val changingPassword: Boolean = false,
    val emailVerificationStatus: EmailVerificationStatusView? = null,
    val sendingEmailCode: Boolean = false,
    val confirmingEmailCode: Boolean = false,
    val profile: CurrentUserProfileView? = null,
    val organization: ProfileOrganizationView? = null,
    val loadingAccess: Boolean = false,
    val accessRoleId: String? = null,
    val accessKeyword: String = "",
    val accessItems: List<ProfileResourceAccessView> = emptyList(),
    val accessPage: Int = 0,
    val accessTotal: Long = 0L,
    val accessHasNext: Boolean = false,
    val loadingPageDetail: Boolean = false,
    val selectedPageDetail: ProfilePageAccessDetailView? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

/**
 * Shared KMP store for the authenticated user's profile, OSS avatar upload, password changes,
 * active workspace organization path, and My Permissions explorer (aligned 1:1 with PC Web
 * `/common/users/me` and `/common/users/me/access` endpoints).
 */
class UserProfileStore(
    private val api: SimplePointHttpClient
) {
    private val _state = MutableStateFlow(UserProfileUiState())
    val state: StateFlow<UserProfileUiState> = _state.asStateFlow()

    fun clearFeedback() {
        _state.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    /** Clears tenant-scoped organization & permission views on tenant or role switch. */
    fun clearForTenantChange() {
        _state.update { current ->
            UserProfileUiState(profile = current.profile)
        }
    }

    /** Clears all user & access state on server switch or sign-out. */
    fun clearAll() {
        _state.value = UserProfileUiState()
    }

    suspend fun loadProfile(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext? = null
    ): Result<CurrentUserProfileView> {
        _state.update { it.copy(loadingProfile = true, errorMessage = null) }
        return runCatching {
            val profile = api.get(
                discovery = discovery,
                path = "/common/users/me",
                deserializer = CurrentUserProfileView.serializer(),
                workspace = workspace
            )
            _state.update { it.copy(loadingProfile = false, profile = profile, errorMessage = null) }
            profile
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    loadingProfile = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    suspend fun loadOrganization(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        silent: Boolean = false
    ): Result<ProfileOrganizationView> {
        if (!silent) {
            _state.update { it.copy(loadingOrganization = true) }
        }
        return runCatching {
            val org = api.get(
                discovery = discovery,
                path = "/common/users/me/organization",
                deserializer = ProfileOrganizationView.serializer(),
                workspace = workspace
            )
            val rawOrgTokens = listOfNotNull(org.name) + org.path
            if (rawOrgTokens.any { it.trim().startsWith("i18n:") }) {
                runCatching {
                    api.ensureI18nMessages(discovery, MessageCatalog.inferNamespaces(rawOrgTokens))
                }
            }
            _state.update { it.copy(loadingOrganization = false, organization = org) }
            org
        }.onFailure { ex ->
            _state.update { current ->
                current.copy(
                    loadingOrganization = false,
                    errorMessage = if (silent) current.errorMessage else {
                        (ex as? SimplePointApiException)?.userMessage ?: ex.message
                    }
                )
            }
        }
    }

    suspend fun updateProfile(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext? = null,
        request: UserProfileUpdateRequest
    ): Result<CurrentUserProfileView> {
        _state.update { it.copy(savingProfile = true, errorMessage = null, statusMessage = null) }
        return runCatching {
            val updated = api.put(
                discovery = discovery,
                path = "/common/users/me",
                body = request,
                serializer = UserProfileUpdateRequest.serializer(),
                deserializer = CurrentUserProfileView.serializer(),
                workspace = workspace
            )
            _state.update {
                it.copy(
                    savingProfile = false,
                    profile = updated,
                    errorMessage = null,
                    statusMessage = "profile_saved"
                )
            }
            updated
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    savingProfile = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    /**
     * Uploads an avatar image to SimplePoint OSS (`avatars/users` / `rbac-avatar`) and persists
     * its stable `/common/object-storage/images/{id}` URL via `PUT /common/users/me/picture`.
     */
    suspend fun uploadAndSaveAvatar(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<CurrentUserProfileView> {
        if (bytes.isEmpty() || bytes.size > 5 * 1024 * 1024) {
            val err = IllegalArgumentException("头像图片须小于 5 MB")
            _state.update { it.copy(errorMessage = err.message) }
            return Result.failure(err)
        }
        _state.update { it.copy(uploadingAvatar = true, errorMessage = null, statusMessage = null) }
        return runCatching {
            val stored = api.uploadMultipartFile(
                discovery = discovery,
                path = "/common/object-storage/upload",
                fileName = fileName,
                mimeType = mimeType,
                bytes = bytes,
                fields = mapOf(
                    "directory" to "avatars/users",
                    "sourceServiceName" to "rbac-avatar"
                ),
                deserializer = UploadedAvatarObjectView.serializer(),
                workspace = workspace
            )
            val picturePath = "/common/object-storage/images/${stored.id}"
            val updated = api.put(
                discovery = discovery,
                path = "/common/users/me/picture",
                body = UserPictureUpdateRequest(picture = picturePath),
                serializer = UserPictureUpdateRequest.serializer(),
                deserializer = CurrentUserProfileView.serializer(),
                workspace = workspace
            )
            _state.update {
                it.copy(
                    uploadingAvatar = false,
                    profile = updated,
                    errorMessage = null,
                    statusMessage = "avatar_updated"
                )
            }
            updated
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    uploadingAvatar = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    suspend fun changePassword(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext? = null,
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): Result<Unit> {
        _state.update { it.copy(changingPassword = true, errorMessage = null, statusMessage = null) }
        return runCatching {
            api.postNoContent(
                discovery = discovery,
                path = "/common/users/change-password",
                body = ChangePasswordRequest(
                    currentPassword = currentPassword,
                    newPassword = newPassword,
                    confirmPassword = confirmPassword
                ),
                serializer = ChangePasswordRequest.serializer(),
                workspace = workspace,
                idempotent = false
            )
            _state.update {
                it.copy(
                    changingPassword = false,
                    errorMessage = null,
                    statusMessage = "password_changed"
                )
            }
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    changingPassword = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    suspend fun loadAccessResources(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        roleId: String? = _state.value.accessRoleId,
        keyword: String = _state.value.accessKeyword,
        resetPage: Boolean = true
    ): Result<List<ProfileResourceAccessView>> {
        val current = _state.value
        val nextPage = if (resetPage) 0 else current.accessPage + 1
        _state.update {
            it.copy(
                loadingAccess = true,
                accessRoleId = roleId,
                accessKeyword = keyword,
                errorMessage = null
            )
        }
        return runCatching {
            val query = buildMap {
                put("type", "PAGE")
                put("keyword", keyword.trim())
                put("page", nextPage.toString())
                put("size", "24")
                if (!roleId.isNullOrBlank()) {
                    put("roleId", roleId)
                }
            }
            val resp = api.get(
                discovery = discovery,
                path = "/common/users/me/access/resources",
                deserializer = SpringAccessPageResponse.serializer(),
                workspace = workspace,
                queryParams = query
            )
            val i18nTokens = buildList {
                resp.content.forEach { item ->
                    add(item.label)
                    add(item.code)
                    addAll(item.directory)
                }
            }
            runCatching {
                api.ensureI18nMessages(discovery, MessageCatalog.inferNamespaces(i18nTokens))
            }
            val merged = if (resetPage) {
                resp.content
            } else {
                val seen = current.accessItems.mapNotNull { it.code }.toHashSet()
                current.accessItems + resp.content.filter { it.code == null || seen.add(it.code) }
            }
            _state.update {
                it.copy(
                    loadingAccess = false,
                    accessItems = merged,
                    accessPage = resp.resolvedPage,
                    accessTotal = resp.resolvedTotal,
                    accessHasNext = resp.hasNext,
                    errorMessage = null
                )
            }
            merged
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    loadingAccess = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    suspend fun openPageAccessDetail(
        discovery: MobileDiscoveryDocument,
        workspace: TenantWorkspaceContext,
        code: String
    ): Result<ProfilePageAccessDetailView> {
        val roleId = _state.value.accessRoleId
        _state.update { it.copy(loadingPageDetail = true, errorMessage = null) }
        return runCatching {
            val query = buildMap {
                put("code", code)
                if (!roleId.isNullOrBlank()) put("roleId", roleId)
            }
            val detail = api.get(
                discovery = discovery,
                path = "/common/users/me/access/page-detail",
                deserializer = ProfilePageAccessDetailView.serializer(),
                workspace = workspace,
                queryParams = query
            )
            val detailTokens = buildList {
                add(detail.page.label)
                add(detail.page.code)
                addAll(detail.page.directory)
                detail.operations.forEach { op ->
                    add(op.label)
                    add(op.code)
                }
            }
            runCatching {
                api.ensureI18nMessages(discovery, MessageCatalog.inferNamespaces(detailTokens))
            }
            _state.update {
                it.copy(
                    loadingPageDetail = false,
                    selectedPageDetail = detail,
                    errorMessage = null
                )
            }
            detail
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    loadingPageDetail = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    fun closePageAccessDetail() {
        _state.update { it.copy(selectedPageDetail = null, loadingPageDetail = false) }
    }

    suspend fun loadEmailVerificationStatus(
        discovery: MobileDiscoveryDocument
    ): Result<EmailVerificationStatusView> = runCatching {
        val status = api.get(
            discovery = discovery,
            path = "/common/users/me/email-verification/status",
            deserializer = EmailVerificationStatusView.serializer()
        )
        _state.update { it.copy(emailVerificationStatus = status) }
        status
    }

    suspend fun sendEmailVerificationCode(
        discovery: MobileDiscoveryDocument
    ): Result<SendEmailVerificationResult> {
        _state.update { it.copy(sendingEmailCode = true, errorMessage = null, statusMessage = null) }
        return runCatching {
            val result = api.postEmpty(
                discovery = discovery,
                path = "/common/users/me/email-verification/send",
                deserializer = SendEmailVerificationResult.serializer()
            )
            _state.update {
                it.copy(
                    sendingEmailCode = false,
                    statusMessage = "email_verification_sent",
                    errorMessage = null
                )
            }
            result
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    sendingEmailCode = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    suspend fun confirmEmailVerificationCode(
        discovery: MobileDiscoveryDocument,
        code: String
    ): Result<CurrentUserProfileView> {
        val clean = code.trim()
        if (clean.length != 6 || clean.any { !it.isDigit() }) {
            val err = IllegalArgumentException("请输入 6 位邮箱验证码")
            _state.update { it.copy(errorMessage = err.message) }
            return Result.failure(err)
        }
        _state.update { it.copy(confirmingEmailCode = true, errorMessage = null, statusMessage = null) }
        return runCatching {
            val updated = api.post(
                discovery = discovery,
                path = "/common/users/me/email-verification/confirm",
                body = ConfirmEmailVerificationRequest(code = clean),
                serializer = ConfirmEmailVerificationRequest.serializer(),
                deserializer = CurrentUserProfileView.serializer(),
                idempotent = false
            )
            _state.update { current ->
                current.copy(
                    confirmingEmailCode = false,
                    profile = updated,
                    emailVerificationStatus = current.emailVerificationStatus?.copy(
                        email = updated.email,
                        emailVerified = updated.emailVerified == true
                    ) ?: EmailVerificationStatusView(
                        email = updated.email,
                        emailVerified = updated.emailVerified == true,
                        mailConfigured = true
                    ),
                    statusMessage = "email_verified",
                    errorMessage = null
                )
            }
            updated
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    confirmingEmailCode = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }
}
