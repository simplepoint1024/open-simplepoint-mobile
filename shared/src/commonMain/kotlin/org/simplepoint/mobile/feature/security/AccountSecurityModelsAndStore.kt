package org.simplepoint.mobile.feature.security

import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import org.simplepoint.mobile.core.network.SimplePointApiException
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument

@Serializable
data class OnlineDeviceSessionView(
    val id: String,
    val sessionType: String = "OAUTH2",
    val clientType: String = "CLIENT",
    val clientId: String? = null,
    val deviceName: String? = null,
    val osName: String? = null,
    val appVersion: String? = null,
    val ipAddress: String? = null,
    val createdAt: String? = null,
    val lastActiveAt: String? = null,
    val expiresAt: String? = null,
    val current: Boolean = false
)

@Serializable
data class RevokeOtherSessionsResult(
    val revokedCount: Int = 0
)

@Serializable
data class ExternalIdentityConnectionView(
    val registrationId: String,
    val displayName: String? = null,
    val preset: String? = null,
    val enabled: Boolean = true,
    val linked: Boolean = false,
    val email: String? = null,
    val linkedAt: String? = null,
    val lastLoginAt: String? = null
)

@Serializable
data class ExternalIdentityLinkTicketView(
    val registrationId: String,
    val ticket: String,
    val linkPath: String,
    val expiresInSeconds: Long = 120L
)

@Serializable
data class QrLoginPreviewView(
    val ticket: String,
    val status: String,
    val clientIp: String? = null,
    val userAgent: String? = null,
    val deviceSummary: String? = null,
    val expiresAt: String? = null
)

@Serializable
data class QrLoginActionResult(
    val ticket: String,
    val status: String
)

@Serializable
data class AuthSecurityPolicyView(
    val requireEmailVerificationOnRegister: Boolean = false,
    val requirePhoneVerificationOnRegister: Boolean = false,
    val enforceTwoFactor: Boolean = false
)

@Serializable
data class TwoFactorStatusView(
    val twoFactorEnabled: Boolean = false,
    val twoFactorEnforced: Boolean = false,
    val twoFactorSetupRequired: Boolean = false,
    val pending: Boolean = false
)

@Serializable
data class TwoFactorSetupChallengeView(
    val secret: String,
    val otpauthUrl: String,
    val qrCodeSvg: String? = null,
    val expiresInSeconds: Long = 300L
)

@Serializable
data class TwoFactorConfirmRequest(
    val code: String
)

@Serializable
data class TwoFactorConfirmResult(
    val twoFactorEnabled: Boolean = true,
    val requiresRelogin: Boolean = true
)

data class AccountSecurityUiState(
    val sessions: List<OnlineDeviceSessionView> = emptyList(),
    val loadingSessions: Boolean = false,
    val revokingSessionId: String? = null,
    val revokingOthers: Boolean = false,
    val externalIdentities: List<ExternalIdentityConnectionView> = emptyList(),
    val loadingExternalIdentities: Boolean = false,
    val busyRegistrationId: String? = null,
    val qrLoginPreview: QrLoginPreviewView? = null,
    val qrLoginLoading: Boolean = false,
    val qrLoginSubmitting: Boolean = false,
    val twoFactorEnforced: Boolean = false,
    val twoFactorSetupRequired: Boolean = false,
    val twoFactorSetupChallenge: TwoFactorSetupChallengeView? = null,
    val twoFactorSetupBusy: Boolean = false,
    val twoFactorConfirmedRequiresRelogin: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
) {
    val otherSessionCount: Int
        get() = sessions.count { !it.current }
}

/**
 * Manages the authenticated user's personal Account Security state:
 * unified online device sessions (PC Web + Mobile) with immediate force-logout,
 * plus third-party external identity provider connections and single-use browser handoff links.
 */
