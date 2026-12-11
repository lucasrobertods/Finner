package com.lrds.finner.core.designsystem.component

import android.content.res.Configuration
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import com.lrds.finner.core.designsystem.theme.FinnerAlpha
import com.lrds.finner.core.designsystem.theme.FinnerTheme

@Immutable
data class FloatingNavBarItem<T>(
    val key: T,
    val testTagKey: String,
    val label: String? = null,
    @param:StringRes val labelRes: Int? = null,
    val icon: ImageVector,
)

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

        val directionChanged =
            (deltaY > 0f && accumulatedDeltaPx < 0f) || (deltaY < 0f && accumulatedDeltaPx > 0f)
        if (directionChanged) {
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
fun <T> FloatingBottomNav(
    items: List<FloatingNavBarItem<T>>,
    selectedKey: T,
    onSelect: (T) -> Unit,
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
                items.forEach { item ->
                    FloatingNavItem(
                        item = item,
                        selected = item.key == selectedKey,
                        isCompact = isCompact,
                        onClick = { onSelect(item.key) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("nav_tab_${item.testTagKey}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> FloatingNavItem(
    item: FloatingNavBarItem<T>,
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

    val destinationLabel = item.labelRes?.let { stringResource(it) } ?: item.label.orEmpty()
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
                imageVector = item.icon,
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

@Composable
fun <T> FinnerFloatingScaffold(
    navItems: List<FloatingNavBarItem<T>>,
    selectedKey: T,
    onDestinationSelect: (T) -> Unit,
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

    LaunchedEffect(selectedKey, showBottomBar) {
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
            items = navItems,
            selectedKey = selectedKey,
            onSelect = { key ->
                barState.expand()
                onDestinationSelect(key)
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

private val PreviewNavItems = listOf(
    FloatingNavBarItem(key = "months", testTagKey = "months", label = "Months", icon = Icons.Default.CalendarMonth),
    FloatingNavBarItem(key = "goals", testTagKey = "goals", label = "Goals", icon = Icons.Default.TrackChanges),
    FloatingNavBarItem(key = "history", testTagKey = "history", label = "History", icon = Icons.Default.History),
    FloatingNavBarItem(key = "profile", testTagKey = "profile", label = "Profile", icon = Icons.Default.Person),
)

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
                items = PreviewNavItems,
                selectedKey = "months",
                onSelect = {},
                visible = true,
                isCompact = false,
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
                items = PreviewNavItems,
                selectedKey = "goals",
                onSelect = {},
                visible = true,
                isCompact = true,
            )
        }
    }
}
