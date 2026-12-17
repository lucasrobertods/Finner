package com.lrds.finner.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.lrds.finner.core.data.repository.DataStoreUserPreferencesRepository
import com.lrds.finner.core.model.AutoLockTimeout
import com.lrds.finner.core.model.BankNotificationPreferences
import com.lrds.finner.core.model.BillingCycleMode
import com.lrds.finner.core.model.BillingCyclePreferences
import com.lrds.finner.core.model.PeriodPreferences
import com.lrds.finner.core.model.SecurityPreferences
import com.lrds.finner.core.model.SupportedBankApp
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreUserPreferencesRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `persists and clears period preferences on disk`() = runTest {
        val dataStoreFile = File(tempFolder.newFolder("datastore"), "user_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dataStoreFile },
        )
        val repository = DataStoreUserPreferencesRepository(dataStore)

        val initial = repository.periodPreferences.first()
        assertEquals(PeriodPreferences(), initial)

        repository.saveSelectedPeriod(year = 2026, month = 11)
        repository.saveSelectedPeriod(year = 2027, month = 4)

        val saved = repository.periodPreferences.first()
        assertEquals(2027, saved.lastSelectedYear)
        assertEquals(4, saved.lastSelectedMonth)
        assertEquals(mapOf(2026 to 11, 2027 to 4), saved.lastVisitedMonthByYear)

        repository.clearVisitedMonthForYear(2027)
        val afterClear = repository.periodPreferences.first()
        assertNull(afterClear.lastSelectedYear)
        assertNull(afterClear.lastSelectedMonth)
        assertEquals(mapOf(2026 to 11), afterClear.lastVisitedMonthByYear)
    }

    @Test
    fun `persists all security preferences on disk`() = runTest {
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
    fun `persists bank notification opt-in and per-app allowlist on disk`() = runTest {
        val dataStoreFile = File(tempFolder.newFolder("bank_notif_prefs"), "user_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dataStoreFile },
        )
        val repository = DataStoreUserPreferencesRepository(dataStore)

        // Strictly disabled by default with empty allowlist
        assertEquals(BankNotificationPreferences(), repository.bankNotificationPreferences.first())

        repository.setBankNotificationsEnabled(true)
        repository.setBankAppAllowed(SupportedBankApp.REVOLUT.packageName, true)
        repository.setBankAppAllowed(SupportedBankApp.NUBANK.packageName, true)
        repository.setShowActionableSuggestionNotification(false)

        val saved = repository.bankNotificationPreferences.first()
        assertTrue(saved.enabled)
        assertEquals(
            setOf(SupportedBankApp.REVOLUT.packageName, SupportedBankApp.NUBANK.packageName),
            saved.allowedPackages,
        )
        assertEquals(false, saved.showActionableNotification)

        repository.setBankAppAllowed(SupportedBankApp.NUBANK.packageName, false)
        assertEquals(
            setOf(SupportedBankApp.REVOLUT.packageName),
            repository.bankNotificationPreferences.first().allowedPackages,
        )
    }

    @Test
    fun `persists billing cycle start day and weekend shift with bounds clamping`() = runTest {
        val dataStoreFile = File(tempFolder.newFolder("billing_cycle_prefs"), "user_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dataStoreFile },
        )
        val repository = DataStoreUserPreferencesRepository(dataStore)

        assertEquals(BillingCyclePreferences(), repository.billingCyclePreferences.first())

        repository.setMonthStartDay(25)
        repository.setShiftEarlierOnWeekends(true)

        val saved = repository.billingCyclePreferences.first()
        assertEquals(25, saved.monthStartDay)
        assertTrue(saved.shiftEarlierOnWeekends)

        repository.setMonthStartDay(31)
        assertEquals(BillingCyclePreferences.MAX_MONTH_START_DAY, repository.billingCyclePreferences.first().monthStartDay)

        repository.setMonthStartDay(0)
        assertEquals(BillingCyclePreferences.MIN_MONTH_START_DAY, repository.billingCyclePreferences.first().monthStartDay)

        val customStart = LocalDate.of(2026, 12, 17)
        val customEnd = LocalDate.of(2027, 1, 24)
        repository.setCustomBillingCycleRange(customStart, customEnd)
        val withCustom = repository.billingCyclePreferences.first()
        assertEquals(BillingCycleMode.CUSTOM_RANGE, withCustom.mode)
        assertEquals(customStart, withCustom.customStartDate)
        assertEquals(customEnd, withCustom.customEndDate)
        assertTrue(withCustom.hasValidCustomRange)

        repository.setBillingCycleMode(BillingCycleMode.MONTHLY)
        assertEquals(BillingCycleMode.MONTHLY, repository.billingCyclePreferences.first().mode)
    }
}
