package com.lrds.finner

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import com.lrds.finner.core.security.AutoLockTimeout
import com.lrds.finner.core.security.SecurityPreferences
import com.lrds.finner.data.repository.DataStoreUserPreferencesRepository
import com.lrds.finner.data.repository.PeriodPreferences
import com.lrds.finner.data.repository.UserPreferencesRepository
import com.lrds.finner.ui.dashboard.PeriodSelectionController
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class PeriodSelectionPersistenceTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeUserPreferencesRepository(
        initial: PeriodPreferences = PeriodPreferences(),
        initialSecurity: SecurityPreferences = SecurityPreferences(),
    ) : UserPreferencesRepository {
        private val state = MutableStateFlow(initial)
        private val securityState = MutableStateFlow(initialSecurity)
        override val periodPreferences: Flow<PeriodPreferences> = state.asStateFlow()
        override val securityPreferences: Flow<SecurityPreferences> = securityState.asStateFlow()

        val current: PeriodPreferences
            get() = state.value

        override suspend fun saveSelectedPeriod(year: Int, month: Int) {
            val safeMonth = month.coerceIn(1, 12)
            val currentPrefs = state.value
            state.value = currentPrefs.copy(
                lastSelectedYear = year,
                lastSelectedMonth = safeMonth,
                lastVisitedMonthByYear = currentPrefs.lastVisitedMonthByYear + (year to safeMonth),
            )
        }

        override suspend fun clearVisitedMonthForYear(year: Int) {
            val currentPrefs = state.value
            val updatedMap = currentPrefs.lastVisitedMonthByYear - year
            state.value = currentPrefs.copy(
                lastSelectedYear = if (currentPrefs.lastSelectedYear == year) null else currentPrefs.lastSelectedYear,
                lastSelectedMonth = if (currentPrefs.lastSelectedYear == year) null else currentPrefs.lastSelectedMonth,
                lastVisitedMonthByYear = updatedMap,
            )
        }

        override suspend fun setBiometricLockEnabled(enabled: Boolean) {
            securityState.value = securityState.value.copy(biometricLockEnabled = enabled)
        }

        override suspend fun setHideBalancesInRecents(enabled: Boolean) {
            securityState.value = securityState.value.copy(hideBalancesInRecents = enabled)
        }

        override suspend fun setHideBalancesOnDashboard(enabled: Boolean) {
            securityState.value = securityState.value.copy(hideBalancesOnDashboard = enabled)
        }

        override suspend fun setAutoLockTimeout(timeout: AutoLockTimeout) {
            securityState.value = securityState.value.copy(autoLockTimeout = timeout)
        }
    }

    private fun createController(
        scope: CoroutineScope,
        prefsRepo: UserPreferencesRepository,
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        initialAvailableYears: List<Int> = listOf(2026, 2027),
        startMonthForYear: (Int) -> Int = { year -> if (year == 2026) 6 else 1 },
        today: LocalDate = LocalDate.of(2026, 12, 8),
        onAvailableYearsChanged: (List<Int>) -> Unit = {},
    ): PeriodSelectionController = PeriodSelectionController(
        savedStateHandle = savedStateHandle,
        userPreferencesRepository = prefsRepo,
        scope = scope,
        initialAvailableYears = initialAvailableYears,
        getStartMonthForYear = startMonthForYear,
        onAvailableYearsChanged = onAvailableYearsChanged,
        currentDateProvider = { today },
    )

    @Test
    fun `cold app launch opens on current calendar year and month even when DataStore has prior selection`() = runTest(UnconfinedTestDispatcher()) {
        val prefsRepo = FakeUserPreferencesRepository(
            initial = PeriodPreferences(
                lastSelectedYear = 2027,
                lastSelectedMonth = 4,
                lastVisitedMonthByYear = mapOf(2026 to 9, 2027 to 4),
            )
        )
        val savedStateHandle = SavedStateHandle()

        val controller = createController(
            scope = backgroundScope,
            prefsRepo = prefsRepo,
            savedStateHandle = savedStateHandle,
            today = LocalDate.of(2026, 12, 8),
        )
        advanceUntilIdle()

        assertEquals(2026, controller.selectedYear.value)
        assertEquals(12, controller.selectedMonth.value)
        assertEquals(2026, savedStateHandle.get<Int>(PeriodSelectionController.KEY_SELECTED_YEAR))
        assertEquals(12, savedStateHandle.get<Int>(PeriodSelectionController.KEY_SELECTED_MONTH))
        // Prior visited month for 2027 must remain preserved in DataStore
        assertEquals(4, prefsRepo.current.lastVisitedMonthByYear[2027])
        assertEquals(12, prefsRepo.current.lastVisitedMonthByYear[2026])
    }

    @Test
    fun `switching to an unvisited year falls back to January or first available month`() = runTest {
        val prefsRepo = FakeUserPreferencesRepository()
        val controller = createController(
            scope = backgroundScope,
            prefsRepo = prefsRepo,
            initialAvailableYears = listOf(2025, 2026, 2027),
            startMonthForYear = { year ->
                when (year) {
                    2025 -> 10
                    2026 -> 6
                    else -> 1
                }
            },
            today = LocalDate.of(2026, 12, 8),
        )
        advanceUntilIdle()

        // 2027 is a full year (startMonth = 1) -> falls back to January
        controller.selectYear(2027)
        advanceUntilIdle()
        assertEquals(2027, controller.selectedYear.value)
        assertEquals(1, controller.selectedMonth.value)

        // 2025 starts at October (startMonth = 10) -> falls back to first available month (10)
        controller.selectYear(2025)
        advanceUntilIdle()
        assertEquals(2025, controller.selectedYear.value)
        assertEquals(10, controller.selectedMonth.value)
    }

    @Test
    fun `switching years restores previously visited month from both in-session and DataStore history`() = runTest(UnconfinedTestDispatcher()) {
        val prefsRepo = FakeUserPreferencesRepository(
            initial = PeriodPreferences(
                lastSelectedYear = 2027,
                lastSelectedMonth = 5,
                lastVisitedMonthByYear = mapOf(2027 to 5),
            )
        )
        val controller = createController(
            scope = backgroundScope,
            prefsRepo = prefsRepo,
            initialAvailableYears = listOf(2026, 2027),
            today = LocalDate.of(2026, 12, 8),
        )
        advanceUntilIdle()

        // Select August in 2026
        controller.selectMonth(8)
        advanceUntilIdle()
        assertEquals(8, controller.selectedMonth.value)

        // Switch to 2027 -> restores May (5) persisted in DataStore from a prior session
        controller.selectYear(2027)
        advanceUntilIdle()
        assertEquals(2027, controller.selectedYear.value)
        assertEquals(5, controller.selectedMonth.value)

        // Move to March in 2027
        controller.selectMonth(3)
        advanceUntilIdle()
        assertEquals(3, controller.selectedMonth.value)

        // Switch back to 2026 -> restores August (8)
        controller.selectYear(2026)
        advanceUntilIdle()
        assertEquals(2026, controller.selectedYear.value)
        assertEquals(8, controller.selectedMonth.value)

        // Switch back to 2027 -> restores March (3)
        controller.selectYear(2027)
        advanceUntilIdle()
        assertEquals(2027, controller.selectedYear.value)
        assertEquals(3, controller.selectedMonth.value)
    }

    @Test
    fun `switching to a year whose remembered month is unavailable falls back to first available month`() = runTest {
        val prefsRepo = FakeUserPreferencesRepository(
            initial = PeriodPreferences(
                lastVisitedMonthByYear = mapOf(2026 to 2), // Feb is before startMonth = 6
            )
        )
        val controller = createController(
            scope = backgroundScope,
            prefsRepo = prefsRepo,
            initialAvailableYears = listOf(2026, 2027),
            startMonthForYear = { year -> if (year == 2026) 6 else 1 },
            today = LocalDate.of(2027, 3, 15),
        )
        advanceUntilIdle()

        controller.selectYear(2026)
        advanceUntilIdle()

        assertEquals(2026, controller.selectedYear.value)
        assertEquals(6, controller.selectedMonth.value)
    }

    @Test
    fun `process death restores active year and month from SavedStateHandle and retains DataStore year history`() = runTest(UnconfinedTestDispatcher()) {
        val prefsRepo = FakeUserPreferencesRepository()
        val savedStateHandle = SavedStateHandle()

        // Session before process death
        val firstController = createController(
            scope = backgroundScope,
            prefsRepo = prefsRepo,
            savedStateHandle = savedStateHandle,
            initialAvailableYears = listOf(2026, 2027),
            today = LocalDate.of(2026, 12, 8),
        )
        advanceUntilIdle()

        firstController.selectMonth(10) // 2026-10
        firstController.selectYear(2027)
        firstController.selectMonth(4) // 2027-04
        advanceUntilIdle()

        assertEquals(2027, savedStateHandle.get<Int>(PeriodSelectionController.KEY_SELECTED_YEAR))
        assertEquals(4, savedStateHandle.get<Int>(PeriodSelectionController.KEY_SELECTED_MONTH))

        // Recreate controller after process death with the restored SavedStateHandle
        val restoredHandle = SavedStateHandle(
            mapOf(
                PeriodSelectionController.KEY_SELECTED_YEAR to savedStateHandle.get<Int>(PeriodSelectionController.KEY_SELECTED_YEAR),
                PeriodSelectionController.KEY_SELECTED_MONTH to savedStateHandle.get<Int>(PeriodSelectionController.KEY_SELECTED_MONTH),
            )
        )
        val restoredController = createController(
            scope = backgroundScope,
            prefsRepo = prefsRepo,
            savedStateHandle = restoredHandle,
            initialAvailableYears = listOf(2026, 2027),
            today = LocalDate.of(2026, 12, 8),
        )
        advanceUntilIdle()

        // Must restore 2027-04 rather than resetting to current calendar 2026-12
        assertEquals(2027, restoredController.selectedYear.value)
        assertEquals(4, restoredController.selectedMonth.value)

        // Switching back to 2026 must still remember October (10) from DataStore
        restoredController.selectYear(2026)
        advanceUntilIdle()
        assertEquals(2026, restoredController.selectedYear.value)
        assertEquals(10, restoredController.selectedMonth.value)
    }

    @Test
    fun `deleting active year clears its stored history and falls back cleanly`() = runTest(UnconfinedTestDispatcher()) {
        val prefsRepo = FakeUserPreferencesRepository()
        val savedYears = mutableListOf<List<Int>>()
        val controller = createController(
            scope = backgroundScope,
            prefsRepo = prefsRepo,
            initialAvailableYears = listOf(2026, 2027),
            today = LocalDate.of(2026, 12, 8),
            onAvailableYearsChanged = { savedYears.add(it) },
        )
        advanceUntilIdle()

        controller.selectMonth(9) // 2026-09
        controller.selectYear(2027)
        controller.selectMonth(5) // 2027-05
        advanceUntilIdle()

        controller.onYearDeleted(2027)
        advanceUntilIdle()

        assertEquals(listOf(2026), controller.availableYears.value)
        assertEquals(2026, controller.selectedYear.value)
        assertEquals(9, controller.selectedMonth.value)
        assertNull(prefsRepo.current.lastVisitedMonthByYear[2027])
        assertEquals(9, prefsRepo.current.lastVisitedMonthByYear[2026])
    }

    @Test
    fun `DataStoreUserPreferencesRepository persists and clears period preferences on disk`() = runTest {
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
    fun `PeriodSelectionController integrates with real DataStore across cold restart`() = runTest(UnconfinedTestDispatcher()) {
        val dataStoreFile = File(tempFolder.newFolder("datastore_e2e"), "period_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dataStoreFile },
        )
        val repository = DataStoreUserPreferencesRepository(dataStore)

        // Session 1: user visits 2027-07 and closes the app
        val session1 = createController(
            scope = backgroundScope,
            prefsRepo = repository,
            savedStateHandle = SavedStateHandle(),
            initialAvailableYears = listOf(2026, 2027),
            today = LocalDate.of(2026, 12, 8),
        )
        session1.selectYear(2027)
        session1.selectMonth(7)
        advanceUntilIdle()

        // Session 2 (cold launch, empty SavedStateHandle): opens on current calendar 2026-12,
        // then switching to 2027 restores July (7) from real DataStore
        val session2 = createController(
            scope = backgroundScope,
            prefsRepo = repository,
            savedStateHandle = SavedStateHandle(),
            initialAvailableYears = listOf(2026, 2027),
            today = LocalDate.of(2026, 12, 8),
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