class AccountSecurityStore(
    private val api: SimplePointHttpClient
) {
    private val _state = MutableStateFlow(AccountSecurityUiState())
    val state: StateFlow<AccountSecurityUiState> = _state.asStateFlow()

    suspend fun loadAll(
        discovery: MobileDiscoveryDocument,
        silent: Boolean = false
    ) {
        loadSessions(discovery, silent = silent)
        loadExternalIdentities(discovery, silent = silent)
    }

    suspend fun loadSessions(
        discovery: MobileDiscoveryDocument,
        silent: Boolean = false
    ): Result<List<OnlineDeviceSessionView>> {
        if (!silent) {
            _state.update { it.copy(loadingSessions = true, errorMessage = null) }
        }
        val path = discovery.endpoints.accountSessions.ifBlank { "/common/oidc/account/sessions" }
        return runCatching {
            val items = api.get(
                discovery = discovery,
                path = path,
                deserializer = ListSerializer(OnlineDeviceSessionView.serializer())
            )
            _state.update {
                it.copy(
                    loadingSessions = false,
                    sessions = items,
                    errorMessage = null
                )
            }
            items
        }.onFailure { ex ->
            _state.update { current ->
                current.copy(
                    loadingSessions = false,
                    errorMessage = if (silent) current.errorMessage else {
                        (ex as? SimplePointApiException)?.userMessage ?: ex.message
                    }
                )
            }
        }
    }

    /**
     * Immediately revokes a single online session owned by the current user.
     * Returns `true` when the revoked session was the caller's current device session.
     */
    suspend fun revokeSession(
        discovery: MobileDiscoveryDocument,
        sessionId: String
    ): Result<Boolean> {
        val cleanId = sessionId.trim()
        if (cleanId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid session id"))
        }
        val wasCurrent = _state.value.sessions.firstOrNull { it.id == cleanId }?.current == true
        _state.update { it.copy(revokingSessionId = cleanId, errorMessage = null, statusMessage = null) }
        val basePath = discovery.endpoints.accountSessions.ifBlank { "/common/oidc/account/sessions" }.trimEnd('/')
        return runCatching {
            api.delete(
                discovery = discovery,
                path = "$basePath/${cleanId.encodeURLPathPart()}"
            )
            _state.update { current ->
                current.copy(
                    revokingSessionId = null,
                    sessions = current.sessions.filterNot { it.id == cleanId },
                    statusMessage = "session_revoked"
                )
            }
            wasCurrent
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    revokingSessionId = null,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    /** Immediately revokes all other active sessions except the current device. */
    suspend fun revokeOtherSessions(
        discovery: MobileDiscoveryDocument
    ): Result<Int> {
        _state.update { it.copy(revokingOthers = true, errorMessage = null, statusMessage = null) }
        val basePath = discovery.endpoints.accountSessions.ifBlank { "/common/oidc/account/sessions" }.trimEnd('/')
        return runCatching {
            val result = api.delete(
                discovery = discovery,
                path = "$basePath/others",
                deserializer = RevokeOtherSessionsResult.serializer()
            )
            _state.update { current ->
                current.copy(
                    revokingOthers = false,
                    sessions = current.sessions.filter { it.current },
                    statusMessage = "other_sessions_revoked:${result.revokedCount}"
                )
            }
            result.revokedCount
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    revokingOthers = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    suspend fun loadExternalIdentities(
        discovery: MobileDiscoveryDocument,
        silent: Boolean = false
    ): Result<List<ExternalIdentityConnectionView>> {
        if (!silent) {
            _state.update { it.copy(loadingExternalIdentities = true, errorMessage = null) }
        }
        val path = discovery.endpoints.externalIdentities.ifBlank { "/common/oidc/account/external-identities" }
        return runCatching {
            val items = api.get(
                discovery = discovery,
                path = path,
                deserializer = ListSerializer(ExternalIdentityConnectionView.serializer())
            )
            _state.update {
                it.copy(
                    loadingExternalIdentities = false,
                    externalIdentities = items,
                    errorMessage = null
                )
            }
            items
        }.onFailure { ex ->
            _state.update { current ->
                current.copy(
                    loadingExternalIdentities = false,
                    errorMessage = if (silent) current.errorMessage else {
                        (ex as? SimplePointApiException)?.userMessage ?: ex.message
                    }
                )
            }
        }
    }

    suspend fun unlinkExternalIdentity(
        discovery: MobileDiscoveryDocument,
        registrationId: String
    ): Result<Unit> {
        val cleanId = registrationId.trim()
        if (cleanId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid provider id"))
        }
        _state.update { it.copy(busyRegistrationId = cleanId, errorMessage = null, statusMessage = null) }
        val basePath = discovery.endpoints.externalIdentities
            .ifBlank { "/common/oidc/account/external-identities" }
            .trimEnd('/')
        return runCatching {
            api.delete(
                discovery = discovery,
                path = "$basePath/${cleanId.encodeURLPathPart()}"
            )
            _state.update { current ->
                current.copy(
                    busyRegistrationId = null,
                    externalIdentities = current.externalIdentities.map { item ->
                        if (item.registrationId == cleanId) {
                            item.copy(linked = false, email = null, linkedAt = null, lastLoginAt = null)
                        } else {
                            item
                        }
                    },
                    statusMessage = "external_unlinked"
                )
            }
            Unit
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    busyRegistrationId = null,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    /**
     * Requests a 120-second single-use handoff ticket and returns the full HTTPS URL to open in
     * Chrome Custom Tabs / ASWebAuthenticationSession so the user can complete interactive linking.
     */
    suspend fun requestExternalLinkUrl(
        discovery: MobileDiscoveryDocument,
        registrationId: String
    ): Result<String> {
        val cleanId = registrationId.trim()
        if (cleanId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid provider id"))
        }
        _state.update { it.copy(busyRegistrationId = cleanId, errorMessage = null, statusMessage = null) }
        val basePath = discovery.endpoints.externalIdentities
            .ifBlank { "/common/oidc/account/external-identities" }
            .trimEnd('/')
        return runCatching {
            val ticket = api.postEmpty(
                discovery = discovery,
                path = "$basePath/${cleanId.encodeURLPathPart()}/link-ticket",
                deserializer = ExternalIdentityLinkTicketView.serializer()
            )
            val issuerBase = discovery.oauth.issuer.trim().ifBlank { discovery.apiBaseUrl.trim() }.trimEnd('/')
            val normalizedPath = if (ticket.linkPath.startsWith("/")) ticket.linkPath else "/${ticket.linkPath}"
            val fullUrl = "$issuerBase$normalizedPath"
            _state.update { it.copy(busyRegistrationId = null, errorMessage = null) }
            fullUrl
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    busyRegistrationId = null,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    /** Swift/iOS-friendly helper returning the handoff URL directly or `null` when an error was captured in state. */
    suspend fun requestExternalLinkUrlOrNull(
        discovery: MobileDiscoveryDocument,
        registrationId: String
    ): String? = requestExternalLinkUrl(discovery, registrationId).getOrNull()

    /** Builds the issuer-hosted two-factor authentication management page URL. */
    fun buildTwoFactorSetupUrl(discovery: MobileDiscoveryDocument): String {
        val issuerBase = discovery.oauth.issuer.trim().ifBlank { discovery.apiBaseUrl.trim() }.trimEnd('/')
        return "$issuerBase/account/2fa"
    }

    /** Marks a scanned web login QR code ticket as scanned and loads target device info. */
    suspend fun scanQrLogin(
        discovery: MobileDiscoveryDocument,
        ticket: String
    ): Result<QrLoginPreviewView> {
        val cleanTicket = ticket.trim()
        if (cleanTicket.isEmpty()) {
            return Result.failure(IllegalArgumentException("无效的登录二维码"))
        }
        _state.update { it.copy(qrLoginLoading = true, errorMessage = null, statusMessage = null) }
        val basePath = discovery.endpoints.qrLogin.ifBlank { "/common/oidc/account/qr-login" }.trimEnd('/')
        return runCatching {
            val preview = api.postEmpty(
                discovery = discovery,
                path = "$basePath/${cleanTicket.encodeURLPathPart()}/scan",
                deserializer = QrLoginPreviewView.serializer()
            )
            _state.update {
                it.copy(
                    qrLoginLoading = false,
                    qrLoginPreview = preview,
                    errorMessage = null
                )
            }
            preview
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    qrLoginLoading = false,
                    qrLoginPreview = null,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    /** Confirms a scanned web login QR ticket for the currently authenticated mobile user. */
    suspend fun confirmQrLogin(
        discovery: MobileDiscoveryDocument,
        ticket: String
    ): Result<QrLoginActionResult> {
        val cleanTicket = ticket.trim()
        if (cleanTicket.isEmpty()) {
            return Result.failure(IllegalArgumentException("无效的登录二维码"))
        }
        _state.update { it.copy(qrLoginSubmitting = true, errorMessage = null, statusMessage = null) }
        val basePath = discovery.endpoints.qrLogin.ifBlank { "/common/oidc/account/qr-login" }.trimEnd('/')
        return runCatching {
            val result = api.postEmpty(
                discovery = discovery,
                path = "$basePath/${cleanTicket.encodeURLPathPart()}/confirm",
                deserializer = QrLoginActionResult.serializer()
            )
            _state.update {
                it.copy(
                    qrLoginSubmitting = false,
                    qrLoginPreview = null,
                    statusMessage = "qr_login_confirmed",
                    errorMessage = null
                )
            }
            result
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    qrLoginSubmitting = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    /** Rejects a scanned web login QR ticket from the mobile client. */
    suspend fun rejectQrLogin(
        discovery: MobileDiscoveryDocument,
        ticket: String
    ): Result<QrLoginActionResult> {
        val cleanTicket = ticket.trim()
        if (cleanTicket.isEmpty()) {
            _state.update { it.copy(qrLoginPreview = null) }
            return Result.failure(IllegalArgumentException("无效的登录二维码"))
        }
        _state.update { it.copy(qrLoginSubmitting = true, errorMessage = null) }
        val basePath = discovery.endpoints.qrLogin.ifBlank { "/common/oidc/account/qr-login" }.trimEnd('/')
        return runCatching {
            val result = api.postEmpty(
                discovery = discovery,
                path = "$basePath/${cleanTicket.encodeURLPathPart()}/reject",
                deserializer = QrLoginActionResult.serializer()
            )
            _state.update {
                it.copy(
                    qrLoginSubmitting = false,
                    qrLoginPreview = null,
                    statusMessage = "qr_login_rejected",
                    errorMessage = null
                )
            }
            result
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    qrLoginSubmitting = false,
                    qrLoginPreview = null,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    fun dismissQrLoginPreview() {
        _state.update { it.copy(qrLoginPreview = null, qrLoginLoading = false, qrLoginSubmitting = false) }
    }

    /** Queries server-derived 2FA enforcement status for the active user. */
    suspend fun loadTwoFactorStatus(
        discovery: MobileDiscoveryDocument,
        knownTwoFactorEnabled: Boolean? = null
    ): Result<TwoFactorStatusView> = runCatching {
        val status = runCatching {
            api.get(
                discovery = discovery,
                path = "/common/users/me/2fa/status",
                deserializer = TwoFactorStatusView.serializer()
            )
        }.getOrElse {
            val policyPath = discovery.endpoints.authPolicy.ifBlank { "/common/system/settings/auth-policy" }
            val policy = api.get(
                discovery = discovery,
                path = policyPath,
                deserializer = AuthSecurityPolicyView.serializer()
            )
            val enabled = knownTwoFactorEnabled == true
            TwoFactorStatusView(
                twoFactorEnabled = enabled,
                twoFactorEnforced = policy.enforceTwoFactor,
                twoFactorSetupRequired = policy.enforceTwoFactor && !enabled,
                pending = false
            )
        }
        _state.update {
            it.copy(
                twoFactorEnforced = status.twoFactorEnforced,
                twoFactorSetupRequired = status.twoFactorSetupRequired
            )
        }
        status
    }

    /** Generates or retrieves a pending TOTP setup secret for inline mobile 2FA onboarding. */
    suspend fun startTwoFactorSetup(
        discovery: MobileDiscoveryDocument
    ): Result<TwoFactorSetupChallengeView> {
        _state.update { it.copy(twoFactorSetupBusy = true, errorMessage = null) }
        return runCatching {
            val challenge = api.postEmpty(
                discovery = discovery,
                path = "/common/users/me/2fa/setup",
                deserializer = TwoFactorSetupChallengeView.serializer()
            )
            _state.update {
                it.copy(
                    twoFactorSetupBusy = false,
                    twoFactorSetupChallenge = challenge,
                    errorMessage = null
                )
            }
            challenge
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    twoFactorSetupBusy = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    /** Confirms inline TOTP enrollment with the 6-digit authenticator code. */
    suspend fun confirmTwoFactorSetup(
        discovery: MobileDiscoveryDocument,
        code: String
    ): Result<TwoFactorConfirmResult> {
        val clean = code.trim()
        if (clean.length != 6 || clean.any { !it.isDigit() }) {
            val err = IllegalArgumentException("请输入 6 位数字验证码")
            _state.update { it.copy(errorMessage = err.message) }
            return Result.failure(err)
        }
        _state.update { it.copy(twoFactorSetupBusy = true, errorMessage = null) }
        return runCatching {
            val result = api.post(
                discovery = discovery,
                path = "/common/users/me/2fa/confirm",
                body = TwoFactorConfirmRequest(code = clean),
                serializer = TwoFactorConfirmRequest.serializer(),
                deserializer = TwoFactorConfirmResult.serializer(),
                idempotent = false
            )
            _state.update {
                it.copy(
                    twoFactorSetupBusy = false,
                    twoFactorSetupChallenge = null,
                    twoFactorSetupRequired = !result.twoFactorEnabled,
                    twoFactorConfirmedRequiresRelogin = result.requiresRelogin,
                    statusMessage = "two_factor_enabled",
                    errorMessage = null
                )
            }
            result
        }.onFailure { ex ->
            _state.update {
                it.copy(
                    twoFactorSetupBusy = false,
                    errorMessage = (ex as? SimplePointApiException)?.userMessage ?: ex.message
                )
            }
        }
    }

    fun clearTwoFactorSetupState() {
        _state.update {
            it.copy(
                twoFactorSetupChallenge = null,
                twoFactorSetupBusy = false,
                twoFactorConfirmedRequiresRelogin = false
            )
        }
    }

    fun clearTransientMessages() {
        _state.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    fun clearAll() {
        _state.value = AccountSecurityUiState()
    }
}
