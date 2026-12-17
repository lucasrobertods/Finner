package com.lrds.finner.feature.household

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.lrds.finner.core.designsystem.component.FinnerFilterPill
import com.lrds.finner.core.designsystem.component.FinnerSectionCard
import com.lrds.finner.core.designsystem.theme.FinnerAlpha
import com.lrds.finner.core.designsystem.theme.FinnerTheme
import com.lrds.finner.core.i18n.LocaleFormatters
import com.lrds.finner.core.model.BillingCycleCalculator
import com.lrds.finner.core.model.BillingCycleMode
import com.lrds.finner.core.model.BillingCyclePreferences
import com.lrds.finner.core.ui.R as CoreUiR
import com.lrds.finner.core.ui.currentAppLocale
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

private val BILLING_CYCLE_DAY_PRESETS = listOf(1, 5, 15, 20, 25)
private const val MIN_DAYS_REMAINING_FOR_CURRENT_END = 14L

private enum class CustomDatePickerTarget {
    START,
    END,
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BillingCycleSettingsCard(
    preferences: BillingCyclePreferences,
    onBillingCycleModeChange: (BillingCycleMode) -> Unit,
    onMonthStartDayChange: (Int) -> Unit,
    onShiftEarlierOnWeekendsToggle: (Boolean) -> Unit,
    onCustomBillingCycleRangeChange: (startDate: LocalDate, endDate: LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
) {
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography
    val appLocale = currentAppLocale()

    var activePickerTarget by remember { mutableStateOf<CustomDatePickerTarget?>(null) }

    val safeDay = preferences.safeMonthStartDay
    val canDecrease = safeDay > BillingCyclePreferences.MIN_MONTH_START_DAY
    val canIncrease = safeDay < BillingCyclePreferences.MAX_MONTH_START_DAY

    val defaultCustomRange = remember(today, preferences.monthStartDay, preferences.shiftEarlierOnWeekends) {
        suggestInitialCustomRange(today, preferences)
    }
    val effectiveCustomStart = preferences.customStartDate ?: defaultCustomRange.first
    val effectiveCustomEnd = preferences.customEndDate
        ?.takeIf { !it.isBefore(effectiveCustomStart) }
        ?: defaultCustomRange.second

    val activeCycle = remember(today, preferences) {
        BillingCycleCalculator.resolveActiveCycle(today, preferences)
    }
    val previewCycle = remember(preferences, effectiveCustomStart, effectiveCustomEnd, activeCycle) {
        if (preferences.mode == BillingCycleMode.CUSTOM_RANGE) {
            val previewPrefs = preferences.copy(
                mode = BillingCycleMode.CUSTOM_RANGE,
                customStartDateEpochDay = effectiveCustomStart.toEpochDay(),
                customEndDateEpochDay = effectiveCustomEnd.toEpochDay(),
            )
            BillingCycleCalculator.customCyclePeriodOrNull(previewPrefs) ?: activeCycle
        } else {
            activeCycle
        }
    }
    val activeMonthName = remember(previewCycle.month, appLocale) {
        LocaleFormatters.monthFullName(previewCycle.month, appLocale)
    }
    val startLabel = remember(previewCycle.startDate, appLocale) {
        LocaleFormatters.formatShortDayMonth(previewCycle.startDate, appLocale)
    }
    val endLabel = remember(previewCycle.endDate, appLocale) {
        LocaleFormatters.formatShortDayMonth(previewCycle.endDate, appLocale)
    }
    val shiftedFromLabel = remember(previewCycle.nominalStartDate, appLocale) {
        LocaleFormatters.formatWeekdayShortDayMonth(previewCycle.nominalStartDate, appLocale)
    }

    FinnerSectionCard(modifier = modifier.testTag("card_billing_cycle")) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(sizes.iconBadgeMd)
                        .clip(shapes.pill)
                        .background(colors.primary.copy(alpha = FinnerAlpha.tintedContainer)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(sizes.iconLg),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    Text(
                        text = stringResource(R.string.profile_billing_cycle_title),
                        style = typography.titleSmall,
                        color = colors.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.profile_billing_cycle_subtitle),
                        style = typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            // Mode selector: Monthly Cycle vs Custom Dates
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                FinnerFilterPill(
                    label = stringResource(R.string.profile_billing_cycle_mode_monthly),
                    selected = preferences.mode == BillingCycleMode.MONTHLY,
                    onClick = { onBillingCycleModeChange(BillingCycleMode.MONTHLY) },
                    modifier = Modifier.testTag("billing_mode_monthly"),
                )
                FinnerFilterPill(
                    label = stringResource(R.string.profile_billing_cycle_mode_custom),
                    selected = preferences.mode == BillingCycleMode.CUSTOM_RANGE,
                    onClick = {
                        if (preferences.customStartDate == null || preferences.customEndDate == null) {
                            onCustomBillingCycleRangeChange(defaultCustomRange.first, defaultCustomRange.second)
                        } else {
                            onBillingCycleModeChange(BillingCycleMode.CUSTOM_RANGE)
                        }
                    },
                    modifier = Modifier.testTag("billing_mode_custom"),
                )
            }

            if (preferences.mode == BillingCycleMode.MONTHLY) {
                // Day stepper (1..28)
                Surface(
                    shape = shapes.actionButton,
                    color = colors.surfaceContainerHigh,
                    border = BorderStroke(sizes.borderThin, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StepperCircleButton(
                            icon = Icons.Default.Remove,
                            contentDescription = stringResource(R.string.profile_billing_cycle_day_decrease_cd),
                            enabled = canDecrease,
                            onClick = { onMonthStartDayChange(safeDay - 1) },
                            testTag = "btn_billing_day_decrease",
                        )

                        Text(
                            text = stringResource(R.string.profile_billing_cycle_day_label, safeDay),
                            style = FinnerTheme.numericStyles.rowAmountBold,
                            color = colors.onSurface,
                            modifier = Modifier.testTag("text_billing_start_day"),
                        )

                        StepperCircleButton(
                            icon = Icons.Default.Add,
                            contentDescription = stringResource(R.string.profile_billing_cycle_day_increase_cd),
                            enabled = canIncrease,
                            onClick = { onMonthStartDayChange(safeDay + 1) },
                            testTag = "btn_billing_day_increase",
                        )
                    }
                }

                // Quick presets
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = stringResource(R.string.profile_billing_cycle_presets_label),
                        style = typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        BILLING_CYCLE_DAY_PRESETS.forEach { presetDay ->
                            FinnerFilterPill(
                                label = stringResource(R.string.profile_billing_cycle_day_label, presetDay),
                                selected = safeDay == presetDay,
                                onClick = { onMonthStartDayChange(presetDay) },
                                modifier = Modifier.testTag("billing_day_preset_$presetDay"),
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.cardBorder)

                // Weekend shift toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.iconBadgeMd)
                            .clip(shapes.pill)
                            .background(colors.primary.copy(alpha = FinnerAlpha.tintedContainer)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.EventRepeat,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(sizes.iconLg),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Text(
                            text = stringResource(R.string.profile_billing_cycle_weekend_shift_title),
                            style = typography.titleSmall,
                            color = colors.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.profile_billing_cycle_weekend_shift_subtitle),
                            style = typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = preferences.shiftEarlierOnWeekends,
                        onCheckedChange = onShiftEarlierOnWeekendsToggle,
                        modifier = Modifier.testTag("switch_billing_weekend_shift"),
                    )
                }
            } else {
                // Custom start & end date pickers
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        CustomDatePickerTile(
                            label = stringResource(R.string.profile_billing_cycle_custom_start_label),
                            value = LocaleFormatters.formatLocalDate(effectiveCustomStart, appLocale),
                            onClick = { activePickerTarget = CustomDatePickerTarget.START },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_billing_custom_start_date"),
                        )
                        CustomDatePickerTile(
                            label = stringResource(R.string.profile_billing_cycle_custom_end_label),
                            value = LocaleFormatters.formatLocalDate(effectiveCustomEnd, appLocale),
                            onClick = { activePickerTarget = CustomDatePickerTarget.END },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_billing_custom_end_date"),
                        )
                    }
                    Text(
                        text = stringResource(R.string.profile_billing_cycle_custom_hint),
                        style = typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            // Live active cycle preview
            Surface(
                shape = shapes.actionButton,
                color = colors.surfaceContainerHigh,
                border = BorderStroke(sizes.borderThin, colors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("billing_cycle_live_preview"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.profile_billing_cycle_preview_label),
                            style = typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                        Surface(
                            shape = shapes.pill,
                            color = colors.inflowContainer,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.profile_billing_cycle_preview_month,
                                    activeMonthName,
                                    previewCycle.year,
                                ),
                                style = typography.labelSmallBold,
                                color = colors.inflow,
                                modifier = Modifier.padding(
                                    horizontal = spacing.compactPillHorizontal,
                                    vertical = spacing.xs,
                                ),
                            )
                        }
                    }

                    Text(
                        text = stringResource(
                            R.string.profile_billing_cycle_preview_range,
                            startLabel,
                            endLabel,
                        ),
                        style = typography.titleSmallBold,
                        color = colors.onSurface,
                    )

                    if (previewCycle.isCustomRange) {
                        Surface(
                            shape = shapes.pill,
                            color = colors.primary.copy(alpha = FinnerAlpha.tintedContainer),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.profile_billing_cycle_custom_duration_badge,
                                    previewCycle.durationDays,
                                ),
                                style = typography.labelSmall,
                                color = colors.primary,
                                modifier = Modifier.padding(
                                    horizontal = spacing.badgeHorizontal,
                                    vertical = spacing.badgeVertical,
                                ),
                            )
                        }
                    } else if (previewCycle.wasShiftedForWeekend) {
                        Surface(
                            shape = shapes.pill,
                            color = colors.primary.copy(alpha = FinnerAlpha.tintedContainer),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.profile_billing_cycle_weekend_shifted_badge,
                                    shiftedFromLabel,
                                ),
                                style = typography.labelSmall,
                                color = colors.primary,
                                modifier = Modifier.padding(
                                    horizontal = spacing.badgeHorizontal,
                                    vertical = spacing.badgeVertical,
                                ),
                            )
                        }
                    } else if (!BillingCycleCalculator.isCustomCycle(preferences)) {
                        Text(
                            text = stringResource(R.string.profile_billing_cycle_calendar_mode_hint),
                            style = typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    activePickerTarget?.let { target ->
        val initialDate = when (target) {
            CustomDatePickerTarget.START -> effectiveCustomStart
            CustomDatePickerTarget.END -> effectiveCustomEnd
        }
        val minUtcMillis = if (target == CustomDatePickerTarget.END) {
            effectiveCustomStart.toUtcEpochMillis()
        } else {
            null
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.toUtcEpochMillis(),
            selectableDates = remember(minUtcMillis) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        minUtcMillis == null || utcTimeMillis >= minUtcMillis
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { activePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedDate = datePickerState.selectedDateMillis?.toUtcLocalDate()
                        if (selectedDate != null) {
                            when (target) {
                                CustomDatePickerTarget.START -> {
                                    val nextEnd = if (effectiveCustomEnd.isBefore(selectedDate)) {
                                        selectedDate.plusMonths(1).minusDays(1)
                                    } else {
                                        effectiveCustomEnd
                                    }
                                    onCustomBillingCycleRangeChange(selectedDate, nextEnd)
                                }
                                CustomDatePickerTarget.END -> {
                                    val safeEnd = if (selectedDate.isBefore(effectiveCustomStart)) {
                                        effectiveCustomStart
                                    } else {
                                        selectedDate
                                    }
                                    onCustomBillingCycleRangeChange(effectiveCustomStart, safeEnd)
                                }
                            }
                        }
                        activePickerTarget = null
                    },
                ) {
                    Text(text = stringResource(CoreUiR.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { activePickerTarget = null }) {
                    Text(text = stringResource(CoreUiR.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun CustomDatePickerTile(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography

    Surface(
        onClick = onClick,
        shape = shapes.actionButton,
        color = colors.surfaceContainerHigh,
        border = BorderStroke(sizes.borderThin, colors.cardBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(sizes.iconSm),
                )
                Text(
                    text = label,
                    style = typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = typography.bodyMediumSemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StepperCircleButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val colors = FinnerTheme.colors
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shapes.pill,
        color = if (enabled) colors.surfaceContainer else colors.surfaceContainer.copy(alpha = FinnerAlpha.dividerSubtle),
        border = BorderStroke(sizes.borderThin, colors.cardBorder),
        modifier = Modifier
            .size(sizes.iconButtonMd)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = FinnerAlpha.unselectedBorder),
                modifier = Modifier.size(sizes.iconMd),
            )
        }
    }
}

private fun suggestInitialCustomRange(
    today: LocalDate,
    preferences: BillingCyclePreferences,
): Pair<LocalDate, LocalDate> {
    val monthlyOnly = preferences.copy(mode = BillingCycleMode.MONTHLY)
    val currentMonthly = BillingCycleCalculator.resolveActiveCycle(today, monthlyOnly)
    val daysRemaining = ChronoUnit.DAYS.between(today, currentMonthly.endDate)
    val suggestedEnd = if (daysRemaining >= MIN_DAYS_REMAINING_FOR_CURRENT_END) {
        currentMonthly.endDate
    } else {
        val nextYm = YearMonth.of(currentMonthly.year, currentMonthly.month).plusMonths(1)
        BillingCycleCalculator.cycleForMonth(nextYm.year, nextYm.monthValue, monthlyOnly).endDate
    }
    return today to suggestedEnd
}

private fun LocalDate.toUtcEpochMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toUtcLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@Preview(name = "Billing Cycle Monthly - Light", showBackground = true)
@Preview(name = "Billing Cycle Monthly - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BillingCycleSettingsCardMonthlyPreview() {
    FinnerTheme {
        Surface(color = FinnerTheme.colors.background) {
            BillingCycleSettingsCard(
                preferences = BillingCyclePreferences(
                    mode = BillingCycleMode.MONTHLY,
                    monthStartDay = 25,
                    shiftEarlierOnWeekends = true,
                ),
                onBillingCycleModeChange = {},
                onMonthStartDayChange = {},
                onShiftEarlierOnWeekendsToggle = {},
                onCustomBillingCycleRangeChange = { _, _ -> },
                today = LocalDate.of(2026, 1, 23),
                modifier = Modifier.padding(FinnerTheme.spacing.screenHorizontal),
            )
        }
    }
}

@Preview(name = "Billing Cycle Custom - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BillingCycleSettingsCardCustomPreview() {
    FinnerTheme {
        Surface(color = FinnerTheme.colors.background) {
            BillingCycleSettingsCard(
                preferences = BillingCyclePreferences(
                    mode = BillingCycleMode.CUSTOM_RANGE,
                    monthStartDay = 25,
                    customStartDateEpochDay = LocalDate.of(2026, 12, 17).toEpochDay(),
                    customEndDateEpochDay = LocalDate.of(2027, 1, 24).toEpochDay(),
                ),
                onBillingCycleModeChange = {},
                onMonthStartDayChange = {},
                onShiftEarlierOnWeekendsToggle = {},
                onCustomBillingCycleRangeChange = { _, _ -> },
                today = LocalDate.of(2026, 12, 17),
                modifier = Modifier.padding(FinnerTheme.spacing.screenHorizontal),
            )
        }
    }
}
