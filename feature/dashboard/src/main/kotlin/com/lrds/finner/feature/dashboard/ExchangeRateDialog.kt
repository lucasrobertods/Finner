package com.lrds.finner.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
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
import com.lrds.finner.core.designsystem.theme.FinnerTheme
import com.lrds.finner.core.ui.R as CoreUiR
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExchangeRateDialog(
    monthLabel: String,
    currentRate: Double,
    onDismiss: () -> Unit,
    selectedYear: Int = 2026,
    onConfirmRate: (Double) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val resources = LocalResources.current
    var rateInput by remember(currentRate) {
        mutableStateOf(String.format(Locale.US, "%.2f", currentRate))
    }
    var rateError by remember { mutableStateOf<String?>(null) }

    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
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
                .padding(horizontal = spacing.sheetHorizontal, vertical = spacing.sheetVertical),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = stringResource(R.string.exchange_rate_dialog_title, monthLabel, selectedYear),
                style = typography.titleLarge,
                color = colors.onSurface,
            )
            Text(
                text = stringResource(R.string.exchange_rate_dialog_description),
                style = typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            OutlinedTextField(
                value = rateInput,
                onValueChange = {
                    rateInput = it
                    rateError = null
                },
                label = { Text(stringResource(R.string.exchange_rate_dialog_input_label)) },
                isError = rateError != null,
                supportingText = rateError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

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
                        val parsed = rateInput.trim().replace(",", ".").toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0) {
                            rateError = resources.getString(R.string.exchange_rate_dialog_error)
                        } else {
                            onConfirmRate(parsed)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(CoreUiR.string.action_save))
                }
            }

            Spacer(modifier = Modifier.height(spacing.sheetBottomPadding))
        }
    }
}
