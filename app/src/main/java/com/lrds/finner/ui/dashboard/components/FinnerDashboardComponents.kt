package com.lrds.finner.ui.dashboard.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.lrds.finner.R
import com.lrds.finner.core.i18n.LocaleFormatters
import com.lrds.finner.core.i18n.currentAppLocale
import com.lrds.finner.ui.navigation.FinnerRoute
import com.lrds.finner.ui.navigation.TOP_LEVEL_DESTINATIONS
import com.lrds.finner.ui.navigation.TopLevelDestination
import com.lrds.finner.ui.theme.FinnerAlpha
import com.lrds.finner.ui.theme.FinnerTheme

// ---------------------------------------------------------------------------------------------
// Theme-aware semantic helpers for Budget Envelopes
// ---------------------------------------------------------------------------------------------

@Composable
@ReadOnlyComposable
fun bucketColorFor(bucketName: String?): Color =
    FinnerTheme.colors.buckets.forName(bucketName)

fun bucketIconFor(bucketName: String?): ImageVector {
    if (bucketName.isNullOrBlank()) return Icons.Default.AccountBalanceWallet
    return when (bucketName.trim().lowercase()) {
        "bills" -> Icons.Default.ReceiptLong
        "reserve" -> Icons.Default.Savings
        "joint" -> Icons.Default.Groups
        "personal" -> Icons.Default.Person
        "trip", "travel", "viagem" -> Icons.Default.Flight
        else -> Icons.Default.AccountBalanceWallet
    }
}

// ---------------------------------------------------------------------------------------------
// Reusable Stitch-style Dark/Light Card & Circular Quick Action Button
// ---------------------------------------------------------------------------------------------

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

// ---------------------------------------------------------------------------------------------
// 1. Top App Bar with Year Selector + Optional Trailing Slot (e.g. Exchange Rate Pill)
// ---------------------------------------------------------------------------------------------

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

// ---------------------------------------------------------------------------------------------
// 2. High-Contrast Revolut-Style Pill Month Tabs (JAN..DEC)
// ---------------------------------------------------------------------------------------------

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

// ---------------------------------------------------------------------------------------------
// 3. Compact Frosted Exchange-Rate Pill Chip ("1 € = R$ 5,50 ✎")
// ---------------------------------------------------------------------------------------------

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

// ---------------------------------------------------------------------------------------------
// 4. Floating Compact-on-Scroll Glass Bottom Navigation Dock (Revolut Style, Navigation 3)
// ---------------------------------------------------------------------------------------------

@Stable
class FloatingNavBarState(
    private val collapseThresholdPx: Float,
    private val expandThresholdPx: Float = collapseThresholdPx,
) {
    var isCompact by mutableStateOf(false)
        private set

    private var accumulatedDeltaPx: Float = 0f

    val connection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            // Compact only when scrollable content actually consumes downward scroll;
            // expand on upward consumed scroll (or overscroll pull-down when already at top).
            val deltaY = when {
                consumed.y != 0f -> consumed.y
                isCompact && available.y > 0f -> available.y
                else -> 0f
            }
            onScrollDelta(deltaY)
            return Offset.Zero
        }
    }

    internal fun onScrollDelta(deltaY: Float) {
        if (deltaY == 0f) return

        if (!isCompact && deltaY > 0f) {
            accumulatedDeltaPx = 0f
            return
        }
        if (isCompact && deltaY < 0f) {
            accumulatedDeltaPx = 0f
            return
        }

        if ((deltaY > 0f && accumulatedDeltaPx < 0f) || (deltaY < 0f && accumulatedDeltaPx > 0f)) {
            accumulatedDeltaPx = 0f
        }

        accumulatedDeltaPx += deltaY

        when {
            !isCompact && accumulatedDeltaPx <= -collapseThresholdPx -> {
                isCompact = true
                accumulatedDeltaPx = 0f
            }
            isCompact && accumulatedDeltaPx >= expandThresholdPx -> {
                isCompact = false
                accumulatedDeltaPx = 0f
            }
        }
    }

    fun expand() {
        isCompact = false
        accumulatedDeltaPx = 0f
    }

    fun compact() {
        isCompact = true
        accumulatedDeltaPx = 0f
    }
}

