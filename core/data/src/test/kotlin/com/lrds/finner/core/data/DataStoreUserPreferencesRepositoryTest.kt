package com.lrds.finner.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.lrds.finner.core.data.repository.DataStoreUserPreferencesRepository
import com.lrds.finner.core.model.AutoLockTimeout
import com.lrds.finner.core.model.PeriodPreferences
import com.lrds.finner.core.model.SecurityPreferences
import java.io.File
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
}
