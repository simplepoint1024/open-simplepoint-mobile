package org.simplepoint.mobile.feature.workspace

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import org.simplepoint.mobile.core.auth.TenantWorkspaceContext
import org.simplepoint.mobile.core.auth.WorkspaceScopeType
import org.simplepoint.mobile.core.design.APPEARANCE_PREFERENCE_KEY
import org.simplepoint.mobile.core.design.AppearancePreference
import org.simplepoint.mobile.core.i18n.LocalizedText
import org.simplepoint.mobile.core.i18n.MessageCatalog
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.SimplePointHttpClient
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument

@Serializable
data class UserInfoResponse(
    val sub: String? = null,
    val id: String? = null,
    val name: String? = null,
    val nickname: String? = null,
    @SerialName("preferred_username") val preferredUsername: String? = null,
    val username: String? = null,
    val email: String? = null,
    @SerialName("phone_number") val phoneNumber: String? = null,
    val picture: String? = null,
    val locale: String? = null
) {
    val resolvedUserId: String get() = id ?: sub ?: preferredUsername ?: username ?: ""
    val displayName: String get() = nickname ?: name ?: preferredUsername ?: username ?: email ?: resolvedUserId
}

@Serializable
data class CurrentTenant(
    val tenantId: String,
    val tenantName: String = "",
    val tenantType: String = "ORGANIZATION",
    val tenantLogo: String? = null
) {
    fun toScopeType(): WorkspaceScopeType = when (tenantType.uppercase()) {
        "SYSTEM" -> WorkspaceScopeType.SYSTEM
        "PLATFORM" -> WorkspaceScopeType.PLATFORM
        "PERSONAL" -> WorkspaceScopeType.PERSONAL
        else -> WorkspaceScopeType.TENANT
    }
}

@Serializable
data class CurrentRole(
    val roleId: String? = null,
    val id: String? = null,
    val roleName: String? = null,
    val name: String? = null,
    val authority: String? = null
) {
    val resolvedRoleId: String get() = (roleId ?: id).orEmpty().trim()
    val displayName: String get() = roleName ?: name ?: authority ?: resolvedRoleId
}

@Serializable
data class AuthorizationContextInfo(
    val scopeType: String? = null,
    val actorRole: String? = null,
    val tenantId: String? = null,
    val userId: String? = null,
    val resources: List<String> = emptyList()
)

@Serializable
data class RouteNode(
    val id: String? = null,
    val key: String? = null,
    val code: String? = null,
    val name: String? = null,
    val label: String? = null,
    val title: String? = null,
    val path: String? = null,
    val icon: String? = null,
    val component: String? = null,
    val type: String? = null,
    val routeKind: String? = null,
    val sort: Int? = null,
    val disabled: Boolean? = null,
    val nameLocalization: LocalizedText? = null,
    val children: List<RouteNode> = emptyList()
) {
    /**
     * Resolves the human-readable menu label in SimplePoint platform priority:
     * tenant {@code nameLocalization} -> {@code label} -> {@code name} -> {@code title},
     * avoiding raw i18n message keys such as {@code menu.app.platform} when a localized label exists.
     */
    fun displayLabel(locale: String = "zh-CN", catalog: MessageCatalog? = null): String {
        nameLocalization?.resolve(locale)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        val candidates = listOfNotNull(
            label?.trim()?.takeIf { it.isNotEmpty() },
            name?.trim()?.takeIf { it.isNotEmpty() },
            title?.trim()?.takeIf { it.isNotEmpty() }
        )
        candidates.firstOrNull { !looksLikeI18nKey(it) }?.let { return it }
        if (catalog != null) {
            for (candidate in candidates) {
                val resolved = catalog.resolveResourceLabel(candidate, "")
                if (resolved.isNotEmpty() && !looksLikeI18nKey(resolved)) {
                    return resolved
                }
            }
        }
        return candidates.firstOrNull() ?: code?.trim()?.takeIf { it.isNotEmpty() } ?: path.orEmpty()
    }

    val displayLabel: String get() = displayLabel("zh-CN")

    internal val isMenuContainer: Boolean
        get() = children.isNotEmpty() ||
            type.equals("GROUP", ignoreCase = true) ||
            type.equals("MODULE", ignoreCase = true) ||
            routeKind.equals("group", ignoreCase = true) ||
            routeKind.equals("submenu", ignoreCase = true)

    companion object {
        private val I18N_KEY_REGEX = Regex("^[a-z][a-z0-9_-]*(\\.[a-zA-Z0-9_-]+)+$")

        internal fun looksLikeI18nKey(value: String): Boolean =
            value.startsWith("i18n:") || I18N_KEY_REGEX.matches(value)
    }
}

