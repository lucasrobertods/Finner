package com.lrds.finner.feature.dashboard

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.lrds.finner.core.designsystem.component.CircularQuickActionButton
import com.lrds.finner.core.designsystem.component.FinnerSectionCard
import com.lrds.finner.core.designsystem.component.MonthPillTabs
import com.lrds.finner.core.designsystem.component.bucketColorFor
import com.lrds.finner.core.designsystem.component.bucketIconFor
import com.lrds.finner.core.designsystem.component.finnerTopAura
import com.lrds.finner.core.designsystem.theme.FinnerAlpha
import com.lrds.finner.core.designsystem.theme.FinnerTheme
import com.lrds.finner.core.i18n.LocaleFormatters
import com.lrds.finner.core.model.ActiveInstallmentItem
import com.lrds.finner.core.model.BillingCycleCalculator
import com.lrds.finner.core.model.BillingCyclePreferences
import com.lrds.finner.core.model.CurrencyCode
import com.lrds.finner.core.model.EnvelopeSummary
import com.lrds.finner.core.model.MonthlyDashboardData
import com.lrds.finner.core.model.PendingTransactionSuggestion
import com.lrds.finner.core.model.TransactionType
import com.lrds.finner.core.ui.R as CoreUiR
import com.lrds.finner.core.ui.currentAppLocale
import com.lrds.finner.core.ui.formatDisplayAmount
import com.lrds.finner.core.ui.labelRes
import com.lrds.finner.core.ui.localizedBucketName
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@Composable
fun MonthlyDashboardScreen(
    selectedYear: Int,
    availableMonths: List<Int>,
    selectedMonth: Int,
    monthlyDataByMonth: Map<Int, MonthlyDashboardData>,
    onSelectMonth: (Int) -> Unit,
    onAddTransaction: () -> Unit,
    onEditExchangeRate: () -> Unit,
    onAddBucket: () -> Unit,
    onOpenDetails: (year: Int, month: Int, filter: MonthDetailsFilter) -> Unit,
    onToggleInstallmentPayment: (ActiveInstallmentItem) -> Unit,
    onEditInstallment: (ActiveInstallmentItem) -> Unit,
    modifier: Modifier = Modifier,
    billingCyclePreferences: BillingCyclePreferences = BillingCyclePreferences(),
    pendingSuggestions: List<PendingTransactionSuggestion> = emptyList(),
    onOpenPendingSuggestions: () -> Unit = {},
    topBar: @Composable () -> Unit = {},
    reselectEvents: Flow<Unit> = emptyFlow(),
) {
    val safeAvailableMonths = remember(availableMonths) {
        availableMonths.ifEmpty { (1..12).toList() }
    }
    val initialPageIndex = remember(safeAvailableMonths, selectedMonth) {
        safeAvailableMonths.indexOf(selectedMonth).coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialPageIndex,
        pageCount = { safeAvailableMonths.size },
    )
    val coroutineScope = rememberCoroutineScope()
    val currentSelectedMonth by rememberUpdatedState(selectedMonth)
    val currentOnSelectMonth by rememberUpdatedState(onSelectMonth)

    LaunchedEffect(selectedYear, safeAvailableMonths) {
        val targetIndex = safeAvailableMonths.indexOf(currentSelectedMonth).coerceAtLeast(0)
        if (pagerState.currentPage != targetIndex && targetIndex < safeAvailableMonths.size) {
            pagerState.scrollToPage(targetIndex)
        }
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val monthNumber = safeAvailableMonths.getOrElse(page) { safeAvailableMonths.first() }
                if (monthNumber != currentSelectedMonth) {
                    currentOnSelectMonth(monthNumber)
                }
            }
    }

    LaunchedEffect(selectedMonth) {
        val targetIndex = safeAvailableMonths.indexOf(selectedMonth).coerceAtLeast(0)
        if (pagerState.currentPage != targetIndex && targetIndex < safeAvailableMonths.size) {
            pagerState.scrollToPage(targetIndex)
        }
    }

    val appLocale = currentAppLocale()
    val activePageIndex = pagerState.currentPage.coerceIn(0, (safeAvailableMonths.size - 1).coerceAtLeast(0))
    val activeMonthNumber = safeAvailableMonths.getOrElse(activePageIndex) { selectedMonth }
    val visibleMonthLabels = remember(safeAvailableMonths, appLocale) {
        safeAvailableMonths.map { m -> LocaleFormatters.monthShortLabel(m, appLocale) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .finnerTopAura(enabled = true)
            .testTag("screen_dashboard"),
    ) {
        topBar()

        MonthPillTabs(
            months = visibleMonthLabels,
            selectedIndex = activePageIndex,
            onMonthSelect = { index ->
                coroutineScope.launch { pagerState.animateScrollToPage(index) }
            },
        )

        HorizontalPager(
            state = pagerState,
            key = { pageIndex -> safeAvailableMonths.getOrElse(pageIndex) { pageIndex } },
            modifier = Modifier.fillMaxSize(),
        ) { pageIndex ->
            val pageMonthNumber = safeAvailableMonths.getOrElse(pageIndex) { activeMonthNumber }
            val monthData = monthlyDataByMonth[pageMonthNumber]
            val pageMonthFullName = LocaleFormatters.monthFullName(pageMonthNumber, appLocale)
            if (monthData != null) {
                MonthlySummaryHomePage(
                    monthFullName = pageMonthFullName,
                    data = monthData,
                    billingCyclePreferences = billingCyclePreferences,
                    isActivePage = pageIndex == activePageIndex,
                    reselectEvents = reselectEvents,
                    pendingSuggestions = pendingSuggestions,
                    onOpenPendingSuggestions = onOpenPendingSuggestions,
                    onAddTransaction = onAddTransaction,
                    onEditExchangeRate = onEditExchangeRate,
                    onAddBucket = onAddBucket,
                    onOpenDetails = { filter -> onOpenDetails(monthData.year, monthData.month, filter) },
                    onToggleInstallmentPayment = onToggleInstallmentPayment,
                    onEditInstallment = onEditInstallment,
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_loading_month, pageMonthFullName),
                        style = FinnerTheme.typography.bodyMedium,
                        color = FinnerTheme.colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlySummaryHomePage(
    monthFullName: String,
    data: MonthlyDashboardData,
    billingCyclePreferences: BillingCyclePreferences,
    isActivePage: Boolean,
    reselectEvents: Flow<Unit>,
    pendingSuggestions: List<PendingTransactionSuggestion>,
    onOpenPendingSuggestions: () -> Unit,
    onAddTransaction: () -> Unit,
    onEditExchangeRate: () -> Unit,
    onAddBucket: () -> Unit,
    onOpenDetails: (MonthDetailsFilter) -> Unit,
    onToggleInstallmentPayment: (ActiveInstallmentItem) -> Unit,
    onEditInstallment: (ActiveInstallmentItem) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(reselectEvents, isActivePage) {
        if (isActivePage) {
            reselectEvents.collect {
                listState.animateScrollToItem(0)
            }
        }
    }

    val isActiveBillingMonth = remember(data.year, data.month, billingCyclePreferences) {
        BillingCycleCalculator.isActiveBillingMonth(
            targetYear = data.year,
            targetMonth = data.month,
            today = LocalDate.now(),
            preferences = billingCyclePreferences,
        )
    }
    val isInstallmentToggleEligible = isActiveBillingMonth || data.hasInflowEntries
    val unlockedEarlyByInflow = !isActiveBillingMonth && data.hasInflowEntries
    val cyclePeriod = remember(data.year, data.month, billingCyclePreferences) {
        BillingCycleCalculator.cycleForMonth(data.year, data.month, billingCyclePreferences)
    }
    val showCycleRangePill = BillingCycleCalculator.isCustomCycle(billingCyclePreferences)

    val incomeCategories = remember(data.categoryReconciliations) {
        data.categoryReconciliations.filter { it.category.type == TransactionType.INCOME }
    }
    val localExpenseCategories = remember(data.categoryReconciliations) {
        data.categoryReconciliations.filter { it.category.type == TransactionType.EXPENSE_LOCAL }
    }
    val brazilCategories = remember(data.categoryReconciliations) {
        data.categoryReconciliations.filter { it.category.type == TransactionType.EXPENSE_BRAZIL }
    }

    val incomePlannedEur = remember(incomeCategories) { incomeCategories.sumOf { it.previstoEurCents } }
    val incomeActualEur = remember(incomeCategories) { incomeCategories.sumOf { it.realizadoEurCents } }
    val localPlannedEur = remember(localExpenseCategories) { localExpenseCategories.sumOf { it.previstoEurCents } }
    val localActualEur = remember(localExpenseCategories) { localExpenseCategories.sumOf { it.realizadoEurCents } }
    val brazilPlannedBrl = remember(brazilCategories) { brazilCategories.sumOf { it.previstoCents } }
    val brazilActualEur = remember(brazilCategories) { brazilCategories.sumOf { it.realizadoEurCents } }

    val appLocale = currentAppLocale()
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = spacing.screenHorizontal,
            end = spacing.screenHorizontal,
            top = spacing.sm,
            bottom = spacing.floatingNavBottomClearance,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        if (pendingSuggestions.isNotEmpty()) {
            item(key = "pending_suggestions_banner") {
                PendingSuggestionsBanner(
                    suggestions = pendingSuggestions,
                    onReviewClick = onOpenPendingSuggestions,
                )
            }
        }

        item(key = "hero_balance") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.md, bottom = spacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.dashboard_actual_spare_cash, monthFullName.uppercase(appLocale)),
                    style = typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(spacing.compactPillVertical))
                Text(
                    text = formatDisplayAmount(data.faltaSobraEurCents, CurrencyCode.EUR),
                    style = FinnerTheme.numericStyles.heroAmount,
                    color = colors.onSurface,
                )
                Spacer(modifier = Modifier.height(spacing.sm))

                val plannedPositive = data.plannedSpareCashEurCents >= 0L
                val plannedColor = if (plannedPositive) colors.inflow else colors.outflow
                val plannedContainer = if (plannedPositive) colors.inflowContainer else colors.outflowContainer
                Surface(
                    shape = shapes.pill,
                    color = plannedContainer,
                ) {
                    Text(
                        text = stringResource(
                            R.string.dashboard_planned_pill,
                            formatDisplayAmount(data.plannedSpareCashEurCents, CurrencyCode.EUR),
                        ),
                        style = typography.labelMedium,
                        color = plannedColor,
                        modifier = Modifier.padding(
                            horizontal = spacing.compactPillHorizontal,
                            vertical = spacing.xs,
                        ),
                    )
                }

                if (showCycleRangePill) {
                    Spacer(modifier = Modifier.height(spacing.xs))
                    val cycleStartLabel = LocaleFormatters.formatShortDayMonth(cyclePeriod.startDate, appLocale)
                    val cycleEndLabel = LocaleFormatters.formatShortDayMonth(cyclePeriod.endDate, appLocale)
                    Text(
                        text = stringResource(
                            R.string.dashboard_billing_cycle_pill,
                            cycleStartLabel,
                            cycleEndLabel,
                        ),
                        style = typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.height(spacing.xxl))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularQuickActionButton(
                        icon = Icons.Default.Add,
                        label = stringResource(R.string.dashboard_action_add),
                        onClick = onAddTransaction,
                        emphasized = true,
                    )
                    CircularQuickActionButton(
                        icon = Icons.Default.CurrencyExchange,
                        label = stringResource(R.string.dashboard_action_rate),
                        onClick = onEditExchangeRate,
                    )
                    CircularQuickActionButton(
                        icon = Icons.Default.AccountBalanceWallet,
                        label = stringResource(R.string.dashboard_action_bucket),
                        onClick = onAddBucket,
                    )
                    CircularQuickActionButton(
                        icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                        label = stringResource(R.string.dashboard_action_details),
                        onClick = { onOpenDetails(MonthDetailsFilter()) },
                    )
                }
            }
        }

        item(key = "budget_envelopes") {
            RevolutEnvelopeBucketsCard(
                envelopes = data.envelopeSummaries,
                onAddBucket = onAddBucket,
                onBucketClick = { bucketName ->
                    onOpenDetails(MonthDetailsFilter(initialBucket = bucketName))
                },
            )
        }

        item(key = "brazil_commitments") {
            RevolutBrazilCommitmentsPreviewCard(
                installments = data.activeInstallments,
                isEligible = isInstallmentToggleEligible,
                unlockedByInflow = unlockedEarlyByInflow,
                onSeeAll = {
                    onOpenDetails(MonthDetailsFilter(initialType = TransactionType.EXPENSE_BRAZIL))
                },
                onTogglePayment = onToggleInstallmentPayment,
                onEditInstallment = onEditInstallment,
            )
        }

        item(key = "categories_summary") {
            FinnerSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.dashboard_categories_summary_title),
                            style = typography.titleMediumBold,
                            color = colors.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.dashboard_categories_summary_subtitle),
                            style = typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.md))

                CategorySummaryRow(
                    title = stringResource(TransactionType.INCOME.labelRes),
                    count = incomeCategories.size,
                    actualFormatted = formatDisplayAmount(incomeActualEur, CurrencyCode.EUR),
                    plannedFormatted = formatDisplayAmount(incomePlannedEur, CurrencyCode.EUR),
                    icon = Icons.Default.ArrowDownward,
                    accentColor = colors.inflow,
                    onClick = { onOpenDetails(MonthDetailsFilter(initialType = TransactionType.INCOME)) },
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = spacing.sm),
                    color = colors.cardBorder,
                )

                CategorySummaryRow(
                    title = stringResource(TransactionType.EXPENSE_LOCAL.labelRes),
                    count = localExpenseCategories.size,
                    actualFormatted = formatDisplayAmount(localActualEur, CurrencyCode.EUR),
                    plannedFormatted = formatDisplayAmount(localPlannedEur, CurrencyCode.EUR),
                    icon = Icons.Default.ArrowUpward,
                    accentColor = colors.outflow,
                    onClick = { onOpenDetails(MonthDetailsFilter(initialType = TransactionType.EXPENSE_LOCAL)) },
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = spacing.sm),
                    color = colors.cardBorder,
                )

                CategorySummaryRow(
                    title = stringResource(TransactionType.EXPENSE_BRAZIL.labelRes),
                    count = brazilCategories.size,
                    actualFormatted = formatDisplayAmount(brazilActualEur, CurrencyCode.EUR),
                    plannedFormatted = formatDisplayAmount(brazilPlannedBrl, CurrencyCode.BRL),
                    icon = Icons.Default.Public,
                    accentColor = colors.brazilAccent,
                    onClick = { onOpenDetails(MonthDetailsFilter(initialType = TransactionType.EXPENSE_BRAZIL)) },
                )
            }
        }
    }
}

