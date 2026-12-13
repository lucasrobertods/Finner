package com.lrds.finner.feature.dashboard

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.lrds.finner.core.designsystem.theme.FinnerAlpha
import com.lrds.finner.core.designsystem.theme.FinnerTheme
import com.lrds.finner.core.i18n.LocaleFormatters
import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.CurrencyCode
import com.lrds.finner.core.model.PendingTransactionSuggestion
import com.lrds.finner.core.model.TransactionType
import com.lrds.finner.core.ui.currentAppLocale
import com.lrds.finner.core.ui.formatDisplayAmount
import java.time.Instant
import java.time.ZoneId

@Composable
fun PendingSuggestionsBanner(
    suggestions: List<PendingTransactionSuggestion>,
    onReviewClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latest = suggestions.firstOrNull() ?: return
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography

    Surface(
        onClick = onReviewClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("pending_suggestions_banner"),
        shape = shapes.sectionCard,
        color = colors.primary.copy(alpha = FinnerAlpha.tintedContainer),
        border = BorderStroke(
            width = sizes.borderThin,
            color = colors.primary.copy(alpha = FinnerAlpha.unselectedBorder),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.cardPadding, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.iconBadgeMd)
                    .clip(shapes.pill)
                    .background(colors.primary.copy(alpha = FinnerAlpha.selectedContainer)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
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
                    text = if (suggestions.size == 1) {
                        stringResource(R.string.dashboard_pending_suggestions_title_one)
                    } else {
                        stringResource(R.string.dashboard_pending_suggestions_title_many, suggestions.size)
                    },
                    style = typography.titleSmallBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.dashboard_pending_suggestions_preview,
                        latest.sourceAppName,
                        formatDisplayAmount(latest.amountCents, latest.currency),
                        latest.merchant,
                    ),
                    style = typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.dashboard_pending_suggestions_review_cd),
                tint = colors.primary,
                modifier = Modifier.size(sizes.iconLg),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingSuggestionsInboxSheet(
    suggestions: List<PendingTransactionSuggestion>,
    categories: List<Category>,
    onReviewSuggestion: (PendingTransactionSuggestion) -> Unit,
    onDismissSuggestion: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismissSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography
    val categoriesById = remember(categories) { categories.associateBy { it.id } }

    ModalBottomSheet(
        onDismissRequest = onDismissSheet,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = shapes.bottomSheet,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.sheetHorizontal, vertical = spacing.sheetVertical),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    Text(
                        text = stringResource(R.string.suggestions_inbox_title),
                        style = typography.titleLarge,
                        color = colors.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.suggestions_inbox_subtitle),
                        style = typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (suggestions.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            onClearAll()
                            onDismissSheet()
                        },
                        modifier = Modifier.testTag("btn_clear_all_suggestions"),
                    ) {
                        Text(
                            text = stringResource(R.string.suggestions_inbox_clear_all),
                            style = typography.labelLarge,
                            color = colors.error,
                        )
                    }
                }
            }

            if (suggestions.isEmpty()) {
                Text(
                    text = stringResource(R.string.suggestions_inbox_empty),
                    style = typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = spacing.lg),
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(
                        items = suggestions,
                        key = { it.id },
                    ) { suggestion ->
                        val categoryName = suggestion.suggestedCategoryId?.let { categoriesById[it]?.name }
                        PendingSuggestionCard(
                            suggestion = suggestion,
                            suggestedCategoryName = categoryName,
                            onReview = { onReviewSuggestion(suggestion) },
                            onDismiss = { onDismissSuggestion(suggestion.id) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.sheetBottomPadding))
        }
    }
}

@Composable
private fun PendingSuggestionCard(
    suggestion: PendingTransactionSuggestion,
    suggestedCategoryName: String?,
    onReview: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography
    val appLocale = currentAppLocale()

    val formattedDate = remember(suggestion.timestampEpochMillis, appLocale) {
        val localDate = Instant.ofEpochMilli(suggestion.timestampEpochMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        LocaleFormatters.formatLocalDate(localDate, appLocale)
    }

    Surface(
        shape = shapes.sectionCard,
        color = colors.surfaceContainer,
        border = BorderStroke(sizes.borderThin, colors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_suggestion_item_${suggestion.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Surface(
                        shape = shapes.pill,
                        color = colors.primary.copy(alpha = FinnerAlpha.tintedContainer),
                    ) {
                        Text(
                            text = suggestion.sourceAppName,
                            style = typography.labelSmallBold,
                            color = colors.primary,
                            modifier = Modifier.padding(
                                horizontal = spacing.compactPillHorizontal,
                                vertical = spacing.xxs,
                            ),
                        )
                    }
                    if (!suggestedCategoryName.isNullOrBlank()) {
                        Surface(
                            shape = shapes.pill,
                            color = colors.surfaceContainerHighest,
                        ) {
                            Text(
                                text = suggestedCategoryName,
                                style = typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(
                                    horizontal = spacing.compactPillHorizontal,
                                    vertical = spacing.xxs,
                                ),
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(sizes.iconButtonSm)
                        .testTag("btn_dismiss_suggestion_${suggestion.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.suggestions_inbox_dismiss_cd),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(sizes.iconMd),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    Text(
                        text = suggestion.merchant,
                        style = typography.titleSmallBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = formattedDate,
                        style = typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Text(
                    text = formatDisplayAmount(
                        amountCents = suggestion.amountCents,
                        currency = suggestion.currency,
                        includeSign = suggestion.transactionType == TransactionType.INCOME,
                    ),
                    style = typography.titleMediumBold,
                    color = if (suggestion.transactionType == TransactionType.INCOME) {
                        colors.inflow
                    } else {
                        colors.onSurface
                    },
                )
            }

            Button(
                onClick = onReview,
                shape = shapes.pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.inverseSurface,
                    contentColor = colors.inverseOnSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_review_suggestion_${suggestion.id}"),
            ) {
                Text(
                    text = stringResource(R.string.suggestions_inbox_review_action),
                    style = typography.labelLargeBold,
                )
            }
        }
    }
}

@Preview(name = "Banner Light", showBackground = true)
@Preview(name = "Banner Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PendingSuggestionsBannerPreview() {
    FinnerTheme {
        PendingSuggestionsBanner(
            suggestions = listOf(
                PendingTransactionSuggestion(
                    id = "s1",
                    fingerprint = "fp1",
                    amountCents = 12_50L,
                    currency = CurrencyCode.EUR,
                    merchant = "Starbucks",
                    sourcePackage = "com.revolut.revolut",
                    sourceAppName = "Revolut",
                    transactionType = TransactionType.EXPENSE_LOCAL,
                    timestampEpochMillis = 1_765_000_000_000L,
                ),
            ),
            onReviewClick = {},
            modifier = Modifier.padding(FinnerTheme.spacing.md),
        )
    }
}
