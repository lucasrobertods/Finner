package com.lrds.finner.feature.dashboard

import androidx.lifecycle.SavedStateHandle
import com.lrds.finner.core.domain.repository.UserPreferencesRepository
import com.lrds.finner.core.model.AutoLockTimeout
import com.lrds.finner.core.model.BankNotificationPreferences
import com.lrds.finner.core.model.BillingCycleMode
import com.lrds.finner.core.model.BillingCyclePreferences
import com.lrds.finner.core.model.PeriodPreferences
import com.lrds.finner.core.model.SecurityPreferences
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PeriodSelectionControllerTest {

    private class FakeUserPreferencesRepository(
        initial: PeriodPreferences = PeriodPreferences(),
        initialBillingCycle: BillingCyclePreferences = BillingCyclePreferences(),
        initialSecurity: SecurityPreferences = SecurityPreferences(),
    ) : UserPreferencesRepository {
        private val state = MutableStateFlow(initial)
        private val billingCycleState = MutableStateFlow(initialBillingCycle)
        private val securityState = MutableStateFlow(initialSecurity)
        private val bankNotifState = MutableStateFlow(BankNotificationPreferences())
        override val periodPreferences: Flow<PeriodPreferences> = state.asStateFlow()
        override val billingCyclePreferences: Flow<BillingCyclePreferences> = billingCycleState.asStateFlow()
        override val securityPreferences: Flow<SecurityPreferences> = securityState.asStateFlow()
        override val bankNotificationPreferences: Flow<BankNotificationPreferences> = bankNotifState.asStateFlow()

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

        override suspend fun setBillingCycleMode(mode: BillingCycleMode) {
            billingCycleState.value = billingCycleState.value.copy(mode = mode)
        }

        override suspend fun setMonthStartDay(day: Int) {
            billingCycleState.value = billingCycleState.value.copy(
                monthStartDay = day.coerceIn(
                    BillingCyclePreferences.MIN_MONTH_START_DAY,
                    BillingCyclePreferences.MAX_MONTH_START_DAY,
                ),
            )
        }

        override suspend fun setShiftEarlierOnWeekends(enabled: Boolean) {
            billingCycleState.value = billingCycleState.value.copy(shiftEarlierOnWeekends = enabled)
        }

        override suspend fun setCustomBillingCycleRange(startDate: LocalDate, endDate: LocalDate) {
            val safeEnd = if (endDate.isBefore(startDate)) startDate else endDate
            billingCycleState.value = billingCycleState.value.copy(
                mode = BillingCycleMode.CUSTOM_RANGE,
                customStartDateEpochDay = startDate.toEpochDay(),
                customEndDateEpochDay = safeEnd.toEpochDay(),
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

        override suspend fun setBankNotificationsEnabled(enabled: Boolean) {
            bankNotifState.value = bankNotifState.value.copy(enabled = enabled)
        }

        override suspend fun setBankAppAllowed(packageName: String, allowed: Boolean) {
            val next = bankNotifState.value.allowedPackages.toMutableSet()
            if (allowed) next.add(packageName) else next.remove(packageName)
            bankNotifState.value = bankNotifState.value.copy(allowedPackages = next)
        }

        override suspend fun setShowActionableSuggestionNotification(enabled: Boolean) {
            bankNotifState.value = bankNotifState.value.copy(showActionableNotification = enabled)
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
    fun `cold app launch opens on current calendar year and month even when preferences have prior selection`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefsRepo = FakeUserPreferencesRepository(
                initial = PeriodPreferences(
                    lastSelectedYear = 2027,
                    lastSelectedMonth = 4,
                    lastVisitedMonthByYear = mapOf(2026 to 9, 2027 to 4),
                ),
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

        controller.selectYear(2027)
        advanceUntilIdle()
        assertEquals(2027, controller.selectedYear.value)
        assertEquals(1, controller.selectedMonth.value)

        controller.selectYear(2025)
        advanceUntilIdle()
        assertEquals(2025, controller.selectedYear.value)
        assertEquals(10, controller.selectedMonth.value)
    }

    @Test
    fun `switching years restores previously visited month from both in-session and repository history`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefsRepo = FakeUserPreferencesRepository(
                initial = PeriodPreferences(
                    lastSelectedYear = 2027,
                    lastSelectedMonth = 5,
                    lastVisitedMonthByYear = mapOf(2027 to 5),
                ),
            )
            val controller = createController(
                scope = backgroundScope,
                prefsRepo = prefsRepo,
                initialAvailableYears = listOf(2026, 2027),
                today = LocalDate.of(2026, 12, 8),
            )
            advanceUntilIdle()

            controller.selectMonth(8)
            advanceUntilIdle()
            assertEquals(8, controller.selectedMonth.value)

            controller.selectYear(2027)
            advanceUntilIdle()
            assertEquals(2027, controller.selectedYear.value)
            assertEquals(5, controller.selectedMonth.value)

            controller.selectMonth(3)
            advanceUntilIdle()
            assertEquals(3, controller.selectedMonth.value)

            controller.selectYear(2026)
            advanceUntilIdle()
            assertEquals(2026, controller.selectedYear.value)
            assertEquals(8, controller.selectedMonth.value)

            controller.selectYear(2027)
            advanceUntilIdle()
            assertEquals(2027, controller.selectedYear.value)
            assertEquals(3, controller.selectedMonth.value)
        }

    @Test
    fun `switching to a year whose remembered month is unavailable falls back to first available month`() = runTest {
        val prefsRepo = FakeUserPreferencesRepository(
            initial = PeriodPreferences(
                lastVisitedMonthByYear = mapOf(2026 to 2),
            ),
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
    fun `process death restores active year and month from SavedStateHandle and retains year history`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefsRepo = FakeUserPreferencesRepository()
            val savedStateHandle = SavedStateHandle()

            val firstController = createController(
                scope = backgroundScope,
                prefsRepo = prefsRepo,
                savedStateHandle = savedStateHandle,
                initialAvailableYears = listOf(2026, 2027),
                today = LocalDate.of(2026, 12, 8),
            )
            advanceUntilIdle()

            firstController.selectMonth(10)
            firstController.selectYear(2027)
            firstController.selectMonth(4)
            advanceUntilIdle()

            assertEquals(2027, savedStateHandle.get<Int>(PeriodSelectionController.KEY_SELECTED_YEAR))
            assertEquals(4, savedStateHandle.get<Int>(PeriodSelectionController.KEY_SELECTED_MONTH))

            val restoredHandle = SavedStateHandle(
                mapOf(
                    PeriodSelectionController.KEY_SELECTED_YEAR to savedStateHandle.get<Int>(PeriodSelectionController.KEY_SELECTED_YEAR),
                    PeriodSelectionController.KEY_SELECTED_MONTH to savedStateHandle.get<Int>(PeriodSelectionController.KEY_SELECTED_MONTH),
                ),
            )
            val restoredController = createController(
                scope = backgroundScope,
                prefsRepo = prefsRepo,
                savedStateHandle = restoredHandle,
                initialAvailableYears = listOf(2026, 2027),
                today = LocalDate.of(2026, 12, 8),
            )
            advanceUntilIdle()

            assertEquals(2027, restoredController.selectedYear.value)
            assertEquals(4, restoredController.selectedMonth.value)

            restoredController.selectYear(2026)
            advanceUntilIdle()
            assertEquals(2026, restoredController.selectedYear.value)
            assertEquals(10, restoredController.selectedMonth.value)
        }

    @Test
    fun `deleting active year clears its stored history and falls back cleanly`() =
        runTest(UnconfinedTestDispatcher()) {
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

            controller.selectMonth(9)
            controller.selectYear(2027)
            controller.selectMonth(5)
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
    fun `cold app launch resolves active billing month using month start day and weekend shift`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefsRepo = FakeUserPreferencesRepository(
                initialBillingCycle = BillingCyclePreferences(
                    monthStartDay = 25,
                    shiftEarlierOnWeekends = true,
                ),
            )
            // Jan 23, 2026 is Friday before Sun Jan 25 -> effective billing month is Feb 2026
            val controller = createController(
                scope = backgroundScope,
                prefsRepo = prefsRepo,
                initialAvailableYears = listOf(2026, 2027),
                startMonthForYear = { 1 },
                today = LocalDate.of(2026, 1, 23),
            )
            advanceUntilIdle()

            assertEquals(2026, controller.selectedYear.value)
            assertEquals(2, controller.selectedMonth.value)
        }

    @Test
    fun `cold app launch rolls December 25 into January of next year when configured`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefsRepo = FakeUserPreferencesRepository(
                initialBillingCycle = BillingCyclePreferences(
                    monthStartDay = 25,
                    shiftEarlierOnWeekends = false,
                ),
            )
            val savedYears = mutableListOf<List<Int>>()
            val controller = createController(
                scope = backgroundScope,
                prefsRepo = prefsRepo,
                initialAvailableYears = listOf(2026),
                startMonthForYear = { 1 },
                today = LocalDate.of(2026, 12, 25),
                onAvailableYearsChanged = { savedYears.add(it) },
            )
            advanceUntilIdle()

            assertEquals(2027, controller.selectedYear.value)
            assertEquals(1, controller.selectedMonth.value)
            assertEquals(listOf(2026, 2027), controller.availableYears.value)
        }

    @Test
    fun `cold app launch resolves custom start and end range (Dec 17 - Jan 24) to January next year`() =
        runTest(UnconfinedTestDispatcher()) {
            val prefsRepo = FakeUserPreferencesRepository(
                initialBillingCycle = BillingCyclePreferences(
                    mode = BillingCycleMode.CUSTOM_RANGE,
                    monthStartDay = 25,
                    customStartDateEpochDay = LocalDate.of(2026, 12, 17).toEpochDay(),
                    customEndDateEpochDay = LocalDate.of(2027, 1, 24).toEpochDay(),
                ),
            )
            val controller = createController(
                scope = backgroundScope,
                prefsRepo = prefsRepo,
                initialAvailableYears = listOf(2026, 2027),
                startMonthForYear = { 1 },
                today = LocalDate.of(2026, 12, 17),
            )
            advanceUntilIdle()

            assertEquals(2027, controller.selectedYear.value)
            assertEquals(1, controller.selectedMonth.value)
        }
}
