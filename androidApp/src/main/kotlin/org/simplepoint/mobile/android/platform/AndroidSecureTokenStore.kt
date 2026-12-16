package org.simplepoint.mobile.android.platform

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.simplepoint.mobile.core.auth.AuthSessionTokens
import org.simplepoint.mobile.core.auth.SecureStringVault
import org.simplepoint.mobile.core.auth.SecureTokenStore

/**
 * Production Android Keystore-backed token vault using {@link EncryptedSharedPreferences}
 * (AES-256-GCM values / AES-256-SIV keys), strictly partitioned by {@code serverId}.
 */
class AndroidSecureTokenStore(
    context: Context,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
) : SecureTokenStore, SecureStringVault {

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context.applicationContext,
            PREFS_FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    override suspend fun read(serverId: String): AuthSessionTokens? = withContext(Dispatchers.IO) {
        val raw = prefs.getString(keyFor(serverId), null) ?: return@withContext null
        runCatching { json.decodeFromString(AuthSessionTokens.serializer(), raw) }.getOrNull()
    }

    override suspend fun write(tokens: AuthSessionTokens) = withContext(Dispatchers.IO) {
        val encoded = json.encodeToString(AuthSessionTokens.serializer(), tokens)
        // commit() guarantees newly rotated single-use refresh tokens hit disk before returning.
        prefs.edit().putString(keyFor(tokens.serverId), encoded).commit()
        Unit
    }

    override suspend fun clear(serverId: String) = withContext(Dispatchers.IO) {
        prefs.edit().remove(keyFor(serverId)).commit()
        Unit
    }

    override fun readString(key: String): String? = prefs.getString(key, null)

    override fun writeString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun deleteKey(key: String) {
        prefs.edit().remove(key).apply()
    }

    private fun keyFor(serverId: String): String = "oauth_session_$serverId"

    companion object {
        private const val PREFS_FILE_NAME = "simplepoint_secure_tokens_v1"
    }
}
