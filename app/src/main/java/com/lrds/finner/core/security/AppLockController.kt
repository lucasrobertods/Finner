package com.lrds.finner.core.security

import androidx.biometric.BiometricPrompt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Typed authentication feedback surfaced on the lock screen so UI strings remain localized.
 */
sealed interface AppLockError {
    data object Cancelled : AppLockError
    data object NotRecognized : AppLockError
    data object Lockout : AppLockError
    data class SystemError(val detail: String?) : AppLockError
}

/**
 * Deterministic, clock-injectable controller governing when Finner's lock overlay is shown.
 *
 * - Locks on cold launch when biometric lock is enabled and a device authenticator is available.
 * - Tracks background timestamps and re-locks on foreground resume once [AutoLockTimeout.durationMs]
 *   has elapsed.
 * - Fails open gracefully when the device has no enrolled biometrics or credentials so users are
 *   never permanently locked out.
 */
class AppLockController(
    private val elapsedRealtimeProvider: () -> Long,
) {
    private var hasReceivedInitialPreferences = false
    private var currentPreferences = SecurityPreferences()
    private var currentAvailability = BiometricAvailability.UNSUPPORTED
    private var lastBackgroundedAtMs: Long? = null

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _authError = MutableStateFlow<AppLockError?>(null)
    val authError: StateFlow<AppLockError?> = _authError.asStateFlow()

    private val _shouldAutoPrompt = MutableStateFlow(false)
    val shouldAutoPrompt: StateFlow<Boolean> = _shouldAutoPrompt.asStateFlow()

    fun updatePreferences(
        preferences: SecurityPreferences,
        availability: BiometricAvailability,
    ) {
        currentPreferences = preferences
        currentAvailability = availability

        if (!preferences.biometricLockEnabled || availability != BiometricAvailability.AVAILABLE) {
            hasReceivedInitialPreferences = true
            lastBackgroundedAtMs = null
            _isLocked.value = false
            _authError.value = null
            _shouldAutoPrompt.value = false
            return
        }

        if (!hasReceivedInitialPreferences) {
            hasReceivedInitialPreferences = true
            _isLocked.value = true
            _authError.value = null
            _shouldAutoPrompt.value = true
        }
    }

    fun onBackgrounded() {
        if (!currentPreferences.biometricLockEnabled || currentAvailability != BiometricAvailability.AVAILABLE) {
            return
        }
        if (!_isLocked.value && lastBackgroundedAtMs == null) {
            lastBackgroundedAtMs = elapsedRealtimeProvider()
        }
    }

    fun onForegrounded(availability: BiometricAvailability) {
        currentAvailability = availability

        if (!currentPreferences.biometricLockEnabled || availability != BiometricAvailability.AVAILABLE) {
            lastBackgroundedAtMs = null
            _isLocked.value = false
            _authError.value = null
            _shouldAutoPrompt.value = false
            return
        }

        if (_isLocked.value) {
            _shouldAutoPrompt.value = true
            return
        }

        val backgroundedAt = lastBackgroundedAtMs ?: return
        lastBackgroundedAtMs = null
        val elapsedMs = (elapsedRealtimeProvider() - backgroundedAt).coerceAtLeast(0L)
        if (elapsedMs >= currentPreferences.autoLockTimeout.durationMs) {
            _isLocked.value = true
            _authError.value = null
            _shouldAutoPrompt.value = true
        }
    }

    fun onPromptLaunched() {
        _shouldAutoPrompt.value = false
    }

    fun onAuthSucceeded() {
        lastBackgroundedAtMs = null
        _isLocked.value = false
        _authError.value = null
        _shouldAutoPrompt.value = false
    }

    fun onAuthError(errorCode: Int, detail: String?) {
        _shouldAutoPrompt.value = false
        _authError.value = when (errorCode) {
            BiometricPrompt.ERROR_USER_CANCELED,
            BiometricPrompt.ERROR_NEGATIVE_BUTTON,
            BiometricPrompt.ERROR_CANCELED,
            -> AppLockError.Cancelled
            BiometricPrompt.ERROR_LOCKOUT,
            BiometricPrompt.ERROR_LOCKOUT_PERMANENT,
            -> AppLockError.Lockout
            else -> AppLockError.SystemError(detail)
        }
    }

    fun onAuthFailed() {
        _authError.value = AppLockError.NotRecognized
    }
}