@Serializable
data class ServiceResourceRouteResult(
    val routes: List<RouteNode> = emptyList(),
    val entryPoint: String? = null,
    val authorizationContext: AuthorizationContextInfo? = null
)

@Serializable
private data class UserPreferenceWriteRequest(val value: String)

/** Primary mobile bottom-navigation tabs (never shows unauthorized/unsupported placeholders). */
enum class MobileTab {
    HOME,
    WORKFLOW,
    APPS,
    CONTACTS,
    PROFILE
}

/** One authorized low-code published business page exposed in the mobile Apps tab. */
@Serializable
data class MobileAppEntry(
    val id: String,
    val title: String,
    val path: String,
    val icon: String?,
    val groupTitle: String?,
    val menuHierarchy: List<String> = listOfNotNull(groupTitle?.takeIf { it.isNotBlank() }),
    val sortOrder: Int = Int.MAX_VALUE
) {
    /**
     * Parses {@code (applicationId, pageId)} from SimplePoint published runtime paths such as
     * {@code /app/runtime/{appId}/{pageId}}, {@code /app/runtime/applications/{appId}/pages/{pageId}},
     * or {@code /apps/{appId}/{pageId}}.
     */
    fun parseAppAndPageIds(): Pair<String, String>? {
        val clean = path.substringBefore('?').trim('/')
        val parts = clean.split('/').filter { it.isNotBlank() }
        return when {
            parts.size >= 6 && parts[0] == "app" && parts[1] == "runtime" &&
                parts[2] == "applications" && parts[4] == "pages" -> parts[3] to parts[5]
            parts.size >= 4 && parts[0] == "app" && parts[1] == "runtime" -> parts[2] to parts[3]
            parts.size >= 3 && parts[0] == "apps" -> parts[1] to parts[2]
            parts.size == 3 && parts[0] == "app" && parts[1] == "runtime" -> parts[2] to parts[2]
            else -> null
        }
    }

    fun parsePortalViewId(): String? {
        val clean = path.substringBefore('?').trim('/')
        val parts = clean.split('/').filter { it.isNotBlank() }
        return if (parts.size == 3 && parts[0] == "portal" && parts[1] == "view") parts[2] else null
    }

    fun parseAnalyticsDashboardId(): String? {
        val clean = path.substringBefore('?').trim('/')
        val parts = clean.split('/').filter { it.isNotBlank() }
        return if (parts.size == 4 && parts[0] == "app" && parts[1] == "analytics" && parts[2] == "view") {
            parts[3]
        } else {
            null
        }
    }
}

/** Second-and-deeper menu level section under a top-level menu group. */
data class MobileAppSubGroup(
    val title: String?,
    val entries: List<MobileAppEntry>
)

/** Top-level menu hierarchy group preserving SimplePoint's exact navigation structure and sort order. */
data class MobileAppMenuGroup(
    val title: String,
    val subGroups: List<MobileAppSubGroup>
) {
    val totalCount: Int get() = subGroups.sumOf { it.entries.size }
}

/**
 * Filters server-authorized routes strictly to mobile-supported execution/consumption pages,
 * stripping all PC governance, SQL, auditing, scheduler, and designer screens.
 */
object MobileRouteFilter {

    private val BLOCKED_PC_PREFIXES = listOf(
        "/dna",
        "/auditing",
        "/audit",
        "/scheduler",
        "/system",
        "/rbac",
        "/oidc",
        "/i18n",
        "/storage",
        "/tenants",
        "/packages",
        "/app/workbench",
        "/app/designer",
        "/workflow/definitions",
        "/workflow/monitor",
        "/ai/providers",
        "/ai/models",
        "/ai/credentials",
        "/ai/mcp",
        "/ai/runtime"
    )

