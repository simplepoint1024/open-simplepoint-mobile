package org.simplepoint.mobile.core.server

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.Clock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Persistence contract for saved SimplePoint server profiles and cached discovery metadata. */
interface ServerProfileStore {
    fun listProfiles(): List<ServerProfile>
    fun getActiveServerId(): String?
    fun setActiveServerId(serverId: String?)
    fun saveProfile(profile: ServerProfile, discovery: MobileDiscoveryDocument)
    fun getDiscovery(serverId: String): MobileDiscoveryDocument?
    fun removeProfile(serverId: String)
    fun saveWorkspaceSelection(serverId: String, tenantId: String?, roleId: String?) {}
    fun getLastTenantId(serverId: String): String? = null
    fun getLastRoleId(serverId: String): String? = null
    fun getPreferredLanguage(): String? = null
    fun setPreferredLanguage(languageCode: String?) {}
    fun isBiometricLockEnabled(): Boolean = false
    fun setBiometricLockEnabled(enabled: Boolean) {}
    fun getBiometricLockTimeoutMinutes(): Int = 1
    fun setBiometricLockTimeoutMinutes(minutes: Int) {}
    fun isPreventScreenshotsEnabled(): Boolean = false
    fun setPreventScreenshotsEnabled(enabled: Boolean) {}
    fun getPinnedAppPaths(serverId: String, tenantId: String): List<String> = emptyList()
    fun setPinnedAppPaths(serverId: String, tenantId: String, paths: List<String>) {}
    fun getCachedSnapshot(scopeKey: String): String? = null
    fun putCachedSnapshot(scopeKey: String, jsonPayload: String) {}
    fun removeCachedSnapshot(scopeKey: String) {}
    fun clearCachedSnapshotsWithPrefix(prefix: String) {}
    fun getMobileDeviceId(): String? = null
    fun setMobileDeviceId(deviceId: String) {}
}

/** Synchronous non-secret string storage contract (e.g. iOS UserDefaults) for server profiles. */
interface PlainStringPreferences {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
}

