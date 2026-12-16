package org.simplepoint.mobile.core.auth

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Layer 2 of mobile isolation: OAuth 2.1 PKCE token set scoped strictly to one {@code serverId}.
 * Must only be persisted inside iOS Keychain or Android Keystore-backed encrypted storage.
 */
@Serializable
data class AuthSessionTokens(
    val serverId: String,
    val accessToken: String,
    val refreshToken: String?,
    val idToken: String?,
    val tokenType: String = "Bearer",
    val expiresAtEpochMs: Long,
    val scope: String? = null
)

/**
 * Layer 3 of mobile isolation: active workspace & tenant headers injected on every tenant API call.
 */
@Serializable
data class TenantWorkspaceContext(
    val serverId: String,
    val userId: String,
    val scopeType: WorkspaceScopeType,
    val tenantId: String? = null,
    val roleId: String? = null,
    val contextId: String? = null
)

@Serializable
enum class WorkspaceScopeType {
    SYSTEM,
    PLATFORM,
    TENANT,
    PERSONAL
}

/** Platform-specific secure secret storage contract implemented by Keychain (iOS) and Keystore (Android). */
interface SecureTokenStore {
    suspend fun read(serverId: String): AuthSessionTokens?
    suspend fun write(tokens: AuthSessionTokens)
    suspend fun clear(serverId: String)
}

/**
 * Synchronous platform key-value secret vault (e.g. iOS Keychain) that integrates cleanly across
 * Kotlin/Native -> Swift boundaries without suspend-protocol bridging overhead.
 */
interface SecureStringVault {
    fun readString(key: String): String?
    fun writeString(key: String, value: String)
    fun deleteKey(key: String)
}

/** Serializes {@link AuthSessionTokens} into a platform-provided {@link SecureStringVault}. */
class VaultBackedSecureTokenStore(
    private val vault: SecureStringVault,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
) : SecureTokenStore {
    override suspend fun read(serverId: String): AuthSessionTokens? {
        val raw = vault.readString(keyFor(serverId)) ?: return null
        return runCatching { json.decodeFromString(AuthSessionTokens.serializer(), raw) }.getOrNull()
    }

    override suspend fun write(tokens: AuthSessionTokens) {
        vault.writeString(keyFor(tokens.serverId), json.encodeToString(AuthSessionTokens.serializer(), tokens))
    }

    override suspend fun clear(serverId: String) {
        vault.deleteKey(keyFor(serverId))
    }

    private fun keyFor(serverId: String): String = "oauth_session_$serverId"
}
