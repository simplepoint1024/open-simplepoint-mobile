package org.simplepoint.mobile.core.security

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLockControllerTest {

    @Test
    fun coldLaunchLocksSynchronouslyBeforeSessionRestoreWhenEnabled() {
        val controller = AppLockController()
        controller.beginColdLaunch(hasSavedServer = true, lockEnabled = true)

        assertTrue(controller.state.value.locked)
        assertFalse(controller.state.value.coldLaunchResolved)

        controller.completeColdLaunchSessionRestore(restoredAuthenticated = true, lockEnabled = true)
        assertTrue(controller.state.value.locked)
        assertTrue(controller.state.value.coldLaunchResolved)

        controller.onUnlockSucceeded()
        assertFalse(controller.state.value.locked)
        assertTrue(controller.state.value.hasUnlockedThisSession)
    }

    @Test
    fun coldLaunchReleasesLockWhenNoPersistedSessionExists() {
        val controller = AppLockController()
        controller.beginColdLaunch(hasSavedServer = true, lockEnabled = true)
        assertTrue(controller.state.value.locked)

        controller.completeColdLaunchSessionRestore(restoredAuthenticated = false, lockEnabled = true)
        assertFalse(controller.state.value.locked)
        assertTrue(controller.state.value.coldLaunchResolved)
    }

    @Test
    fun activityRecreationOnConfigurationChangeNeverRelocksUnlockedSession() {
        val controller = AppLockController()
        controller.beginColdLaunch(hasSavedServer = true, lockEnabled = true)
        controller.completeColdLaunchSessionRestore(restoredAuthenticated = true, lockEnabled = true)
        controller.onUnlockSucceeded()

        // Screen rotation / dark-mode change triggers onStop(isConfigurationChange=true) + onCreate
        controller.onEnteredBackground(
            nowElapsedMs = 10_000L,
            isAuthenticated = true,
            lockEnabled = true,
            isConfigurationChange = true
        )
        controller.beginColdLaunch(hasSavedServer = true, lockEnabled = true)
        controller.onReturnedForeground(
            nowElapsedMs = 100_000L,
            isAuthenticated = true,
            lockEnabled = true,
            timeoutMinutes = 0
        )

        assertFalse(controller.state.value.locked)
        assertTrue(controller.state.value.hasUnlockedThisSession)
    }

    @Test
    fun returningBeforeTimeoutClearsTimestampSoLaterForegroundEventsNeverRandomlyLock() {
        val controller = AppLockController()
        controller.onInteractiveLoginCompleted()

        // Leave app for 10 seconds (timeout = 1 minute) -> should NOT lock
        controller.onEnteredBackground(nowElapsedMs = 10_000L, isAuthenticated = true, lockEnabled = true)
        controller.onReturnedForeground(
            nowElapsedMs = 20_000L,
            isAuthenticated = true,
            lockEnabled = true,
            timeoutMinutes = 1
        )
        assertFalse(controller.state.value.locked)

        // Two minutes later, another foreground callback fires without a new background event:
        // must NOT lock against the old 10_000L timestamp.
        controller.onReturnedForeground(
            nowElapsedMs = 150_000L,
            isAuthenticated = true,
            lockEnabled = true,
            timeoutMinutes = 1
        )
        assertFalse(controller.state.value.locked)
    }

    @Test
    fun locksAfterBackgroundTimeoutAndImmediatelyWhenTimeoutIsZero() {
        val controller = AppLockController()
        controller.onInteractiveLoginCompleted()

        // Timeout = 1 minute, elapsed = 60_000ms -> locks
        controller.onEnteredBackground(nowElapsedMs = 1_000L, isAuthenticated = true, lockEnabled = true)
        controller.onReturnedForeground(
            nowElapsedMs = 61_000L,
            isAuthenticated = true,
            lockEnabled = true,
            timeoutMinutes = 1
        )
        assertTrue(controller.state.value.locked)

        controller.onUnlockSucceeded()
        assertFalse(controller.state.value.locked)

        // Timeout = 0 (immediate), elapsed = 500ms -> locks immediately
        controller.onEnteredBackground(nowElapsedMs = 70_000L, isAuthenticated = true, lockEnabled = true)
        controller.onReturnedForeground(
            nowElapsedMs = 70_500L,
            isAuthenticated = true,
            lockEnabled = true,
            timeoutMinutes = 0
        )
        assertTrue(controller.state.value.locked)
    }

    @Test
    fun inAppExternalFlowSuppressesLockWithinBoundedWindow() {
        val controller = AppLockController()
        controller.onInteractiveLoginCompleted()

        // User opens camera / file picker / authenticator app while timeout = 0 (immediate)
        controller.suppressNextBackgroundLock(nowElapsedMs = 5_000L, maxSuppressionDurationMs = 60_000L)
        controller.onEnteredBackground(nowElapsedMs = 5_100L, isAuthenticated = true, lockEnabled = true)
        controller.onReturnedForeground(
            nowElapsedMs = 25_000L,
            isAuthenticated = true,
            lockEnabled = true,
            timeoutMinutes = 0
        )
        assertFalse(controller.state.value.locked)

        // Once suppression is consumed, leaving the app normally locks immediately again
        controller.onEnteredBackground(nowElapsedMs = 30_000L, isAuthenticated = true, lockEnabled = true)
        controller.onReturnedForeground(
            nowElapsedMs = 31_000L,
            isAuthenticated = true,
            lockEnabled = true,
            timeoutMinutes = 0
        )
        assertTrue(controller.state.value.locked)
    }

    @Test
    fun expiredSuppressionWindowStillLocksOnReturn() {
        val controller = AppLockController()
        controller.onInteractiveLoginCompleted()

        controller.suppressNextBackgroundLock(nowElapsedMs = 5_000L, maxSuppressionDurationMs = 60_000L)
        controller.onEnteredBackground(nowElapsedMs = 5_100L, isAuthenticated = true, lockEnabled = true)
        // User never came back from picker for 5 minutes -> suppression expired -> lock!
        controller.onReturnedForeground(
            nowElapsedMs = 305_000L,
            isAuthenticated = true,
            lockEnabled = true,
            timeoutMinutes = 1
        )
        assertTrue(controller.state.value.locked)
    }

    @Test
    fun enablingAndDisablingLockOrLoggingOutUpdatesStateCleanly() {
        val controller = AppLockController()
        controller.onInteractiveLoginCompleted()

        controller.onLockSettingChanged(true)
        assertFalse(controller.state.value.locked)
        assertTrue(controller.state.value.hasUnlockedThisSession)

        controller.onEnteredBackground(nowElapsedMs = 1_000L, isAuthenticated = true, lockEnabled = true)
        controller.onReturnedForeground(nowElapsedMs = 10_000L, isAuthenticated = true, lockEnabled = true, timeoutMinutes = 0)
        assertTrue(controller.state.value.locked)

        controller.onLockSettingChanged(false)
        assertFalse(controller.state.value.locked)

        controller.onLoggedOut()
        assertFalse(controller.state.value.locked)
        assertFalse(controller.state.value.hasUnlockedThisSession)
    }

    @Test
    fun explicitActivityExitRearmsImmediateLockOnNextOpen() {
        val controller = AppLockController()
        controller.beginColdLaunch(hasSavedServer = true, lockEnabled = true)
        controller.completeColdLaunchSessionRestore(restoredAuthenticated = true, lockEnabled = true)
        controller.onUnlockSucceeded()
        assertFalse(controller.state.value.locked)

        // User exits app via Back (process stays warm in Android memory)
        controller.onActivityExited(hasSavedServer = true, lockEnabled = true, isConfigurationChange = false)
        assertTrue(controller.state.value.locked)
        assertFalse(controller.state.value.coldLaunchResolved)

        // User re-opens app -> stays locked immediately on frame 1
        controller.beginColdLaunch(hasSavedServer = true, lockEnabled = true)
        assertTrue(controller.state.value.locked)
        controller.completeColdLaunchSessionRestore(restoredAuthenticated = true, lockEnabled = true)
        assertTrue(controller.state.value.locked)
        assertTrue(controller.state.value.coldLaunchResolved)
    }
}
