package com.lrds.finner.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class FinnerSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 24.dp,
    val xxxl: Dp = 32.dp,
    val screenHorizontal: Dp = 16.dp,
    val topBarHorizontal: Dp = 20.dp,
    val topBarVertical: Dp = 12.dp,
    val sheetHorizontal: Dp = 20.dp,
    val sheetVertical: Dp = 12.dp,
    val sheetBottomPadding: Dp = 16.dp,
    val cardPadding: Dp = 16.dp,
    val cardPaddingCompactHorizontal: Dp = 12.dp,
    val cardPaddingCompactVertical: Dp = 8.dp,
    val sectionGap: Dp = 16.dp,
    val itemGap: Dp = 12.dp,
    val pillHorizontal: Dp = 16.dp,
    val pillVertical: Dp = 8.dp,
    val compactPillHorizontal: Dp = 12.dp,
    val compactPillVertical: Dp = 6.dp,
    val badgeHorizontal: Dp = 8.dp,
    val badgeVertical: Dp = 2.dp,
    val fabGap: Dp = 12.dp,
    val floatingNavBottomMargin: Dp = 12.dp,
    val floatingNavBottomClearance: Dp = 124.dp,
    val detailListBottomClearance: Dp = 36.dp,
)

val DefaultFinnerSpacing = FinnerSpacing()

val LocalFinnerSpacing = staticCompositionLocalOf { DefaultFinnerSpacing }
