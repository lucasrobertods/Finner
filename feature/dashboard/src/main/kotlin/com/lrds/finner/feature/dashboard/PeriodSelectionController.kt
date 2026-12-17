package com.lrds.finner.feature.dashboard

import androidx.lifecycle.SavedStateHandle
import com.lrds.finner.core.domain.repository.UserPreferencesRepository
import com.lrds.finner.core.model.BillingCycleCalculator
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PeriodSelectionController(
    private val savedStateHandle: SavedStateHandle,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val scope: CoroutineScope,
    initialAvailableYears: List<Int>,
    private val getStartMonthForYear: (Int) -> Int,
    private val onAvailableYearsChanged: (List<Int>) -> Unit,
    private val currentDateProvider: () -> LocalDate = { LocalDate.now() },
) {
    private val _availableYears = MutableStateFlow(initialAvailableYears.distinct().sorted())
    val availableYears: StateFlow<List<Int>> = _availableYears.asStateFlow()

    private val _selectedYear: MutableStateFlow<Int>
    val selectedYear: StateFlow<Int>

    private val _selectedMonth: MutableStateFlow<Int>
    val selectedMonth: StateFlow<Int>

    private val inSessionVisitedMonthByYear = mutableMapOf<Int, Int>()
    private var persistedVisitedMonthByYear: Map<Int, Int> = emptyMap()
    private var hasUserManuallySelectedPeriod = false

    init {
        val today = currentDateProvider()
        val savedYear = savedStateHandle.get<Int>(KEY_SELECTED_YEAR)
        val savedMonth = savedStateHandle.get<Int>(KEY_SELECTED_MONTH)
        val isRestoredFromSavedState = savedYear != null

        val initialYear = if (isRestoredFromSavedState) {
            if (savedYear in _availableYears.value) savedYear else today.year
        } else {
            today.year
        }

        if (initialYear !in _availableYears.value) {
            val updatedYears = (_availableYears.value + initialYear).distinct().sorted()
            _availableYears.value = updatedYears
            onAvailableYearsChanged(updatedYears)
        }

        val startMonth = getStartMonthForYear(initialYear).coerceIn(1, DECEMBER_MONTH)
        val initialMonth = if (isRestoredFromSavedState && savedMonth != null) {
            savedMonth.coerceIn(startMonth, DECEMBER_MONTH)
        } else {
            today.monthValue.coerceIn(startMonth, DECEMBER_MONTH)
        }

        _selectedYear = MutableStateFlow(initialYear)
        selectedYear = _selectedYear.asStateFlow()

        _selectedMonth = MutableStateFlow(initialMonth)
        selectedMonth = _selectedMonth.asStateFlow()

        inSessionVisitedMonthByYear[initialYear] = initialMonth
        saveToSavedState(initialYear, initialMonth)

        if (!isRestoredFromSavedState) {
            persistSelection(initialYear, initialMonth)
        }

        scope.launch {
            userPreferencesRepository.periodPreferences.collect { prefs ->
                persistedVisitedMonthByYear = prefs.lastVisitedMonthByYear
            }
        }

        if (!isRestoredFromSavedState) {
            scope.launch {
                val billingPrefs = userPreferencesRepository.billingCyclePreferences.first()
                if (hasUserManuallySelectedPeriod) return@launch
                val activeCycle = BillingCycleCalculator.resolveActiveCycle(
                    today = currentDateProvider(),
                    preferences = billingPrefs,
                )
                if (activeCycle.year != _selectedYear.value || activeCycle.month != _selectedMonth.value) {
                    if (activeCycle.year !in _availableYears.value) {
                        val updatedYears = (_availableYears.value + activeCycle.year).distinct().sorted()
                        _availableYears.value = updatedYears
                        onAvailableYearsChanged(updatedYears)
                    }
                    val targetStartMonth = getStartMonthForYear(activeCycle.year).coerceIn(1, DECEMBER_MONTH)
                    val safeMonth = activeCycle.month.coerceIn(targetStartMonth, DECEMBER_MONTH)
                    applySelection(activeCycle.year, safeMonth)
                }
            }
        }
    }

    fun selectYear(targetYear: Int) {
        if (targetYear == _selectedYear.value) return
        hasUserManuallySelectedPeriod = true
        inSessionVisitedMonthByYear[_selectedYear.value] = _selectedMonth.value

        val startMonth = getStartMonthForYear(targetYear).coerceIn(1, DECEMBER_MONTH)
        val availableMonths = startMonth..DECEMBER_MONTH
        val rememberedMonth = lastVisitedMonthFor(targetYear)
        val targetMonth = if (rememberedMonth != null && rememberedMonth in availableMonths) {
            rememberedMonth
        } else {
            startMonth
        }

        applySelection(targetYear, targetMonth)
    }

    fun selectMonth(month: Int) {
        val year = _selectedYear.value
        val startMonth = getStartMonthForYear(year).coerceIn(1, DECEMBER_MONTH)
        if (month !in startMonth..DECEMBER_MONTH) return
        if (month == _selectedMonth.value && inSessionVisitedMonthByYear[year] == month) return
        hasUserManuallySelectedPeriod = true

        applySelection(year, month)
    }

    fun selectPeriod(year: Int, month: Int) {
        hasUserManuallySelectedPeriod = true
        if (year !in _availableYears.value) {
            addYear(year)
        }
        val startMonth = getStartMonthForYear(year).coerceIn(1, DECEMBER_MONTH)
        val safeMonth = month.coerceIn(startMonth, DECEMBER_MONTH)
        applySelection(year, safeMonth)
    }

    fun addYear(year: Int) {
        val updated = (_availableYears.value + year).distinct().sorted()
        _availableYears.value = updated
        onAvailableYearsChanged(updated)
    }

    fun onYearDeleted(deletedYear: Int) {
        val currentCalendarYear = currentDateProvider().year
        val remaining = _availableYears.value.filter { it != deletedYear }.sorted()
        val updated = if (remaining.isEmpty()) listOf(currentCalendarYear) else remaining
        _availableYears.value = updated
        onAvailableYearsChanged(updated)

        inSessionVisitedMonthByYear.remove(deletedYear)
        persistedVisitedMonthByYear = persistedVisitedMonthByYear - deletedYear
        scope.launch {
            userPreferencesRepository.clearVisitedMonthForYear(deletedYear)
        }

        val currentYear = _selectedYear.value
        if (currentYear == deletedYear || currentYear !in updated) {
            val nextSelectedYear = updated.last()
            val startMonth = getStartMonthForYear(nextSelectedYear).coerceIn(1, DECEMBER_MONTH)
            val rememberedMonth = lastVisitedMonthFor(nextSelectedYear)
            val nextMonth = if (rememberedMonth != null && rememberedMonth in startMonth..DECEMBER_MONTH) {
                rememberedMonth
            } else {
                startMonth
            }
            applySelection(nextSelectedYear, nextMonth)
        } else {
            val startMonth = getStartMonthForYear(currentYear).coerceIn(1, DECEMBER_MONTH)
            if (_selectedMonth.value < startMonth) {
                applySelection(currentYear, startMonth)
            }
        }
    }

    private fun lastVisitedMonthFor(year: Int): Int? =
        inSessionVisitedMonthByYear[year] ?: persistedVisitedMonthByYear[year]

    private fun applySelection(year: Int, month: Int) {
        _selectedYear.value = year
        _selectedMonth.value = month
        inSessionVisitedMonthByYear[year] = month
        saveToSavedState(year, month)
        persistSelection(year, month)
    }

    private fun saveToSavedState(year: Int, month: Int) {
        savedStateHandle[KEY_SELECTED_YEAR] = year
        savedStateHandle[KEY_SELECTED_MONTH] = month
    }

    private fun persistSelection(year: Int, month: Int) {
        scope.launch {
            userPreferencesRepository.saveSelectedPeriod(year, month)
        }
    }

    companion object {
        const val KEY_SELECTED_YEAR = "dashboard_selected_year"
        const val KEY_SELECTED_MONTH = "dashboard_selected_month"
        private const val DECEMBER_MONTH = 12
    }
}
