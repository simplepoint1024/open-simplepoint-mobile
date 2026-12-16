package org.simplepoint.mobile.core.cache

import kotlinx.datetime.Clock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.simplepoint.mobile.core.server.ServerProfileRepository
import org.simplepoint.mobile.feature.contacts.ContactFavoriteItemView
import org.simplepoint.mobile.feature.personal.PersonalOverview
import org.simplepoint.mobile.feature.workspace.MobileAppEntry

/** Timestamped read-only snapshot persisted strictly per {@code (serverId, tenantId)}. */
@Serializable
data class CachedSnapshot<T>(
    val serverId: String,
    val tenantId: String,
    val savedAtEpochMs: Long,
    val payload: T
)

/**
 * Lightweight, tenant-isolated read-only offline cache for high-frequency mobile views
 * (personal overview, favorite contacts, and published app entries).
 *
 * <p>Security invariants:
 * <ul>
 *   <li>Never stores tokens, passwords, or authorization decisions;</li>
 *   <li>Strictly partitioned by {@code (serverId, tenantId)} so tenants/servers never bleed;</li>
 *   <li>Cleared immediately on server logout or server removal.</li>
 * </ul>
 */
class OfflineCacheStore(
    private val repository: ServerProfileRepository,
    private val clock: Clock = Clock.System,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
) {

    fun savePersonalOverview(serverId: String, tenantId: String, overview: PersonalOverview) {
        save(
            scopeKey = key(serverId, tenantId, SLOT_PERSONAL_OVERVIEW),
            serverId = serverId,
            tenantId = tenantId,
            payload = overview,
            serializer = PersonalOverview.serializer()
        )
    }

    fun loadPersonalOverview(serverId: String, tenantId: String): CachedSnapshot<PersonalOverview>? =
        load(
            scopeKey = key(serverId, tenantId, SLOT_PERSONAL_OVERVIEW),
            expectedServerId = serverId,
            expectedTenantId = tenantId,
            serializer = PersonalOverview.serializer()
        )

    fun saveFavoriteContacts(serverId: String, tenantId: String, favorites: List<ContactFavoriteItemView>) {
        save(
            scopeKey = key(serverId, tenantId, SLOT_FAVORITE_CONTACTS),
            serverId = serverId,
            tenantId = tenantId,
            payload = favorites,
            serializer = ListSerializer(ContactFavoriteItemView.serializer())
        )
    }

    fun loadFavoriteContacts(serverId: String, tenantId: String): CachedSnapshot<List<ContactFavoriteItemView>>? =
        load(
            scopeKey = key(serverId, tenantId, SLOT_FAVORITE_CONTACTS),
            expectedServerId = serverId,
            expectedTenantId = tenantId,
            serializer = ListSerializer(ContactFavoriteItemView.serializer())
        )

    fun savePublishedApps(serverId: String, tenantId: String, apps: List<MobileAppEntry>) {
        save(
            scopeKey = key(serverId, tenantId, SLOT_PUBLISHED_APPS),
            serverId = serverId,
            tenantId = tenantId,
            payload = apps,
            serializer = ListSerializer(MobileAppEntry.serializer())
        )
    }

    fun loadPublishedApps(serverId: String, tenantId: String): CachedSnapshot<List<MobileAppEntry>>? =
        load(
            scopeKey = key(serverId, tenantId, SLOT_PUBLISHED_APPS),
            expectedServerId = serverId,
            expectedTenantId = tenantId,
            serializer = ListSerializer(MobileAppEntry.serializer())
        )

    fun clearForWorkspace(serverId: String, tenantId: String) {
        repository.clearCachedSnapshotsWithPrefix("srv_${sanitize(serverId)}_t_${sanitize(tenantId)}_")
    }

    fun clearForServer(serverId: String) {
        repository.clearCachedSnapshotsWithPrefix("srv_${sanitize(serverId)}_")
    }

    private fun <T> save(
        scopeKey: String,
        serverId: String,
        tenantId: String,
        payload: T,
        serializer: KSerializer<T>
    ) {
        val snapshot = CachedSnapshot(
            serverId = serverId,
            tenantId = tenantId,
            savedAtEpochMs = clock.now().toEpochMilliseconds(),
            payload = payload
        )
        val encoded = runCatching {
            json.encodeToString(CachedSnapshot.serializer(serializer), snapshot)
        }.getOrNull() ?: return
        repository.putCachedSnapshot(scopeKey, encoded)
    }

    private fun <T> load(
        scopeKey: String,
        expectedServerId: String,
        expectedTenantId: String,
        serializer: KSerializer<T>
    ): CachedSnapshot<T>? {
        val raw = repository.getCachedSnapshot(scopeKey) ?: return null
        val decoded = runCatching {
            json.decodeFromString(CachedSnapshot.serializer(serializer), raw)
        }.getOrNull() ?: return null
        if (decoded.serverId != expectedServerId || decoded.tenantId != expectedTenantId) {
            return null
        }
        return decoded
    }

    private fun key(serverId: String, tenantId: String, slot: String): String =
        "srv_${sanitize(serverId)}_t_${sanitize(tenantId)}_$slot"

    private fun sanitize(segment: String): String =
        segment.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")

    companion object {
        private const val SLOT_PERSONAL_OVERVIEW = "personal_overview"
        private const val SLOT_FAVORITE_CONTACTS = "favorite_contacts"
        private const val SLOT_PUBLISHED_APPS = "published_apps"
    }
}
