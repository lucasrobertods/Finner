package com.lrds.finner.feature.dashboard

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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.lrds.finner.core.currency.CurrencyConverter
import com.lrds.finner.core.designsystem.component.bucketColorFor
import com.lrds.finner.core.designsystem.theme.FinnerAlpha
import com.lrds.finner.core.designsystem.theme.FinnerTheme
import com.lrds.finner.core.i18n.LocaleFormatters
import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.CurrencyCode
import com.lrds.finner.core.model.EnvelopeType
import com.lrds.finner.core.model.TransactionType
import com.lrds.finner.core.ui.R as CoreUiR
import com.lrds.finner.core.ui.currentAppLocale
import com.lrds.finner.core.ui.labelRes
import com.lrds.finner.core.ui.localizedBucketName
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryDialog(
    monthLabel: String,
    selectedMonth: Int,
    selectedYear: Int,
    availableBuckets: List<String>,
    onDismiss: () -> Unit,
    onAddBucket: (String) -> Unit,
    plannedIncomeEurCents: Long = 0L,
    eurToBrlRate: Double = CurrencyConverter.DEFAULT_EUR_TO_BRL_RATE,
    existingCategory: Category? = null,
    initialType: TransactionType = TransactionType.EXPENSE_LOCAL,
    onSaveCategory: (
        name: String,
        type: TransactionType,
        envelopeName: String?,
        plannedAmountCents: Long,
        plannedPercentage: Double?,
        currency: CurrencyCode,
        applyToSubsequentMonths: Boolean,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val resources = LocalResources.current
    val appLocale = currentAppLocale()
    val decemberLabel = remember(appLocale) { LocaleFormatters.monthShortLabel(12, appLocale) }
    val isEditing = existingCategory != null
    val fixedType = existingCategory?.type ?: initialType

    var name by remember(existingCategory) {
        mutableStateOf(existingCategory?.name ?: "")
    }
    var selectedBucket by remember(existingCategory, availableBuckets) {
        mutableStateOf(
            existingCategory?.envelopeName
                ?: availableBuckets.firstOrNull()
                ?: EnvelopeType.BILLS.displayName,
        )
    }
    val selectedCurrency = if (fixedType == TransactionType.EXPENSE_BRAZIL) {
        CurrencyCode.BRL
    } else {
        CurrencyCode.EUR
    }
    var usePercentageMode by remember(existingCategory, fixedType) {
        mutableStateOf(fixedType != TransactionType.INCOME && existingCategory?.plannedPercentage != null)
    }
    var plannedPercentageText by remember(existingCategory) {
        mutableStateOf(
            existingCategory?.plannedPercentage?.let { pct ->
                val roundedInt = kotlin.math.round(pct).toInt()
                if (kotlin.math.abs(pct - roundedInt) < 0.001) {
                    roundedInt.toString()
                } else {
                    String.format(Locale.US, "%.2f", pct)
                }
            } ?: "",
        )
    }
    var plannedAmountText by remember(existingCategory) {
        mutableStateOf(
            if (existingCategory != null && existingCategory.plannedAmountCents > 0L) {
                String.format(Locale.US, "%.2f", existingCategory.plannedAmountCents / 100.0)
            } else {
                ""
            },
        )
    }

    var nameError by remember { mutableStateOf<String?>(null) }
    var bucketError by remember { mutableStateOf<String?>(null) }
    var percentageError by remember { mutableStateOf<String?>(null) }

    var showNewBucketField by remember { mutableStateOf(false) }
    var newBucketText by remember { mutableStateOf("") }
    var newBucketError by remember { mutableStateOf<String?>(null) }
    var showSubsequentMonthsPrompt by remember { mutableStateOf(false) }

    val parsedPercentage: Double? = remember(plannedPercentageText) {
        plannedPercentageText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
    }

    val plannedInflowsInSelectedCurrencyCents: Long = remember(plannedIncomeEurCents, selectedCurrency, eurToBrlRate) {
        when (selectedCurrency) {
            CurrencyCode.EUR -> plannedIncomeEurCents
            CurrencyCode.BRL -> CurrencyConverter.eurCentsToBrlCents(plannedIncomeEurCents, eurToBrlRate)
        }
    }

    val calculatedPercentageAmountCents: Long = remember(parsedPercentage, plannedInflowsInSelectedCurrencyCents) {
        val pct = parsedPercentage ?: 0.0
        kotlin.math.round(plannedInflowsInSelectedCurrencyCents.toDouble() * (pct / 100.0)).toLong()
    }

    fun validateFields(): Boolean {
        val cleanName = name.trim()
        nameError = if (cleanName.isEmpty()) resources.getString(R.string.category_dialog_name_error) else null
        bucketError = if (fixedType != TransactionType.INCOME && selectedBucket.trim().isEmpty()) {
            resources.getString(R.string.category_dialog_bucket_error)
        } else {
            null
        }
        percentageError = if (fixedType != TransactionType.INCOME && usePercentageMode && parsedPercentage == null) {
            resources.getString(R.string.category_dialog_percentage_error)
        } else {
            null
        }
        return nameError == null && bucketError == null && percentageError == null
    }

    fun commitSave(applyToSubsequentMonths: Boolean) {
        if (!validateFields()) return
        val cleanName = name.trim()
        val isPct = fixedType != TransactionType.INCOME && usePercentageMode
        val plannedCents = if (isPct) {
            calculatedPercentageAmountCents
        } else {
            CurrencyConverter.parseToCents(plannedAmountText) ?: 0L
        }
        val pctForSave = if (isPct) parsedPercentage else null
        val envelopeForSave = if (fixedType == TransactionType.INCOME) null else selectedBucket.trim()
        onSaveCategory(
            cleanName,
            fixedType,
            envelopeForSave,
            plannedCents.coerceAtLeast(0L),
            pctForSave,
            selectedCurrency,
            applyToSubsequentMonths,
        )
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
                    if (isEditing) R.string.category_dialog_edit_title else R.string.category_dialog_new_title,
                    stringResource(fixedType.labelRes),
                    monthLabel,
                    selectedYear,
                ),
                style = typography.titleLarge,
                color = colors.onSurface,
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (nameError != null) nameError = null
                },
                label = { Text(stringResource(R.string.category_dialog_name_label)) },
                isError = nameError != null,
                supportingText = nameError?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (fixedType != TransactionType.INCOME) {
                Text(
                    text = stringResource(R.string.category_dialog_bucket_label),
                    style = typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.compactPillVertical),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    val displayedBuckets = remember(availableBuckets, selectedBucket) {
                        buildList {
                            addAll(availableBuckets)
                            if (selectedBucket.isNotBlank() && none { it.equals(selectedBucket, ignoreCase = true) }) {
                                add(selectedBucket)
                            }
                        }
                    }
                    displayedBuckets.forEach { bucket ->
                        val bColor = bucketColorFor(bucket)
                        val isSelected = selectedBucket.equals(bucket, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedBucket = bucket
                                bucketError = null
                            },
                            label = {
                                Text(
                                    text = localizedBucketName(bucket),
                                    style = if (isSelected) typography.labelLargeBold else typography.labelLargeMedium,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = bColor.copy(alpha = FinnerAlpha.selectedContainer),
                                selectedLabelColor = bColor,
                                labelColor = bColor,
                            ),
                            border = BorderStroke(
                                width = if (isSelected) sizes.borderSelected else sizes.borderThin,
                                color = if (isSelected) bColor else bColor.copy(alpha = FinnerAlpha.unselectedBorder),
                            ),
                        )
                    }
                    FilterChip(
                        selected = showNewBucketField,
                        onClick = { showNewBucketField = !showNewBucketField },
                        label = { Text(stringResource(CoreUiR.string.bucket_new_plus)) },
                    )
                }

                if (bucketError != null) {
                    Text(
                        text = bucketError!!,
                        style = typography.bodySmall,
                        color = colors.error,
                    )
                }

                if (showNewBucketField) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        OutlinedTextField(
                            value = newBucketText,
                            onValueChange = {
                                newBucketText = it
                                newBucketError = null
                            },
                            label = { Text(stringResource(CoreUiR.string.bucket_dialog_new_name_label)) },
                            isError = newBucketError != null,
                            supportingText = newBucketError?.let { err -> { Text(err) } },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val cleanBucket = newBucketText.trim()
                                if (cleanBucket.isEmpty()) {
                                    newBucketError = resources.getString(CoreUiR.string.bucket_dialog_name_error)
                                } else {
                                    onAddBucket(cleanBucket)
                                    selectedBucket = cleanBucket
                                    newBucketText = ""
                                    newBucketError = null
                                    showNewBucketField = false
                                }
                            },
                            modifier = Modifier.padding(top = spacing.sm),
                        ) {
                            Text(stringResource(CoreUiR.string.action_create))
                        }
                    }
                }
            }

            if (fixedType != TransactionType.INCOME) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = colors.surfaceContainerHighest,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = spacing.cardPaddingCompactHorizontal,
                            vertical = spacing.md,
                        ),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.category_dialog_planned_inflows,
                                monthLabel,
                                CurrencyConverter.formatCents(plannedIncomeEurCents, CurrencyCode.EUR, locale = appLocale),
                            ),
                            style = typography.bodyMediumSemiBold,
                            color = colors.inflow,
                        )
                        if (selectedCurrency == CurrencyCode.BRL) {
                            Text(
                                text = stringResource(
                                    R.string.category_dialog_in_brl,
                                    CurrencyConverter.formatCents(
                                        plannedInflowsInSelectedCurrencyCents,
                                        CurrencyCode.BRL,
                                        locale = appLocale,
                                    ),
                                ),
                                style = FinnerTheme.numericStyles.metaAmount,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.category_dialog_value_mode_label),
                    style = typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    FilterChip(
                        selected = !usePercentageMode,
                        onClick = {
                            usePercentageMode = false
                            percentageError = null
                        },
                        label = { Text(stringResource(R.string.category_dialog_mode_fixed)) },
                    )
                    FilterChip(
                        selected = usePercentageMode,
                        onClick = {
                            usePercentageMode = true
                            percentageError = null
                        },
                        label = { Text(stringResource(R.string.category_dialog_mode_percentage)) },
                    )
                }
            }

            if (fixedType != TransactionType.INCOME && usePercentageMode) {
                OutlinedTextField(
                    value = plannedPercentageText,
                    onValueChange = {
                        plannedPercentageText = it
                        if (percentageError != null) percentageError = null
                    },
                    label = { Text(stringResource(R.string.category_dialog_percentage_label)) },
                    isError = percentageError != null,
                    supportingText = percentageError?.let { err -> { Text(err) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                OutlinedTextField(
                    value = plannedAmountText,
                    onValueChange = { plannedAmountText = it },
                    label = { Text(stringResource(R.string.category_dialog_planned_amount_label, selectedCurrency.symbol)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (fixedType != TransactionType.INCOME && usePercentageMode) {
                val pctDisplay = parsedPercentage?.let { pct ->
                    LocaleFormatters.formatPercentage(pct, appLocale)
                } ?: LocaleFormatters.formatPercentage(0.0, appLocale)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = colors.primaryContainer.copy(alpha = FinnerAlpha.previewContainer),
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = spacing.cardPaddingCompactHorizontal,
                            vertical = spacing.md,
                        ),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.category_dialog_calculated_amount,
                                pctDisplay,
                                CurrencyConverter.formatCents(calculatedPercentageAmountCents, selectedCurrency, locale = appLocale),
                            ),
                            style = typography.bodyMediumBold,
                            color = colors.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.category_dialog_percentage_auto_note),
                            style = typography.labelSmall,
                            color = colors.onPrimaryContainer,
                        )
                    }
                }
            }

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
                                    R.string.category_dialog_subsequent_edit_prompt
                                } else {
                                    R.string.category_dialog_subsequent_create_prompt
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
                                Text(stringResource(CoreUiR.string.dialog_only_month, monthLabel))
                            }
                            Button(
                                onClick = { commitSave(applyToSubsequentMonths = true) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(CoreUiR.string.dialog_month_and_following, monthLabel))
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(CoreUiR.string.action_cancel))
                    }
                    Button(
                        onClick = {
                            if (validateFields()) {
                                if (!isEditing) {
                                    commitSave(applyToSubsequentMonths = true)
                                } else if (selectedMonth < 12) {
                                    showSubsequentMonthsPrompt = true
                                } else {
                                    commitSave(applyToSubsequentMonths = false)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(CoreUiR.string.action_save))
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.sheetBottomPadding))
        }
    }
}
