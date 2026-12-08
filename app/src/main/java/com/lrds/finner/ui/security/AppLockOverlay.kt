package com.lrds.finner.ui.security

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lrds.finner.R
import com.lrds.finner.core.security.AppLockError
import com.lrds.finner.ui.dashboard.components.finnerTopAura
import com.lrds.finner.ui.theme.FinnerAlpha
import com.lrds.finner.ui.theme.FinnerTheme

/**
 * Full-screen opaque biometric lock overlay covering all financial screens until the user
 * completes [androidx.biometric.BiometricPrompt] verification.
 */
@Composable
fun AppLockOverlay(
    authError: AppLockError?,
    onUnlockClick: () -> Unit,
    onBackBlocked: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Prevent dismissing the lock screen via the system back button.
    BackHandler(enabled = true) {
        onBackBlocked()
    }

    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .finnerTopAura(enabled = true)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = spacing.xxl)
            .testTag("app_lock_overlay"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Concentric vault emblem
            Surface(
                shape = shapes.pill,
                color = colors.primary.copy(alpha = FinnerAlpha.tintedContainer),
                border = BorderStroke(sizes.borderThin, colors.primary.copy(alpha = FinnerAlpha.selectedContainer)),
                modifier = Modifier.size(96.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(shapes.pill)
                            .background(colors.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.xxl))

            Text(
                text = stringResource(R.string.app_lock_title),
                style = typography.headlineMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(spacing.sm))

            Text(
                text = stringResource(R.string.app_lock_subtitle),
                style = typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(spacing.xl))

            AnimatedVisibility(
                visible = authError != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                val errorText = when (authError) {
                    AppLockError.Cancelled -> stringResource(R.string.app_lock_error_cancelled)
                    AppLockError.NotRecognized -> stringResource(R.string.app_lock_error_not_recognized)
                    AppLockError.Lockout -> stringResource(R.string.app_lock_error_lockout)
                    is AppLockError.SystemError -> authError.detail
                        ?: stringResource(R.string.app_lock_error_generic)
                    null -> ""
                }
                Surface(
                    shape = shapes.rowItem,
                    color = colors.errorContainer,
                    border = BorderStroke(sizes.borderThin, colors.error.copy(alpha = FinnerAlpha.unselectedBorder)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorText,
                        style = typography.bodySmall,
                        color = colors.onErrorContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(horizontal = spacing.lg, vertical = spacing.md)
                            .testTag("app_lock_error_message"),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = spacing.xxxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Button(
                onClick = onUnlockClick,
                shape = shapes.pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.inverseSurface,
                    contentColor = colors.inverseOnSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("btn_unlock_app"),
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(sizes.iconXl),
                )
                Spacer(modifier = Modifier.width(spacing.sm))
                Text(
                    text = stringResource(R.string.app_lock_unlock_button),
                    style = typography.labelLargeBold,
                )
            }

            Text(
                text = stringResource(R.string.app_lock_device_credential_hint),
                style = typography.labelSmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview(name = "App Lock Light", showBackground = true)
@Preview(name = "App Lock Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AppLockOverlayPreview() {
    FinnerTheme {
        AppLockOverlay(
            authError = null,
            onUnlockClick = {},
        )
    }
}

@Preview(name = "App Lock Error Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AppLockOverlayErrorPreview() {
    FinnerTheme {
        AppLockOverlay(
            authError = AppLockError.Cancelled,
            onUnlockClick = {},
        )
    }
}