@Composable
private fun RevolutEnvelopeBucketsCard(
    envelopes: List<EnvelopeSummary>,
    onAddBucket: () -> Unit,
    onBucketClick: (String) -> Unit,
) {
    val appLocale = currentAppLocale()
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography

    FinnerSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.dashboard_envelopes_title),
                    style = typography.titleMediumBold,
                    color = colors.onSurface,
                )
                Text(
                    text = stringResource(R.string.dashboard_envelopes_subtitle),
                    style = typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(CoreUiR.string.action_new_plus),
                style = typography.labelLarge,
                color = colors.primary,
                modifier = Modifier
                    .clip(shapes.pill)
                    .clickable(onClick = onAddBucket)
                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
            )
        }

        if (envelopes.isEmpty()) {
            Spacer(modifier = Modifier.height(spacing.md))
            Text(
                text = stringResource(R.string.dashboard_envelopes_empty),
                style = typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        } else {
            Spacer(modifier = Modifier.height(spacing.md))
            Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                envelopes.forEach { envelope ->
                    val badgeColor = bucketColorFor(envelope.bucketName)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.rowItem)
                            .clickable { onBucketClick(envelope.bucketName) }
                            .padding(vertical = spacing.xxs),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(sizes.iconBadgeSm)
                                    .clip(shapes.pill)
                                    .background(badgeColor.copy(alpha = FinnerAlpha.envelopeBadgeContainer)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = bucketIconFor(envelope.bucketName),
                                    contentDescription = null,
                                    tint = badgeColor,
                                    modifier = Modifier.size(sizes.iconMd),
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.compactPillVertical),
                                ) {
                                    Text(
                                        text = localizedBucketName(envelope.bucketName),
                                        style = typography.bodyMediumSemiBold,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = envelope.formattedPercentage(appLocale),
                                        style = typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatDisplayAmount(envelope.actualEurCents, CurrencyCode.EUR),
                                    style = FinnerTheme.numericStyles.rowAmountBold,
                                    color = colors.onSurface,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.dashboard_amount_of,
                                        formatDisplayAmount(envelope.plannedEurCents, CurrencyCode.EUR),
                                    ),
                                    style = FinnerTheme.numericStyles.metaAmount,
                                    color = if (envelope.plannedEurCents < 0L) {
                                        colors.outflow
                                    } else {
                                        colors.onSurfaceVariant
                                    },
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { envelope.usageFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sizes.progressBarSm)
                                .clip(shapes.pill),
                            color = badgeColor,
                            trackColor = colors.surfaceContainerHighest,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RevolutBrazilCommitmentsPreviewCard(
    installments: List<ActiveInstallmentItem>,
    isEligible: Boolean,
    unlockedByInflow: Boolean,
    onSeeAll: () -> Unit,
    onTogglePayment: (ActiveInstallmentItem) -> Unit,
    onEditInstallment: (ActiveInstallmentItem) -> Unit,
) {
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography

    FinnerSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = stringResource(R.string.dashboard_brazil_commitments_title),
                    style = typography.titleMediumBold,
                    color = colors.onSurface,
                )
                if (installments.isNotEmpty()) {
                    Surface(
                        shape = shapes.pill,
                        color = colors.inflowContainer,
                    ) {
                        Text(
                            text = pluralStringResource(
                                R.plurals.installments_active_badge,
                                installments.size,
                                installments.size,
                            ),
                            style = typography.labelSmall,
                            color = colors.inflow,
                            modifier = Modifier.padding(
                                horizontal = spacing.badgeHorizontal,
                                vertical = spacing.xs,
                            ),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .clip(shapes.pill)
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(CoreUiR.string.action_see_all),
                    style = typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(sizes.iconSm),
                )
            }
        }

        if (installments.isEmpty()) {
            Spacer(modifier = Modifier.height(spacing.md))
            Text(
                text = stringResource(R.string.dashboard_brazil_commitments_empty),
                style = typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        } else {
            Spacer(modifier = Modifier.height(spacing.md))
            installments.take(3).forEachIndexed { idx, item ->
                if (idx > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = spacing.sm),
                        color = colors.cardBorder,
                    )
                }
                val badge = item.projection.badgeText
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.rowItem)
                        .clickable { onEditInstallment(item) }
                        .padding(vertical = spacing.xxs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    val iconTint = when {
                        item.isPaid && isEligible -> colors.inflow
                        item.isPaid -> colors.inflow.copy(alpha = FinnerAlpha.selectedBorder)
                        isEligible -> colors.onSurfaceVariant
                        else -> colors.onSurfaceVariant.copy(alpha = FinnerAlpha.unselectedBorder)
                    }
                    val toggleContentDescription = when {
                        !isEligible -> stringResource(R.string.installment_status_locked_cd)
                        item.isPaid -> stringResource(R.string.installment_status_paid_cd)
                        else -> stringResource(R.string.installment_status_unpaid_cd)
                    }
                    IconButton(
                        onClick = { onTogglePayment(item) },
                        modifier = Modifier
                            .size(sizes.iconButtonMd)
                            .testTag("installment_paid_toggle_${item.projection.contract.id}"),
                    ) {
                        Icon(
                            imageVector = if (item.isPaid) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = toggleContentDescription,
                            tint = iconTint,
                            modifier = Modifier.size(sizes.iconXl),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.compactPillVertical),
                        ) {
                            Text(
                                text = item.projection.contract.name,
                                style = typography.bodyMediumSemiBold,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Surface(
                                shape = shapes.pill,
                                color = colors.brazilContainer,
                            ) {
                                Text(
                                    text = badge,
                                    style = typography.labelSmall,
                                    color = colors.brazilAccent,
                                    modifier = Modifier.padding(
                                        horizontal = spacing.badgeHorizontal,
                                        vertical = spacing.badgeVertical,
                                    ),
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Text(
                                text = item.categoryName.ifBlank { stringResource(R.string.dashboard_installment_fallback_category) },
                                style = typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (unlockedByInflow && !item.isPaid) {
                                Surface(
                                    shape = shapes.pill,
                                    color = colors.inflowContainer,
                                ) {
                                    Text(
                                        text = stringResource(R.string.installment_unlocked_by_inflow_badge),
                                        style = typography.labelSmall,
                                        color = colors.inflow,
                                        maxLines = 1,
                                        modifier = Modifier.padding(
                                            horizontal = spacing.badgeHorizontal,
                                            vertical = spacing.badgeVertical,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatDisplayAmount(item.amountOriginalCents, item.currency),
                            style = FinnerTheme.numericStyles.rowAmountBold,
                            color = colors.onSurface,
                        )
                        if (item.currency == CurrencyCode.BRL) {
                            Text(
                                text = stringResource(
                                    CoreUiR.string.dashboard_approx_amount,
                                    formatDisplayAmount(item.amountEurCents, CurrencyCode.EUR),
                                ),
                                style = FinnerTheme.numericStyles.metaAmount,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (!isEligible) {
                Spacer(modifier = Modifier.height(spacing.md))
                Text(
                    text = stringResource(R.string.installment_locked_hint),
                    style = typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CategorySummaryRow(
    title: String,
    count: Int,
    actualFormatted: String,
    plannedFormatted: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.rowItem)
            .clickable(onClick = onClick)
            .padding(vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(sizes.iconBadgeSm)
                .clip(shapes.pill)
                .background(accentColor.copy(alpha = FinnerAlpha.tintedContainer)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(sizes.iconMd),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = typography.bodyMediumSemiBold,
                color = colors.onSurface,
            )
            Text(
                text = pluralStringResource(R.plurals.categories_count, count, count),
                style = typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = actualFormatted,
                style = FinnerTheme.numericStyles.rowAmountBold,
                color = colors.onSurface,
            )
            Text(
                text = stringResource(R.string.dashboard_amount_of, plannedFormatted),
                style = FinnerTheme.numericStyles.metaAmount,
                color = colors.onSurfaceVariant,
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = stringResource(R.string.dashboard_open_category_cd, title),
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(sizes.iconLg),
        )
    }
}

@Preview(name = "Monthly Dashboard Light", showBackground = true)
@Preview(name = "Monthly Dashboard Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MonthlyDashboardScreenPreview() {
    val sampleData = MonthlyDashboardData(
        year = 2026,
        month = 11,
        eurToBrlRate = 5.50,
        lastUpdatedDate = LocalDate.of(2026, 11, 20),
        plannedIncomeEurCents = 5_000_00L,
        plannedOutflowsEurCents = 3_400_00L,
        plannedSpareCashEurCents = 1_600_00L,
        plannedSpareCashBrlCents = 8_800_00L,
        totalIncomeEurCents = 5_000_00L,
        totalLocalExpenseEurCents = 2_100_00L,
        totalBrazilExpenseBrlCents = 1_650_00L,
        totalBrazilExpenseEurCents = 300_00L,
        totalOutflowsEurCents = 2_400_00L,
        faltaSobraEurCents = 2_600_00L,
        faltaSobraBrlCents = 14_300_00L,
        activeInstallments = emptyList(),
        categoryReconciliations = emptyList(),
        envelopeSummaries = listOf(
            EnvelopeSummary(
                bucketName = "Bills",
                spentOfIncomePercentage = 40.0,
                plannedEurCents = 2_000_00L,
                actualEurCents = 1_650_00L,
                totalIncomeEurCents = 5_000_00L,
            ),
            EnvelopeSummary(
                bucketName = "Reserve",
                spentOfIncomePercentage = 20.0,
                plannedEurCents = 1_000_00L,
                actualEurCents = 750_00L,
                totalIncomeEurCents = 5_000_00L,
            ),
        ),
        transactions = emptyList(),
    )
    FinnerTheme {
        MonthlyDashboardScreen(
            selectedYear = 2026,
            availableMonths = listOf(10, 11, 12),
            selectedMonth = 11,
            monthlyDataByMonth = mapOf(11 to sampleData),
            onSelectMonth = {},
            onAddTransaction = {},
            onEditExchangeRate = {},
            onAddBucket = {},
            onOpenDetails = { _, _, _ -> },
            onToggleInstallmentPayment = {},
            onEditInstallment = {},
        )
    }
}
