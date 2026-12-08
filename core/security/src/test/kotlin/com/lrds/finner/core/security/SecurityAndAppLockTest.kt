package com.lrds.finner.core.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import com.lrds.finner.core.model.AppLockError
import com.lrds.finner.core.model.AutoLockTimeout
import com.lrds.finner.core.model.BiometricAvailability
import com.lrds.finner.core.model.SecurityPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndAppLockTest {

    @Test
    fun `cold launch locks app when biometric lock is enabled and device is available`() {
        var nowMs = 1_000L
        val controller = AppLockController(elapsedRealtimeProvider = { nowMs })

        controller.updatePreferences(
            preferences = SecurityPreferences(biometricLockEnabled = true),
            availability = BiometricAvailability.AVAILABLE,
        )

        assertTrue(controller.isLocked.value)
        assertTrue(controller.shouldAutoPrompt.value)
        assertNull(controller.authError.value)
    }

    @Test
    fun `cold launch stays unlocked when biometric lock is disabled`() {
        val controller = AppLockController(elapsedRealtimeProvider = { 1_000L })

        controller.updatePreferences(
            preferences = SecurityPreferences(biometricLockEnabled = false),
            availability = BiometricAvailability.AVAILABLE,
        )

        assertFalse(controller.isLocked.value)
        assertFalse(controller.shouldAutoPrompt.value)
    }

    @Test
    fun `gracefully fails open when device has no enrolled biometrics or unsupported hardware`() {
        val controller = AppLockController(elapsedRealtimeProvider = { 1_000L })

        controller.updatePreferences(
            preferences = SecurityPreferences(biometricLockEnabled = true),
            availability = BiometricAvailability.NOT_ENROLLED,
        )
        assertFalse(controller.isLocked.value)

        controller.updatePreferences(
            preferences = SecurityPreferences(biometricLockEnabled = true),
            availability = BiometricAvailability.AVAILABLE,
        )
        controller.onBackgrounded()
        controller.onForegrounded(BiometricAvailability.UNSUPPORTED)
        assertFalse(controller.isLocked.value)
    }

    @Test
    fun `immediate auto-lock timeout locks upon any background to foreground transition`() {
        var nowMs = 5_000L
        val controller = AppLockController(elapsedRealtimeProvider = { nowMs })

        controller.updatePreferences(
            preferences = SecurityPreferences(
                biometricLockEnabled = true,
                autoLockTimeout = AutoLockTimeout.IMMEDIATELY,
            ),
            availability = BiometricAvailability.AVAILABLE,
        )
        controller.onAuthSucceeded()
        assertFalse(controller.isLocked.value)

        controller.onBackgrounded()
        nowMs += 100L
        controller.onForegrounded(BiometricAvailability.AVAILABLE)

        assertTrue(controller.isLocked.value)
        assertTrue(controller.shouldAutoPrompt.value)
    }

    @Test
    fun `timed auto-lock respects grace period before re-locking`() {
        var nowMs = 10_000L
        val controller = AppLockController(elapsedRealtimeProvider = { nowMs })

        controller.updatePreferences(
            preferences = SecurityPreferences(
                biometricLockEnabled = true,
                autoLockTimeout = AutoLockTimeout.ONE_MINUTE,
            ),
            availability = BiometricAvailability.AVAILABLE,
        )
        controller.onAuthSucceeded()
        assertFalse(controller.isLocked.value)

        controller.onBackgrounded()
        nowMs += 30_000L
        controller.onForegrounded(BiometricAvailability.AVAILABLE)
        assertFalse(controller.isLocked.value)

        controller.onBackgrounded()
        nowMs += 60_000L
        controller.onForegrounded(BiometricAvailability.AVAILABLE)
        assertTrue(controller.isLocked.value)
        assertTrue(controller.shouldAutoPrompt.value)
    }

    @Test
    fun `auth errors keep app locked and surface typed error until retry succeeds`() {
        val controller = AppLockController(elapsedRealtimeProvider = { 1_000L })

        controller.updatePreferences(
            preferences = SecurityPreferences(biometricLockEnabled = true),
            availability = BiometricAvailability.AVAILABLE,
        )
        controller.onPromptLaunched()
        assertFalse(controller.shouldAutoPrompt.value)

        controller.onAuthFailed()
        assertTrue(controller.isLocked.value)
        assertEquals(AppLockError.NotRecognized, controller.authError.value)

        controller.onAuthError(BiometricPrompt.ERROR_USER_CANCELED, "Cancelled")
        assertTrue(controller.isLocked.value)
        assertEquals(AppLockError.Cancelled, controller.authError.value)

        controller.onAuthError(BiometricPrompt.ERROR_LOCKOUT, "Too many attempts")
        assertEquals(AppLockError.Lockout, controller.authError.value)

        controller.onAuthSucceeded()
        assertFalse(controller.isLocked.value)
        assertNull(controller.authError.value)
    }

    @Test
    fun `BiometricAuthenticator maps BiometricManager status codes accurately`() {
        assertEquals(
            BiometricAvailability.AVAILABLE,
            BiometricAuthenticator.mapCanAuthenticateResult(BiometricManager.BIOMETRIC_SUCCESS),
        )
        assertEquals(
            BiometricAvailability.NOT_ENROLLED,
            BiometricAuthenticator.mapCanAuthenticateResult(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED),
        )
        assertEquals(
            BiometricAvailability.HARDWARE_UNAVAILABLE,
            BiometricAuthenticator.mapCanAuthenticateResult(BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE),
        )
        assertEquals(
            BiometricAvailability.UNSUPPORTED,
            BiometricAuthenticator.mapCanAuthenticateResult(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE),
        )
    }
}
