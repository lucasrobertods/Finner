package com.lrds.finner.ui.transaction

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.lrds.finner.R
import com.lrds.finner.core.currency.CurrencyConverter
import com.lrds.finner.core.i18n.LocaleFormatters
import com.lrds.finner.core.i18n.currentAppLocale
import com.lrds.finner.core.i18n.localizedBucketName
import com.lrds.finner.core.model.HouseholdSession
import com.lrds.finner.data.local.entity.CategoryEntity
import com.lrds.finner.data.local.entity.CurrencyCode
import com.lrds.finner.data.local.entity.InstallmentContractEntity
import com.lrds.finner.data.local.entity.TransactionEntity
import com.lrds.finner.data.local.entity.TransactionType
import com.lrds.finner.ui.dashboard.components.bucketColorFor
import com.lrds.finner.ui.theme.FinnerAlpha
import com.lrds.finner.ui.theme.FinnerTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickTransactionModal(
    monthLabel: String,
    selectedMonth: Int,
    selectedYear: Int = 2026,
    session: HouseholdSession,
    categories: List<CategoryEntity>,
    preselectedCategory: CategoryEntity? = null,
    existingTransaction: TransactionEntity? = null,
    existingInstallmentContract: InstallmentContractEntity? = null,
    onDismiss: () -> Unit,
    onRequestCreateCategory: (TransactionType) -> Unit,
    onSaveSingleTransaction: (
        description: String,
        amountCents: Long,
        currency: CurrencyCode,
        categoryId: String?,
        type: TransactionType,
        userId: String,
        userDisplayName: String,
        applyToSubsequentMonths: Boolean,
    ) -> Unit,
    onSaveInstallmentContract: (
        description: String,
        monthlyAmountCents: Long,
        currency: CurrencyCode,
        initialInstallment: Int,
        totalInstallments: Int,
        categoryId: String?,
        type: TransactionType,
        userId: String,
        userDisplayName: String,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val resources = LocalResources.current
    val appLocale = currentAppLocale()
    val decemberLabel = remember(appLocale) { LocaleFormatters.monthShortLabel(12, appLocale) }
    val isEditingTransaction = existingTransaction != null
    val isEditingInstallment = existingInstallmentContract != null
    val isEditing = isEditingTransaction || isEditingInstallment

    var isInstallment by remember(existingTransaction, existingInstallmentContract) {
        mutableStateOf(isEditingInstallment)
    }
    var selectedType by remember(existingTransaction, existingInstallmentContract, preselectedCategory) {
        mutableStateOf(
            existingTransaction?.type
                ?: existingInstallmentContract?.type
                ?: preselectedCategory?.type
                ?: TransactionType.EXPENSE_LOCAL,
        )
    }
    val selectedCurrency = CurrencyCode.EUR
    var authorDisplayName by remember(existingTransaction, existingInstallmentContract, session.userDisplayName) {
        mutableStateOf(
            existingTransaction?.userDisplayName?.ifBlank { session.userDisplayName }
                ?: existingInstallmentContract?.userDisplayName?.ifBlank { session.userDisplayName }
                ?: session.userDisplayName,
        )
    }
    var description by remember(existingTransaction, existingInstallmentContract, preselectedCategory) {
        mutableStateOf(
            existingTransaction?.description
                ?: existingInstallmentContract?.name
                ?: preselectedCategory?.name
                ?: "",
        )
    }
    var amountText by remember(existingTransaction, existingInstallmentContract) {
        val initialCents = existingTransaction?.amountCents
            ?: existingInstallmentContract?.monthlyAmountCents
        mutableStateOf(
            if (initialCents != null && initialCents > 0L) {
                String.format(Locale.US, "%.2f", initialCents / 100.0)
            } else {
                ""
            },
        )
    }
    var initialInstallmentText by remember(existingInstallmentContract) {
        mutableStateOf((existingInstallmentContract?.initialInstallmentNumber ?: 1).toString())
    }
    var totalInstallmentsText by remember(existingInstallmentContract) {
        mutableStateOf((existingInstallmentContract?.totalInstallments ?: 3).toString())
    }

    val matchingCategories = categories
        .filter { it.year == selectedYear && it.month == selectedMonth && it.type == selectedType }
        .sortedWith(
            compareBy<CategoryEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.envelopeName ?: "" }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
        )

    // Unselected by default unless editing or opened from a category item's '+' button
    var selectedCategoryId by remember(
        existingTransaction,
        existingInstallmentContract,
        preselectedCategory,
        selectedYear,
        selectedMonth,
        selectedType,
    ) {
        val editingCatId = existingTransaction?.categoryId ?: existingInstallmentContract?.categoryId
        val editingType = existingTransaction?.type ?: existingInstallmentContract?.type
        mutableStateOf(
            when {
                editingType == selectedType && editingCatId != null -> {
                    if (matchingCategories.any { it.id == editingCatId }) {
                        editingCatId
                    } else {
                        val referencedCat = categories.firstOrNull { it.id == editingCatId }
                        matchingCategories.firstOrNull {
                            referencedCat != null &&
                                (it.seriesId == referencedCat.seriesId ||
                                    it.name.equals(referencedCat.name, ignoreCase = true))
                        }?.id ?: editingCatId
                    }
                }
                preselectedCategory != null && preselectedCategory.type == selectedType -> preselectedCategory.id
                else -> null
            },
        )
    }

    var descriptionError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var categoryError by remember { mutableStateOf<String?>(null) }
    var installmentError by remember { mutableStateOf<String?>(null) }
    var showSubsequentMonthsPrompt by remember { mutableStateOf(false) }

    fun validateForm(): Boolean {
        val cleanDesc = description.trim()
        descriptionError = if (cleanDesc.isEmpty()) resources.getString(R.string.tx_modal_desc_error) else null

        val cents = CurrencyConverter.parseToCents(amountText)
        amountError = if (cents == null || cents <= 0L) resources.getString(R.string.tx_modal_amount_error) else null

        categoryError = if (selectedCategoryId == null) resources.getString(R.string.tx_modal_category_error) else null

        if (isInstallment) {
            val initNum = initialInstallmentText.toIntOrNull()
            val totalNum = totalInstallmentsText.toIntOrNull()
            installmentError = if (initNum == null || totalNum == null || initNum < 1 || totalNum < initNum) {
                resources.getString(R.string.tx_modal_installment_error)
            } else {
                null
            }
        } else {
            installmentError = null
        }

        return descriptionError == null &&
            amountError == null &&
            categoryError == null &&
            installmentError == null
    }

    fun commitSave(applyToSubsequentMonths: Boolean) {
        if (!validateForm()) return
        val cents = CurrencyConverter.parseToCents(amountText) ?: return
        val cleanDesc = description.trim()
        val cleanMemberName = authorDisplayName.trim().ifEmpty { session.userDisplayName }

        if (isInstallment && (!isEditing || isEditingInstallment)) {
            val initNum = initialInstallmentText.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val totalNum = totalInstallmentsText.toIntOrNull()?.coerceAtLeast(initNum) ?: 3
            onSaveInstallmentContract(
                cleanDesc,
                cents,
                selectedCurrency,
                initNum,
                totalNum,
                selectedCategoryId,
                selectedType,
                session.userId,
                cleanMemberName,
            )
        } else {
            onSaveSingleTransaction(
                cleanDesc,
                cents,
                selectedCurrency,
                selectedCategoryId,
                selectedType,
                existingTransaction?.userId ?: session.userId,
                cleanMemberName,
                applyToSubsequentMonths,
            )
        }
        onDismiss()
    }

    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = shapes.bottomSheet,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.sheetHorizontal, vertical = spacing.sheetVertical),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = stringResource(
                    if (isEditing) R.string.tx_modal_edit_title else R.string.tx_modal_new_title,
                    monthLabel,
                    selectedYear,
                ),
                style = typography.titleLarge,
                color = colors.onSurface,
            )

            // Entry Mode: Single Transaction vs Multi-Month Installment Contract (only when creating)
            if (!isEditing) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !isInstallment,
                        onClick = {
                            isInstallment = false
                            showSubsequentMonthsPrompt = false
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    ) {
                        Text(stringResource(R.string.tx_modal_mode_single))
                    }
                    SegmentedButton(
                        selected = isInstallment,
                        onClick = {
                            isInstallment = true
                            showSubsequentMonthsPrompt = false
                            if (selectedType == TransactionType.INCOME) {
                                selectedType = TransactionType.EXPENSE_BRAZIL
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    ) {
                        Text(stringResource(R.string.tx_modal_mode_installment))
                    }
                }
            }

            // Transaction Type: INCOME, EXPENSE_LOCAL, EXPENSE_BRAZIL
            val availableTypes = if (isInstallment) {
                listOf(TransactionType.EXPENSE_BRAZIL, TransactionType.EXPENSE_LOCAL)
            } else {
                TransactionType.entries
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                availableTypes.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = selectedType == type,
                        onClick = {
                            selectedType = type
                            showSubsequentMonthsPrompt = false
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = availableTypes.size,
                        ),
                    ) {
                        Text(stringResource(type.labelRes))
                    }
                }
            }

            // Description + Amount (EUR €)
            OutlinedTextField(
                value = description,
                onValueChange = {
                    description = it
                    if (descriptionError != null) descriptionError = null
                },
                label = {
                    Text(
                        stringResource(
                            if (isInstallment) R.string.tx_modal_desc_installment_label else R.string.tx_modal_desc_single_label,
                        ),
                    )
                },
                isError = descriptionError != null,
                supportingText = descriptionError?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    if (amountError != null) amountError = null
                },
                label = {
                    Text(
                        stringResource(
                            if (isInstallment) R.string.tx_modal_amount_installment_label else R.string.tx_modal_amount_single_label,
                        ),
                    )
                },
                isError = amountError != null,
                supportingText = amountError?.let { err -> { Text(err) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (isInstallment && (!isEditing || isEditingInstallment)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    OutlinedTextField(
                        value = initialInstallmentText,
                        onValueChange = {
                            initialInstallmentText = it.filter(Char::isDigit)
                            installmentError = null
                        },
                        label = {
                            Text(
                                if (isEditingInstallment) {
                                    stringResource(R.string.tx_modal_initial_installment_edit_label)
                                } else {
                                    stringResource(R.string.tx_modal_initial_installment_month_label, monthLabel)
                                },
                            )
                        },
                        isError = installmentError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = totalInstallmentsText,
                        onValueChange = {
                            totalInstallmentsText = it.filter(Char::isDigit)
                            installmentError = null
                        },
                        label = { Text(stringResource(R.string.tx_modal_total_installments_label)) },
                        isError = installmentError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (installmentError != null) {
                    Text(
                        text = installmentError!!,
                        style = typography.bodySmall,
                        color = colors.error,
                    )
                }
            }

            // Dynamic Household Member attribution
            OutlinedTextField(
                value = authorDisplayName,
                onValueChange = { authorDisplayName = it },
                label = { Text(stringResource(R.string.tx_modal_member_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Category selector with bucket colors
            Text(
                text = stringResource(
                    if (selectedType == TransactionType.INCOME) {
                        R.string.tx_modal_category_income_label
                    } else {
                        R.string.tx_modal_category_expense_label
                    },
                ),
                style = typography.labelLarge,
                color = colors.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                matchingCategories.forEach { category ->
                    val isSelected = selectedCategoryId == category.id
                    val hasBucket = category.type != TransactionType.INCOME && !category.envelopeName.isNullOrBlank()
                    val chipColor = if (hasBucket) bucketColorFor(category.envelopeName) else colors.primary
                    val chipLabel = if (!hasBucket) {
                        category.name
                    } else {
                        "${category.name} (${localizedBucketName(category.envelopeName!!)})"
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedCategoryId = category.id
                            categoryError = null
                        },
                        label = {
                            Text(
                                text = chipLabel,
                                style = if (isSelected) typography.labelLargeBold else typography.labelLargeMedium,
                            )
                        },
                        colors = if (hasBucket) {
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipColor.copy(alpha = FinnerAlpha.selectedContainer),
                                selectedLabelColor = chipColor,
                                labelColor = chipColor,
                            )
                        } else {
                            FilterChipDefaults.filterChipColors()
                        },
                        border = if (hasBucket) {
                            BorderStroke(
                                width = if (isSelected) sizes.borderSelected else sizes.borderThin,
                                color = if (isSelected) chipColor else chipColor.copy(alpha = FinnerAlpha.unselectedBorder),
                            )
                        } else {
                            FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                            )
                        },
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = { onRequestCreateCategory(selectedType) },
                    label = { Text(stringResource(R.string.tx_modal_new_category_chip)) },
                )
            }
            if (categoryError != null) {
                Text(
                    text = categoryError!!,
                    style = typography.bodySmall,
                    color = colors.error,
                )
            }

            Spacer(modifier = Modifier.height(spacing.xs))

            if (showSubsequentMonthsPrompt) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = colors.secondaryContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(spacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        Text(
                            text = stringResource(
                                if (isEditing) {
                                    R.string.tx_modal_subsequent_edit_prompt
                                } else {
                                    R.string.tx_modal_subsequent_inflow_prompt
                                },
                                monthLabel,
                                decemberLabel,
                            ),
                            style = typography.bodyMediumSemiBold,
                            color = colors.onSecondaryContainer,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            OutlinedButton(
                                onClick = { commitSave(applyToSubsequentMonths = false) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.dialog_only_month, monthLabel))
                            }
                            Button(
                                onClick = { commitSave(applyToSubsequentMonths = true) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.dialog_month_and_following, monthLabel))
                            }
                        }
                    }
                }
            } else {
                Button(
                    onClick = {
                        if (validateForm()) {
                            val shouldAskSubsequent = !isInstallment &&
                                selectedMonth < 12 &&
                                (isEditing || selectedType == TransactionType.INCOME)
                            if (shouldAskSubsequent) {
                                showSubsequentMonthsPrompt = true
                            } else {
                                commitSave(applyToSubsequentMonths = false)
                            }
                        }
                    },
                    shape = shapes.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.inverseSurface,
                        contentColor = colors.inverseOnSurface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.primaryButtonHeight),
                ) {
                    Text(
                        text = when {
                            isEditing -> stringResource(R.string.action_save_changes)
                            isInstallment -> stringResource(R.string.tx_modal_save_installment, selectedMonth, selectedYear)
                            else -> stringResource(R.string.tx_modal_save_transaction)
                        },
                        style = typography.titleSmallBold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.sheetBottomPadding))
        }
    }
}
