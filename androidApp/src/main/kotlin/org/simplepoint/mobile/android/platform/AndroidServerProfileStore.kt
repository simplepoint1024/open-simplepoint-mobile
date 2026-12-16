package org.simplepoint.mobile.android.platform

import android.content.Context
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.simplepoint.mobile.core.server.MobileDiscoveryDocument
import org.simplepoint.mobile.core.server.ServerProfile
import org.simplepoint.mobile.core.server.ServerProfileStore

/**
 * Persists non-secret multi-server profiles and discovery snapshots in private Android storage.
 * OAuth credentials are NEVER stored here; they live exclusively in {@link AndroidSecureTokenStore}.
 */
class AndroidServerProfileStore(
    context: Context,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
) : ServerProfileStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)

    override fun listProfiles(): List<ServerProfile> {
        val raw = prefs.getString(KEY_PROFILES, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(ServerProfile.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    override fun getActiveServerId(): String? = prefs.getString(KEY_ACTIVE_SERVER_ID, null)

    override fun setActiveServerId(serverId: String?) {
        prefs.edit().apply {
            if (serverId.isNullOrBlank()) remove(KEY_ACTIVE_SERVER_ID)
            else putString(KEY_ACTIVE_SERVER_ID, serverId)
        }.commit()
    }

    override fun saveProfile(profile: ServerProfile, discovery: MobileDiscoveryDocument) {
        val updated = listProfiles()
            .filterNot { it.serverId == profile.serverId }
            .toMutableList()
            .apply { add(0, profile) }
        prefs.edit()
            .putString(KEY_PROFILES, json.encodeToString(ListSerializer(ServerProfile.serializer()), updated))
            .putString(discoveryKey(profile.serverId), json.encodeToString(MobileDiscoveryDocument.serializer(), discovery))
            .commit()
    }

    override fun getDiscovery(serverId: String): MobileDiscoveryDocument? {
        val raw = prefs.getString(discoveryKey(serverId), null) ?: return null
        return runCatching {
            json.decodeFromString(MobileDiscoveryDocument.serializer(), raw)
        }.getOrNull()
    }

    override fun removeProfile(serverId: String) {
        val remaining = listProfiles().filterNot { it.serverId == serverId }
        val editor = prefs.edit()
            .putString(KEY_PROFILES, json.encodeToString(ListSerializer(ServerProfile.serializer()), remaining))
            .remove(discoveryKey(serverId))
            .remove(lastTenantKey(serverId))
            .remove(lastRoleKey(serverId))
        prefs.all.keys
            .filter { it.startsWith("cache_srv_${serverId}_") || it.startsWith("pinned_${serverId}_") }
            .forEach { editor.remove(it) }
        if (getActiveServerId() == serverId) {
            val nextActive = remaining.firstOrNull()?.serverId
            if (nextActive == null) editor.remove(KEY_ACTIVE_SERVER_ID)
            else editor.putString(KEY_ACTIVE_SERVER_ID, nextActive)
        }
        editor.commit()
    }

    override fun saveWorkspaceSelection(serverId: String, tenantId: String?, roleId: String?) {
        prefs.edit().apply {
            if (tenantId.isNullOrBlank()) remove(lastTenantKey(serverId))
            else putString(lastTenantKey(serverId), tenantId)
            if (roleId.isNullOrBlank()) remove(lastRoleKey(serverId))
            else putString(lastRoleKey(serverId), roleId)
        }.commit()
    }

    override fun getLastTenantId(serverId: String): String? =
        prefs.getString(lastTenantKey(serverId), null)

    override fun getLastRoleId(serverId: String): String? =
        prefs.getString(lastRoleKey(serverId), null)

    override fun getPreferredLanguage(): String? =
        prefs.getString(KEY_PREFERRED_LANGUAGE, null)

    override fun setPreferredLanguage(languageCode: String?) {
        prefs.edit().apply {
            if (languageCode.isNullOrBlank()) remove(KEY_PREFERRED_LANGUAGE)
            else putString(KEY_PREFERRED_LANGUAGE, languageCode)
        }.commit()
    }

    override fun isBiometricLockEnabled(): Boolean =
        prefs.getBoolean(KEY_BIOMETRIC_LOCK, false)

    override fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, enabled).commit()
    }

    override fun getBiometricLockTimeoutMinutes(): Int =
        prefs.getInt(KEY_BIOMETRIC_TIMEOUT, 1).coerceIn(0, 60)

    override fun setBiometricLockTimeoutMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_BIOMETRIC_TIMEOUT, minutes.coerceIn(0, 60)).commit()
    }

    override fun isPreventScreenshotsEnabled(): Boolean =
        prefs.getBoolean(KEY_PREVENT_SCREENSHOTS, false)

    override fun setPreventScreenshotsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PREVENT_SCREENSHOTS, enabled).commit()
    }

    override fun getPinnedAppPaths(serverId: String, tenantId: String): List<String> {
        val raw = prefs.getString(pinnedAppsKey(serverId, tenantId), null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(String.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    override fun setPinnedAppPaths(serverId: String, tenantId: String, paths: List<String>) {
        val clean = paths.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs.edit().apply {
            val key = pinnedAppsKey(serverId, tenantId)
            if (clean.isEmpty()) remove(key)
            else putString(key, json.encodeToString(ListSerializer(String.serializer()), clean))
        }.commit()
    }

    override fun getCachedSnapshot(scopeKey: String): String? =
        prefs.getString("cache_$scopeKey", null)

    override fun putCachedSnapshot(scopeKey: String, jsonPayload: String) {
        prefs.edit().putString("cache_$scopeKey", jsonPayload).commit()
    }

    override fun removeCachedSnapshot(scopeKey: String) {
        prefs.edit().remove("cache_$scopeKey").commit()
    }

    override fun clearCachedSnapshotsWithPrefix(prefix: String) {
        val targetPrefix = "cache_$prefix"
        val matchingKeys = prefs.all.keys.filter { it.startsWith(targetPrefix) }
        if (matchingKeys.isEmpty()) return
        val editor = prefs.edit()
        matchingKeys.forEach { editor.remove(it) }
        editor.commit()
    }

    override fun getMobileDeviceId(): String? =
        prefs.getString(KEY_MOBILE_DEVICE_ID, null)?.trim()?.takeIf { it.isNotEmpty() }

    override fun setMobileDeviceId(deviceId: String) {
        val clean = deviceId.trim()
        if (clean.isNotEmpty()) {
            prefs.edit().putString(KEY_MOBILE_DEVICE_ID, clean).commit()
        }
    }

    private fun discoveryKey(serverId: String): String = "discovery_$serverId"
    private fun lastTenantKey(serverId: String): String = "last_tenant_$serverId"
    private fun lastRoleKey(serverId: String): String = "last_role_$serverId"
    private fun pinnedAppsKey(serverId: String, tenantId: String): String = "pinned_${serverId}_$tenantId"

    companion object {
        private const val PREFS_FILE = "simplepoint_server_profiles_v1"
        private const val KEY_PROFILES = "profiles_json"
        private const val KEY_ACTIVE_SERVER_ID = "active_server_id"
        private const val KEY_PREFERRED_LANGUAGE = "preferred_language"
        private const val KEY_BIOMETRIC_LOCK = "biometric_lock_enabled"
        private const val KEY_BIOMETRIC_TIMEOUT = "biometric_lock_timeout_min"
        private const val KEY_PREVENT_SCREENSHOTS = "prevent_screenshots_enabled"
        private const val KEY_MOBILE_DEVICE_ID = "mobile_device_id_v1"
    }
}
