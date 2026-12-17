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
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.lrds.finner.core.designsystem.component.FinnerFilterPill
import com.lrds.finner.core.designsystem.component.FinnerSectionCard
import com.lrds.finner.core.designsystem.theme.FinnerAlpha
import com.lrds.finner.core.designsystem.theme.FinnerTheme
import com.lrds.finner.core.i18n.LocaleFormatters
import com.lrds.finner.core.model.BillingCycleCalculator
import com.lrds.finner.core.model.BillingCyclePreferences
import com.lrds.finner.core.ui.currentAppLocale
import java.time.LocalDate

private val BILLING_CYCLE_DAY_PRESETS = listOf(1, 5, 15, 20, 25)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BillingCycleSettingsCard(
    preferences: BillingCyclePreferences,
    onMonthStartDayChange: (Int) -> Unit,
    onShiftEarlierOnWeekendsToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
) {
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography
    val appLocale = currentAppLocale()

    val safeDay = preferences.safeMonthStartDay
    val canDecrease = safeDay > BillingCyclePreferences.MIN_MONTH_START_DAY
    val canIncrease = safeDay < BillingCyclePreferences.MAX_MONTH_START_DAY

    val activeCycle = remember(today, preferences) {
        BillingCycleCalculator.resolveActiveCycle(today, preferences)
    }
    val activeMonthName = remember(activeCycle.month, appLocale) {
        LocaleFormatters.monthFullName(activeCycle.month, appLocale)
    }
    val startLabel = remember(activeCycle.startDate, appLocale) {
        LocaleFormatters.formatShortDayMonth(activeCycle.startDate, appLocale)
    }
    val endLabel = remember(activeCycle.endDate, appLocale) {
        LocaleFormatters.formatShortDayMonth(activeCycle.endDate, appLocale)
    }
    val shiftedFromLabel = remember(activeCycle.nominalStartDate, appLocale) {
        LocaleFormatters.formatWeekdayShortDayMonth(activeCycle.nominalStartDate, appLocale)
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
                                    activeCycle.year,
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

                    if (activeCycle.wasShiftedForWeekend) {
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
}

@Composable
private fun StepperCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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

@Preview(name = "Billing Cycle - Light", showBackground = true)
@Preview(name = "Billing Cycle - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BillingCycleSettingsCardPreview() {
    FinnerTheme {
        Surface(color = FinnerTheme.colors.background) {
            BillingCycleSettingsCard(
                preferences = BillingCyclePreferences(
                    monthStartDay = 25,
                    shiftEarlierOnWeekends = true,
                ),
                onMonthStartDayChange = {},
                onShiftEarlierOnWeekendsToggle = {},
                today = LocalDate.of(2026, 1, 23),
                modifier = Modifier.padding(FinnerTheme.spacing.screenHorizontal),
            )
        }
    }
}
