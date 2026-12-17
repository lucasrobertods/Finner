package com.lrds.finner.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.lrds.finner.R
import com.lrds.finner.core.currency.CurrencyConverter
import com.lrds.finner.core.designsystem.component.FinnerFloatingScaffold
import com.lrds.finner.core.designsystem.theme.FinnerTheme
import com.lrds.finner.core.i18n.LocaleFormatters
import com.lrds.finner.core.model.BiometricAvailability
import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.CloudSyncState
import com.lrds.finner.core.model.Goal
import com.lrds.finner.core.model.InstallmentContract
import com.lrds.finner.core.model.PendingTransactionSuggestion
import com.lrds.finner.core.model.Transaction
import com.lrds.finner.core.model.TransactionType
import com.lrds.finner.core.sync.GoogleIdTokenFetcher
import com.lrds.finner.core.ui.AppLocaleManager
import com.lrds.finner.core.ui.ConfirmDeleteBottomSheet
import com.lrds.finner.core.ui.ExchangeRateChip
import com.lrds.finner.core.ui.FinnerTopBar
import com.lrds.finner.core.ui.R as CoreUiR
import com.lrds.finner.core.ui.currentAppLocale
import com.lrds.finner.feature.dashboard.BucketDialog
import com.lrds.finner.feature.dashboard.CategoryDialog
import com.lrds.finner.feature.dashboard.ExchangeRateDialog
import com.lrds.finner.feature.dashboard.InstallmentToggleFeedback
import com.lrds.finner.feature.dashboard.MonthDetailsScreen
import com.lrds.finner.feature.dashboard.MonthlyDashboardScreen
import com.lrds.finner.feature.dashboard.MonthlyDashboardViewModel
import com.lrds.finner.feature.dashboard.PendingSuggestionsInboxSheet
import com.lrds.finner.feature.dashboard.R as DashboardR
import com.lrds.finner.feature.goals.GoalDialog
import com.lrds.finner.feature.goals.GoalsScreen
import com.lrds.finner.feature.household.HouseholdSyncDialog
import com.lrds.finner.feature.household.ProfileScreen
import com.lrds.finner.feature.transactions.ConfirmInstallmentPaidBottomSheet
import com.lrds.finner.feature.transactions.HistoryScreen
import com.lrds.finner.feature.transactions.QuickTransactionModal
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

private data class PendingDeleteAction(
    val title: String,
    val message: String,
    val confirmLabel: String? = null,
    val confirmAllLabel: String? = null,
    val onConfirm: () -> Unit,
    val onConfirmAll: (() -> Unit)? = null,
)

