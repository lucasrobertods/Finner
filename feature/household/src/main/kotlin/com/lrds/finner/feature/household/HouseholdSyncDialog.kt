package com.lrds.finner.feature.household

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.lrds.finner.core.designsystem.theme.FinnerTheme
import com.lrds.finner.core.model.AuthFailureReason
import com.lrds.finner.core.model.AuthFeedback
import com.lrds.finner.core.model.HouseholdSession
import com.lrds.finner.core.ui.R as CoreUiR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HouseholdSyncDialog(
    session: HouseholdSession,
    isFirebaseConfigured: Boolean = true,
    configuredWebClientId: String?,
    authFeedback: AuthFeedback?,
    onDismiss: () -> Unit,
    onSaveProfileAndWorkspace: (displayName: String, householdId: String, householdName: String) -> Unit,
    onSignInWithFirebaseEmail: (email: String, password: String, displayName: String, householdId: String) -> Unit,
    onSignInWithGoogle: (activityContext: Context, webClientId: String?, displayName: String, householdId: String) -> Unit,
    onSignOut: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activityContext = LocalContext.current
    var displayName by remember(session.userDisplayName) { mutableStateOf(session.userDisplayName) }
    var householdName by remember(session.householdName) { mutableStateOf(session.householdName) }
    var householdId by remember(session.householdId) { mutableStateOf(session.householdId) }
    var email by remember(session.userEmail) { mutableStateOf(session.userEmail ?: "") }
    var password by remember { mutableStateOf("") }
    var webClientIdInput by remember(configuredWebClientId) { mutableStateOf(configuredWebClientId ?: "") }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.sheetHorizontal, vertical = spacing.sheetVertical),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = stringResource(
                    if (isFirebaseConfigured) R.string.sync_dialog_firebase_title else R.string.sync_dialog_local_title,
                ),
                style = typography.titleLarge,
                color = colors.onSurface,
            )
            Text(
                text = stringResource(
                    if (isFirebaseConfigured) R.string.sync_dialog_firebase_desc else R.string.sync_dialog_local_desc,
                ),
                style = typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text(stringResource(R.string.sync_dialog_your_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = householdName,
                onValueChange = { householdName = it },
                label = { Text(stringResource(R.string.sync_dialog_budget_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = householdId,
                onValueChange = { householdId = it },
                label = { Text(stringResource(R.string.sync_dialog_workspace_code_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider(color = colors.cardBorder)

            if (!isFirebaseConfigured) {
                Surface(
                    shape = shapes.medium,
                    color = colors.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.sync_dialog_local_card_title),
                            style = typography.titleSmall,
                            color = colors.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.sync_dialog_local_card_desc),
                            style = typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            } else if (session.isFirebaseAuthenticated) {
                Text(
                    text = stringResource(R.string.sync_dialog_signed_in_as, session.userEmail ?: session.userId),
                    style = typography.bodyMediumBold,
                    color = colors.primary,
                )
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.sync_dialog_sign_out))
                }
            } else {
                Text(
                    text = stringResource(R.string.sync_dialog_google_section),
                    style = typography.labelMediumBold,
                    color = colors.onSurface,
                )
                if (configuredWebClientId.isNullOrBlank()) {
                    OutlinedTextField(
                        value = webClientIdInput,
                        onValueChange = { webClientIdInput = it },
                        label = { Text(stringResource(R.string.sync_dialog_web_client_id_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Button(
                    onClick = {
                        onSignInWithGoogle(
                            activityContext,
                            webClientIdInput.ifBlank { configuredWebClientId },
                            displayName,
                            householdId,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.sync_dialog_sign_in_google))
                }

                HorizontalDivider(color = colors.cardBorder)

                Text(
                    text = stringResource(R.string.sync_dialog_email_section),
                    style = typography.labelMediumBold,
                    color = colors.onSurface,
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.sync_dialog_email_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.sync_dialog_password_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        if (email.isNotBlank() && password.length >= 6) {
                            onSignInWithFirebaseEmail(email, password, displayName, householdId)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.sync_dialog_sign_in_email))
                }
            }

            val resolvedFeedback = when (authFeedback) {
                null -> null
                is AuthFeedback.SignedInWithEmail -> stringResource(R.string.auth_feedback_signed_in_email, authFeedback.email)
                is AuthFeedback.EmailAuthFailed -> authFeedback.errorDetail ?: stringResource(R.string.auth_feedback_email_failed)
                is AuthFeedback.SignedInWithGoogle -> stringResource(R.string.auth_feedback_signed_in_google, authFeedback.identity)
                is AuthFeedback.GoogleSignInFailed -> authFeedback.errorDetail ?: stringResource(R.string.auth_feedback_google_failed)
                AuthFeedback.SignedOut -> stringResource(R.string.auth_feedback_signed_out)
                is AuthFeedback.KnownFailure -> stringResource(
                    when (authFeedback.reason) {
                        AuthFailureReason.FIREBASE_NOT_CONFIGURED -> R.string.auth_feedback_firebase_not_configured
                        AuthFailureReason.MISSING_WEB_CLIENT_ID -> R.string.auth_feedback_missing_web_client_id
                        AuthFailureReason.INVALID_GOOGLE_CREDENTIAL -> R.string.auth_feedback_invalid_google_credential
                    },
                )
            }
            if (!resolvedFeedback.isNullOrBlank()) {
                Text(
                    text = resolvedFeedback,
                    style = typography.bodySmall,
                    color = colors.primary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(CoreUiR.string.action_close))
                }
                Button(
                    onClick = {
                        onSaveProfileAndWorkspace(displayName, householdId, householdName)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.sync_dialog_save_workspace))
                }
            }

            Spacer(modifier = Modifier.height(spacing.sheetBottomPadding))
        }
    }
}