/** Persists non-secret server profiles and discovery snapshots into platform preferences. */
class PreferencesServerProfileStore(
    private val prefs: PlainStringPreferences,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
) : ServerProfileStore {

    override fun listProfiles(): List<ServerProfile> {
        val raw = prefs.getString(KEY_PROFILES) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(ServerProfile.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    override fun getActiveServerId(): String? = prefs.getString(KEY_ACTIVE_SERVER)

    override fun setActiveServerId(serverId: String?) {
        if (serverId.isNullOrBlank()) prefs.remove(KEY_ACTIVE_SERVER)
        else prefs.putString(KEY_ACTIVE_SERVER, serverId)
    }

    override fun saveProfile(profile: ServerProfile, discovery: MobileDiscoveryDocument) {
        val updated = listProfiles()
            .filterNot { it.serverId == profile.serverId }
            .toMutableList()
            .apply { add(0, profile) }
        prefs.putString(KEY_PROFILES, json.encodeToString(ListSerializer(ServerProfile.serializer()), updated))
        prefs.putString(discoveryKey(profile.serverId), json.encodeToString(MobileDiscoveryDocument.serializer(), discovery))
    }

    override fun getDiscovery(serverId: String): MobileDiscoveryDocument? {
        val raw = prefs.getString(discoveryKey(serverId)) ?: return null
        return runCatching {
            json.decodeFromString(MobileDiscoveryDocument.serializer(), raw)
        }.getOrNull()
    }

    override fun removeProfile(serverId: String) {
        val remaining = listProfiles().filterNot { it.serverId == serverId }
        prefs.putString(KEY_PROFILES, json.encodeToString(ListSerializer(ServerProfile.serializer()), remaining))
        prefs.remove(discoveryKey(serverId))
        prefs.remove(lastTenantKey(serverId))
        prefs.remove(lastRoleKey(serverId))
        clearCachedSnapshotsWithPrefix("srv_${serverId}_")
        if (getActiveServerId() == serverId) {
            setActiveServerId(remaining.firstOrNull()?.serverId)
        }
    }

    override fun saveWorkspaceSelection(serverId: String, tenantId: String?, roleId: String?) {
        if (tenantId.isNullOrBlank()) prefs.remove(lastTenantKey(serverId))
        else prefs.putString(lastTenantKey(serverId), tenantId)
        if (roleId.isNullOrBlank()) prefs.remove(lastRoleKey(serverId))
        else prefs.putString(lastRoleKey(serverId), roleId)
    }

    override fun getLastTenantId(serverId: String): String? = prefs.getString(lastTenantKey(serverId))

    override fun getLastRoleId(serverId: String): String? = prefs.getString(lastRoleKey(serverId))

    override fun getPreferredLanguage(): String? = prefs.getString(KEY_LANGUAGE)

    override fun setPreferredLanguage(languageCode: String?) {
        if (languageCode.isNullOrBlank()) prefs.remove(KEY_LANGUAGE)
        else prefs.putString(KEY_LANGUAGE, languageCode)
    }

    override fun isBiometricLockEnabled(): Boolean = prefs.getString(KEY_BIOMETRIC_LOCK) == "true"

    override fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.putString(KEY_BIOMETRIC_LOCK, enabled.toString())
    }

    override fun getBiometricLockTimeoutMinutes(): Int =
        prefs.getString(KEY_BIOMETRIC_TIMEOUT)?.toIntOrNull()?.coerceIn(0, 60) ?: 1

    override fun setBiometricLockTimeoutMinutes(minutes: Int) {
        prefs.putString(KEY_BIOMETRIC_TIMEOUT, minutes.coerceIn(0, 60).toString())
    }

    override fun isPreventScreenshotsEnabled(): Boolean = prefs.getString(KEY_PREVENT_SCREENSHOTS) == "true"

    override fun setPreventScreenshotsEnabled(enabled: Boolean) {
        prefs.putString(KEY_PREVENT_SCREENSHOTS, enabled.toString())
    }

    override fun getPinnedAppPaths(serverId: String, tenantId: String): List<String> {
        val raw = prefs.getString(pinnedAppsKey(serverId, tenantId)) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(String.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    override fun setPinnedAppPaths(serverId: String, tenantId: String, paths: List<String>) {
        val key = pinnedAppsKey(serverId, tenantId)
        val clean = paths.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.isEmpty()) {
            prefs.remove(key)
        } else {
            prefs.putString(key, json.encodeToString(ListSerializer(String.serializer()), clean))
            trackSnapshotKey(key)
        }
    }

    override fun getCachedSnapshot(scopeKey: String): String? = prefs.getString(snapshotStorageKey(scopeKey))

    override fun putCachedSnapshot(scopeKey: String, jsonPayload: String) {
        val storageKey = snapshotStorageKey(scopeKey)
        prefs.putString(storageKey, jsonPayload)
        trackSnapshotKey(storageKey)
    }

    override fun removeCachedSnapshot(scopeKey: String) {
        val storageKey = snapshotStorageKey(scopeKey)
        prefs.remove(storageKey)
        untrackSnapshotKeys { it == storageKey }
    }

    override fun clearCachedSnapshotsWithPrefix(prefix: String) {
        val targetPrefix = snapshotStorageKey(prefix)
        val pinnedPrefix = "sp_pinned_${prefix.removePrefix("srv_")}"
        val tracked = readTrackedSnapshotKeys()
        val toRemove = tracked.filter { it.startsWith(targetPrefix) || it.startsWith(pinnedPrefix) }
        toRemove.forEach { prefs.remove(it) }
        if (toRemove.isNotEmpty()) {
            val remaining = tracked.filterNot { it in toRemove }
            writeTrackedSnapshotKeys(remaining)
        }
    }

    override fun getMobileDeviceId(): String? = prefs.getString(KEY_MOBILE_DEVICE_ID)

    override fun setMobileDeviceId(deviceId: String) {
        val clean = deviceId.trim()
        if (clean.isNotEmpty()) prefs.putString(KEY_MOBILE_DEVICE_ID, clean)
    }

    private fun readTrackedSnapshotKeys(): List<String> {
        val raw = prefs.getString(KEY_SNAPSHOT_INDEX) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(String.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    private fun writeTrackedSnapshotKeys(keys: List<String>) {
        if (keys.isEmpty()) prefs.remove(KEY_SNAPSHOT_INDEX)
        else prefs.putString(KEY_SNAPSHOT_INDEX, json.encodeToString(ListSerializer(String.serializer()), keys.distinct()))
    }

    private fun trackSnapshotKey(key: String) {
        val current = readTrackedSnapshotKeys()
        if (key !in current) writeTrackedSnapshotKeys(current + key)
    }

    private fun untrackSnapshotKeys(predicate: (String) -> Boolean) {
        val current = readTrackedSnapshotKeys()
        val filtered = current.filterNot(predicate)
        if (filtered.size != current.size) writeTrackedSnapshotKeys(filtered)
    }

    private fun discoveryKey(serverId: String): String = "sp_discovery_$serverId"
    private fun lastTenantKey(serverId: String): String = "sp_last_tenant_$serverId"
    private fun lastRoleKey(serverId: String): String = "sp_last_role_$serverId"
    private fun pinnedAppsKey(serverId: String, tenantId: String): String = "sp_pinned_${serverId}_t_${tenantId}"
    private fun snapshotStorageKey(scopeKey: String): String = "sp_cache_$scopeKey"

    companion object {
        private const val KEY_PROFILES = "sp_server_profiles_v1"
        private const val KEY_ACTIVE_SERVER = "sp_active_server_id_v1"
        private const val KEY_LANGUAGE = "sp_preferred_language_v1"
        private const val KEY_BIOMETRIC_LOCK = "sp_biometric_lock_v1"
        private const val KEY_BIOMETRIC_TIMEOUT = "sp_biometric_timeout_min_v1"
        private const val KEY_PREVENT_SCREENSHOTS = "sp_prevent_screenshots_v1"
        private const val KEY_SNAPSHOT_INDEX = "sp_snapshot_keys_v1"
        private const val KEY_MOBILE_DEVICE_ID = "sp_mobile_device_id_v1"
    }
}

/** Thread-safe in-memory store suitable for tests and ephemeral sessions. */
class InMemoryServerProfileStore : ServerProfileStore {
    private val profiles = linkedMapOf<String, ServerProfile>()
    private val discoveries = linkedMapOf<String, MobileDiscoveryDocument>()
    private val lastTenants = linkedMapOf<String, String>()
    private val lastRoles = linkedMapOf<String, String>()
    private val pinnedApps = linkedMapOf<String, List<String>>()
    private val snapshots = linkedMapOf<String, String>()
    private var activeId: String? = null
    private var preferredLanguage: String? = null
    private var biometricLockEnabled: Boolean = false
    private var biometricLockTimeoutMinutes: Int = 1
    private var preventScreenshotsEnabled: Boolean = false
    private var mobileDeviceId: String? = null

    override fun listProfiles(): List<ServerProfile> = profiles.values.toList()
    override fun getActiveServerId(): String? = activeId
    override fun setActiveServerId(serverId: String?) {
        activeId = serverId
    }

    override fun saveProfile(profile: ServerProfile, discovery: MobileDiscoveryDocument) {
        profiles[profile.serverId] = profile
        discoveries[profile.serverId] = discovery
    }

    override fun getDiscovery(serverId: String): MobileDiscoveryDocument? = discoveries[serverId]

    override fun removeProfile(serverId: String) {
        profiles.remove(serverId)
        discoveries.remove(serverId)
        lastTenants.remove(serverId)
        lastRoles.remove(serverId)
        pinnedApps.keys.removeAll { it.startsWith("${serverId}|") }
        clearCachedSnapshotsWithPrefix("srv_${serverId}_")
        if (activeId == serverId) {
            activeId = profiles.keys.firstOrNull()
        }
    }

    override fun saveWorkspaceSelection(serverId: String, tenantId: String?, roleId: String?) {
        if (tenantId.isNullOrBlank()) lastTenants.remove(serverId) else lastTenants[serverId] = tenantId
        if (roleId.isNullOrBlank()) lastRoles.remove(serverId) else lastRoles[serverId] = roleId
    }

    override fun getLastTenantId(serverId: String): String? = lastTenants[serverId]

    override fun getLastRoleId(serverId: String): String? = lastRoles[serverId]

    override fun getPreferredLanguage(): String? = preferredLanguage

    override fun setPreferredLanguage(languageCode: String?) {
        preferredLanguage = languageCode
    }

    override fun isBiometricLockEnabled(): Boolean = biometricLockEnabled

    override fun setBiometricLockEnabled(enabled: Boolean) {
        biometricLockEnabled = enabled
    }

    override fun getBiometricLockTimeoutMinutes(): Int = biometricLockTimeoutMinutes

    override fun setBiometricLockTimeoutMinutes(minutes: Int) {
        biometricLockTimeoutMinutes = minutes.coerceIn(0, 60)
    }

    override fun isPreventScreenshotsEnabled(): Boolean = preventScreenshotsEnabled

    override fun setPreventScreenshotsEnabled(enabled: Boolean) {
        preventScreenshotsEnabled = enabled
    }

    override fun getPinnedAppPaths(serverId: String, tenantId: String): List<String> =
        pinnedApps["$serverId|$tenantId"].orEmpty()

    override fun setPinnedAppPaths(serverId: String, tenantId: String, paths: List<String>) {
        val clean = paths.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.isEmpty()) pinnedApps.remove("$serverId|$tenantId")
        else pinnedApps["$serverId|$tenantId"] = clean
    }

    override fun getCachedSnapshot(scopeKey: String): String? = snapshots[scopeKey]

    override fun putCachedSnapshot(scopeKey: String, jsonPayload: String) {
        snapshots[scopeKey] = jsonPayload
    }

    override fun removeCachedSnapshot(scopeKey: String) {
        snapshots.remove(scopeKey)
    }

    override fun clearCachedSnapshotsWithPrefix(prefix: String) {
        snapshots.keys.removeAll { it.startsWith(prefix) }
    }

    override fun getMobileDeviceId(): String? = mobileDeviceId

    override fun setMobileDeviceId(deviceId: String) {
        mobileDeviceId = deviceId.trim().takeIf { it.isNotEmpty() }
    }
}

/** Observable state snapshot of configured servers and the currently active server profile. */
data class ServerRegistryState(
    val profiles: List<ServerProfile> = emptyList(),
    val activeServerId: String? = null,
    val activeDiscovery: MobileDiscoveryDocument? = null
) {
    val activeProfile: ServerProfile?
        get() = profiles.firstOrNull { it.serverId == activeServerId }
}

/** Manages Layer-1 multi-server profiles and switches cleanly across self-hosted instances. */
class ServerProfileRepository(
    private val store: ServerProfileStore = InMemoryServerProfileStore(),
    private val clock: Clock = Clock.System
) {
    private val _state = MutableStateFlow(snapshot())
    val state: StateFlow<ServerRegistryState> = _state.asStateFlow()

    fun upsertFromDiscovery(
        discovery: MobileDiscoveryDocument,
        activate: Boolean = true
    ): ServerProfile {
        val profile = ServerProfile(
            serverId = discovery.serverId,
            displayName = discovery.serverName.ifBlank { discovery.apiBaseUrl },
            baseUrl = discovery.apiBaseUrl.trimEnd('/'),
            deploymentMode = discovery.deploymentMode,
            lastSyncedEpochMs = clock.now().toEpochMilliseconds()
        )
        store.saveProfile(profile, discovery)
        if (activate || store.getActiveServerId() == null) {
            store.setActiveServerId(profile.serverId)
        }
        _state.value = snapshot()
        return profile
    }

    fun selectServer(serverId: String): MobileDiscoveryDocument? {
        val discovery = store.getDiscovery(serverId) ?: return null
        store.setActiveServerId(serverId)
        _state.value = snapshot()
        return discovery
    }

    fun removeServer(serverId: String) {
        store.removeProfile(serverId)
        _state.value = snapshot()
    }

    fun getDiscovery(serverId: String): MobileDiscoveryDocument? = store.getDiscovery(serverId)

    fun saveWorkspaceSelection(serverId: String, tenantId: String?, roleId: String?) {
        store.saveWorkspaceSelection(serverId, tenantId, roleId)
    }

    fun getLastTenantId(serverId: String): String? = store.getLastTenantId(serverId)

    fun getLastRoleId(serverId: String): String? = store.getLastRoleId(serverId)

    fun getPreferredLanguage(): String? = store.getPreferredLanguage()

    fun setPreferredLanguage(languageCode: String?) {
        store.setPreferredLanguage(languageCode)
    }

    fun isBiometricLockEnabled(): Boolean = store.isBiometricLockEnabled()

    fun setBiometricLockEnabled(enabled: Boolean) {
        store.setBiometricLockEnabled(enabled)
    }

    fun getBiometricLockTimeoutMinutes(): Int = store.getBiometricLockTimeoutMinutes()

    fun setBiometricLockTimeoutMinutes(minutes: Int) {
        store.setBiometricLockTimeoutMinutes(minutes)
    }

    fun isPreventScreenshotsEnabled(): Boolean = store.isPreventScreenshotsEnabled()

    fun setPreventScreenshotsEnabled(enabled: Boolean) {
        store.setPreventScreenshotsEnabled(enabled)
    }

    fun getPinnedAppPaths(serverId: String, tenantId: String): List<String> =
        store.getPinnedAppPaths(serverId, tenantId)

    fun setPinnedAppPaths(serverId: String, tenantId: String, paths: List<String>) {
        store.setPinnedAppPaths(serverId, tenantId, paths)
    }

    fun getCachedSnapshot(scopeKey: String): String? = store.getCachedSnapshot(scopeKey)

    fun putCachedSnapshot(scopeKey: String, jsonPayload: String) {
        store.putCachedSnapshot(scopeKey, jsonPayload)
    }

    fun removeCachedSnapshot(scopeKey: String) {
        store.removeCachedSnapshot(scopeKey)
    }

    fun clearCachedSnapshotsWithPrefix(prefix: String) {
        store.clearCachedSnapshotsWithPrefix(prefix)
    }

    /** Returns a stable, privacy-safe per-installation device ID generated once and persisted locally. */
    fun getOrCreateMobileDeviceId(platformPrefix: String): String {
        store.getMobileDeviceId()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        val normalizedPrefix = platformPrefix.trim().lowercase().ifEmpty { "mobile" }
        val nowHex = clock.now().toEpochMilliseconds().toString(16)
        val randHex = buildString {
            repeat(16) {
                append("0123456789abcdef"[kotlin.random.Random.nextInt(16)])
            }
        }
        val generated = "$normalizedPrefix-$nowHex-$randHex"
        store.setMobileDeviceId(generated)
        return generated
    }

    private fun snapshot(): ServerRegistryState {
        val activeId = store.getActiveServerId()
        return ServerRegistryState(
            profiles = store.listProfiles(),
            activeServerId = activeId,
            activeDiscovery = activeId?.let { store.getDiscovery(it) }
        )
    }
}
