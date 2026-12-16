package org.simplepoint.mobile.core.cache

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import org.simplepoint.mobile.core.server.MobileAppReleaseMetadata
import org.simplepoint.mobile.core.server.PlainStringPreferences
import org.simplepoint.mobile.core.server.PreferencesServerProfileStore
import org.simplepoint.mobile.core.server.ServerProfileRepository
import org.simplepoint.mobile.feature.contacts.ContactFavoriteItemView
import org.simplepoint.mobile.feature.contacts.FavoriteTargetType
import org.simplepoint.mobile.feature.personal.PersonalOverview
import org.simplepoint.mobile.feature.personal.PersonalTodoView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfflineCacheAndSecurityPrefsTest {

    private class MapPrefs : PlainStringPreferences {
        val map = linkedMapOf<String, String>()
        override fun getString(key: String): String? = map[key]
        override fun putString(key: String, value: String) { map[key] = value }
        override fun remove(key: String) { map.remove(key) }
    }

    private val fixedClock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_765_000_000_000L)
    }

    @Test
    fun isolatesOfflineSnapshotsStrictlyByServerAndTenantAndClearsOnServerPurge() {
        val prefs = MapPrefs()
        val repo = ServerProfileRepository(PreferencesServerProfileStore(prefs), fixedClock)
        val cache = OfflineCacheStore(repo, fixedClock)

        val overviewA = PersonalOverview(
            pendingTodos = 2,
            todos = listOf(PersonalTodoView(id = "t1", title = "Tenant A Todo", status = "PENDING", source = "MANUAL"))
        )
        val overviewB = PersonalOverview(
            pendingTodos = 5,
            todos = listOf(PersonalTodoView(id = "t2", title = "Tenant B Todo", status = "PENDING", source = "MANUAL"))
        )

        cache.savePersonalOverview("srv-1", "tenant-a", overviewA)
        cache.savePersonalOverview("srv-1", "tenant-b", overviewB)
        cache.saveFavoriteContacts(
            "srv-1",
            "tenant-a",
            listOf(ContactFavoriteItemView(targetType = FavoriteTargetType.MEMBER, targetId = "u1", name = "Alice"))
        )

        val loadedA = cache.loadPersonalOverview("srv-1", "tenant-a")
        val loadedB = cache.loadPersonalOverview("srv-1", "tenant-b")
        assertNotNull(loadedA)
        assertNotNull(loadedB)
        assertEquals(2L, loadedA.payload.pendingTodos)
        assertEquals(5L, loadedB.payload.pendingTodos)
        assertNull(cache.loadPersonalOverview("srv-2", "tenant-a"))
        assertEquals(1, cache.loadFavoriteContacts("srv-1", "tenant-a")?.payload?.size)

        cache.clearForServer("srv-1")
        assertNull(cache.loadPersonalOverview("srv-1", "tenant-a"))
        assertNull(cache.loadPersonalOverview("srv-1", "tenant-b"))
        assertNull(cache.loadFavoriteContacts("srv-1", "tenant-a"))
    }

    @Test
    fun persistsBiometricLockScreenshotGuardAndWorkspaceScopedPinnedApps() {
        val prefs = MapPrefs()
        val repo = ServerProfileRepository(PreferencesServerProfileStore(prefs), fixedClock)

        assertFalse(repo.isBiometricLockEnabled())
        assertEquals(1, repo.getBiometricLockTimeoutMinutes())
        assertFalse(repo.isPreventScreenshotsEnabled())

        repo.setBiometricLockEnabled(true)
        repo.setBiometricLockTimeoutMinutes(5)
        repo.setPreventScreenshotsEnabled(true)
        repo.setPinnedAppPaths("srv-1", "tenant-a", listOf("/app/runtime/a/1", "/app/runtime/a/2"))
        repo.setPinnedAppPaths("srv-1", "tenant-b", listOf("/app/runtime/b/9"))

        assertTrue(repo.isBiometricLockEnabled())
        assertEquals(5, repo.getBiometricLockTimeoutMinutes())
        assertTrue(repo.isPreventScreenshotsEnabled())
        assertEquals(listOf("/app/runtime/a/1", "/app/runtime/a/2"), repo.getPinnedAppPaths("srv-1", "tenant-a"))
        assertEquals(listOf("/app/runtime/b/9"), repo.getPinnedAppPaths("srv-1", "tenant-b"))
    }

    @Test
    fun comparesAppReleaseVersionsAccurately() {
        val release = MobileAppReleaseMetadata(latestVersion = "1.2.0", forceUpdate = false)
        assertTrue(release.isNewerThan("1.0.0"))
        assertTrue(release.isNewerThan("1.1.9"))
        assertFalse(release.isNewerThan("1.2.0"))
        assertFalse(release.isNewerThan("2.0.0"))
    }
}