    fun extractPublishedAppEntries(
        routes: List<RouteNode>,
        locale: String = "zh-CN",
        catalog: MessageCatalog? = null
    ): List<MobileAppEntry> {
        val result = mutableListOf<MobileAppEntry>()
        var traversalSeq = 0
        fun walk(nodes: List<RouteNode>, ancestors: List<String>) {
            val ordered = nodes.sortedWith(
                compareBy<RouteNode> { it.sort ?: Int.MAX_VALUE }
            )
            for (node in ordered) {
                if (node.disabled == true) continue
                val path = node.path?.trim().orEmpty()
                val label = node.displayLabel(locale, catalog).trim()
                val isAppLeaf = isPublishedBusinessAppRoute(path)
                if (isAppLeaf) {
                    result.add(
                        MobileAppEntry(
                            id = node.id ?: node.code ?: path,
                            title = label.ifEmpty { path },
                            path = path,
                            icon = node.icon?.trim()?.takeIf { it.isNotEmpty() },
                            groupTitle = ancestors.joinToString(" / ").ifBlank { null },
                            menuHierarchy = ancestors,
                            sortOrder = traversalSeq++
                        )
                    )
                }
                if (node.children.isNotEmpty()) {
                    val nextAncestors = if (!isAppLeaf && node.isMenuContainer && label.isNotEmpty()) {
                        ancestors + label
                    } else {
                        ancestors
                    }
                    walk(node.children, nextAncestors)
                }
            }
        }
        walk(routes, emptyList())
        return result.distinctBy { it.path }
    }

    /**
     * Groups published app entries by their exact server menu hierarchy (top-level menu group ->
     * optional sub-level directory trail), preserving insertion/sort order for tiled grid rendering.
     */
    fun groupByMenuHierarchy(
        entries: List<MobileAppEntry>,
        defaultGroupTitle: String = "业务应用"
    ): List<MobileAppMenuGroup> {
        if (entries.isEmpty()) return emptyList()
        val topBuckets = linkedMapOf<String, LinkedHashMap<String?, MutableList<MobileAppEntry>>>()
        for (entry in entries) {
            val hierarchy = entry.menuHierarchy
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty {
                    entry.groupTitle
                        ?.split("/")
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        .orEmpty()
                }
            val topTitle = hierarchy.firstOrNull() ?: defaultGroupTitle
            val subTitle = if (hierarchy.size > 1) {
                hierarchy.drop(1).joinToString(" / ")
            } else {
                null
            }
            val subMap = topBuckets.getOrPut(topTitle) { linkedMapOf() }
            subMap.getOrPut(subTitle) { mutableListOf() }.add(entry)
        }
        return topBuckets.map { (topTitle, subMap) ->
            // Place direct entries under the top menu first, then nested sub-directories in order.
            val orderedSubs = buildList {
                subMap[null]?.let { direct -> add(MobileAppSubGroup(title = null, entries = direct)) }
                subMap.forEach { (subTitle, list) ->
                    if (subTitle != null) {
                        add(MobileAppSubGroup(title = subTitle, entries = list))
                    }
                }
            }
            MobileAppMenuGroup(title = topTitle, subGroups = orderedSubs)
        }
    }

    fun isPublishedBusinessAppRoute(path: String): Boolean {
        if (path.isBlank()) return false
        if (BLOCKED_PC_PREFIXES.any { path == it || path.startsWith("$it/") }) return false
        return path.startsWith("/app/runtime/") ||
            path.startsWith("/apps/") ||
            path.startsWith("/portal/view/") ||
            path.startsWith("/app/analytics/view/")
    }

    fun hasAnalyticsAccess(result: ServiceResourceRouteResult?): Boolean {
        val resources = result?.authorizationContext?.resources.orEmpty()
        if (resources.any {
                it == "app.analytics.view" ||
                    it == "app.analytics.manage" ||
                    it.startsWith("app.analytics.dashboard.")
            }
        ) {
            return true
        }
        return containsPath(result?.routes.orEmpty(), "/app/analytics")
    }

    fun hasWorkflowAccess(result: ServiceResourceRouteResult?): Boolean {
        val resources = result?.authorizationContext?.resources.orEmpty()
        if (resources.any { it.startsWith("workflow.tasks.") || it.startsWith("workflow.instances.") }) {
            return true
        }
        return containsPath(result?.routes.orEmpty(), "/my/todos") ||
            containsPath(result?.routes.orEmpty(), "/my/items") ||
            containsPath(result?.routes.orEmpty(), "/workflow")
    }

    private fun containsPath(nodes: List<RouteNode>, target: String): Boolean {
        for (node in nodes) {
            val p = node.path?.trim().orEmpty()
            if (p == target || p.startsWith("$target/")) return true
            if (containsPath(node.children, target)) return true
        }
        return false
    }
}

