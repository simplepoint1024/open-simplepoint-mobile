package org.simplepoint.mobile.core.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Snapshot of the device app-lock gate across cold launch and foreground/background transitions. */
data class AppLockState(
    val locked: Boolean = false,
    val coldLaunchResolved: Boolean = false,
    val hasUnlockedThisSession: Boolean = false
)

/**
 * Deterministic, monotonic-clock app-lock state machine shared by Android and iOS.
 *
 * Guarantees:
 * 1. Cold launch with app lock enabled locks synchronously before any authenticated business UI
 *    can render or accept input.
 * 2. Background timestamps are always cleared upon returning to foreground and measured using
 *    monotonic uptime so stale timestamps or wall-clock jumps can never trigger random mid-use locks.
 * 3. Expected in-app external flows (camera, gallery, file picker, OAuth/Custom Tabs, authenticator
 *    app handoff, package installer, system settings) can suppress spurious locking for a bounded window.
 * 4. Activity recreation due to configuration changes (rotation, dark-mode toggle, foldables) never
 *    re-locks an already unlocked process session.
 */
class AppLockController {

    private val _state = MutableStateFlow(AppLockState())
    val state: StateFlow<AppLockState> = _state.asStateFlow()

    private var backgroundedAtElapsedMs: Long? = null
    private var suppressUntilElapsedMs: Long = 0L

    /**
     * Prepares the cold-launch gate synchronously before the first UI frame.
     * If this process has already been unlocked (e.g. Activity recreated on rotation), preserves
     * the unlocked session without re-locking.
     */
    fun beginColdLaunch(hasSavedServer: Boolean, lockEnabled: Boolean) {
        val current = _state.value
        if (current.hasUnlockedThisSession && current.coldLaunchResolved) {
            return
        }
        backgroundedAtElapsedMs = null
        suppressUntilElapsedMs = 0L
        _state.value = AppLockState(
            locked = lockEnabled && hasSavedServer,
            coldLaunchResolved = false,
            hasUnlockedThisSession = false
        )
    }

    /** Finalizes the cold-launch gate immediately after local token storage has been checked. */
    fun completeColdLaunchSessionRestore(restoredAuthenticated: Boolean, lockEnabled: Boolean) {
        val current = _state.value
        backgroundedAtElapsedMs = null
        suppressUntilElapsedMs = 0L
        if (!restoredAuthenticated) {
            _state.value = AppLockState(
                locked = false,
                coldLaunchResolved = true,
                hasUnlockedThisSession = false
            )
            return
        }
        val shouldLock = lockEnabled && !current.hasUnlockedThisSession
        _state.value = AppLockState(
            locked = shouldLock,
            coldLaunchResolved = true,
            hasUnlockedThisSession = current.hasUnlockedThisSession || !lockEnabled
        )
    }

    /** Marks that the app is launching an intentional in-app external flow (camera/picker/etc.). */
    fun suppressNextBackgroundLock(
        nowElapsedMs: Long,
        maxSuppressionDurationMs: Long = DEFAULT_EXTERNAL_FLOW_SUPPRESSION_MS
    ) {
        val clampedDuration = maxSuppressionDurationMs.coerceIn(1_000L, MAX_EXTERNAL_FLOW_SUPPRESSION_MS)
        suppressUntilElapsedMs = nowElapsedMs + clampedDuration
    }

    /** Records when the app genuinely leaves the foreground (ignoring configuration changes). */
    fun onEnteredBackground(
        nowElapsedMs: Long,
        isAuthenticated: Boolean,
        lockEnabled: Boolean,
        isConfigurationChange: Boolean = false
    ) {
        if (isConfigurationChange) {
            return
        }
        if (!isAuthenticated || !lockEnabled) {
            backgroundedAtElapsedMs = null
            return
        }
        if (!_state.value.locked) {
            backgroundedAtElapsedMs = nowElapsedMs
        }
    }

    /**
     * Evaluates whether the app should lock upon returning to foreground and always consumes the
     * recorded background timestamp so it can never fire again unexpectedly during active use.
     */
    fun onReturnedForeground(
        nowElapsedMs: Long,
        isAuthenticated: Boolean,
        lockEnabled: Boolean,
        timeoutMinutes: Int
    ) {
        val bgAt = backgroundedAtElapsedMs
        val suppressUntil = suppressUntilElapsedMs
        backgroundedAtElapsedMs = null
        suppressUntilElapsedMs = 0L

        if (!isAuthenticated || !lockEnabled) {
            if (_state.value.locked) {
                _state.value = _state.value.copy(locked = false)
            }
            return
        }
        if (_state.value.locked || bgAt == null) {
            return
        }
        if (suppressUntil > 0L && nowElapsedMs <= suppressUntil) {
            return
        }
        val elapsedMs = (nowElapsedMs - bgAt).coerceAtLeast(0L)
        val timeoutMs = timeoutMinutes.coerceAtLeast(0).toLong() * 60_000L
        if (elapsedMs >= timeoutMs) {
            _state.value = _state.value.copy(locked = true)
        }
    }

    /** Unlocks the app after successful biometric or device-credential verification. */
    fun onUnlockSucceeded() {
        backgroundedAtElapsedMs = null
        suppressUntilElapsedMs = 0L
        _state.value = _state.value.copy(
            locked = false,
            coldLaunchResolved = true,
            hasUnlockedThisSession = true
        )
    }

    /** Marks interactive OAuth login completion as already verified for this foreground session. */
    fun onInteractiveLoginCompleted() {
        backgroundedAtElapsedMs = null
        suppressUntilElapsedMs = 0L
        _state.value = AppLockState(
            locked = false,
            coldLaunchResolved = true,
            hasUnlockedThisSession = true
        )
    }

    /** Synchronizes lock state when the user toggles the app-lock preference in Settings. */
    fun onLockSettingChanged(enabled: Boolean) {
        backgroundedAtElapsedMs = null
        suppressUntilElapsedMs = 0L
        _state.value = if (enabled) {
            _state.value.copy(locked = false, hasUnlockedThisSession = true)
        } else {
            _state.value.copy(locked = false)
        }
    }

    /** Clears all lock state upon logout or session expiration. */
    fun onLoggedOut() {
        backgroundedAtElapsedMs = null
        suppressUntilElapsedMs = 0L
        _state.value = AppLockState(
            locked = false,
            coldLaunchResolved = true,
            hasUnlockedThisSession = false
        )
    }

    /**
     * Re-arms the cold-launch lock gate when the user explicitly exits the main activity
     * (e.g. Back exit on Android while the OS still keeps the process warm), ignoring config changes.
     */
    fun onActivityExited(
        hasSavedServer: Boolean,
        lockEnabled: Boolean,
        isConfigurationChange: Boolean = false
    ) {
        if (isConfigurationChange) {
            return
        }
        backgroundedAtElapsedMs = null
        suppressUntilElapsedMs = 0L
        _state.value = AppLockState(
            locked = lockEnabled && hasSavedServer,
            coldLaunchResolved = false,
            hasUnlockedThisSession = false
        )
    }

    companion object {
        const val DEFAULT_EXTERNAL_FLOW_SUPPRESSION_MS: Long = 180_000L
        private const val MAX_EXTERNAL_FLOW_SUPPRESSION_MS: Long = 300_000L
    }
}
