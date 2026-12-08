package com.lrds.finner

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import com.lrds.finner.core.data.repository.DataStoreUserPreferencesRepository
import com.lrds.finner.feature.dashboard.PeriodSelectionController
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class PeriodSelectionPersistenceTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `PeriodSelectionController integrates with real DataStore across cold restart`() =
        runTest(UnconfinedTestDispatcher()) {
            val dataStoreFile = File(tempFolder.newFolder("datastore_e2e"), "period_prefs.preferences_pb")
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { dataStoreFile },
            )
            val repository = DataStoreUserPreferencesRepository(dataStore)

            val session1 = PeriodSelectionController(
                savedStateHandle = SavedStateHandle(),
                userPreferencesRepository = repository,
                scope = backgroundScope,
                initialAvailableYears = listOf(2026, 2027),
                getStartMonthForYear = { year -> if (year == 2026) 6 else 1 },
                onAvailableYearsChanged = {},
                currentDateProvider = { LocalDate.of(2026, 12, 8) },
            )
            session1.selectYear(2027)
            session1.selectMonth(7)
            advanceUntilIdle()

            val session2 = PeriodSelectionController(
                savedStateHandle = SavedStateHandle(),
                userPreferencesRepository = repository,
                scope = backgroundScope,
                initialAvailableYears = listOf(2026, 2027),
                getStartMonthForYear = { year -> if (year == 2026) 6 else 1 },
                onAvailableYearsChanged = {},
                currentDateProvider = { LocalDate.of(2026, 12, 8) },
            )
            advanceUntilIdle()

            assertEquals(2026, session2.selectedYear.value)
            assertEquals(12, session2.selectedMonth.value)

            session2.selectYear(2027)
            advanceUntilIdle()

            assertEquals(2027, session2.selectedYear.value)
            assertEquals(7, session2.selectedMonth.value)
        }
}