data class WorkspaceUiState(
    val loading: Boolean = false,
    val user: UserInfoResponse? = null,
    val tenants: List<CurrentTenant> = emptyList(),
    val activeTenant: CurrentTenant? = null,
    val roles: List<CurrentRole> = emptyList(),
    val activeRole: CurrentRole? = null,
    val workspaceContext: TenantWorkspaceContext? = null,
    val visibleTabs: List<MobileTab> = listOf(MobileTab.HOME, MobileTab.PROFILE),
    val hasAnalyticsAccess: Boolean = false,
    val publishedAppEntries: List<MobileAppEntry> = emptyList(),
    val appearance: AppearancePreference = AppearancePreference.DEFAULT,
    val appearanceSyncPending: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Manages Layer-3 workspace & tenant switching, server-derived mobile tab visibility, and
 * account-synchronized appearance preferences (`appearance.v1`).
 */
class WorkspaceStore(
    private val api: SimplePointHttpClient
) {
    private val _state = MutableStateFlow(WorkspaceUiState())
    val state: StateFlow<WorkspaceUiState> = _state.asStateFlow()
    private var lastRawRoutes: List<RouteNode> = emptyList()

    /** Clears all tenant/user/route state immediately when switching server or logging out. */
    suspend fun resetForServerSwitch() {
        api.clearScopedCaches()
        lastRawRoutes = emptyList()
        _state.value = WorkspaceUiState(appearance = _state.value.appearance)
    }

    /** Re-localizes cached route titles immediately when the user switches app language. */
    fun relocalizeRoutes(locale: String) {
        if (lastRawRoutes.isEmpty()) return
        val localizedApps = MobileRouteFilter.extractPublishedAppEntries(
            lastRawRoutes,
            locale = locale,
            catalog = api.i18nCatalog
        )
        _state.value = _state.value.copy(publishedAppEntries = localizedApps)
    }

    /** Synchronizes edited personal profile / avatar fields into the active session header immediately. */
    fun syncUserProfileSummary(
        name: String?,
        nickname: String?,
        email: String?,
        phoneNumber: String?,
        picture: String?
    ) {
        val current = _state.value.user ?: return
        _state.value = _state.value.copy(
            user = current.copy(
                name = name ?: current.name,
                nickname = nickname ?: current.nickname,
                email = email ?: current.email,
                phoneNumber = phoneNumber ?: current.phoneNumber,
                picture = picture
            )
        )
    }

    /** Bootstraps user profile, account appearance preference, tenants, and initial workspace. */
    suspend fun bootstrap(
        discovery: MobileDiscoveryDocument,
        preferredTenantId: String? = null,
        preferredRoleId: String? = null
    ) {
        _state.value = _state.value.copy(loading = true, errorMessage = null)
        try {
            val user = api.get(discovery, "/userinfo", UserInfoResponse.serializer())
            val appearance = loadAppearanceOrDefault(discovery)
            val rawTenants = api.get(
                discovery,
                "/common/tenants/current",
                ListSerializer(CurrentTenant.serializer())
            )
            val sortedTenants = sortTenants(rawTenants)
            val selected = sortedTenants.firstOrNull { it.tenantId == preferredTenantId }
                ?: sortedTenants.firstOrNull { it.tenantType.equals("ORGANIZATION", ignoreCase = true) }
                ?: sortedTenants.firstOrNull()

            _state.value = _state.value.copy(
                user = user,
                tenants = sortedTenants,
                appearance = appearance,
                appearanceSyncPending = false
            )
            if (selected != null) {
                selectTenant(discovery, selected, preferredRoleId = preferredRoleId)
            } else {
                _state.value = _state.value.copy(
                    loading = false,
                    activeTenant = null,
                    workspaceContext = null,
                    visibleTabs = listOf(MobileTab.HOME, MobileTab.PROFILE)
                )
            }
        } catch (ex: Exception) {
            _state.value = _state.value.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    /** Switches active tenant, clearing previous scoped caches and recomputing authorized tabs. */
    suspend fun selectTenant(
        discovery: MobileDiscoveryDocument,
        tenant: CurrentTenant,
        preferredRoleId: String? = null
    ) {
        api.clearScopedCaches()
        _state.value = _state.value.copy(
            loading = true,
            activeTenant = tenant,
            roles = emptyList(),
            activeRole = null,
            publishedAppEntries = emptyList(),
            errorMessage = null
        )
        try {
            val roles = runCatching {
                api.get(
                    discovery,
                    "/common/tenants/current-roles",
                    ListSerializer(CurrentRole.serializer()),
                    queryParams = mapOf("tenantId" to tenant.tenantId)
                ).filter { it.resolvedRoleId.isNotEmpty() }
            }.getOrDefault(emptyList())

            val selectedRole = roles.firstOrNull { it.resolvedRoleId == preferredRoleId }
                ?: roles.firstOrNull()
            val ctx = TenantWorkspaceContext(
                serverId = discovery.serverId,
                userId = _state.value.user?.resolvedUserId.orEmpty(),
                scopeType = tenant.toScopeType(),
                tenantId = tenant.tenantId,
                roleId = selectedRole?.resolvedRoleId
            )

            val routesResult = runCatching {
                api.get(
                    discovery,
                    discovery.endpoints.serviceRoutes,
                    ServiceResourceRouteResult.serializer(),
                    workspace = ctx
                )
            }.getOrNull()

            val rawRoutes = routesResult?.routes.orEmpty()
            lastRawRoutes = rawRoutes
            val apps = MobileRouteFilter.extractPublishedAppEntries(
                rawRoutes,
                locale = api.activeLocale,
                catalog = api.i18nCatalog
            )
            val showWorkflow = discovery.capabilities.workflow &&
                (routesResult == null || MobileRouteFilter.hasWorkflowAccess(routesResult))
            val showApps = discovery.capabilities.lowcodeForms && apps.isNotEmpty()
            val showContacts = discovery.capabilities.contacts &&
                ctx.scopeType != WorkspaceScopeType.PLATFORM &&
                ctx.scopeType != WorkspaceScopeType.SYSTEM
            val hasAnalytics = discovery.capabilities.analytics &&
                MobileRouteFilter.hasAnalyticsAccess(routesResult)

            val tabs = buildList {
                add(MobileTab.HOME)
                if (showWorkflow) add(MobileTab.WORKFLOW)
                if (showApps) add(MobileTab.APPS)
                if (showContacts) add(MobileTab.CONTACTS)
                add(MobileTab.PROFILE)
            }

            _state.value = _state.value.copy(
                loading = false,
                activeTenant = tenant,
                roles = roles,
                activeRole = selectedRole,
                workspaceContext = ctx,
                visibleTabs = tabs,
                hasAnalyticsAccess = hasAnalytics,
                publishedAppEntries = apps,
                errorMessage = null
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(loading = false, errorMessage = api.formatError(ex, MobileErrorContext.LOAD))
        }
    }

    /**
     * Updates account appearance preference optimistically and syncs `appearance.v1` to backend,
     * retaining local edits on synchronization failure per platform standards.
     */
    suspend fun updateAppearance(
        discovery: MobileDiscoveryDocument?,
        updated: AppearancePreference
    ) {
        _state.value = _state.value.copy(appearance = updated, appearanceSyncPending = true)
        if (discovery == null) return
        val encoded = api.json.encodeToString(AppearancePreference.serializer(), updated)
        val synced = runCatching {
            api.putNoContent(
                discovery = discovery,
                path = "/common/users/preferences",
                body = UserPreferenceWriteRequest(encoded),
                serializer = UserPreferenceWriteRequest.serializer(),
                queryParams = mapOf("key" to APPEARANCE_PREFERENCE_KEY)
            )
        }.isSuccess
        _state.value = _state.value.copy(appearanceSyncPending = !synced)
    }

    private suspend fun loadAppearanceOrDefault(discovery: MobileDiscoveryDocument): AppearancePreference {
        val raw = runCatching {
            api.getRawText(
                discovery = discovery,
                path = "/common/users/preferences",
                queryParams = mapOf("key" to APPEARANCE_PREFERENCE_KEY)
            )
        }.getOrNull()?.trim().orEmpty()
        if (raw.isEmpty() || raw == "null") return _state.value.appearance
        val unwrapped = if (raw.startsWith("\"")) {
            runCatching { api.json.decodeFromString(String.serializer(), raw) }.getOrDefault(raw)
        } else {
            raw
        }
        return runCatching {
            api.json.decodeFromString(AppearancePreference.serializer(), unwrapped)
        }.getOrElse { _state.value.appearance }
    }

    companion object {
        internal fun sortTenants(tenants: List<CurrentTenant>): List<CurrentTenant> {
            fun rank(type: String): Int = when (type.uppercase()) {
                "SYSTEM" -> 0
                "PLATFORM" -> 1
                "ORGANIZATION" -> 2
                else -> 3
            }
            return tenants.sortedWith(compareBy<CurrentTenant>({ rank(it.tenantType) }, { it.tenantName }))
        }
    }
}
