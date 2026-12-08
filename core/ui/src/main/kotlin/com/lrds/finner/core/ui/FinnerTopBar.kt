package com.lrds.finner.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.lrds.finner.core.designsystem.theme.FinnerTheme
import com.lrds.finner.core.i18n.LocaleFormatters

@Composable
fun YearTitleSelector(
    selectedYear: Int,
    availableYears: List<Int>,
    onYearSelected: (Int) -> Unit,
    onAddNextYear: () -> Unit,
    onDeleteYear: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val sortedYears = remember(availableYears, selectedYear) {
        (availableYears + selectedYear).distinct().sorted()
    }
    val nextYear = (sortedYears.maxOrNull() ?: selectedYear) + 1

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(FinnerTheme.shapes.rowItem)
                .clickable { expanded = true }
                .padding(vertical = FinnerTheme.spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinnerTheme.spacing.xxs),
        ) {
            Text(
                text = stringResource(R.string.app_title_year, selectedYear),
                style = FinnerTheme.typography.headlineMedium,
                color = FinnerTheme.colors.onSurface,
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = stringResource(R.string.year_select_cd),
                tint = FinnerTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(FinnerTheme.sizes.iconXxl),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            sortedYears.forEach { year ->
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = year.toString(),
                                style = if (year == selectedYear) {
                                    FinnerTheme.typography.bodyMediumBold
                                } else {
                                    FinnerTheme.typography.bodyMedium
                                },
                                color = if (year == selectedYear) {
                                    FinnerTheme.colors.primary
                                } else {
                                    FinnerTheme.colors.onSurface
                                },
                            )
                            if (sortedYears.size > 1) {
                                IconButton(
                                    onClick = {
                                        expanded = false
                                        onDeleteYear(year)
                                    },
                                    modifier = Modifier.size(FinnerTheme.sizes.iconButtonMd),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = stringResource(R.string.year_delete_cd, year),
                                        tint = FinnerTheme.colors.error,
                                        modifier = Modifier.size(FinnerTheme.sizes.iconMd),
                                    )
                                }
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onYearSelected(year)
                    },
                )
            }
            HorizontalDivider(color = FinnerTheme.colors.cardBorder)
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = FinnerTheme.colors.primary,
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.year_add_next, nextYear),
                        style = FinnerTheme.typography.bodyMediumSemiBold,
                        color = FinnerTheme.colors.primary,
                    )
                },
                onClick = {
                    expanded = false
                    onAddNextYear()
                },
            )
        }
    }
}

@Composable
fun FinnerTopBar(
    selectedYear: Int,
    availableYears: List<Int>,
    onYearSelected: (Int) -> Unit,
    onAddNextYear: () -> Unit,
    onDeleteYear: (Int) -> Unit,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(
                horizontal = FinnerTheme.spacing.topBarHorizontal,
                vertical = FinnerTheme.spacing.topBarVertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            YearTitleSelector(
                selectedYear = selectedYear,
                availableYears = availableYears,
                onYearSelected = onYearSelected,
                onAddNextYear = onAddNextYear,
                onDeleteYear = onDeleteYear,
            )
            Text(
                text = subtitle,
                style = FinnerTheme.typography.bodySmall,
                color = FinnerTheme.colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailingContent != null) {
            Spacer(modifier = Modifier.size(FinnerTheme.spacing.sm))
            trailingContent()
        }
    }
}

@Composable
fun ExchangeRateChip(
    rate: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = FinnerTheme.shapes.pill,
        color = FinnerTheme.colors.surfaceContainerHigh,
        border = BorderStroke(FinnerTheme.sizes.borderThin, FinnerTheme.colors.cardBorder),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = FinnerTheme.spacing.compactPillHorizontal,
                vertical = FinnerTheme.spacing.compactPillVertical,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinnerTheme.spacing.compactPillVertical),
        ) {
            val appLocale = currentAppLocale()
            Text(
                text = stringResource(
                    R.string.exchange_rate_chip_format,
                    LocaleFormatters.formatDecimal(rate, locale = appLocale),
                ),
                style = FinnerTheme.typography.labelMedium,
                color = FinnerTheme.colors.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = stringResource(R.string.exchange_rate_edit_cd),
                tint = FinnerTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(FinnerTheme.sizes.iconXs),
            )
        }
    }
}
