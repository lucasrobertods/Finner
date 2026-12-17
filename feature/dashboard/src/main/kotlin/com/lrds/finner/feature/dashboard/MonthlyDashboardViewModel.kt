package com.lrds.finner.feature.dashboard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lrds.finner.core.domain.repository.FinanceRepository
import com.lrds.finner.core.domain.repository.HouseholdSessionRepository
import com.lrds.finner.core.domain.repository.PendingTransactionSuggestionRepository
import com.lrds.finner.core.domain.repository.UserPreferencesRepository
import com.lrds.finner.core.domain.usecase.DemoBudgetSeeder
import com.lrds.finner.core.domain.usecase.ObserveMonthlyDashboardUseCase
import com.lrds.finner.core.model.ActiveInstallmentItem
import com.lrds.finner.core.model.AuthFeedback
import com.lrds.finner.core.model.AutoLockTimeout
import com.lrds.finner.core.model.BankNotificationPreferences
import com.lrds.finner.core.model.BillingCycleMode
import com.lrds.finner.core.model.BillingCyclePreferences
import com.lrds.finner.core.model.BudgetBucket
import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.CloudSyncState
import com.lrds.finner.core.model.CurrencyCode
import com.lrds.finner.core.model.EnvelopeType
import com.lrds.finner.core.model.Goal
import com.lrds.finner.core.model.GoalPriority
import com.lrds.finner.core.model.GoogleIdTokenPayload
import com.lrds.finner.core.model.HouseholdAuthException
import com.lrds.finner.core.model.HouseholdSession
import com.lrds.finner.core.model.InstallmentContract
import com.lrds.finner.core.model.MonthlyDashboardData
import com.lrds.finner.core.model.PendingTransactionSuggestion
import com.lrds.finner.core.model.SecurityPreferences
import com.lrds.finner.core.model.Transaction
import com.lrds.finner.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val selectedYear: Int = LocalDate.now().year,
    val availableYears: List<Int> = listOf(LocalDate.now().year),
    val availableMonths: List<Int> = (LocalDate.now().monthValue..12).toList(),
    val selectedMonth: Int = LocalDate.now().monthValue,
    val selectedUserFilter: String? = null,
    val session: HouseholdSession = HouseholdSession(
        userId = "local",
        userDisplayName = "Member 1",
        householdId = HouseholdSession.DEFAULT_HOUSEHOLD_ID,
        householdName = HouseholdSession.DEFAULT_HOUSEHOLD_NAME,
    ),
    val authFeedback: AuthFeedback? = null,
    val cloudSyncState: CloudSyncState = CloudSyncState.LOCAL_ONLY_UNCONFIGURED,
    val hasDemoData: Boolean = false,
    val billingCyclePreferences: BillingCyclePreferences = BillingCyclePreferences(),
    val securityPreferences: SecurityPreferences = SecurityPreferences(),
    val bankNotificationPreferences: BankNotificationPreferences = BankNotificationPreferences(),
    val pendingSuggestions: List<PendingTransactionSuggestion> = emptyList(),
    val monthlyDataByMonth: Map<Int, MonthlyDashboardData> = emptyMap(),
    val categories: List<Category> = emptyList(),
    val bucketNames: List<String> = EnvelopeType.DEFAULT_BUCKET_NAMES,
    val goals: List<Goal> = emptyList(),
)

private data class FilterState(
    val year: Int,
    val availableYears: List<Int>,
    val month: Int,
    val userFilter: String?,
)

private data class DomainBundle(
    val monthsMap: Map<Int, MonthlyDashboardData>,
    val categories: List<Category>,
    val buckets: List<BudgetBucket>,
    val goals: List<Goal>,
    val pendingSuggestions: List<PendingTransactionSuggestion>,
)

