package com.lrds.finner

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.lrds.finner.core.currency.CurrencyConverter
import com.lrds.finner.core.security.AppLockController
import com.lrds.finner.core.security.AppLockError
import com.lrds.finner.core.security.AutoLockTimeout
import com.lrds.finner.core.security.BiometricAuthenticator
import com.lrds.finner.core.security.BiometricAvailability
import com.lrds.finner.core.security.SecurityPreferences
import com.lrds.finner.data.local.entity.CurrencyCode
import com.lrds.finner.data.repository.DataStoreUserPreferencesRepository
import java.io.File
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SecurityAndAppLockTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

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

        // Even if previously locked, removing biometrics in OS settings unlocks gracefully on foreground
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
        nowMs += 100L // 100ms in background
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

        // Short background trip (30s < 60s) -> stays unlocked
        controller.onBackgrounded()
        nowMs += 30_000L
        controller.onForegrounded(BiometricAvailability.AVAILABLE)
        assertFalse(controller.isLocked.value)

        // Long background trip (60s >= 60s) -> locks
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
    fun `DataStoreUserPreferencesRepository persists all security preferences`() = runTest {
        val dataStoreFile = File(tempFolder.newFolder("security_prefs"), "user_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dataStoreFile },
        )
        val repository = DataStoreUserPreferencesRepository(dataStore)

        assertEquals(SecurityPreferences(), repository.securityPreferences.first())

        repository.setBiometricLockEnabled(true)
        repository.setHideBalancesInRecents(true)
        repository.setHideBalancesOnDashboard(true)
        repository.setAutoLockTimeout(AutoLockTimeout.FIVE_MINUTES)

        val saved = repository.securityPreferences.first()
        assertTrue(saved.biometricLockEnabled)
        assertTrue(saved.hideBalancesInRecents)
        assertTrue(saved.hideBalancesOnDashboard)
        assertEquals(AutoLockTimeout.FIVE_MINUTES, saved.autoLockTimeout)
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

    @Test
    fun `CurrencyConverter formatCentsOrMask hides balances when masked is true`() {
        assertEquals(
            CurrencyConverter.MASKED_AMOUNT,
            CurrencyConverter.formatCentsOrMask(
                amountCents = 250_000L,
                currency = CurrencyCode.EUR,
                masked = true,
                locale = Locale.US,
            ),
        )

        val unmasked = CurrencyConverter.formatCentsOrMask(
            amountCents = 250_000L,
            currency = CurrencyCode.EUR,
            masked = false,
            locale = Locale.US,
        )
        assertTrue(unmasked.contains("2,500.00"))
    }
}
