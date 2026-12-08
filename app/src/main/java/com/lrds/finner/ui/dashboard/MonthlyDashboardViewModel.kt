package com.lrds.finner.ui.dashboard

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lrds.finner.core.model.AuthFailureReason
import com.lrds.finner.core.model.HouseholdAuthException
import com.lrds.finner.core.model.HouseholdAuthManager
import com.lrds.finner.core.model.HouseholdSession
import com.lrds.finner.core.security.AutoLockTimeout
import com.lrds.finner.core.security.SecurityPreferences
import com.lrds.finner.data.local.DemoBudgetSeeder
import com.lrds.finner.data.local.entity.BudgetBucketEntity
import com.lrds.finner.data.local.entity.CategoryEntity
import com.lrds.finner.data.local.entity.CurrencyCode
import com.lrds.finner.data.local.entity.EnvelopeType
import com.lrds.finner.data.local.entity.GoalEntity
import com.lrds.finner.data.local.entity.GoalPriority
import com.lrds.finner.data.local.entity.InstallmentContractEntity
import com.lrds.finner.data.local.entity.TransactionEntity
import com.lrds.finner.data.local.entity.TransactionType
import com.lrds.finner.data.remote.CloudSyncState
import com.lrds.finner.data.repository.FinanceRepository
import com.lrds.finner.data.repository.UserPreferencesRepository
import com.lrds.finner.domain.model.ActiveInstallmentItem
import com.lrds.finner.domain.model.MonthlyDashboardData
import com.lrds.finner.domain.usecase.ObserveMonthlyDashboardUseCase
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AuthFeedback {
    data class SignedInWithEmail(val email: String) : AuthFeedback
    data class EmailAuthFailed(val errorDetail: String? = null) : AuthFeedback
    data class SignedInWithGoogle(val identity: String) : AuthFeedback
    data class GoogleSignInFailed(val errorDetail: String? = null) : AuthFeedback
    data object SignedOut : AuthFeedback
    data class KnownFailure(val reason: AuthFailureReason) : AuthFeedback
}

data class DashboardUiState(
    val selectedYear: Int = LocalDate.now().year,
    val availableYears: List<Int> = listOf(LocalDate.now().year),
    val availableMonths: List<Int> = (LocalDate.now().monthValue..12).toList(),
    val selectedMonth: Int = LocalDate.now().monthValue,
    val selectedUserFilter: String? = null,
    val session: HouseholdSession = HouseholdSession(
        userId = "local",
        userDisplayName = "Member 1",
        householdId = HouseholdAuthManager.DEFAULT_HOUSEHOLD_ID,
        householdName = HouseholdAuthManager.DEFAULT_HOUSEHOLD_NAME
    ),
    val authFeedback: AuthFeedback? = null,
    val cloudSyncState: CloudSyncState = CloudSyncState.LOCAL_ONLY_UNCONFIGURED,
    val hasDemoData: Boolean = false,
    val securityPreferences: SecurityPreferences = SecurityPreferences(),
    val monthlyDataByMonth: Map<Int, MonthlyDashboardData> = emptyMap(),
    val categories: List<CategoryEntity> = emptyList(),
    val bucketNames: List<String> = EnvelopeType.DEFAULT_BUCKET_NAMES,
    val goals: List<GoalEntity> = emptyList()
)

private data class FilterState(
    val year: Int,
    val availableYears: List<Int>,
    val month: Int,
    val userFilter: String?
)

private data class DomainBundle(
    val monthsMap: Map<Int, MonthlyDashboardData>,
    val categories: List<CategoryEntity>,
    val buckets: List<BudgetBucketEntity>,
    val goals: List<GoalEntity>
)

