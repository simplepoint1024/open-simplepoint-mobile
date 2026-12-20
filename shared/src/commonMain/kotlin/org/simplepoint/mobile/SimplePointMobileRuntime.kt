package org.simplepoint.mobile

import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.datetime.Clock
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import org.simplepoint.mobile.core.auth.InMemorySecureTokenStore
import org.simplepoint.mobile.core.auth.OAuth2PkceCoordinator
import org.simplepoint.mobile.core.auth.PendingAuthorizationRequest
import org.simplepoint.mobile.core.auth.SecureStringVault
import org.simplepoint.mobile.core.auth.SecureTokenStore
import org.simplepoint.mobile.core.cache.OfflineCacheStore
import org.simplepoint.mobile.core.i18n.AppLanguageOption
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.SimplePointApiException
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.network.createPlatformHttpClient
import org.simplepoint.mobile.core.network.createPlatformStreamHttpClient
import org.simplepoint.mobile.core.push.IncomingNotificationAlert
import org.simplepoint.mobile.core.push.MobileDestination
import org.simplepoint.mobile.core.push.MobileDeviceView
import org.simplepoint.mobile.core.push.MobilePlatform
import org.simplepoint.mobile.core.push.MobilePushChannel
import org.simplepoint.mobile.core.push.PushDeepLinkRouter
import org.simplepoint.mobile.core.push.PushDeepLinkTarget
import org.simplepoint.mobile.core.push.PushDeviceRegistrationStatus
import org.simplepoint.mobile.core.push.PushRegistrationMode
import org.simplepoint.mobile.core.push.RegisterDeviceRequest
import org.simplepoint.mobile.core.push.SseConnectionState
import org.simplepoint.mobile.core.security.AppLockController
import org.simplepoint.mobile.core.server.InMemoryServerProfileStore
import org.simplepoint.mobile.core.server.MobileAppReleaseMetadata
import org.simplepoint.mobile.core.server.MobileReleaseUpdateCheckResponse
import org.simplepoint.mobile.core.server.ServerDiscoveryClient
import org.simplepoint.mobile.core.server.ServerDiscoveryResult
import org.simplepoint.mobile.core.server.ServerProfileRepository
import org.simplepoint.mobile.core.server.ServerProfileStore
import org.simplepoint.mobile.feature.ai.AiAssistantStore
import org.simplepoint.mobile.feature.analytics.AnalyticsStore
import org.simplepoint.mobile.feature.app.AppFormRuntimeStore
import org.simplepoint.mobile.feature.attendance.AttendanceStore
import org.simplepoint.mobile.feature.contacts.ContactsStore
import org.simplepoint.mobile.feature.content.ContentKind
import org.simplepoint.mobile.feature.content.ContentStore
import org.simplepoint.mobile.feature.invoice.InvoiceStore
import org.simplepoint.mobile.feature.personal.PersonalHomeStore
import org.simplepoint.mobile.feature.portal.PortalStore
import org.simplepoint.mobile.feature.profile.CurrentUserProfileView
import org.simplepoint.mobile.feature.profile.UserProfileStore
import org.simplepoint.mobile.feature.profile.UserProfileUpdateRequest
import org.simplepoint.mobile.feature.search.GlobalSearchEngine
import org.simplepoint.mobile.feature.security.AccountSecurityStore
import org.simplepoint.mobile.feature.workflow.WorkflowListTab
import org.simplepoint.mobile.feature.workflow.WorkflowStore
import org.simplepoint.mobile.feature.workspace.CurrentRole
import org.simplepoint.mobile.feature.workspace.CurrentTenant
import org.simplepoint.mobile.feature.workspace.WorkspaceStore
import org.simplepoint.mobile.form.EncryptedDraftStore

/**
 * Unified KMP application runtime coordinating 3-layer isolation
 * (`ServerProfile -> AuthSession -> TenantWorkspace`) across all mobile feature stores.
 */