private data class PreferencesBundle(
    val billingCycle: BillingCyclePreferences,
    val security: SecurityPreferences,
    val bankNotifications: BankNotificationPreferences,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
@Suppress("TooManyFunctions", "LargeClass")
class MonthlyDashboardViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val observeMonthlyDashboardUseCase: ObserveMonthlyDashboardUseCase,
    private val sessionRepository: HouseholdSessionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val pendingSuggestionRepository: PendingTransactionSuggestionRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val periodController = PeriodSelectionController(
        savedStateHandle = savedStateHandle,
        userPreferencesRepository = userPreferencesRepository,
        scope = viewModelScope,
        initialAvailableYears = sessionRepository.loadAvailableYears(),
        getStartMonthForYear = sessionRepository::getStartMonthForYear,
        onAvailableYearsChanged = sessionRepository::saveAvailableYears,
    )

    private val availableYears: StateFlow<List<Int>> = periodController.availableYears
    private val selectedYear: StateFlow<Int> = periodController.selectedYear
    private val selectedMonth: StateFlow<Int> = periodController.selectedMonth
    private val selectedUserFilter = MutableStateFlow<String?>(null)
    private val authFeedback = MutableStateFlow<AuthFeedback?>(null)
    private val installmentToggleController = InstallmentPaidToggleController(
        onSaveContract = repository::saveInstallmentContract,
    )

    val pendingInstallmentToggle: StateFlow<ActiveInstallmentItem?> =
        installmentToggleController.pendingConfirmation
    val installmentFeedbackEvents: Flow<InstallmentToggleFeedback> =
        installmentToggleController.feedbackEvents

    init {
        viewModelScope.launch {
            sessionRepository.session.collect { session ->
                repository.startRealtimeSync(session.householdId)
            }
        }
    }

    private val filterStateFlow = combine(
        selectedYear,
        availableYears,
        selectedMonth,
        selectedUserFilter,
    ) { year, years, month, userFilter ->
        FilterState(year, years, month, userFilter)
    }

    fun observeMonth(year: Int, month: Int): Flow<MonthlyDashboardData> =
        selectedUserFilter.flatMapLatest { userFilter ->
            observeMonthlyDashboardUseCase(year, month, userFilter)
        }

    private val allMonthsFlow = combine(selectedYear, selectedUserFilter) { year, userFilter ->
        year to userFilter
    }.flatMapLatest { (year, userFilter) ->
        val startMonth = sessionRepository.getStartMonthForYear(year)
        val monthFlows = (startMonth..12).map { month ->
            observeMonthlyDashboardUseCase(year, month, userFilter)
        }
        combine(monthFlows) { array ->
            array.associateBy { it.month }
        }
    }

    private val domainDataFlow = combine(
        allMonthsFlow,
        repository.observeCategories(),
        repository.observeBudgetBuckets(),
        repository.observeGoals(),
        pendingSuggestionRepository.observePendingSuggestions(),
    ) { monthsMap, categories, buckets, goals, suggestions ->
        DomainBundle(monthsMap, categories, buckets, goals, suggestions)
    }

    private val preferencesFlow = combine(
        userPreferencesRepository.billingCyclePreferences,
        userPreferencesRepository.securityPreferences,
        userPreferencesRepository.bankNotificationPreferences,
    ) { billingCycle, security, bankNotifications ->
        PreferencesBundle(billingCycle, security, bankNotifications)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        filterStateFlow,
        sessionRepository.session,
        authFeedback,
        domainDataFlow,
        preferencesFlow,
    ) { filter, session, feedback, bundle, prefs ->
        val mergedBucketNames = buildList {
            addAll(EnvelopeType.DEFAULT_BUCKET_NAMES)
            bundle.buckets.forEach { b ->
                if (b.bucketName.isNotBlank() && none { it.equals(b.bucketName, ignoreCase = true) }) {
                    add(b.bucketName)
                }
            }
            bundle.categories.forEach { cat ->
                val env = cat.envelopeName?.trim()
                if (cat.type != TransactionType.INCOME && !env.isNullOrEmpty() &&
                    none { it.equals(env, ignoreCase = true) }
                ) {
                    add(env)
                }
            }
            bundle.goals.forEach { goal ->
                val env = goal.bucketName?.trim()
                if (!env.isNullOrEmpty() && none { it.equals(env, ignoreCase = true) }) {
                    add(env)
                }
            }
        }
        val startMonth = sessionRepository.getStartMonthForYear(filter.year)
        val availableMonths = (startMonth..12).toList()
        val safeSelectedMonth = if (filter.month in availableMonths) filter.month else startMonth

        val hasDemoData = bundle.categories.any { it.id.startsWith(DemoBudgetSeeder.DEMO_ID_PREFIX) } ||
            bundle.goals.any { it.id.startsWith(DemoBudgetSeeder.DEMO_ID_PREFIX) }

        DashboardUiState(
            selectedYear = filter.year,
            availableYears = filter.availableYears,
            availableMonths = availableMonths,
            selectedMonth = safeSelectedMonth,
            selectedUserFilter = filter.userFilter,
            session = session,
            authFeedback = feedback,
            cloudSyncState = repository.cloudSyncState,
            hasDemoData = hasDemoData,
            billingCyclePreferences = prefs.billingCycle,
            securityPreferences = prefs.security,
            bankNotificationPreferences = prefs.bankNotifications,
            pendingSuggestions = bundle.pendingSuggestions,
            monthlyDataByMonth = bundle.monthsMap,
            categories = bundle.categories,
            bucketNames = mergedBucketNames,
            goals = bundle.goals,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(
            selectedYear = selectedYear.value,
            availableYears = availableYears.value,
            availableMonths = (sessionRepository.getStartMonthForYear(selectedYear.value)..12).toList(),
            selectedMonth = selectedMonth.value.coerceAtLeast(
                sessionRepository.getStartMonthForYear(selectedYear.value),
            ),
            session = sessionRepository.session.value,
            cloudSyncState = repository.cloudSyncState,
        ),
    )

    fun selectYear(year: Int) {
        periodController.selectYear(year)
    }

    fun addNextYear() {
        val sourceYear = availableYears.value.maxOrNull() ?: selectedYear.value
        val nextYear = sourceYear + 1
        periodController.addYear(nextYear)
        viewModelScope.launch {
            repository.initializeYearFromPreviousDecember(
                sourceYear = sourceYear,
                targetYear = nextYear,
            )
            periodController.selectPeriod(year = nextYear, month = 1)
        }
    }

    fun deleteYear(year: Int) {
        viewModelScope.launch {
            repository.deleteYear(year)
            periodController.onYearDeleted(year)
        }
    }

    fun selectMonth(month: Int) {
        periodController.selectMonth(month)
    }

    fun selectUserFilter(userId: String?) {
        selectedUserFilter.value = userId
    }

    fun updateProfileAndWorkspace(
        displayName: String,
        householdId: String,
        householdName: String,
    ) {
        sessionRepository.updateProfileAndWorkspace(displayName, householdId, householdName)
        authFeedback.value = null
    }

    fun signInWithEmail(
        email: String,
        password: String,
        displayName: String,
        householdId: String,
    ) {
        viewModelScope.launch {
            val result = sessionRepository.signInOrRegisterWithEmail(
                email = email,
                password = password,
                displayName = displayName,
                householdId = householdId,
            )
            authFeedback.value = result.fold(
                onSuccess = { AuthFeedback.SignedInWithEmail(it.userEmail ?: email) },
                onFailure = { error ->
                    if (error is HouseholdAuthException) {
                        AuthFeedback.KnownFailure(error.reason)
                    } else {
                        AuthFeedback.EmailAuthFailed(error.message)
                    }
                },
            )
        }
    }

    fun signInWithGoogle(
        webClientId: String?,
        displayName: String,
        householdId: String,
        fetchGoogleIdToken: suspend (webClientId: String) -> Result<GoogleIdTokenPayload>,
    ) {
        viewModelScope.launch {
            val result = sessionRepository.signInWithGoogle(
                customWebClientId = webClientId,
                displayName = displayName,
                householdId = householdId,
                fetchGoogleIdToken = fetchGoogleIdToken,
            )
            authFeedback.value = result.fold(
                onSuccess = { AuthFeedback.SignedInWithGoogle(it.userEmail ?: it.userDisplayName) },
                onFailure = { error ->
                    if (error is HouseholdAuthException) {
                        AuthFeedback.KnownFailure(error.reason)
                    } else {
                        AuthFeedback.GoogleSignInFailed(error.message)
                    }
                },
            )
        }
    }

    fun signOut() {
        sessionRepository.signOut()
        authFeedback.value = AuthFeedback.SignedOut
    }

    fun getConfiguredWebClientId(): String? = sessionRepository.getConfiguredWebClientId()

    fun clearAuthFeedback() {
        authFeedback.value = null
    }

    fun updateExchangeRate(month: Int, newRate: Double, year: Int = selectedYear.value) {
        if (newRate <= 0.0) return
        viewModelScope.launch {
            repository.updateExchangeRate(
                year = year,
                month = month,
                eurToBrlRate = newRate,
                userId = sessionRepository.session.value.userId,
            )
        }
    }

    fun addSingleTransaction(
        existingTransaction: Transaction? = null,
        description: String,
        amountCents: Long,
        currency: CurrencyCode,
        month: Int,
        categoryId: String?,
        type: TransactionType,
        userId: String,
        userDisplayName: String,
        applyToSubsequentMonths: Boolean = false,
        year: Int = selectedYear.value,
    ) {
        viewModelScope.launch {
            val today = LocalDate.now()
            val safeDay = (existingTransaction?.date?.dayOfMonth ?: today.dayOfMonth)
                .coerceAtMost(MAX_SAFE_DAY_OF_MONTH)
            val date = LocalDate.of(year, month, safeDay)
            val model = if (existingTransaction != null) {
                existingTransaction.copy(
                    description = description,
                    amountCents = amountCents,
                    currency = currency,
                    date = date,
                    year = year,
                    month = month,
                    categoryId = categoryId,
                    type = type,
                    userId = userId,
                    userDisplayName = userDisplayName,
                )
            } else {
                Transaction(
                    description = description,
                    amountCents = amountCents,
                    currency = currency,
                    date = date,
                    categoryId = categoryId,
                    type = type,
                    userId = userId,
                    userDisplayName = userDisplayName,
                )
            }
            repository.saveTransaction(
                transaction = model,
                applyToSubsequentMonths = applyToSubsequentMonths,
                originalTransactionForSeriesMatch = existingTransaction,
            )
        }
    }

    fun addInstallmentContract(
        description: String,
        monthlyAmountCents: Long,
        currency: CurrencyCode,
        startMonth: Int,
        initialInstallmentNumber: Int,
        totalInstallments: Int,
        categoryId: String?,
        type: TransactionType,
        userId: String,
        userDisplayName: String,
        existingContract: InstallmentContract? = null,
        startYear: Int = selectedYear.value,
    ) {
        viewModelScope.launch {
            val coercedInitial = initialInstallmentNumber.coerceAtLeast(1)
            val coercedTotal = totalInstallments.coerceAtLeast(coercedInitial)
            val model = if (existingContract != null) {
                existingContract.copy(
                    description = description,
                    monthlyAmountCents = monthlyAmountCents,
                    currency = currency,
                    initialInstallmentNumber = coercedInitial,
                    totalInstallments = coercedTotal,
                    categoryId = categoryId,
                    type = type,
                    userId = userId,
                    userDisplayName = userDisplayName,
                    updatedAtEpochMillis = System.currentTimeMillis(),
                )
            } else {
                InstallmentContract(
                    description = description,
                    monthlyAmountCents = monthlyAmountCents,
                    currency = currency,
                    startYear = startYear,
                    startMonth = startMonth,
                    initialInstallmentNumber = coercedInitial,
                    totalInstallments = coercedTotal,
                    categoryId = categoryId,
                    type = type,
                    userId = userId,
                    userDisplayName = userDisplayName,
                )
            }
            repository.saveInstallmentContract(model)
        }
    }

    fun deleteTransaction(id: String, deleteFromAllMonthsAndYears: Boolean = false) {
        viewModelScope.launch {
            repository.deleteTransaction(id, applyToSubsequentMonths = deleteFromAllMonthsAndYears)
        }
    }

    fun deleteInstallmentContract(id: String) {
        viewModelScope.launch {
            repository.deleteInstallmentContract(id)
        }
    }

    fun requestToggleInstallmentPaid(
        item: ActiveInstallmentItem,
        hasInflowForTargetMonth: Boolean? = null,
        today: LocalDate = LocalDate.now(),
    ) {
        val state = uiState.value
        val resolvedHasInflow = hasInflowForTargetMonth
            ?: (state.monthlyDataByMonth[item.projection.targetMonth]
                ?.takeIf { it.year == item.projection.targetYear }
                ?.hasInflowEntries == true)
        installmentToggleController.requestToggle(
            item = item,
            today = today,
            billingCyclePreferences = state.billingCyclePreferences,
            hasInflowForTargetMonth = resolvedHasInflow,
        )
    }

    fun dismissInstallmentToggleConfirmation() {
        installmentToggleController.dismissConfirmation()
    }

    fun confirmToggleInstallmentPaid(today: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            installmentToggleController.confirmToggle(
                today = today,
                billingCyclePreferences = uiState.value.billingCyclePreferences,
            )
        }
    }

    fun toggleInstallmentPaid(
        item: ActiveInstallmentItem,
        hasInflowForTargetMonth: Boolean? = null,
        today: LocalDate = LocalDate.now(),
    ) {
        val state = uiState.value
        val resolvedHasInflow = hasInflowForTargetMonth
            ?: (state.monthlyDataByMonth[item.projection.targetMonth]
                ?.takeIf { it.year == item.projection.targetYear }
                ?.hasInflowEntries == true)
        viewModelScope.launch {
            installmentToggleController.toggleDirectly(
                item = item,
                today = today,
                billingCyclePreferences = state.billingCyclePreferences,
                hasInflowForTargetMonth = resolvedHasInflow,
            )
        }
    }

    fun saveCategory(
        existingCategory: Category?,
        month: Int,
        name: String,
        type: TransactionType,
        envelopeName: String?,
        plannedAmountCents: Long,
        plannedPercentage: Double? = null,
        currency: CurrencyCode,
        applyToSubsequentMonths: Boolean,
        year: Int = selectedYear.value,
    ) {
        viewModelScope.launch {
            val resolvedEnvelope = if (type == TransactionType.INCOME) null else (envelopeName ?: "Bills")
            val normalizedPercentage = if (type == TransactionType.INCOME) null else plannedPercentage
            if (!resolvedEnvelope.isNullOrBlank()) {
                repository.saveBudgetBucket(resolvedEnvelope)
            }
            val model = if (existingCategory != null) {
                existingCategory.copy(
                    year = year,
                    month = month,
                    name = name,
                    type = type,
                    envelopeName = resolvedEnvelope,
                    plannedAmountCents = plannedAmountCents,
                    plannedPercentage = normalizedPercentage,
                    currency = currency,
                )
            } else {
                val newId = UUID.randomUUID().toString()
                Category(
                    id = newId,
                    seriesId = newId,
                    year = year,
                    month = month,
                    name = name,
                    type = type,
                    envelopeName = resolvedEnvelope,
                    plannedAmountCents = plannedAmountCents,
                    plannedPercentage = normalizedPercentage,
                    currency = currency,
                )
            }
            repository.saveCategory(model, applyToSubsequentMonths = applyToSubsequentMonths)
        }
    }

    fun addBudgetBucket(bucketName: String) {
        viewModelScope.launch {
            repository.saveBudgetBucket(bucketName)
        }
    }

    fun deleteCategory(id: String, deleteFromAllMonthsAndYears: Boolean = false) {
        viewModelScope.launch {
            repository.deleteCategory(id, applyToSubsequentMonths = deleteFromAllMonthsAndYears)
        }
    }

    fun saveGoal(
        existingGoal: Goal? = null,
        title: String,
        targetAmountCents: Long,
        currentSavedCents: Long,
        currency: CurrencyCode,
        priority: GoalPriority,
        bucketName: String?,
        notes: String,
    ) {
        viewModelScope.launch {
            val cleanBucket = bucketName?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanBucket != null) {
                repository.saveBudgetBucket(cleanBucket)
            }
            val model = if (existingGoal != null) {
                existingGoal.copy(
                    title = title,
                    targetAmountCents = targetAmountCents,
                    currentSavedCents = currentSavedCents,
                    currency = currency,
                    priority = priority,
                    bucketName = cleanBucket,
                    notes = notes,
                )
            } else {
                Goal(
                    title = title,
                    targetAmountCents = targetAmountCents,
                    currentSavedCents = currentSavedCents,
                    currency = currency,
                    priority = priority,
                    bucketName = cleanBucket,
                    notes = notes,
                )
            }
            repository.saveGoal(model)
        }
    }

    fun deleteGoal(id: String) {
        viewModelScope.launch {
            repository.deleteGoal(id)
        }
    }

    fun loadSampleBudget() {
        val currentSession = sessionRepository.session.value
        viewModelScope.launch {
            repository.seedDemoBudget(
                year = selectedYear.value,
                month = selectedMonth.value,
                userId = currentSession.userId,
                userDisplayName = currentSession.userDisplayName,
            )
        }
    }

    fun clearSampleBudget() {
        viewModelScope.launch {
            repository.clearDemoBudget()
        }
    }

    fun setBillingCycleMode(mode: BillingCycleMode) {
        viewModelScope.launch {
            userPreferencesRepository.setBillingCycleMode(mode)
        }
    }

    fun setMonthStartDay(day: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setMonthStartDay(day)
        }
    }

    fun setShiftEarlierOnWeekends(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setShiftEarlierOnWeekends(enabled)
        }
    }

    fun setCustomBillingCycleRange(startDate: LocalDate, endDate: LocalDate) {
        viewModelScope.launch {
            userPreferencesRepository.setCustomBillingCycleRange(startDate, endDate)
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setBiometricLockEnabled(enabled)
        }
    }

    fun setHideBalancesInRecents(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setHideBalancesInRecents(enabled)
        }
    }

    fun setHideBalancesOnDashboard(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setHideBalancesOnDashboard(enabled)
        }
    }

    fun toggleHideBalancesOnDashboard() {
        val next = !uiState.value.securityPreferences.hideBalancesOnDashboard
        setHideBalancesOnDashboard(next)
    }

    fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        viewModelScope.launch {
            userPreferencesRepository.setAutoLockTimeout(timeout)
        }
    }

    fun setBankNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setBankNotificationsEnabled(enabled)
        }
    }

    fun setBankAppAllowed(packageName: String, allowed: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setBankAppAllowed(packageName, allowed)
        }
    }

    fun setShowActionableSuggestionNotification(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setShowActionableSuggestionNotification(enabled)
        }
    }

    fun dismissPendingSuggestion(id: String) {
        viewModelScope.launch {
            pendingSuggestionRepository.dismiss(id)
        }
    }

    fun clearAllPendingSuggestions() {
        viewModelScope.launch {
            pendingSuggestionRepository.clearAll()
        }
    }

    @Suppress("LongParameterList")
    fun approvePendingSuggestion(
        suggestionId: String,
        description: String,
        amountCents: Long,
        currency: CurrencyCode,
        month: Int,
        categoryId: String?,
        type: TransactionType,
        userId: String,
        userDisplayName: String,
        applyToSubsequentMonths: Boolean = false,
        year: Int = selectedYear.value,
    ) {
        viewModelScope.launch {
            val date = LocalDate.of(
                year,
                month,
                LocalDate.now().dayOfMonth.coerceAtMost(MAX_SAFE_DAY_OF_MONTH),
            )
            repository.saveTransaction(
                transaction = Transaction(
                    description = description,
                    amountCents = amountCents,
                    currency = currency,
                    date = date,
                    year = year,
                    month = month,
                    categoryId = categoryId,
                    type = type,
                    userId = userId,
                    userDisplayName = userDisplayName,
                ),
                applyToSubsequentMonths = applyToSubsequentMonths,
            )
            pendingSuggestionRepository.dismiss(suggestionId)
        }
    }

    private companion object {
        const val MAX_SAFE_DAY_OF_MONTH = 28
    }
}