@Composable
fun rememberFloatingNavBarState(
    collapseThreshold: Dp = 24.dp,
    expandThreshold: Dp = 24.dp,
): FloatingNavBarState {
    val density = LocalDensity.current
    val collapsePx = with(density) { collapseThreshold.toPx() }
    val expandPx = with(density) { expandThreshold.toPx() }
    return remember(collapsePx, expandPx) {
        FloatingNavBarState(
            collapseThresholdPx = collapsePx,
            expandThresholdPx = expandPx,
        )
    }
}

@Composable
fun FloatingBottomNav(
    selectedRoute: NavKey,
    onSelected: (FinnerRoute) -> Unit,
    visible: Boolean,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
) {
    val dockHorizontalInset by animateDpAsState(
        targetValue = if (isCompact) {
            FinnerTheme.spacing.xxxl
        } else {
            FinnerTheme.spacing.screenHorizontal
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "navDockHorizontalInset",
    )
    val dockVerticalPadding by animateDpAsState(
        targetValue = if (isCompact) {
            FinnerTheme.spacing.xs
        } else {
            FinnerTheme.spacing.compactPillVertical
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "navDockVerticalPadding",
    )

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(initialOffsetY = { it * 2 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it * 2 }) + fadeOut(),
    ) {
        Surface(
            shape = FinnerTheme.shapes.navDock,
            color = FinnerTheme.colors.navDockBackground,
            border = BorderStroke(FinnerTheme.sizes.borderThin, FinnerTheme.colors.cardBorder),
            shadowElevation = FinnerTheme.elevation.floatingDock,
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = dockHorizontalInset)
                .fillMaxWidth()
                .testTag("floating_bottom_nav"),
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = FinnerTheme.spacing.compactPillVertical,
                    vertical = dockVerticalPadding,
                ),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TOP_LEVEL_DESTINATIONS.forEach { destination ->
                    FloatingNavItem(
                        destination = destination,
                        selected = destination.route == selectedRoute,
                        isCompact = isCompact,
                        onClick = { onSelected(destination.route) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("nav_tab_${destination.testTagKey}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingNavItem(
    destination: TopLevelDestination,
    selected: Boolean,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeBg = FinnerTheme.colors.primary.copy(alpha = FinnerAlpha.tintedContainer)
    val containerColor by animateColorAsState(
        targetValue = if (selected) activeBg else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "navItemContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            FinnerTheme.colors.primary
        } else {
            FinnerTheme.colors.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 180),
        label = "navItemContentColor",
    )
    val itemVerticalPadding by animateDpAsState(
        targetValue = if (isCompact) {
            FinnerTheme.spacing.xs
        } else {
            FinnerTheme.spacing.sm
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "navItemVerticalPadding",
    )

    val destinationLabel = stringResource(destination.labelRes)
    Surface(
        onClick = onClick,
        shape = FinnerTheme.shapes.navDockItem,
        color = containerColor,
        modifier = modifier
            .heightIn(min = FinnerTheme.sizes.minTouchTarget)
            .widthIn(min = FinnerTheme.sizes.minTouchTarget)
            .semantics {
                role = Role.Tab
                this.selected = selected
                contentDescription = destinationLabel
            },
    ) {
        Column(
            modifier = Modifier.padding(vertical = itemVerticalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = null,
                modifier = Modifier.size(FinnerTheme.sizes.iconXl),
                tint = contentColor,
            )
            AnimatedVisibility(
                visible = !isCompact,
                enter = fadeIn(animationSpec = tween(durationMillis = 180, delayMillis = 40)) +
                    expandVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        expandFrom = Alignment.Top,
                    ),
                exit = fadeOut(animationSpec = tween(durationMillis = 120)) +
                    shrinkVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        shrinkTowards = Alignment.Top,
                    ),
            ) {
                Text(
                    text = destinationLabel,
                    style = if (selected) {
                        FinnerTheme.typography.labelSmallBold
                    } else {
                        FinnerTheme.typography.labelSmallMedium
                    },
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = FinnerTheme.spacing.xxs),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 5. Ambient Revolut Top Aura Modifier & Edge-to-Edge Floating Dock Scaffold
// ---------------------------------------------------------------------------------------------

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

@Composable
fun FinnerFloatingScaffold(
    selectedTopLevelRoute: NavKey,
    onDestinationSelected: (FinnerRoute) -> Unit,
    showBottomBar: Boolean,
    fabLabel: String?,
    onFabClick: () -> Unit,
    modifier: Modifier = Modifier,
    barState: FloatingNavBarState = rememberFloatingNavBarState(),
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val colors = FinnerTheme.colors

    LaunchedEffect(selectedTopLevelRoute, showBottomBar) {
        if (showBottomBar) {
            barState.expand()
        }
    }

    val fabBottomPadding by animateDpAsState(
        targetValue = when {
            !showBottomBar -> spacing.screenHorizontal
            barState.isCompact -> sizes.floatingNavCompactSlotHeight + spacing.fabGap
            else -> sizes.floatingNavSlotHeight + spacing.fabGap
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "fabBottomPadding",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .nestedScroll(barState.connection),
    ) {
        content()

        AnimatedVisibility(
            visible = fabLabel != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = spacing.screenHorizontal, bottom = fabBottomPadding),
        ) {
            ExtendedFloatingActionButton(
                onClick = onFabClick,
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(fabLabel.orEmpty(), style = FinnerTheme.typography.labelLargeBold) },
                shape = FinnerTheme.shapes.pill,
                modifier = Modifier.testTag("finner_fab"),
            )
        }

        FloatingBottomNav(
            selectedRoute = selectedTopLevelRoute,
            onSelected = { route ->
                barState.expand()
                onDestinationSelected(route)
            },
            visible = showBottomBar,
            isCompact = barState.isCompact,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = spacing.floatingNavBottomMargin),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = spacing.screenHorizontal,
                    end = spacing.screenHorizontal,
                    bottom = fabBottomPadding,
                ),
        ) {
            snackbarHost()
        }
    }
}

@Preview(name = "Floating Nav Expanded (Dark)", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun FloatingBottomNavExpandedDarkPreview() {
    FinnerTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(FinnerTheme.colors.background)
                .padding(vertical = FinnerTheme.spacing.lg),
        ) {
            FloatingBottomNav(
                selectedRoute = FinnerRoute.Dashboard,
                onSelected = {},
                visible = true,
                isCompact = false,
            )
        }
    }
}

@Preview(name = "Floating Nav Compact (Dark)", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun FloatingBottomNavCompactDarkPreview() {
    FinnerTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(FinnerTheme.colors.background)
                .padding(vertical = FinnerTheme.spacing.lg),
        ) {
            FloatingBottomNav(
                selectedRoute = FinnerRoute.Dashboard,
                onSelected = {},
                visible = true,
                isCompact = true,
            )
        }
    }
}

@Preview(name = "Floating Nav Compact (Light)", uiMode = Configuration.UI_MODE_NIGHT_NO, showBackground = true)
@Composable
private fun FloatingBottomNavCompactLightPreview() {
    FinnerTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .background(FinnerTheme.colors.background)
                .padding(vertical = FinnerTheme.spacing.lg),
        ) {
            FloatingBottomNav(
                selectedRoute = FinnerRoute.Goals,
                onSelected = {},
                visible = true,
                isCompact = true,
            )
        }
    }
}
