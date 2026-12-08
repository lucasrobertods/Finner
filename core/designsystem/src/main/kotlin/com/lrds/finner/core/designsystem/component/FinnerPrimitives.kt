package com.lrds.finner.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.lrds.finner.core.designsystem.theme.FinnerAlpha
import com.lrds.finner.core.designsystem.theme.FinnerTheme

@Composable
@ReadOnlyComposable
fun bucketColorFor(bucketName: String?): Color =
    FinnerTheme.colors.buckets.forName(bucketName)

fun bucketIconFor(bucketName: String?): ImageVector {
    if (bucketName.isNullOrBlank()) return Icons.Default.AccountBalanceWallet
    return when (bucketName.trim().lowercase()) {
        "bills" -> Icons.AutoMirrored.Filled.ReceiptLong
        "reserve" -> Icons.Default.Savings
        "joint" -> Icons.Default.Groups
        "personal" -> Icons.Default.Person
        "trip", "travel", "viagem" -> Icons.Default.Flight
        else -> Icons.Default.AccountBalanceWallet
    }
}

@Composable
fun FinnerSectionCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(FinnerTheme.spacing.cardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = FinnerTheme.shapes.sectionCard
    val border = BorderStroke(FinnerTheme.sizes.borderThin, FinnerTheme.colors.cardBorder)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = FinnerTheme.colors.surfaceContainer,
            border = border,
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = FinnerTheme.colors.surfaceContainer,
            border = border,
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    }
}

@Composable
fun CircularQuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FinnerTheme.spacing.sm),
    ) {
        Surface(
            onClick = onClick,
            shape = FinnerTheme.shapes.pill,
            color = if (emphasized) {
                FinnerTheme.colors.inverseSurface
            } else {
                FinnerTheme.colors.surfaceContainerHigh
            },
            border = if (emphasized) {
                null
            } else {
                BorderStroke(FinnerTheme.sizes.borderThin, FinnerTheme.colors.cardBorder)
            },
            modifier = Modifier.size(FinnerTheme.sizes.quickActionButton),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (emphasized) {
                        FinnerTheme.colors.inverseOnSurface
                    } else {
                        FinnerTheme.colors.onSurface
                    },
                    modifier = Modifier.size(FinnerTheme.sizes.iconXl),
                )
            }
        }
        Text(
            text = label,
            style = FinnerTheme.typography.labelMedium,
            color = FinnerTheme.colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun FinnerFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    Surface(
        onClick = onClick,
        shape = FinnerTheme.shapes.pill,
        color = if (selected) colors.inverseSurface else colors.surfaceContainerHigh,
        border = if (selected) null else BorderStroke(FinnerTheme.sizes.borderThin, colors.cardBorder),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = if (selected) {
                FinnerTheme.typography.labelMediumBold
            } else {
                FinnerTheme.typography.labelMediumMedium
            },
            color = if (selected) colors.inverseOnSurface else colors.onSurfaceVariant,
            modifier = Modifier.padding(
                horizontal = spacing.pillHorizontal,
                vertical = spacing.pillVertical,
            ),
        )
    }
}

@Composable
fun MonthPillTabs(
    months: List<String>,
    selectedIndex: Int,
    onMonthSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        listState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            horizontal = FinnerTheme.spacing.topBarHorizontal,
            vertical = FinnerTheme.spacing.compactPillVertical,
        ),
        horizontalArrangement = Arrangement.spacedBy(FinnerTheme.spacing.sm),
    ) {
        itemsIndexed(months) { index, label ->
            MonthPill(
                label = label,
                selected = index == selectedIndex,
                onClick = { onMonthSelected(index) },
            )
        }
    }
}

@Composable
private fun MonthPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = FinnerTheme.shapes.pill,
        color = if (selected) {
            FinnerTheme.colors.inverseSurface
        } else {
            FinnerTheme.colors.surfaceContainerHigh
        },
        border = if (selected) {
            null
        } else {
            BorderStroke(FinnerTheme.sizes.borderThin, FinnerTheme.colors.cardBorder)
        },
        modifier = Modifier
            .heightIn(min = FinnerTheme.sizes.pillMinHeight)
            .widthIn(min = FinnerTheme.sizes.monthPillMinWidth),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(
                horizontal = FinnerTheme.spacing.pillHorizontal,
                vertical = FinnerTheme.spacing.pillVertical,
            ),
        ) {
            Text(
                text = label,
                style = if (selected) {
                    FinnerTheme.typography.labelLargeBold
                } else {
                    FinnerTheme.typography.labelLargeMedium
                },
                color = if (selected) {
                    FinnerTheme.colors.inverseOnSurface
                } else {
                    FinnerTheme.colors.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
fun Modifier.finnerTopAura(enabled: Boolean = true): Modifier {
    val colors = FinnerTheme.colors
    val auraStart = colors.heroGradientStart
    return this
        .background(colors.background)
        .then(
            if (enabled) {
                Modifier.background(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to auraStart.copy(alpha = FinnerAlpha.auraTop),
                            0.28f to auraStart.copy(alpha = FinnerAlpha.auraMid),
                            0.52f to Color.Transparent,
                        ),
                    ),
                )
            } else {
                Modifier
            },
        )
}