class SimplePointMobileRuntime(
    httpClient: HttpClient? = null,
    tokenStore: SecureTokenStore = InMemorySecureTokenStore(),
    serverProfileStore: ServerProfileStore = InMemoryServerProfileStore(),
    draftVault: SecureStringVault? = null,
    val messageCatalog: MessageCatalog = MessageCatalog(),
    private val platformTag: String = "kmp",
    val appVersion: String = "1.0.0",
    val appBuildNumber: Long = 1L,
    val deviceName: String? = null,
    allowInsecureHttp: Boolean = false,
    systemLocale: String = "zh-CN",
    private val clock: Clock = Clock.System,
    streamHttpClient: HttpClient? = null
) {
    private val effectiveHttpClient: HttpClient = httpClient ?: createPlatformHttpClient()
    private val effectiveStreamHttpClient: HttpClient =
        streamHttpClient ?: (httpClient ?: createPlatformStreamHttpClient())

    private val _isNetworkOnline = MutableStateFlow(true)
    val isNetworkOnline: StateFlow<Boolean> = _isNetworkOnline.asStateFlow()

    val discoveryClient = ServerDiscoveryClient(
        httpClient = effectiveHttpClient,
        currentAppVersion = appVersion,
        allowInsecureHttp = allowInsecureHttp,
        messageCatalog = messageCatalog,
        isNetworkOnline = { _isNetworkOnline.value }
    )
    val serverProfiles = ServerProfileRepository(store = serverProfileStore, clock = clock)
    val offlineCache = OfflineCacheStore(repository = serverProfiles, clock = clock)
    private val initialLanguagePref = AppLanguageOption.fromCode(serverProfiles.getPreferredLanguage()).code
    private val initialEffectiveLocale = AppLanguageOption.resolveEffectiveLocale(initialLanguagePref, systemLocale)

    init {
        messageCatalog.locale = initialEffectiveLocale
    }

    private val _languagePreference = MutableStateFlow(initialLanguagePref)
    val languagePreference: StateFlow<String> = _languagePreference.asStateFlow()

    private val _activeLocale = MutableStateFlow(initialEffectiveLocale)
    val activeLocale: StateFlow<String> = _activeLocale.asStateFlow()

    private val _biometricLockEnabled = MutableStateFlow(serverProfiles.isBiometricLockEnabled())
    val biometricLockEnabled: StateFlow<Boolean> = _biometricLockEnabled.asStateFlow()

    private val _biometricLockTimeoutMinutes = MutableStateFlow(serverProfiles.getBiometricLockTimeoutMinutes())
    val biometricLockTimeoutMinutes: StateFlow<Int> = _biometricLockTimeoutMinutes.asStateFlow()

    private val _preventScreenshots = MutableStateFlow(serverProfiles.isPreventScreenshotsEnabled())
    val preventScreenshots: StateFlow<Boolean> = _preventScreenshots.asStateFlow()

    private val _pinnedAppPaths = MutableStateFlow<List<String>>(emptyList())
    val pinnedAppPaths: StateFlow<List<String>> = _pinnedAppPaths.asStateFlow()

    private val _availableAppUpdate = MutableStateFlow<MobileAppReleaseMetadata?>(null)
    val availableAppUpdate: StateFlow<MobileAppReleaseMetadata?> = _availableAppUpdate.asStateFlow()

    private val _showAppUpdatePrompt = MutableStateFlow(false)
    val showAppUpdatePrompt: StateFlow<Boolean> = _showAppUpdatePrompt.asStateFlow()

    private val _checkingAppUpdate = MutableStateFlow(false)
    val checkingAppUpdate: StateFlow<Boolean> = _checkingAppUpdate.asStateFlow()

    private val _appUpdateFeedback = MutableStateFlow<String?>(null)
    val appUpdateFeedback: StateFlow<String?> = _appUpdateFeedback.asStateFlow()

    private var lastAutoUpdateCheckEpochMs: Long = 0L
    private var lastAutoUpdateServerId: String? = null

    val auth = OAuth2PkceCoordinator(
        httpClient = effectiveHttpClient,
        tokenStore = tokenStore,
        clock = clock,
        platformTag = platformTag,
        appVersion = appVersion,
        deviceName = deviceName,
        messageCatalog = messageCatalog,
        isNetworkOnline = { _isNetworkOnline.value }
    )
    val api = SimplePointHttpClient(
        httpClient = effectiveHttpClient,
        authCoordinator = auth,
        messageCatalog = messageCatalog,
        platformTag = platformTag,
        appVersion = appVersion,
        deviceName = deviceName,
        streamHttpClient = effectiveStreamHttpClient,
        isNetworkOnline = { _isNetworkOnline.value }
    )

    /** Converts any runtime or network exception into a concise, localized user-facing message. */
    fun formatError(
        throwable: Throwable?,
        context: MobileErrorContext = MobileErrorContext.GENERAL
    ): String = api.formatError(throwable, context)

    /** Sanitizes a raw diagnostic/platform error string into a concise, localized user-facing message. */
    fun formatRawError(
        raw: String?,
        context: MobileErrorContext = MobileErrorContext.GENERAL
    ): String = api.formatRawError(raw, context)
    val workspace = WorkspaceStore(api)
    val personal = PersonalHomeStore(api)
    val portal = PortalStore(api)
    val content = ContentStore(api)
    val aiAssistant = AiAssistantStore(api)
    val workflow = WorkflowStore(api)
    val analytics = AnalyticsStore(api)
    val attendance = AttendanceStore(api, clock)
    val contacts = ContactsStore(api)
    val invoice = InvoiceStore(api)
    val userProfile = UserProfileStore(api)
    val accountSecurity = AccountSecurityStore(api)
    val globalSearch = GlobalSearchEngine(api)
    val appRuntime = AppFormRuntimeStore(api, EncryptedDraftStore(vault = draftVault, clock = clock))

    private val _pendingDestination = MutableStateFlow<MobileDestination?>(null)
    val pendingDestination: StateFlow<MobileDestination?> = _pendingDestination.asStateFlow()

    private val _sessionRestoring = MutableStateFlow(true)
    val sessionRestoring: StateFlow<Boolean> = _sessionRestoring.asStateFlow()

    val appLock = AppLockController()

    private var pendingAuth: PendingAuthorizationRequest? = null

    init {
        appLock.beginColdLaunch(
            hasSavedServer = serverProfiles.state.value.activeDiscovery != null,
            lockEnabled = _biometricLockEnabled.value
        )
    }

    /**
     * Phase 1 of cold launch: synchronously/locally checks persisted tokens for the active server
     * without waiting on any network I/O, and immediately finalizes the [appLock] cold-launch gate
     * so protected sessions transition straight to the biometric/PIN shield with zero interactive gap.
     */
    suspend fun restoreLocalSessionOnLaunch(): Boolean {
        if (appLock.state.value.coldLaunchResolved &&
            auth.sessionState.value is org.simplepoint.mobile.core.auth.AuthSessionState.Authenticated
        ) {
            _sessionRestoring.value = false
            return true
        }
        _sessionRestoring.value = true
        return try {
            val cachedDiscovery = serverProfiles.state.value.activeDiscovery
            if (cachedDiscovery == null) {
                appLock.completeColdLaunchSessionRestore(
                    restoredAuthenticated = false,
                    lockEnabled = _biometricLockEnabled.value
                )
                return false
            }
            val restored = auth.restoreSession(cachedDiscovery.serverId)
            val authenticated = restored != null && restored.accessToken.isNotBlank()
            appLock.completeColdLaunchSessionRestore(
                restoredAuthenticated = authenticated,
                lockEnabled = _biometricLockEnabled.value
            )
            authenticated
        } finally {
            _sessionRestoring.value = false
        }
    }

    /**
     * Phase 2 of cold launch: refreshes discovery, proactively slides rotating refresh tokens, and
     * hydrates workspace data in the background while never blocking the app-lock gate.
     */
    suspend fun hydrateActiveSessionAfterLaunch(): Boolean {
        val cachedDiscovery = serverProfiles.state.value.activeDiscovery ?: return false
        if (auth.sessionState.value !is org.simplepoint.mobile.core.auth.AuthSessionState.Authenticated) {
            return false
        }
        val discovery = refreshDiscoveryIfReachable(cachedDiscovery)
        runCatching { auth.refreshIfNeeded(discovery) }
        return if (auth.sessionState.value is org.simplepoint.mobile.core.auth.AuthSessionState.Authenticated) {
            bootstrapActiveServer(
                preferredTenantId = serverProfiles.getLastTenantId(discovery.serverId),
                preferredRoleId = serverProfiles.getLastRoleId(discovery.serverId)
            )
            true
        } else {
            appLock.onLoggedOut()
            false
        }
    }

    /**
     * Attempts to restore the last active server session from secure storage on app cold launch.
     * Finalizes the local session and app-lock gate immediately before running network hydration.
     */
    suspend fun restoreSessionOnLaunch(): Boolean {
        val restored = restoreLocalSessionOnLaunch()
        if (!restored) {
            return false
        }
        return hydrateActiveSessionAfterLaunch()
    }

    /**
     * Called when the app returns to foreground to proactively slide the rotating refresh token
     * and recover workspace bootstrap if cold launch happened while offline.
     */
    suspend fun ensureActiveSessionFresh() {
        val cachedDiscovery = serverProfiles.state.value.activeDiscovery ?: return
        if (auth.sessionState.value !is org.simplepoint.mobile.core.auth.AuthSessionState.Authenticated) {
            return
        }
        val discovery = refreshDiscoveryIfReachable(cachedDiscovery)
        val capabilityChanged = discovery.capabilities != cachedDiscovery.capabilities
        runCatching { auth.refreshIfNeeded(discovery) }
        if (auth.sessionState.value is org.simplepoint.mobile.core.auth.AuthSessionState.Authenticated &&
            (workspace.state.value.workspaceContext == null || capabilityChanged)
        ) {
            bootstrapActiveServer(
                preferredTenantId = serverProfiles.getLastTenantId(discovery.serverId),
                preferredRoleId = serverProfiles.getLastRoleId(discovery.serverId)
            )
        }
    }

    private suspend fun refreshDiscoveryIfReachable(
        cached: org.simplepoint.mobile.core.server.MobileDiscoveryDocument
    ): org.simplepoint.mobile.core.server.MobileDiscoveryDocument {
        val result = runCatching { discoveryClient.discover(cached.apiBaseUrl) }.getOrNull()
        val resolved = if (result is ServerDiscoveryResult.Success && result.document.serverId == cached.serverId) {
            serverProfiles.upsertFromDiscovery(result.document, activate = true)
            result.document
        } else {
            cached
        }
        updateAvailableAppRelease(resolved)
        return resolved
    }

    private fun updateAvailableAppRelease(
        discovery: org.simplepoint.mobile.core.server.MobileDiscoveryDocument?,
        showPromptWhenFound: Boolean = false
    ) {
        val release = discovery?.appRelease
        val newer = release?.takeIf { it.isNewerThan(appBuildNumber, appVersion) }
        _availableAppUpdate.value = newer
        if (newer != null && (showPromptWhenFound || newer.forceUpdate)) {
            _showAppUpdatePrompt.value = true
        }
    }

    /**
     * Checks the active server for a newer mobile release (Android or iOS), defaulting latest
     * resolution to highest {@code buildNumber}. Automatic checks are throttled per server;
     * manual checks always execute immediately and emit feedback when already up to date.
     */
    suspend fun checkForAppUpdate(manual: Boolean = false): Result<MobileAppReleaseMetadata?> {
        val discovery = serverProfiles.state.value.activeDiscovery
            ?: return Result.failure(IllegalStateException("未选择服务器"))
        val nowMs = clock.now().toEpochMilliseconds()
        if (!manual &&
            lastAutoUpdateServerId == discovery.serverId &&
            nowMs - lastAutoUpdateCheckEpochMs < 30L * 60L * 1000L
        ) {
            return Result.success(_availableAppUpdate.value)
        }
        _checkingAppUpdate.value = true
        if (manual) {
            _appUpdateFeedback.value = null
        }
        val platformParam = if (platformTag.equals("ios", ignoreCase = true)) "IOS" else "ANDROID"
        val checkPath = discovery.endpoints.mobileReleaseCheck.ifBlank { "/common/mobile-releases/check" }
        return try {
            val resolved: MobileAppReleaseMetadata? =
                if (auth.sessionState.value is org.simplepoint.mobile.core.auth.AuthSessionState.Authenticated) {
                    val remoteResult = runCatching {
                        api.get(
                            discovery = discovery,
                            path = checkPath,
                            deserializer = MobileReleaseUpdateCheckResponse.serializer(),
                            queryParams = mapOf(
                                "platform" to platformParam,
                                "buildNumber" to appBuildNumber.toString(),
                                "versionName" to appVersion
                            )
                        )
                    }
                    if (remoteResult.isSuccess) {
                        val response = remoteResult.getOrThrow()
                        response.toReleaseMetadata()?.takeIf { it.isNewerThan(appBuildNumber, appVersion) }
                    } else {
                        val refreshed = refreshDiscoveryIfReachable(discovery)
                        refreshed.appRelease?.takeIf { it.isNewerThan(appBuildNumber, appVersion) }
                    }
                } else {
                    val refreshed = refreshDiscoveryIfReachable(discovery)
                    refreshed.appRelease?.takeIf { it.isNewerThan(appBuildNumber, appVersion) }
                }
            lastAutoUpdateServerId = discovery.serverId
            lastAutoUpdateCheckEpochMs = nowMs
            _availableAppUpdate.value = resolved
            if (resolved != null) {
                _showAppUpdatePrompt.value = true
                if (manual) {
                    _appUpdateFeedback.value = null
                }
            } else if (manual) {
                _appUpdateFeedback.value = "up_to_date"
            }
            Result.success(resolved)
        } catch (ex: Exception) {
            val msg = formatError(ex, MobileErrorContext.UPDATE_CHECK)
            if (manual) {
                _appUpdateFeedback.value = "error:$msg"
            }
            Result.failure(ex)
        } finally {
            _checkingAppUpdate.value = false
        }
    }

    /** Dismisses the update prompt dialog when the update is optional. */
    fun dismissAppUpdatePrompt() {
        val current = _availableAppUpdate.value
        if (current == null || !current.forceUpdate) {
            _showAppUpdatePrompt.value = false
        }
    }

    /** Clears transient manual update check feedback. */
    fun clearAppUpdateFeedback() {
        _appUpdateFeedback.value = null
    }

    /** Resolves a relative server package download path against the active server origin. */
    fun resolveDownloadUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            return trimmed
        }
        val base = serverProfiles.state.value.activeDiscovery?.apiBaseUrl?.trim()?.trimEnd('/').orEmpty()
        if (base.isEmpty()) return trimmed
        return if (trimmed.startsWith("/")) "$base$trimmed" else "$base/$trimmed"
    }

    /** Removes a saved server, revoking/clearing its tokens first if it is currently active. */
    suspend fun removeServer(serverId: String, deviceId: String? = null) {
        if (serverProfiles.state.value.activeServerId == serverId) {
            logoutCurrentServer(deviceId = deviceId)
        } else {
            auth.clearLocalSession(serverId)
        }
        serverProfiles.removeServer(serverId)
    }

    /** Switches active role within the active tenant and resets scoped caches immediately. */
    suspend fun switchRole(role: CurrentRole) {
        val discovery = serverProfiles.state.value.activeDiscovery ?: return
        val tenant = workspace.state.value.activeTenant ?: return
        clearAllFeatureStores()
        workspace.selectTenant(discovery, tenant, preferredRoleId = role.resolvedRoleId)
        serverProfiles.saveWorkspaceSelection(
            serverId = discovery.serverId,
            tenantId = tenant.tenantId,
            roleId = workspace.state.value.activeRole?.resolvedRoleId
        )
        refreshActiveWorkspaceData()
    }

    /** Discovers a server by URL and saves/activates it when compatible. */
    suspend fun connectServer(rawUrl: String): ServerDiscoveryResult {
        val result = discoveryClient.discover(rawUrl)
        if (result is ServerDiscoveryResult.Success) {
            clearAllFeatureStores()
            messageCatalog.clearServerCache()
            personal.clearAllIncludingRegistration()
            userProfile.clearAll()
            accountSecurity.clearAll()
            _availableAppUpdate.value = null
            _showAppUpdatePrompt.value = false
            _appUpdateFeedback.value = null
            lastAutoUpdateServerId = null
            lastAutoUpdateCheckEpochMs = 0L
            workspace.resetForServerSwitch()
            serverProfiles.upsertFromDiscovery(result.document, activate = true)
            updateAvailableAppRelease(result.document)
            val restored = auth.restoreSession(result.document.serverId)
            if (restored != null) {
                runCatching { auth.refreshIfNeeded(result.document) }
                if (auth.sessionState.value is org.simplepoint.mobile.core.auth.AuthSessionState.Authenticated) {
                    bootstrapActiveServer(
                        preferredTenantId = serverProfiles.getLastTenantId(result.document.serverId),
                        preferredRoleId = serverProfiles.getLastRoleId(result.document.serverId)
                    )
                }
            }
        }
        return result
    }

    /** Switches to a previously saved server while guaranteeing zero cross-server data leakage. */
    suspend fun switchServer(serverId: String): Boolean {
        val discovery = serverProfiles.selectServer(serverId) ?: return false
        clearAllFeatureStores()
        messageCatalog.clearServerCache()
        personal.clearAllIncludingRegistration()
        userProfile.clearAll()
        accountSecurity.clearAll()
        _availableAppUpdate.value = null
        _showAppUpdatePrompt.value = false
        _appUpdateFeedback.value = null
        lastAutoUpdateServerId = null
        lastAutoUpdateCheckEpochMs = 0L
        workspace.resetForServerSwitch()
        updateAvailableAppRelease(discovery)
        val restored = auth.restoreSession(discovery.serverId)
        if (restored != null) {
            runCatching { auth.refreshIfNeeded(discovery) }
            if (auth.sessionState.value is org.simplepoint.mobile.core.auth.AuthSessionState.Authenticated) {
                bootstrapActiveServer(
                    preferredTenantId = serverProfiles.getLastTenantId(discovery.serverId),
                    preferredRoleId = serverProfiles.getLastRoleId(discovery.serverId)
                )
            }
        }
        return true
    }

    /** Starts an OAuth 2.1 PKCE login flow for the active server and returns the browser URL. */
    fun beginLogin(): PendingAuthorizationRequest? {
        val discovery = serverProfiles.state.value.activeDiscovery ?: return null
        return auth.createAuthorizationRequest(discovery).also { pendingAuth = it }
    }

    /** Completes the OAuth 2.1 callback and bootstraps the user's active tenant workspace. */
    suspend fun completeLogin(callbackUri: String): Result<Unit> {
        val discovery = serverProfiles.state.value.activeDiscovery
            ?: return Result.failure(IllegalStateException("请先选择服务器"))
        val pending = pendingAuth
            ?: return Result.failure(IllegalStateException("未找到待完成的登录会话"))
        val tokenResult = auth.completeAuthorization(discovery, pending, callbackUri)
        if (tokenResult.isFailure) {
            return Result.failure(tokenResult.exceptionOrNull()!!)
        }
        pendingAuth = null
        appLock.onInteractiveLoginCompleted()
        bootstrapActiveServer()
        return Result.success(Unit)
    }

    /** Loads user profile, tenants, appearance preference, and initial tenant data. */
    suspend fun bootstrapActiveServer(
        preferredTenantId: String? = null,
        preferredRoleId: String? = null
    ) {
        val discovery = serverProfiles.state.value.activeDiscovery ?: return
        workspace.bootstrap(
            discovery = discovery,
            preferredTenantId = preferredTenantId,
            preferredRoleId = preferredRoleId
        )
        workspace.state.value.activeTenant?.let { activeTenant ->
            serverProfiles.saveWorkspaceSelection(
                serverId = discovery.serverId,
                tenantId = activeTenant.tenantId,
                roleId = workspace.state.value.activeRole?.resolvedRoleId
            )
        }
        refreshActiveWorkspaceData()
    }

    /** Switches tenant workspace and immediately clears previous tenant caches and stores. */
    suspend fun switchTenant(tenant: CurrentTenant) {
        val discovery = serverProfiles.state.value.activeDiscovery ?: return
        clearAllFeatureStores()
        workspace.selectTenant(discovery, tenant)
        serverProfiles.saveWorkspaceSelection(
            serverId = discovery.serverId,
            tenantId = tenant.tenantId,
            roleId = workspace.state.value.activeRole?.resolvedRoleId
        )
        refreshActiveWorkspaceData()
    }

    /** Refreshes personal overview, pending approvals, and analytics for the active workspace. */
    suspend fun refreshActiveWorkspaceData() {
        val discovery = serverProfiles.state.value.activeDiscovery ?: return
        val ctx = workspace.state.value.workspaceContext ?: return
        val serverId = discovery.serverId
        val tenantId = ctx.tenantId?.takeIf { it.isNotBlank() } ?: "__platform__"

        // Reload workspace-scoped pinned apps and pre-hydrate read-only offline cache immediately.
        _pinnedAppPaths.value = serverProfiles.getPinnedAppPaths(serverId, tenantId)
        offlineCache.loadPersonalOverview(serverId, tenantId)?.let { snap ->
            personal.applyOfflineSnapshot(snap.payload, snap.savedAtEpochMs)
        }
        offlineCache.loadFavoriteContacts(serverId, tenantId)?.let { snap ->
            contacts.applyOfflineFavoritesSnapshot(snap.payload)
        }
        if (workspace.state.value.publishedAppEntries.isNotEmpty()) {
            offlineCache.savePublishedApps(serverId, tenantId, workspace.state.value.publishedAppEntries)
        }

        supervisorScope {
            launch {
                val personalOk = runCatching { personal.refresh(discovery, ctx) }.getOrDefault(false)
                if (personalOk) {
                    personal.state.value.overview?.let { overview ->
                        offlineCache.savePersonalOverview(serverId, tenantId, overview)
                    }
                }
            }
            if (discovery.capabilities.portal || discovery.endpoints.portal.isNotBlank()) {
                launch { runCatching { portal.loadActivePortal(discovery, ctx) } }
            }
            if (discovery.capabilities.workflow) {
                launch { runCatching { workflow.loadTab(discovery, ctx, WorkflowListTab.PENDING) } }
            }
            if (workspace.state.value.hasAnalyticsAccess) {
                launch { runCatching { analytics.loadDashboards(discovery, ctx) } }
            }
            if (discovery.capabilities.attendance) {
                launch { runCatching { attendance.loadToday(discovery, ctx) } }
            }
            if (discovery.capabilities.contacts &&
                ctx.scopeType != org.simplepoint.mobile.core.auth.WorkspaceScopeType.PLATFORM &&
                ctx.scopeType != org.simplepoint.mobile.core.auth.WorkspaceScopeType.SYSTEM
            ) {
                launch {
                    runCatching {
                        contacts.loadInitial(discovery, ctx)
                        if (contacts.state.value.favorites.isNotEmpty()) {
                            offlineCache.saveFavoriteContacts(serverId, tenantId, contacts.state.value.favorites)
                        }
                    }
                }
            }
            launch {
                runCatching { loadCurrentUserProfile(includeOrganization = true) }
                runCatching {
                    val knownTwoFactor = userProfile.state.value.profile?.twoFactorEnabled
                    accountSecurity.loadTwoFactorStatus(discovery, knownTwoFactorEnabled = knownTwoFactor)
                }
            }
            launch { runCatching { checkForAppUpdate(manual = false) } }
            launch {
                runCatching {
                    val bootTokens = workspace.state.value.roles.map { it.displayName }
                    api.ensureI18nMessages(discovery, MessageCatalog.inferNamespaces(bootTokens))
                    workspace.relocalizeRoutes(activeLocale.value)
                }
            }
            if (discovery.capabilities.accountSecurity) {
                launch { runCatching { accountSecurity.loadSessions(discovery, silent = true) } }
            }
        }
    }

    /** Loads the current user's profile (including authoritative OSS avatar) and syncs workspace identity. */
    suspend fun loadCurrentUserProfile(includeOrganization: Boolean = true): Result<CurrentUserProfileView> {
        val discovery = serverProfiles.state.value.activeDiscovery
            ?: return Result.failure(IllegalStateException("未选择服务器"))
        val ctx = workspace.state.value.workspaceContext
        val result = userProfile.loadProfile(discovery, ctx).onSuccess { loaded ->
            workspace.syncUserProfileSummary(
                name = loaded.name,
                nickname = loaded.nickname,
                email = loaded.email,
                phoneNumber = loaded.phoneNumber,
                picture = loaded.picture
            )
        }
        if (includeOrganization && ctx != null) {
            runCatching { userProfile.loadOrganization(discovery, ctx, silent = true) }
        }
        return result
    }

    /** Updates the current user's profile and immediately syncs workspace header identity. */
    suspend fun updateCurrentUserProfile(request: UserProfileUpdateRequest): Result<CurrentUserProfileView> {
        val discovery = serverProfiles.state.value.activeDiscovery
            ?: return Result.failure(IllegalStateException("未选择服务器"))
        val ctx = workspace.state.value.workspaceContext
        return userProfile.updateProfile(discovery, ctx, request).onSuccess { updated ->
            workspace.syncUserProfileSummary(
                name = updated.name,
                nickname = updated.nickname,
                email = updated.email,
                phoneNumber = updated.phoneNumber,
                picture = updated.picture
            )
        }
    }

    /** Uploads an avatar image to OSS, saves it on `/common/users/me/picture`, and syncs header identity. */
    suspend fun uploadCurrentUserAvatar(
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<CurrentUserProfileView> {
        val discovery = serverProfiles.state.value.activeDiscovery
            ?: return Result.failure(IllegalStateException("未选择服务器"))
        val ctx = workspace.state.value.workspaceContext
            ?: return Result.failure(IllegalStateException("当前未选择工作空间"))
        return userProfile.uploadAndSaveAvatar(discovery, ctx, fileName, mimeType, bytes).onSuccess { updated ->
            workspace.syncUserProfileSummary(
                name = updated.name,
                nickname = updated.nickname,
                email = updated.email,
                phoneNumber = updated.phoneNumber,
                picture = updated.picture
            )
        }
    }

    /** Updates device biometric lock preference (enforced on app foreground/resume). */
    fun setBiometricLockEnabled(enabled: Boolean) {
        serverProfiles.setBiometricLockEnabled(enabled)
        _biometricLockEnabled.value = enabled
        appLock.onLockSettingChanged(enabled)
    }

    /** Updates biometric lock background timeout in minutes (0 = immediately on background). */
    fun setBiometricLockTimeoutMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(0, 60)
        serverProfiles.setBiometricLockTimeoutMinutes(clamped)
        _biometricLockTimeoutMinutes.value = clamped
    }

    /** Updates screenshot / screen-recording protection flag (`FLAG_SECURE` on Android). */
    fun setPreventScreenshotsEnabled(enabled: Boolean) {
        serverProfiles.setPreventScreenshotsEnabled(enabled)
        _preventScreenshots.value = enabled
    }

    /** Pins or unpins a published app path for quick access on the Home screen (per server+tenant). */
    fun togglePinApp(appPath: String) {
        val serverId = serverProfiles.state.value.activeServerId ?: return
        val tenantId = workspace.state.value.activeTenant?.tenantId ?: return
        val clean = appPath.trim()
        if (clean.isEmpty()) return
        val current = serverProfiles.getPinnedAppPaths(serverId, tenantId)
        val updated = if (clean in current) current.filterNot { it == clean } else (listOf(clean) + current).take(8)
        serverProfiles.setPinnedAppPaths(serverId, tenantId, updated)
        _pinnedAppPaths.value = updated
    }

    /** Updates live network availability observed from platform connectivity APIs. */
    fun setNetworkOnline(online: Boolean) {
        _isNetworkOnline.value = online
    }

    /** Runs unified cross-module search for the active workspace. */
    suspend fun runGlobalSearch(query: String) {
        globalSearch.search(
            query = query,
            discovery = serverProfiles.state.value.activeDiscovery,
            workspace = workspace.state.value.workspaceContext,
            localApps = workspace.state.value.publishedAppEntries,
            localTodos = personal.state.value.overview?.todos.orEmpty()
        )
    }

    /** Dismisses the non-forced in-app release banner for the current session. */
    fun dismissAppUpdateBanner() {
        val current = _availableAppUpdate.value ?: return
        if (!current.forceUpdate) {
            _availableAppUpdate.value = null
            _showAppUpdatePrompt.value = false
        }
    }

    /** Stable per-installation device identifier persisted in local non-secret storage. */
    fun mobileDeviceId(): String = serverProfiles.getOrCreateMobileDeviceId(platformTag)

    /**
     * Registers this device with the active SimplePoint server under either a real vendor push
     * channel (`FCM`/`HMS`/`APNS`/OEM) or the truthful built-in `SSE` real-time stream channel.
     * Gracefully degrades to local-stream-only mode when connected to an older backend lacking `SSE`.
     */
    suspend fun registerActivePushDevice(
        platform: MobilePlatform,
        channel: MobilePushChannel,
        pushToken: String,
        osVersion: String?,
        locale: String = activeLocale.value
    ): Result<MobileDeviceView> {
        val discovery = serverProfiles.state.value.activeDiscovery
            ?: return Result.failure(IllegalStateException("未选择服务器"))
        if (auth.sessionState.value !is org.simplepoint.mobile.core.auth.AuthSessionState.Authenticated) {
            return Result.failure(IllegalStateException("尚未登录"))
        }
        val deviceId = mobileDeviceId()
        if (!discovery.capabilities.mobilePush) {
            personal.setDeviceRegistrationStatus(
                PushDeviceRegistrationStatus(
                    mode = PushRegistrationMode.LOCAL_STREAM_ONLY,
                    channel = channel,
                    deviceId = deviceId,
                    detailMessage = "当前服务器未启用移动推送设备登记，已自动启用应用内实时通知流",
                    lastSyncedEpochMs = clock.now().toEpochMilliseconds()
                )
            )
            return Result.failure(IllegalStateException("当前服务器未启用移动推送设备登记"))
        }
        return try {
            val view = personal.registerPushDevice(
                discovery = discovery,
                request = RegisterDeviceRequest(
                    deviceId = deviceId,
                    platform = platform,
                    pushChannel = channel,
                    pushToken = pushToken,
                    appVersion = appVersion,
                    osVersion = osVersion,
                    locale = locale
                )
            )
            personal.setDeviceRegistrationStatus(
                PushDeviceRegistrationStatus(
                    mode = if (channel == MobilePushChannel.SSE) {
                        PushRegistrationMode.REGISTERED_SSE
                    } else {
                        PushRegistrationMode.REGISTERED_VENDOR
                    },
                    channel = channel,
                    deviceId = view.deviceId,
                    detailMessage = null,
                    lastSyncedEpochMs = clock.now().toEpochMilliseconds()
                )
            )
            Result.success(view)
        } catch (ex: SimplePointApiException) {
            if (channel == MobilePushChannel.SSE && ex.statusCode in 400..499 && ex.statusCode != 401) {
                personal.setDeviceRegistrationStatus(
                    PushDeviceRegistrationStatus(
                        mode = PushRegistrationMode.LOCAL_STREAM_ONLY,
                        channel = MobilePushChannel.SSE,
                        deviceId = deviceId,
                        detailMessage = "应用内实时推送（SSE）已生效；升级服务端通知模块后将自动同步设备登记",
                        lastSyncedEpochMs = clock.now().toEpochMilliseconds()
                    )
                )
            } else {
                personal.setDeviceRegistrationStatus(
                    PushDeviceRegistrationStatus(
                        mode = PushRegistrationMode.FAILED,
                        channel = channel,
                        deviceId = deviceId,
                        detailMessage = ex.userMessage,
                        lastSyncedEpochMs = clock.now().toEpochMilliseconds()
                    )
                )
            }
            Result.failure(ex)
        } catch (ex: Exception) {
            personal.setDeviceRegistrationStatus(
                PushDeviceRegistrationStatus(
                    mode = PushRegistrationMode.FAILED,
                    channel = channel,
                    deviceId = deviceId,
                    detailMessage = formatError(ex, MobileErrorContext.GENERAL),
                    lastSyncedEpochMs = clock.now().toEpochMilliseconds()
                )
            )
            Result.failure(ex)
        }
    }

    /**
     * Connects to the server's authenticated SSE stream for the currently active workspace and
     * invokes [onNewAlerts] whenever brand-new unread notifications or workflow messages arrive.
     */
    suspend fun observeActiveNotificationStream(
        onNewAlerts: suspend (List<IncomingNotificationAlert>) -> Unit
    ) {
        val discovery = serverProfiles.state.value.activeDiscovery ?: return
        val ctx = workspace.state.value.workspaceContext ?: return
        if (!discovery.capabilities.notifications) {
            personal.setSseState(SseConnectionState.DISCONNECTED)
            return
        }
        api.observeNotificationStream(
            discovery = discovery,
            workspace = ctx,
            onStatusChanged = personal::setSseState
        ) {
            val alerts = personal.reconcileIncomingNotifications(discovery, ctx)
            if (alerts.isNotEmpty()) {
                onNewAlerts(alerts)
            }
        }
    }

    /** Reconciles unread notifications & business messages immediately and returns brand-new alerts. */
    suspend fun reconcileNotificationsNow(): List<IncomingNotificationAlert> {
        val discovery = serverProfiles.state.value.activeDiscovery ?: return emptyList()
        val ctx = workspace.state.value.workspaceContext ?: return emptyList()
        if (auth.sessionState.value !is org.simplepoint.mobile.core.auth.AuthSessionState.Authenticated) {
            return emptyList()
        }
        return personal.reconcileIncomingNotifications(discovery, ctx)
    }

    /** Unregisters push binding, revokes tokens on server (Redis blacklist), and clears all state. */
    suspend fun logoutCurrentServer(deviceId: String? = null) {
        val discovery = serverProfiles.state.value.activeDiscovery
        val targetDeviceId = deviceId?.takeIf { it.isNotBlank() } ?: mobileDeviceId()
        if (discovery != null) {
            auth.logout(discovery) {
                if (targetDeviceId.isNotBlank()) {
                    runCatching { personal.unregisterPushDevice(discovery, targetDeviceId) }
                }
            }
            offlineCache.clearForServer(discovery.serverId)
        }
        clearAllFeatureStores()
        messageCatalog.clearServerCache()
        personal.clearAllIncludingRegistration()
        userProfile.clearAll()
        accountSecurity.clearAll()
        _availableAppUpdate.value = null
        _showAppUpdatePrompt.value = false
        _appUpdateFeedback.value = null
        lastAutoUpdateServerId = null
        lastAutoUpdateCheckEpochMs = 0L
        workspace.resetForServerSwitch()
        appLock.onLoggedOut()
    }

    /** Routes a sanitized push notification click across servers and tenants safely. */
    suspend fun handlePushDeepLink(target: PushDeepLinkTarget): MobileDestination {
        val destination = PushDeepLinkRouter.resolve(target)
        _pendingDestination.value = destination
        if (serverProfiles.state.value.activeServerId != destination.serverId) {
            switchServer(destination.serverId)
        }
        val targetTenantId = destination.tenantId
        if (!targetTenantId.isNullOrBlank() &&
            workspace.state.value.activeTenant?.tenantId != targetTenantId
        ) {
            val matchedTenant = workspace.state.value.tenants.firstOrNull { it.tenantId == targetTenantId }
            if (matchedTenant != null) {
                switchTenant(matchedTenant)
            }
        }
        return destination
    }

    fun consumePendingDestination() {
        _pendingDestination.value = null
    }

    /**
     * Updates the persisted app language preference (`system`, `zh-CN`, `en-US`, `ja-JP`),
     * updates HTTP `Accept-Language`, re-localizes cached routes immediately, and loads any
     * server-hosted i18n message overrides in the background.
     */
    suspend fun setLanguagePreference(
        preferenceCode: String,
        systemLocale: String = "zh-CN"
    ) {
        val option = AppLanguageOption.fromCode(preferenceCode)
        val resolved = AppLanguageOption.resolveEffectiveLocale(option.code, systemLocale)
        serverProfiles.setPreferredLanguage(option.code)
        _languagePreference.value = option.code
        _activeLocale.value = resolved
        messageCatalog.locale = resolved
        syncServerI18nBundle(resolved)
        workspace.relocalizeRoutes(resolved)
    }

    private suspend fun syncServerI18nBundle(locale: String) {
        val discovery = serverProfiles.state.value.activeDiscovery ?: return
        if (auth.sessionState.value !is org.simplepoint.mobile.core.auth.AuthSessionState.Authenticated) {
            return
        }
        val extraTokens = buildList {
            userProfile.state.value.accessItems.forEach { item ->
                add(item.label)
                add(item.code)
                addAll(item.directory)
            }
            userProfile.state.value.selectedPageDetail?.let { detail ->
                add(detail.page.label)
                add(detail.page.code)
                addAll(detail.page.directory)
                detail.operations.forEach { op ->
                    add(op.label)
                    add(op.code)
                }
            }
            workspace.state.value.roles.forEach { add(it.displayName) }
        }
        val namespaces = if (extraTokens.isEmpty()) {
            MessageCatalog.CORE_RESOURCE_NAMESPACES
        } else {
            MessageCatalog.inferNamespaces(extraTokens)
        }
        runCatching { api.ensureI18nMessages(discovery, namespaces) }
    }

    private fun clearAllFeatureStores() {
        val currentServer = serverProfiles.state.value.activeServerId
        val currentTenant = workspace.state.value.activeTenant?.tenantId
        personal.clearForScopeChange()
        portal.clearForScopeChange()
        content.clearForScopeChange()
        aiAssistant.clearForScopeChange()
        workflow.clearForScopeChange()
        analytics.clearForScopeChange()
        attendance.clearForScopeChange()
        contacts.clearForScopeChange()
        invoice.clearForScopeChange()
        userProfile.clearForTenantChange()
        globalSearch.clear()
        _pinnedAppPaths.value = emptyList()
        appRuntime.clearForScopeChange(serverId = currentServer, tenantId = currentTenant)
    }
}
