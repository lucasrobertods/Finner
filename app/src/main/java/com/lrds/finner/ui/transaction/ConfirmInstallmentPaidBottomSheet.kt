package com.lrds.finner.ui.transaction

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.lrds.finner.R
import com.lrds.finner.core.currency.CurrencyConverter
import com.lrds.finner.core.i18n.currentAppLocale
import com.lrds.finner.data.local.entity.CurrencyCode
import com.lrds.finner.data.local.entity.InstallmentContractEntity
import com.lrds.finner.data.local.entity.TransactionType
import com.lrds.finner.domain.model.ActiveInstallmentItem
import com.lrds.finner.ui.theme.FinnerTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmInstallmentPaidBottomSheet(
    item: ActiveInstallmentItem,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val appLocale = currentAppLocale()
    val colors = FinnerTheme.colors
    val shapes = FinnerTheme.shapes

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = shapes.bottomSheet,
        modifier = Modifier.testTag("installment_confirm_sheet"),
    ) {
        ConfirmInstallmentPaidSheetContent(
            item = item,
            onDismiss = onDismiss,
            onConfirm = onConfirm,
        )
    }
}

@Composable
internal fun ConfirmInstallmentPaidSheetContent(
    item: ActiveInstallmentItem,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appLocale = currentAppLocale()
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography

    val markingAsPaid = !item.isPaid
    val statusAccent = if (markingAsPaid) colors.inflow else colors.warning
    val statusContainer = if (markingAsPaid) colors.inflowContainer else colors.warningContainer
    val statusOnAccent = if (markingAsPaid) colors.onInflow else colors.onWarning
    val statusIcon = if (markingAsPaid) {
        Icons.Default.CheckCircle
    } else {
        Icons.Default.RadioButtonUnchecked
    }

    val titleRes = if (markingAsPaid) {
        R.string.installment_confirm_mark_paid_title
    } else {
        R.string.installment_confirm_unmark_paid_title
    }
    val messageRes = if (markingAsPaid) {
        R.string.installment_confirm_mark_paid_message
    } else {
        R.string.installment_confirm_unmark_paid_message
    }
    val actionRes = if (markingAsPaid) {
        R.string.installment_confirm_mark_paid_action
    } else {
        R.string.installment_confirm_unmark_paid_action
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.sheetHorizontal, vertical = spacing.sheetVertical),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.iconBadgeMd)
                    .clip(shapes.pill)
                    .background(statusContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusAccent,
                    modifier = Modifier.size(sizes.iconLg),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                Text(
                    text = stringResource(titleRes),
                    style = typography.titleLarge,
                    color = colors.onSurface,
                )
                Text(
                    text = stringResource(messageRes),
                    style = typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        // Installment summary card: title, cycle (k/N), category, and formatted amount
        Surface(
            shape = shapes.sectionCard,
            color = colors.surfaceContainer,
            border = BorderStroke(sizes.borderThin, colors.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.cardPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = item.projection.contract.name,
                        style = typography.titleSmallBold,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Surface(
                            shape = shapes.pill,
                            color = colors.brazilContainer,
                        ) {
                            Text(
                                text = item.projection.badgeText,
                                style = typography.labelSmallBold,
                                color = colors.brazilAccent,
                                modifier = Modifier.padding(
                                    horizontal = spacing.badgeHorizontal,
                                    vertical = spacing.badgeVertical,
                                ),
                            )
                        }
                        if (item.categoryName.isNotBlank()) {
                            Text(
                                text = item.categoryName,
                                style = typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyConverter.formatCents(item.amountOriginalCents, item.currency, locale = appLocale),
                        style = FinnerTheme.numericStyles.rowAmountBold,
                        color = colors.onSurface,
                        maxLines = 1,
                    )
                    if (item.currency == CurrencyCode.BRL) {
                        Text(
                            text = stringResource(
                                R.string.dashboard_approx_amount,
                                CurrencyConverter.formatCents(item.amountEurCents, CurrencyCode.EUR, locale = appLocale),
                            ),
                            style = FinnerTheme.numericStyles.metaAmount,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = shapes.actionButton,
                border = BorderStroke(sizes.borderThin, colors.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .testTag("installment_cancel_action"),
            ) {
                Text(
                    text = stringResource(R.string.installment_confirm_cancel_action),
                    style = typography.labelLarge,
                    color = colors.onSurface,
                )
            }
            Button(
                onClick = onConfirm,
                shape = shapes.actionButton,
                colors = ButtonDefaults.buttonColors(
                    containerColor = statusAccent,
                    contentColor = statusOnAccent,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("installment_confirm_action"),
            ) {
                Text(
                    text = stringResource(actionRes),
                    style = typography.labelLargeBold,
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.sheetBottomPadding))
    }
}

@Preview(name = "Confirm Mark Paid - Light", showBackground = true)
@Preview(name = "Confirm Mark Paid - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ConfirmInstallmentPaidPreview() {
    val contract = InstallmentContractEntity(
        id = "preview_inst",
        description = "Car Loan",
        monthlyAmountCents = 1450_00L,
        currency = CurrencyCode.BRL,
        startYear = 2026,
        startMonth = 1,
        initialInstallmentNumber = 34,
        totalInstallments = 48,
        categoryId = "cat_br",
        type = TransactionType.EXPENSE_BRAZIL,
    )
    val projection = contract.projectForMonth(2026, 12)!!
    val item = ActiveInstallmentItem(
        projection = projection,
        amountOriginalCents = 1450_00L,
        currency = CurrencyCode.BRL,
        amountEurCents = 263_64L,
        categoryName = "Brazil",
        isPaid = false,
    )
    FinnerTheme {
        Surface(color = FinnerTheme.colors.surfaceContainerLow) {
            ConfirmInstallmentPaidSheetContent(
                item = item,
                onDismiss = {},
                onConfirm = {},
            )
        }
    }
}