@Composable
fun FinnerAppHost(
    viewModel: MonthlyDashboardViewModel,
    modifier: Modifier = Modifier,
    biometricAvailability: BiometricAvailability = BiometricAvailability.UNSUPPORTED,
    onBiometricLockToggle: (Boolean) -> Unit = viewModel::setBiometricLockEnabled,
    onOpenDeviceSecuritySettings: () -> Unit = {},
    isNotificationAccessGranted: Boolean = false,
    onOpenNotificationAccessSettings: () -> Unit = {},
    pendingSuggestionIdToOpen: String? = null,
    onHandlePendingSuggestion: (String?) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingInstallmentToggle by viewModel.pendingInstallmentToggle.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = LocalResources.current
    val appLocale = currentAppLocale()
    val currentLanguageOption = remember(appLocale) {
        AppLocaleManager.getCurrentLanguageOption(context)
    }

    LaunchedEffect(viewModel, appLocale) {
        viewModel.installmentFeedbackEvents.collect { event ->
            when (event) {
                is InstallmentToggleFeedback.DateRestricted -> {
                    val message = if (event.isPastMonth) {
                        resources.getString(R.string.installment_toggle_restricted_past)
                    } else {
                        val monthName = LocaleFormatters.monthFullName(event.targetMonth, appLocale)
                        resources.getString(
                            R.string.installment_toggle_restricted_future,
                            monthName,
                            event.targetYear,
                        )
                    }
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = message,
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    val navigationState = rememberNavigationState(
        startRoute = FinnerRoute.Dashboard,
        topLevelRoutes = TOP_LEVEL_ROUTES,
    )
    val navigator = remember(navigationState) { Navigator(navigationState) }

    val dashboardReselectEvents = remember(navigator) {
        navigator.reselectEvents.filter { it == FinnerRoute.Dashboard }.map { Unit }
    }
    val goalsReselectEvents = remember(navigator) {
        navigator.reselectEvents.filter { it == FinnerRoute.Goals }.map { Unit }
    }
    val historyReselectEvents = remember(navigator) {
        navigator.reselectEvents.filter { it == FinnerRoute.History }.map { Unit }
    }
    val profileReselectEvents = remember(navigator) {
        navigator.reselectEvents.filter { it == FinnerRoute.Profile }.map { Unit }
    }

    var showTransactionModal by remember { mutableStateOf(false) }
    var preselectedCategoryForModal by remember { mutableStateOf<Category?>(null) }
    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var editingInstallmentContract by remember { mutableStateOf<InstallmentContract?>(null) }
    var reviewingSuggestion by remember { mutableStateOf<PendingTransactionSuggestion?>(null) }
    var showPendingSuggestionsInbox by remember { mutableStateOf(false) }
    var showExchangeRateDialog by remember { mutableStateOf(false) }
    var showHouseholdSyncDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var initialCategoryType by remember { mutableStateOf(TransactionType.EXPENSE_LOCAL) }
    var showBucketDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<Goal?>(null) }
    var pendingDelete by remember { mutableStateOf<PendingDeleteAction?>(null) }
    var modalTargetYear by remember { mutableIntStateOf(uiState.selectedYear) }
    var modalTargetMonth by remember { mutableIntStateOf(uiState.selectedMonth) }

    val currentRoute = navigationState.currentRoute
    val isTopLevel = currentRoute.isTopLevelRoute()
    val activeMonthData = uiState.monthlyDataByMonth[uiState.selectedMonth]

    val openTransactionModal: (Int, Int, Category?, Transaction?, InstallmentContract?) -> Unit =
        { year, month, preselectedCat, tx, contract ->
            modalTargetYear = year
            modalTargetMonth = month
            preselectedCategoryForModal = preselectedCat
            editingTransaction = tx
            editingInstallmentContract = contract
            reviewingSuggestion = null
            showTransactionModal = true
        }

    val openSuggestionReviewModal: (PendingTransactionSuggestion) -> Unit = { suggestion ->
        val date = Instant.ofEpochMilli(suggestion.timestampEpochMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        modalTargetYear = date.year
        modalTargetMonth = date.monthValue
        preselectedCategoryForModal = null
        editingTransaction = null
        editingInstallmentContract = null
        reviewingSuggestion = suggestion
        showPendingSuggestionsInbox = false
        showTransactionModal = true
    }

    val currentOnHandlePendingSuggestion by rememberUpdatedState(onHandlePendingSuggestion)
    val currentOpenSuggestionReviewModal by rememberUpdatedState(openSuggestionReviewModal)

    LaunchedEffect(pendingSuggestionIdToOpen, uiState.pendingSuggestions) {
        val targetId = pendingSuggestionIdToOpen ?: return@LaunchedEffect
        val match = uiState.pendingSuggestions.firstOrNull { it.id == targetId }
        if (match != null) {
            currentOpenSuggestionReviewModal(match)
            currentOnHandlePendingSuggestion(targetId)
        }
    }

    val openCategoryModal: (Int, Int, Category?, TransactionType) -> Unit =
        { year, month, existing, type ->
            modalTargetYear = year
            modalTargetMonth = month
            editingCategory = existing
            initialCategoryType = type
            showCategoryDialog = true
        }

    val openExchangeRateModal: (Int, Int) -> Unit = { year, month ->
        modalTargetYear = year
        modalTargetMonth = month
        showExchangeRateDialog = true
    }

    val requestDeleteCategory: (Category, Int, Int) -> Unit = { category, year, month ->
        val monthFullName = LocaleFormatters.monthFullName(month, appLocale)
        pendingDelete = PendingDeleteAction(
            title = resources.getString(R.string.delete_category_title),
            message = resources.getString(R.string.delete_category_message, category.name, monthFullName, year),
            confirmLabel = resources.getString(R.string.delete_only_month, monthFullName),
            confirmAllLabel = resources.getString(R.string.delete_all_months_years),
            onConfirm = { viewModel.deleteCategory(category.id, deleteFromAllMonthsAndYears = false) },
            onConfirmAll = { viewModel.deleteCategory(category.id, deleteFromAllMonthsAndYears = true) },
        )
    }

    val requestDeleteTransaction: (Transaction) -> Unit = { tx ->
        val txMonthName = LocaleFormatters.monthFullName(tx.month, appLocale)
        pendingDelete = PendingDeleteAction(
            title = resources.getString(R.string.delete_entry_title),
            message = resources.getString(
                R.string.delete_entry_message,
                tx.description,
                CurrencyConverter.formatCents(tx.amountCents, tx.currency, locale = appLocale),
                txMonthName,
                tx.year,
            ),
            confirmLabel = resources.getString(R.string.delete_only_month, txMonthName),
            confirmAllLabel = resources.getString(R.string.delete_all_months_years),
            onConfirm = { viewModel.deleteTransaction(tx.id, deleteFromAllMonthsAndYears = false) },
            onConfirmAll = { viewModel.deleteTransaction(tx.id, deleteFromAllMonthsAndYears = true) },
        )
    }

    val requestDeleteInstallment: (String, String) -> Unit = { contractId, contractName ->
        pendingDelete = PendingDeleteAction(
            title = resources.getString(R.string.delete_installment_title),
            message = resources.getString(R.string.delete_installment_message, contractName),
            onConfirm = { viewModel.deleteInstallmentContract(contractId) },
        )
    }

    @Composable
    fun SharedTopBar(showExchangeRate: Boolean) {
        FinnerTopBar(
            selectedYear = uiState.selectedYear,
            availableYears = uiState.availableYears,
            onYearSelect = viewModel::selectYear,
            onAddNextYear = viewModel::addNextYear,
            onDeleteYear = { yearToDelete ->
                pendingDelete = PendingDeleteAction(
                    title = resources.getString(R.string.delete_year_title, yearToDelete),
                    message = resources.getString(R.string.delete_year_message, yearToDelete),
                    onConfirm = { viewModel.deleteYear(yearToDelete) },
                )
            },
            subtitle = stringResource(CoreUiR.string.app_subtitle_currency, uiState.session.householdName),
            trailingContent = if (showExchangeRate) {
                {
                    val hideBalances = uiState.securityPreferences.hideBalancesOnDashboard
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FinnerTheme.spacing.xs),
                    ) {
                        if (activeMonthData != null) {
                            ExchangeRateChip(
                                rate = activeMonthData.eurToBrlRate,
                                onClick = { openExchangeRateModal(uiState.selectedYear, uiState.selectedMonth) },
                            )
                        }
                        IconButton(
                            onClick = viewModel::toggleHideBalancesOnDashboard,
                            modifier = Modifier
                                .size(FinnerTheme.sizes.iconButtonMd)
                                .testTag("btn_toggle_hide_balances"),
                        ) {
                            Icon(
                                imageVector = if (hideBalances) {
                                    Icons.Default.VisibilityOff
                                } else {
                                    Icons.Default.Visibility
                                },
                                contentDescription = stringResource(
                                    if (hideBalances) {
                                        R.string.dashboard_show_balances_cd
                                    } else {
                                        R.string.dashboard_hide_balances_cd
                                    },
                                ),
                                tint = if (hideBalances) {
                                    FinnerTheme.colors.primary
                                } else {
                                    FinnerTheme.colors.onSurfaceVariant
                                },
                                modifier = Modifier.size(FinnerTheme.sizes.iconLg),
                            )
                        }
                    }
                }
            } else {
                null
            },
        )
    }

    val entryProvider = entryProvider<NavKey> {
        entry<FinnerRoute.Dashboard>(
            metadata = FinnerTransitions.tabMetadata(tabIndex = 0),
        ) {
            val lifecycleOwner = LocalLifecycleOwner.current
            MonthlyDashboardScreen(
                selectedYear = uiState.selectedYear,
                availableMonths = uiState.availableMonths,
                selectedMonth = uiState.selectedMonth,
                monthlyDataByMonth = uiState.monthlyDataByMonth,
                onSelectMonth = viewModel::selectMonth,
                onAddTransaction = {
                    openTransactionModal(uiState.selectedYear, uiState.selectedMonth, null, null, null)
                },
                onEditExchangeRate = {
                    openExchangeRateModal(uiState.selectedYear, uiState.selectedMonth)
                },
                onAddBucket = { showBucketDialog = true },
                onOpenDetails = { year, month, filter ->
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navigator.navigate(
                            FinnerRoute.MonthDetails(
                                year = year,
                                month = month,
                                initialType = filter.initialType,
                                initialBucket = filter.initialBucket,
                            ),
                        )
                    }
                },
                onToggleInstallmentPayment = { item -> viewModel.requestToggleInstallmentPaid(item) },
                onEditInstallment = { item ->
                    openTransactionModal(
                        item.projection.targetYear,
                        item.projection.targetMonth,
                        null,
                        null,
                        item.projection.contract,
                    )
                },
                billingCyclePreferences = uiState.billingCyclePreferences,
                pendingSuggestions = uiState.pendingSuggestions,
                onOpenPendingSuggestions = { showPendingSuggestionsInbox = true },
                topBar = { SharedTopBar(showExchangeRate = true) },
                reselectEvents = dashboardReselectEvents,
            )
        }

        entry<FinnerRoute.MonthDetails>(
            metadata = FinnerTransitions.detailMetadata(),
        ) { key ->
            val monthFullName = LocaleFormatters.monthFullName(key.month, appLocale)
            val monthData by remember(key.year, key.month) {
                viewModel.observeMonth(key.year, key.month)
            }.collectAsStateWithLifecycle(
                initialValue = if (key.year == uiState.selectedYear) {
                    uiState.monthlyDataByMonth[key.month]
                } else {
                    null
                },
            )

            val resolvedData = monthData
            if (resolvedData != null) {
                MonthDetailsScreen(
                    monthFullName = monthFullName,
                    data = resolvedData,
                    availableBuckets = uiState.bucketNames,
                    initialFilter = key.toFilter(),
                    onBack = dropUnlessResumed { navigator.goBack() },
                    onEditExchangeRate = { openExchangeRateModal(key.year, key.month) },
                    onAddTransaction = { openTransactionModal(key.year, key.month, null, null, null) },
                    onAddCategory = { type -> openCategoryModal(key.year, key.month, null, type) },
                    onEditCategory = { category ->
                        openCategoryModal(key.year, key.month, category, category.type)
                    },
                    onDeleteCategory = { category ->
                        requestDeleteCategory(category, key.year, key.month)
                    },
                    onQuickAddForCategory = { category ->
                        openTransactionModal(key.year, key.month, category, null, null)
                    },
                    onEditTransaction = { tx ->
                        openTransactionModal(tx.year, tx.month, null, tx, null)
                    },
                    onDeleteTransaction = requestDeleteTransaction,
                    onEditInstallment = { item ->
                        openTransactionModal(key.year, key.month, null, null, item.projection.contract)
                    },
                    onDeleteInstallment = { item ->
                        requestDeleteInstallment(item.projection.contract.id, item.projection.contract.name)
                    },
                    onToggleInstallmentPayment = { item ->
                        viewModel.requestToggleInstallmentPaid(
                            item = item,
                            hasInflowForTargetMonth = resolvedData.hasInflowEntries,
                        )
                    },
                    billingCyclePreferences = uiState.billingCyclePreferences,
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(DashboardR.string.dashboard_loading_month_year, monthFullName, key.year),
                        style = FinnerTheme.typography.bodyMedium,
                        color = FinnerTheme.colors.onSurfaceVariant,
                    )
                }
            }
        }

        entry<FinnerRoute.Goals>(
            metadata = FinnerTransitions.tabMetadata(tabIndex = 1),
        ) {
            GoalsScreen(
                goals = uiState.goals,
                selectedYear = uiState.selectedYear,
                selectedMonth = uiState.selectedMonth,
                monthlyDataByMonth = uiState.monthlyDataByMonth,
                onAddGoal = {
                    editingGoal = null
                    showGoalDialog = true
                },
                onEditGoal = { goal ->
                    editingGoal = goal
                    showGoalDialog = true
                },
                onDeleteGoal = { goal ->
                    pendingDelete = PendingDeleteAction(
                        title = resources.getString(R.string.delete_goal_title),
                        message = resources.getString(R.string.delete_goal_message, goal.title),
                        onConfirm = { viewModel.deleteGoal(goal.id) },
                    )
                },
                topBar = { SharedTopBar(showExchangeRate = false) },
                reselectEvents = goalsReselectEvents,
            )
        }

        entry<FinnerRoute.History>(
            metadata = FinnerTransitions.tabMetadata(tabIndex = 2),
        ) {
            val sortedTransactions = remember(uiState.monthlyDataByMonth) {
                uiState.monthlyDataByMonth.values
                    .flatMap { it.transactions }
                    .sortedByDescending { it.date }
            }
            HistoryScreen(
                transactions = sortedTransactions,
                onEditTransaction = { tx ->
                    openTransactionModal(tx.year, tx.month, null, tx, null)
                },
                onDeleteTransaction = requestDeleteTransaction,
                topBar = { SharedTopBar(showExchangeRate = false) },
                reselectEvents = historyReselectEvents,
            )
        }

        entry<FinnerRoute.Profile>(
            metadata = FinnerTransitions.tabMetadata(tabIndex = 3),
        ) {
            ProfileScreen(
                selectedYear = uiState.selectedYear,
                userDisplayName = uiState.session.userDisplayName,
                userEmail = uiState.session.userEmail,
                householdName = uiState.session.householdName,
                householdId = uiState.session.householdId,
                cloudSyncState = uiState.cloudSyncState,
                selectedUserFilter = uiState.selectedUserFilter,
                currentUserId = uiState.session.userId,
                onUserFilterChange = viewModel::selectUserFilter,
                onManageAccount = { showHouseholdSyncDialog = true },
                hasDemoData = uiState.hasDemoData,
                onLoadSampleBudget = viewModel::loadSampleBudget,
                onClearSampleBudget = viewModel::clearSampleBudget,
                selectedLanguageOption = currentLanguageOption,
                onLanguageSelect = { option ->
                    AppLocaleManager.setApplicationLanguage(context, option)
                },
                billingCyclePreferences = uiState.billingCyclePreferences,
                onBillingCycleModeChange = viewModel::setBillingCycleMode,
                onMonthStartDayChange = viewModel::setMonthStartDay,
                onShiftEarlierOnWeekendsToggle = viewModel::setShiftEarlierOnWeekends,
                onCustomBillingCycleRangeChange = viewModel::setCustomBillingCycleRange,
                securityPreferences = uiState.securityPreferences,
                biometricAvailability = biometricAvailability,
                onBiometricLockToggle = onBiometricLockToggle,
                onHideBalancesInRecentsToggle = viewModel::setHideBalancesInRecents,
                onHideBalancesOnDashboardToggle = viewModel::setHideBalancesOnDashboard,
                onAutoLockTimeoutSelect = viewModel::setAutoLockTimeout,
                onOpenDeviceSecuritySettings = onOpenDeviceSecuritySettings,
                bankNotificationPreferences = uiState.bankNotificationPreferences,
                isNotificationAccessGranted = isNotificationAccessGranted,
                onBankNotificationsEnabledToggle = viewModel::setBankNotificationsEnabled,
                onBankAppAllowlistToggle = viewModel::setBankAppAllowed,
                onShowActionableSuggestionNotificationToggle = viewModel::setShowActionableSuggestionNotification,
                onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                topBar = { SharedTopBar(showExchangeRate = false) },
                reselectEvents = profileReselectEvents,
            )
        }
    }

    FinnerFloatingScaffold(
        modifier = modifier,
        navItems = TOP_LEVEL_NAV_ITEMS,
        selectedKey = navigationState.topLevelRoute,
        onDestinationSelect = { target -> navigator.navigate(target) },
        showBottomBar = isTopLevel,
        fabLabel = null,
        onFabClick = {},
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.testTag("finner_snackbar_host"),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = FinnerTheme.shapes.actionButton,
                    containerColor = FinnerTheme.colors.surfaceContainerHighest,
                    contentColor = FinnerTheme.colors.onSurface,
                )
            }
        },
    ) {
        NavDisplay(
            entries = navigationState.toEntries(entryProvider),
            onBack = { navigator.goBack() },
            transitionSpec = FinnerTransitions.forwardTransitionSpec,
            popTransitionSpec = FinnerTransitions.popTransitionSpec,
            predictivePopTransitionSpec = FinnerTransitions.predictivePopTransitionSpec,
            modifier = Modifier.fillMaxSize(),
        )
    }

    if (showHouseholdSyncDialog) {
        HouseholdSyncDialog(
            session = uiState.session,
            isFirebaseConfigured = uiState.cloudSyncState != CloudSyncState.LOCAL_ONLY_UNCONFIGURED,
            configuredWebClientId = viewModel.getConfiguredWebClientId(),
            authFeedback = uiState.authFeedback,
            onDismiss = {
                viewModel.clearAuthFeedback()
                showHouseholdSyncDialog = false
            },
            onSaveProfileAndWorkspace = viewModel::updateProfileAndWorkspace,
            onSignInWithFirebaseEmail = viewModel::signInWithEmail,
            onSignInWithGoogle = { activityContext, webClientId, displayName, householdId ->
                viewModel.signInWithGoogle(
                    webClientId = webClientId,
                    displayName = displayName,
                    householdId = householdId,
                    fetchGoogleIdToken = { resolvedClientId ->
                        GoogleIdTokenFetcher.fetch(activityContext, resolvedClientId)
                    },
                )
            },
            onSignOut = viewModel::signOut,
        )
    }

    if (showExchangeRateDialog) {
        val rateMonthData = uiState.monthlyDataByMonth[modalTargetMonth]
        val rateMonthFullName = LocaleFormatters.monthFullName(modalTargetMonth, appLocale)
        ExchangeRateDialog(
            monthLabel = rateMonthFullName,
            selectedYear = modalTargetYear,
            currentRate = rateMonthData?.eurToBrlRate ?: CurrencyConverter.DEFAULT_EUR_TO_BRL_RATE,
            onDismiss = { showExchangeRateDialog = false },
            onConfirmRate = { newRate ->
                viewModel.updateExchangeRate(
                    month = modalTargetMonth,
                    newRate = newRate,
                    year = modalTargetYear,
                )
            },
        )
    }

    if (showBucketDialog) {
        BucketDialog(
            onDismiss = { showBucketDialog = false },
            onSaveBucket = viewModel::addBudgetBucket,
        )
    }

    if (showCategoryDialog) {
        val catMonthLabel = LocaleFormatters.monthShortLabel(modalTargetMonth, appLocale)
        val catMonthData = uiState.monthlyDataByMonth[modalTargetMonth]
        CategoryDialog(
            monthLabel = catMonthLabel,
            selectedMonth = modalTargetMonth,
            selectedYear = modalTargetYear,
            availableBuckets = uiState.bucketNames,
            plannedIncomeEurCents = catMonthData?.plannedIncomeEurCents ?: 0L,
            eurToBrlRate = catMonthData?.eurToBrlRate ?: CurrencyConverter.DEFAULT_EUR_TO_BRL_RATE,
            existingCategory = editingCategory,
            initialType = initialCategoryType,
            onDismiss = {
                showCategoryDialog = false
                editingCategory = null
            },
            onAddBucket = viewModel::addBudgetBucket,
            onSaveCategory = { name, type, envName, plannedCents, plannedPct, currency, applyToSubsequent ->
                viewModel.saveCategory(
                    existingCategory = editingCategory,
                    month = modalTargetMonth,
                    name = name,
                    type = type,
                    envelopeName = envName,
                    plannedAmountCents = plannedCents,
                    plannedPercentage = plannedPct,
                    currency = currency,
                    applyToSubsequentMonths = applyToSubsequent,
                    year = modalTargetYear,
                )
            },
        )
    }

    if (showGoalDialog) {
        GoalDialog(
            availableBuckets = uiState.bucketNames,
            existingGoal = editingGoal,
            onDismiss = {
                showGoalDialog = false
                editingGoal = null
            },
            onAddBucket = viewModel::addBudgetBucket,
            onSaveGoal = { title, targetCents, savedCents, currency, priority, bucketName, notes ->
                viewModel.saveGoal(
                    existingGoal = editingGoal,
                    title = title,
                    targetAmountCents = targetCents,
                    currentSavedCents = savedCents,
                    currency = currency,
                    priority = priority,
                    bucketName = bucketName,
                    notes = notes,
                )
            },
        )
    }

    if (showPendingSuggestionsInbox) {
        PendingSuggestionsInboxSheet(
            suggestions = uiState.pendingSuggestions,
            categories = uiState.categories,
            onReviewSuggestion = openSuggestionReviewModal,
            onDismissSuggestion = { id ->
                viewModel.dismissPendingSuggestion(id)
                onHandlePendingSuggestion(id)
            },
            onClearAll = viewModel::clearAllPendingSuggestions,
            onDismissSheet = { showPendingSuggestionsInbox = false },
        )
    }

    if (showTransactionModal) {
        val txMonthNumber = editingTransaction?.month ?: modalTargetMonth
        val txYear = editingTransaction?.year ?: modalTargetYear
        val txMonthLabel = LocaleFormatters.monthShortLabel(txMonthNumber, appLocale)
        val activeSuggestion = reviewingSuggestion
        QuickTransactionModal(
            monthLabel = txMonthLabel,
            selectedMonth = txMonthNumber,
            selectedYear = txYear,
            session = uiState.session,
            categories = uiState.categories,
            preselectedCategory = preselectedCategoryForModal,
            existingTransaction = editingTransaction,
            existingInstallmentContract = editingInstallmentContract,
            prefilledSuggestion = activeSuggestion,
            onDismiss = {
                showTransactionModal = false
                preselectedCategoryForModal = null
                editingTransaction = null
                editingInstallmentContract = null
                reviewingSuggestion = null
            },
            onRequestCreateCategory = { type ->
                openCategoryModal(txYear, txMonthNumber, null, type)
            },
            onSaveSingleTransaction = { desc, cents, currency, catId, type, userId, userDisplayName, applyToSubsequent ->
                if (activeSuggestion != null) {
                    viewModel.approvePendingSuggestion(
                        suggestionId = activeSuggestion.id,
                        description = desc,
                        amountCents = cents,
                        currency = currency,
                        month = txMonthNumber,
                        categoryId = catId,
                        type = type,
                        userId = userId,
                        userDisplayName = userDisplayName,
                        applyToSubsequentMonths = applyToSubsequent,
                        year = txYear,
                    )
                    onHandlePendingSuggestion(activeSuggestion.id)
                } else {
                    viewModel.addSingleTransaction(
                        existingTransaction = editingTransaction,
                        description = desc,
                        amountCents = cents,
                        currency = currency,
                        month = txMonthNumber,
                        categoryId = catId,
                        type = type,
                        userId = userId,
                        userDisplayName = userDisplayName,
                        applyToSubsequentMonths = applyToSubsequent,
                        year = txYear,
                    )
                }
            },
            onSaveInstallmentContract = { desc, cents, currency, initInst, totalInst, catId, type, userId, userDisplayName ->
                viewModel.addInstallmentContract(
                    description = desc,
                    monthlyAmountCents = cents,
                    currency = currency,
                    startMonth = txMonthNumber,
                    initialInstallmentNumber = initInst,
                    totalInstallments = totalInst,
                    categoryId = catId,
                    type = type,
                    userId = userId,
                    userDisplayName = userDisplayName,
                    existingContract = editingInstallmentContract,
                    startYear = txYear,
                )
            },
        )
    }

    pendingDelete?.let { action ->
        ConfirmDeleteBottomSheet(
            title = action.title,
            message = action.message,
            confirmLabel = action.confirmLabel ?: stringResource(CoreUiR.string.action_delete),
            confirmAllLabel = action.confirmAllLabel,
            onDismiss = { pendingDelete = null },
            onConfirmDelete = action.onConfirm,
            onConfirmDeleteAll = action.onConfirmAll,
        )
    }

    pendingInstallmentToggle?.let { item ->
        ConfirmInstallmentPaidBottomSheet(
            item = item,
            onDismiss = viewModel::dismissInstallmentToggleConfirmation,
            onConfirm = viewModel::confirmToggleInstallmentPaid,
        )
    }
}