@OptIn(ExperimentalCoroutinesApi::class)
class MonthlyDashboardViewModel(
    private val repository: FinanceRepository,
    private val observeMonthlyDashboardUseCase: ObserveMonthlyDashboardUseCase,
    private val authManager: HouseholdAuthManager,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val savedStateHandle: SavedStateHandle,
    private val currentDateProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private val periodController = PeriodSelectionController(
        savedStateHandle = savedStateHandle,
        userPreferencesRepository = userPreferencesRepository,
        scope = viewModelScope,
        initialAvailableYears = authManager.loadAvailableYears(),
        getStartMonthForYear = authManager::getStartMonthForYear,
        onAvailableYearsChanged = authManager::saveAvailableYears,
        currentDateProvider = currentDateProvider,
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
            authManager.session.collect { session ->
                repository.startRealtimeSync(session.householdId)
            }
        }
    }

    private val filterStateFlow = combine(
        selectedYear,
        availableYears,
        selectedMonth,
        selectedUserFilter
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
        val startMonth = authManager.getStartMonthForYear(year)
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
        repository.observeGoals()
    ) { monthsMap, categories, buckets, goals ->
        DomainBundle(monthsMap, categories, buckets, goals)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        filterStateFlow,
        authManager.session,
        authFeedback,
        domainDataFlow,
        userPreferencesRepository.securityPreferences,
    ) { filter, session, feedback, bundle, securityPrefs ->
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
        val startMonth = authManager.getStartMonthForYear(filter.year)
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
            securityPreferences = securityPrefs,
            monthlyDataByMonth = bundle.monthsMap,
            categories = bundle.categories,
            bucketNames = mergedBucketNames,
            goals = bundle.goals
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(
            selectedYear = selectedYear.value,
            availableYears = availableYears.value,
            availableMonths = (authManager.getStartMonthForYear(selectedYear.value)..12).toList(),
            selectedMonth = selectedMonth.value.coerceAtLeast(authManager.getStartMonthForYear(selectedYear.value)),
            session = authManager.session.value,
            cloudSyncState = repository.cloudSyncState
        )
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
                targetYear = nextYear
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
        householdName: String
    ) {
        authManager.updateProfileAndWorkspace(displayName, householdId, householdName)
        authFeedback.value = null
    }

    fun signInWithEmail(
        email: String,
        password: String,
        displayName: String,
        householdId: String
    ) {
        viewModelScope.launch {
            val result = authManager.signInOrRegisterWithEmail(
                email = email,
                password = password,
                displayName = displayName,
                householdId = householdId
            )
            authFeedback.value = result.fold(
                onSuccess = { AuthFeedback.SignedInWithEmail(it.userEmail ?: email) },
                onFailure = { error ->
                    if (error is HouseholdAuthException) {
                        AuthFeedback.KnownFailure(error.reason)
                    } else {
                        AuthFeedback.EmailAuthFailed(error.message)
                    }
                }
            )
        }
    }

    fun signInWithGoogle(
        activityContext: Context,
        webClientId: String?,
        displayName: String,
        householdId: String
    ) {
        viewModelScope.launch {
            val result = authManager.signInWithGoogle(
                activityContext = activityContext,
                customWebClientId = webClientId,
                displayName = displayName,
                householdId = householdId
            )
            authFeedback.value = result.fold(
                onSuccess = { AuthFeedback.SignedInWithGoogle(it.userEmail ?: it.userDisplayName) },
                onFailure = { error ->
                    if (error is HouseholdAuthException) {
                        AuthFeedback.KnownFailure(error.reason)
                    } else {
                        AuthFeedback.GoogleSignInFailed(error.message)
                    }
                }
            )
        }
    }

    fun signOut() {
        authManager.signOut()
        authFeedback.value = AuthFeedback.SignedOut
    }

    fun getConfiguredWebClientId(): String? = authManager.getConfiguredWebClientId()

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
                userId = authManager.session.value.userId
            )
        }
    }

    fun addSingleTransaction(
        existingTransaction: TransactionEntity? = null,
        description: String,
        amountCents: Long,
        currency: CurrencyCode,
        month: Int,
        categoryId: String?,
        type: TransactionType,
        userId: String,
        userDisplayName: String,
        applyToSubsequentMonths: Boolean = false,
        year: Int = selectedYear.value
    ) {
        viewModelScope.launch {
            val today = LocalDate.now()
            val safeDay = (existingTransaction?.date?.dayOfMonth ?: today.dayOfMonth).coerceAtMost(28)
            val date = LocalDate.of(year, month, safeDay)
            val entity = if (existingTransaction != null) {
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
                    userDisplayName = userDisplayName
                )
            } else {
                TransactionEntity(
                    description = description,
                    amountCents = amountCents,
                    currency = currency,
                    date = date,
                    categoryId = categoryId,
                    type = type,
                    userId = userId,
                    userDisplayName = userDisplayName
                )
            }
            repository.saveTransaction(
                transaction = entity,
                applyToSubsequentMonths = applyToSubsequentMonths,
                originalTransactionForSeriesMatch = existingTransaction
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
        existingContract: InstallmentContractEntity? = null,
        startYear: Int = selectedYear.value
    ) {
        viewModelScope.launch {
            val coercedInitial = initialInstallmentNumber.coerceAtLeast(1)
            val coercedTotal = totalInstallments.coerceAtLeast(coercedInitial)
            val entity = if (existingContract != null) {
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
                    updatedAtEpochMillis = System.currentTimeMillis()
                )
            } else {
                InstallmentContractEntity(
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
                    userDisplayName = userDisplayName
                )
            }
            repository.saveInstallmentContract(entity)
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
        today: LocalDate = LocalDate.now()
    ) {
        installmentToggleController.requestToggle(item, today)
    }

    fun dismissInstallmentToggleConfirmation() {
        installmentToggleController.dismissConfirmation()
    }

    fun confirmToggleInstallmentPaid(today: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            installmentToggleController.confirmToggle(today)
        }
    }

    fun toggleInstallmentPaid(
        item: ActiveInstallmentItem,
        today: LocalDate = LocalDate.now()
    ) {
        viewModelScope.launch {
            installmentToggleController.toggleDirectly(item, today)
        }
    }

    fun saveCategory(
        existingCategory: CategoryEntity?,
        month: Int,
        name: String,
        type: TransactionType,
        envelopeName: String?,
        plannedAmountCents: Long,
        plannedPercentage: Double? = null,
        currency: CurrencyCode,
        applyToSubsequentMonths: Boolean,
        year: Int = selectedYear.value
    ) {
        viewModelScope.launch {
            val resolvedEnvelope = if (type == TransactionType.INCOME) null else (envelopeName ?: "Bills")
            val normalizedPercentage = if (type == TransactionType.INCOME) null else plannedPercentage
            if (!resolvedEnvelope.isNullOrBlank()) {
                repository.saveBudgetBucket(resolvedEnvelope)
            }
            val entity = if (existingCategory != null) {
                existingCategory.copy(
                    year = year,
                    month = month,
                    name = name,
                    type = type,
                    envelopeName = resolvedEnvelope,
                    plannedAmountCents = plannedAmountCents,
                    plannedPercentage = normalizedPercentage,
                    currency = currency
                )
            } else {
                val newId = UUID.randomUUID().toString()
                CategoryEntity(
                    id = newId,
                    seriesId = newId,
                    year = year,
                    month = month,
                    name = name,
                    type = type,
                    envelopeName = resolvedEnvelope,
                    plannedAmountCents = plannedAmountCents,
                    plannedPercentage = normalizedPercentage,
                    currency = currency
                )
            }
            repository.saveCategory(entity, applyToSubsequentMonths = applyToSubsequentMonths)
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
        existingGoal: GoalEntity? = null,
        title: String,
        targetAmountCents: Long,
        currentSavedCents: Long,
        currency: CurrencyCode,
        priority: GoalPriority,
        bucketName: String?,
        notes: String
    ) {
        viewModelScope.launch {
            val cleanBucket = bucketName?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanBucket != null) {
                repository.saveBudgetBucket(cleanBucket)
            }
            val entity = if (existingGoal != null) {
                existingGoal.copy(
                    title = title,
                    targetAmountCents = targetAmountCents,
                    currentSavedCents = currentSavedCents,
                    currency = currency,
                    priority = priority,
                    bucketName = cleanBucket,
                    notes = notes
                )
            } else {
                GoalEntity(
                    title = title,
                    targetAmountCents = targetAmountCents,
                    currentSavedCents = currentSavedCents,
                    currency = currency,
                    priority = priority,
                    bucketName = cleanBucket,
                    notes = notes
                )
            }
            repository.saveGoal(entity)
        }
    }

    fun deleteGoal(id: String) {
        viewModelScope.launch {
            repository.deleteGoal(id)
        }
    }

    fun loadSampleBudget() {
        val currentSession = authManager.session.value
        viewModelScope.launch {
            repository.seedDemoBudget(
                year = selectedYear.value,
                month = selectedMonth.value,
                userId = currentSession.userId,
                userDisplayName = currentSession.userDisplayName
            )
        }
    }

    fun clearSampleBudget() {
        viewModelScope.launch {
            repository.clearDemoBudget()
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

    companion object {
        fun provideFactory(
            repository: FinanceRepository,
            observeMonthlyDashboardUseCase: ObserveMonthlyDashboardUseCase,
            authManager: HouseholdAuthManager,
            userPreferencesRepository: UserPreferencesRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MonthlyDashboardViewModel(
                    repository = repository,
                    observeMonthlyDashboardUseCase = observeMonthlyDashboardUseCase,
                    authManager = authManager,
                    userPreferencesRepository = userPreferencesRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
