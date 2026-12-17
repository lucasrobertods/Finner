package com.lrds.finner.feature.household

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.lrds.finner.core.designsystem.component.FinnerFilterPill
import com.lrds.finner.core.designsystem.component.FinnerSectionCard
import com.lrds.finner.core.designsystem.theme.FinnerAlpha
import com.lrds.finner.core.designsystem.theme.FinnerTheme
import com.lrds.finner.core.model.AppLanguageOption
import com.lrds.finner.core.model.AutoLockTimeout
import com.lrds.finner.core.model.BankNotificationPreferences
import com.lrds.finner.core.model.BillingCycleMode
import com.lrds.finner.core.model.BillingCyclePreferences
import com.lrds.finner.core.model.BiometricAvailability
import com.lrds.finner.core.model.CloudSyncState
import com.lrds.finner.core.model.SecurityPreferences
import com.lrds.finner.core.model.SupportedBankApp
import com.lrds.finner.core.ui.R as CoreUiR
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    selectedYear: Int,
    userDisplayName: String,
    userEmail: String?,
    householdName: String,
    householdId: String,
    cloudSyncState: CloudSyncState,
    selectedUserFilter: String?,
    currentUserId: String,
    onUserFilterChange: (String?) -> Unit,
    onManageAccount: () -> Unit,
    modifier: Modifier = Modifier,
    hasDemoData: Boolean = false,
    onLoadSampleBudget: () -> Unit = {},
    onClearSampleBudget: () -> Unit = {},
    selectedLanguageOption: AppLanguageOption = AppLanguageOption.SYSTEM,
    onLanguageSelect: (AppLanguageOption) -> Unit = {},
    billingCyclePreferences: BillingCyclePreferences = BillingCyclePreferences(),
    onBillingCycleModeChange: (BillingCycleMode) -> Unit = {},
    onMonthStartDayChange: (Int) -> Unit = {},
    onShiftEarlierOnWeekendsToggle: (Boolean) -> Unit = {},
    onCustomBillingCycleRangeChange: (LocalDate, LocalDate) -> Unit = { _, _ -> },
    securityPreferences: SecurityPreferences = SecurityPreferences(),
    biometricAvailability: BiometricAvailability = BiometricAvailability.UNSUPPORTED,
    onBiometricLockToggle: (Boolean) -> Unit = {},
    onHideBalancesInRecentsToggle: (Boolean) -> Unit = {},
    onHideBalancesOnDashboardToggle: (Boolean) -> Unit = {},
    onAutoLockTimeoutSelect: (AutoLockTimeout) -> Unit = {},
    onOpenDeviceSecuritySettings: () -> Unit = {},
    bankNotificationPreferences: BankNotificationPreferences = BankNotificationPreferences(),
    isNotificationAccessGranted: Boolean = false,
    onBankNotificationsEnabledToggle: (Boolean) -> Unit = {},
    onBankAppAllowlistToggle: (packageName: String, allowed: Boolean) -> Unit = { _, _ -> },
    onShowActionableSuggestionNotificationToggle: (Boolean) -> Unit = {},
    onOpenNotificationAccessSettings: () -> Unit = {},
    topBar: @Composable () -> Unit = {},
    reselectEvents: Flow<Unit> = emptyFlow(),
) {
    val isCloudConnected = cloudSyncState == CloudSyncState.CLOUD_CONNECTED
    val isFirebaseUnconfigured = cloudSyncState == CloudSyncState.LOCAL_ONLY_UNCONFIGURED
    var showBankNotifConsentDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(reselectEvents) {
        reselectEvents.collect {
            listState.animateScrollToItem(0)
        }
    }

    val initials = remember(userDisplayName) {
        userDisplayName
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "F" }
    }

    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("screen_profile"),
    ) {
        topBar()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = spacing.screenHorizontal,
                end = spacing.screenHorizontal,
                top = spacing.sm,
                bottom = spacing.floatingNavBottomClearance,
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.itemGap),
        ) {
            item(key = "profile_header") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                    Text(
                        text = stringResource(R.string.profile_title),
                        style = typography.titleLarge,
                        color = colors.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.profile_subtitle),
                        style = typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            item(key = "profile_identity") {
                FinnerSectionCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(sizes.avatarLg)
                                .clip(shapes.pill)
                                .background(colors.primary.copy(alpha = FinnerAlpha.selectedContainer)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = initials,
                                style = typography.titleMediumBold,
                                color = colors.primary,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Text(
                                text = householdName,
                                style = typography.titleMediumBold,
                                color = colors.onSurface,
                            )
                            Text(
                                text = userEmail ?: userDisplayName,
                                style = typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            shape = shapes.pill,
                            color = if (isCloudConnected) {
                                colors.inflowContainer
                            } else {
                                colors.surfaceContainerHighest
                            },
                        ) {
                            Text(
                                text = stringResource(
                                    when (cloudSyncState) {
                                        CloudSyncState.CLOUD_CONNECTED -> R.string.profile_status_synced
                                        CloudSyncState.OFFLINE_LOCAL_ONLY -> R.string.profile_status_offline
                                        CloudSyncState.LOCAL_ONLY_UNCONFIGURED -> R.string.profile_status_local_mode
                                    },
                                ),
                                style = typography.labelSmallBold,
                                color = if (isCloudConnected) {
                                    colors.inflow
                                } else {
                                    colors.onSurfaceVariant
                                },
                                modifier = Modifier.padding(
                                    horizontal = spacing.compactPillHorizontal,
                                    vertical = spacing.xs,
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.lg))
                    HorizontalDivider(color = colors.cardBorder)
                    Spacer(modifier = Modifier.height(spacing.md))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        ProfileStatItem(
                            label = stringResource(R.string.profile_stat_currency),
                            value = stringResource(CoreUiR.string.currency_pair_eur_brl),
                        )
                        ProfileStatItem(
                            label = stringResource(R.string.profile_stat_member),
                            value = userDisplayName,
                        )
                        ProfileStatItem(
                            label = stringResource(R.string.profile_stat_cycle),
                            value = stringResource(R.string.profile_cycle_year, selectedYear),
                        )
                    }
                }
            }

            item(key = "profile_sync_label") {
                Text(
                    text = stringResource(R.string.profile_section_data_sync),
                    style = typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = spacing.xs),
                )
            }
            item(key = "profile_sync_card") {
                FinnerSectionCard(onClick = onManageAccount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(sizes.iconBadgeMd)
                                .clip(shapes.pill)
                                .background(colors.primary.copy(alpha = FinnerAlpha.tintedContainer)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isCloudConnected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(sizes.iconLg),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    when (cloudSyncState) {
                                        CloudSyncState.CLOUD_CONNECTED -> R.string.profile_sync_cloud_title
                                        CloudSyncState.OFFLINE_LOCAL_ONLY -> R.string.profile_sync_offline_title
                                        CloudSyncState.LOCAL_ONLY_UNCONFIGURED -> R.string.profile_sync_local_title
                                    },
                                ),
                                style = typography.titleSmall,
                                color = colors.onSurface,
                            )
                            Text(
                                text = if (isFirebaseUnconfigured) {
                                    stringResource(R.string.profile_sync_local_subtitle, householdId)
                                } else {
                                    stringResource(R.string.profile_sync_workspace_subtitle, householdId)
                                },
                                style = typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = stringResource(CoreUiR.string.action_manage),
                            style = typography.labelLarge,
                            color = colors.primary,
                        )
                    }
                }
            }

            item(key = "profile_filter_label") {
                Text(
                    text = stringResource(R.string.profile_section_view_entries),
                    style = typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = spacing.xs),
                )
            }
            item(key = "profile_filter_card") {
                FinnerSectionCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                        FinnerFilterPill(
                            label = stringResource(R.string.profile_filter_all_members),
                            selected = selectedUserFilter == null,
                            onClick = { onUserFilterChange(null) },
                        )
                        FinnerFilterPill(
                            label = userDisplayName,
                            selected = selectedUserFilter == currentUserId,
                            onClick = { onUserFilterChange(currentUserId) },
                        )
                    }
                }
            }

            item(key = "profile_billing_cycle_label") {
                Text(
                    text = stringResource(R.string.profile_section_billing_cycle),
                    style = typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = spacing.xs),
                )
            }
            item(key = "profile_billing_cycle_card") {
                BillingCycleSettingsCard(
                    preferences = billingCyclePreferences,
                    onBillingCycleModeChange = onBillingCycleModeChange,
                    onMonthStartDayChange = onMonthStartDayChange,
                    onShiftEarlierOnWeekendsToggle = onShiftEarlierOnWeekendsToggle,
                    onCustomBillingCycleRangeChange = onCustomBillingCycleRangeChange,
                )
            }

            item(key = "profile_security_label") {
                Text(
                    text = stringResource(R.string.profile_section_security),
                    style = typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = spacing.xs),
                )
            }
            item(key = "profile_security_card") {
                val isBiometricAvailable = biometricAvailability == BiometricAvailability.AVAILABLE
                val isBiometricChecked = securityPreferences.biometricLockEnabled && isBiometricAvailable
                val biometricSubtitle = when (biometricAvailability) {
                    BiometricAvailability.AVAILABLE -> stringResource(R.string.profile_security_biometric_subtitle)
                    BiometricAvailability.NOT_ENROLLED -> stringResource(R.string.profile_security_biometric_not_enrolled)
                    BiometricAvailability.HARDWARE_UNAVAILABLE -> stringResource(R.string.profile_security_biometric_hw_unavailable)
                    BiometricAvailability.UNSUPPORTED -> stringResource(R.string.profile_security_biometric_unsupported)
                }

                FinnerSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                        SecurityToggleRow(
                            icon = Icons.Default.Fingerprint,
                            title = stringResource(R.string.profile_security_biometric_title),
                            subtitle = biometricSubtitle,
                            checked = isBiometricChecked,
                            enabled = isBiometricAvailable,
                            onCheckedChange = onBiometricLockToggle,
                            switchTestTag = "switch_biometric_lock",
                        )

                        if (biometricAvailability == BiometricAvailability.NOT_ENROLLED) {
                            TextButton(
                                onClick = onOpenDeviceSecuritySettings,
                                modifier = Modifier
                                    .align(Alignment.Start)
                                    .testTag("btn_setup_device_lock"),
                            ) {
                                Text(
                                    text = stringResource(R.string.profile_security_setup_device_lock),
                                    style = typography.labelLarge,
                                    color = colors.primary,
                                )
                            }
                        }

                        AnimatedVisibility(visible = isBiometricChecked) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                                modifier = Modifier.padding(top = spacing.xs),
                            ) {
                                Text(
                                    text = stringResource(R.string.profile_security_autolock_label),
                                    style = typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    AutoLockTimeout.entries.forEach { timeout ->
                                        val labelRes = when (timeout) {
                                            AutoLockTimeout.IMMEDIATELY -> R.string.profile_security_autolock_immediately
                                            AutoLockTimeout.ONE_MINUTE -> R.string.profile_security_autolock_1m
                                            AutoLockTimeout.FIVE_MINUTES -> R.string.profile_security_autolock_5m
                                            AutoLockTimeout.FIFTEEN_MINUTES -> R.string.profile_security_autolock_15m
                                        }
                                        FinnerFilterPill(
                                            label = stringResource(labelRes),
                                            selected = securityPreferences.autoLockTimeout == timeout,
                                            onClick = { onAutoLockTimeoutSelect(timeout) },
                                            modifier = Modifier.testTag("autolock_option_${timeout.key}"),
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = colors.cardBorder)

                        SecurityToggleRow(
                            icon = Icons.Default.Shield,
                            title = stringResource(R.string.profile_security_recents_title),
                            subtitle = stringResource(R.string.profile_security_recents_subtitle),
                            checked = securityPreferences.hideBalancesInRecents,
                            enabled = true,
                            onCheckedChange = onHideBalancesInRecentsToggle,
                            switchTestTag = "switch_recents_privacy",
                        )

                        HorizontalDivider(color = colors.cardBorder)

                        SecurityToggleRow(
                            icon = Icons.Default.VisibilityOff,
                            title = stringResource(R.string.profile_security_hide_balances_title),
                            subtitle = stringResource(R.string.profile_security_hide_balances_subtitle),
                            checked = securityPreferences.hideBalancesOnDashboard,
                            enabled = true,
                            onCheckedChange = onHideBalancesOnDashboardToggle,
                            switchTestTag = "switch_hide_balances",
                        )
                    }
                }
            }

            item(key = "profile_language_label") {
                Text(
                    text = stringResource(R.string.profile_section_smart_automation),
                    style = typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = spacing.xs),
                )
            }
            item(key = "profile_bank_notifications_card") {
                BankNotificationsSettingsCard(
                    preferences = bankNotificationPreferences,
                    isNotificationAccessGranted = isNotificationAccessGranted,
                    onMasterToggle = { enable ->
                        if (enable) {
                            showBankNotifConsentDialog = true
                        } else {
                            onBankNotificationsEnabledToggle(false)
                        }
                    },
                    onBankAppToggle = onBankAppAllowlistToggle,
                    onShowActionableToggle = onShowActionableSuggestionNotificationToggle,
                    onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                )
            }

            item(key = "profile_language_label_section") {
                Text(
                    text = stringResource(R.string.profile_section_language),
                    style = typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = spacing.xs),
                )
            }
            item(key = "profile_language_card") {
                FinnerSectionCard {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        FinnerFilterPill(
                            label = stringResource(R.string.profile_language_system),
                            selected = selectedLanguageOption == AppLanguageOption.SYSTEM,
                            onClick = { onLanguageSelect(AppLanguageOption.SYSTEM) },
                            modifier = Modifier.testTag("lang_option_system"),
                        )
                        FinnerFilterPill(
                            label = stringResource(R.string.profile_language_english),
                            selected = selectedLanguageOption == AppLanguageOption.ENGLISH,
                            onClick = { onLanguageSelect(AppLanguageOption.ENGLISH) },
                            modifier = Modifier.testTag("lang_option_en"),
                        )
                        FinnerFilterPill(
                            label = stringResource(R.string.profile_language_pt_br),
                            selected = selectedLanguageOption == AppLanguageOption.PORTUGUESE_BRAZIL,
                            onClick = { onLanguageSelect(AppLanguageOption.PORTUGUESE_BRAZIL) },
                            modifier = Modifier.testTag("lang_option_pt_br"),
                        )
                    }
                }
            }

            item(key = "profile_demo_label") {
                Text(
                    text = stringResource(R.string.profile_section_demo),
                    style = typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = spacing.xs),
                )
            }
            item(key = "profile_demo_card") {
                FinnerSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(sizes.iconBadgeMd)
                                    .clip(shapes.pill)
                                    .background(colors.primary.copy(alpha = FinnerAlpha.tintedContainer)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Science,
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
                                    text = stringResource(R.string.profile_demo_title),
                                    style = typography.titleSmall,
                                    color = colors.onSurface,
                                )
                                Text(
                                    text = stringResource(
                                        if (hasDemoData) R.string.profile_demo_loaded_desc else R.string.profile_demo_empty_desc,
                                    ),
                                    style = typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Button(
                                onClick = onLoadSampleBudget,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_load_sample_budget"),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (hasDemoData) R.string.profile_demo_reload else R.string.profile_demo_load,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = onClearSampleBudget,
                                enabled = hasDemoData,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_clear_sample_budget"),
                            ) {
                                Text(
                                    text = stringResource(R.string.profile_demo_clear),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBankNotifConsentDialog) {
        AlertDialog(
            onDismissRequest = { showBankNotifConsentDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.profile_bank_notif_consent_title),
                    style = typography.titleMediumBold,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.profile_bank_notif_consent_body),
                    style = typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBankNotifConsentDialog = false
                        onBankNotificationsEnabledToggle(true)
                        if (!isNotificationAccessGranted) {
                            onOpenNotificationAccessSettings()
                        }
                    },
                    modifier = Modifier.testTag("btn_confirm_bank_notif_opt_in"),
                ) {
                    Text(
                        text = stringResource(
                            if (isNotificationAccessGranted) {
                                R.string.profile_bank_notif_consent_enable
                            } else {
                                R.string.profile_bank_notif_consent_enable_and_grant
                            },
                        ),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showBankNotifConsentDialog = false }) {
                    Text(text = stringResource(CoreUiR.string.action_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BankNotificationsSettingsCard(
    preferences: BankNotificationPreferences,
    isNotificationAccessGranted: Boolean,
    onMasterToggle: (Boolean) -> Unit,
    onBankAppToggle: (packageName: String, allowed: Boolean) -> Unit,
    onShowActionableToggle: (Boolean) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
) {
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography

    FinnerSectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
            SecurityToggleRow(
                icon = Icons.Default.AutoAwesome,
                title = stringResource(R.string.profile_bank_notif_title),
                subtitle = stringResource(R.string.profile_bank_notif_subtitle),
                checked = preferences.enabled,
                enabled = true,
                onCheckedChange = onMasterToggle,
                switchTestTag = "switch_bank_notifications",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = shapes.pill,
                    color = if (isNotificationAccessGranted) {
                        colors.inflowContainer
                    } else {
                        colors.warningContainer
                    },
                ) {
                    Text(
                        text = stringResource(
                            if (isNotificationAccessGranted) {
                                R.string.profile_bank_notif_access_granted
                            } else {
                                R.string.profile_bank_notif_access_required
                            },
                        ),
                        style = typography.labelSmallBold,
                        color = if (isNotificationAccessGranted) {
                            colors.inflow
                        } else {
                            colors.warning
                        },
                        modifier = Modifier.padding(
                            horizontal = spacing.compactPillHorizontal,
                            vertical = spacing.xs,
                        ),
                    )
                }
                TextButton(
                    onClick = onOpenNotificationAccessSettings,
                    modifier = Modifier.testTag("btn_open_notification_access"),
                ) {
                    Text(
                        text = stringResource(R.string.profile_bank_notif_open_settings),
                        style = typography.labelLarge,
                        color = colors.primary,
                    )
                }
            }

            AnimatedVisibility(visible = preferences.enabled) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                    HorizontalDivider(color = colors.cardBorder)

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(
                            text = stringResource(R.string.profile_bank_notif_allowlist_label),
                            style = typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.profile_bank_notif_allowlist_hint),
                            style = typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(spacing.xs))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            SupportedBankApp.entries.forEach { bankApp ->
                                val isAllowed = bankApp.packageName in preferences.allowedPackages
                                FinnerFilterPill(
                                    label = bankApp.displayName,
                                    selected = isAllowed,
                                    onClick = { onBankAppToggle(bankApp.packageName, !isAllowed) },
                                    modifier = Modifier.testTag("bank_allowlist_${bankApp.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colors.cardBorder)

                    SecurityToggleRow(
                        icon = Icons.Default.NotificationsActive,
                        title = stringResource(R.string.profile_bank_notif_actionable_title),
                        subtitle = stringResource(R.string.profile_bank_notif_actionable_subtitle),
                        checked = preferences.showActionableNotification,
                        enabled = true,
                        onCheckedChange = onShowActionableToggle,
                        switchTestTag = "switch_bank_notif_actionable",
                    )
                }
            }
        }
    }
}

@Composable
private fun SecurityToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String,
) {
    val colors = FinnerTheme.colors
    val spacing = FinnerTheme.spacing
    val sizes = FinnerTheme.sizes
    val shapes = FinnerTheme.shapes
    val typography = FinnerTheme.typography

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(sizes.iconBadgeMd)
                .clip(shapes.pill)
                .background(colors.primary.copy(alpha = FinnerAlpha.tintedContainer)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier.size(sizes.iconLg),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Text(
                text = title,
                style = typography.titleSmall,
                color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
            )
            Text(
                text = subtitle,
                style = typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(switchTestTag),
        )
    }
}

@Composable
private fun ProfileStatItem(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(FinnerTheme.spacing.xxs)) {
        Text(
            text = label,
            style = FinnerTheme.typography.labelSmall,
            color = FinnerTheme.colors.onSurfaceVariant,
        )
        Text(
            text = value,
            style = FinnerTheme.typography.bodySmallSemiBold,
            color = FinnerTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(name = "Profile Light", showBackground = true)
@Preview(name = "Profile Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ProfileScreenPreview() {
    FinnerTheme {
        ProfileScreen(
            selectedYear = 2026,
            userDisplayName = "Lucas Roberto",
            userEmail = "lucas@finner.app",
            householdName = "Household Ledger",
            householdId = "household-default",
            cloudSyncState = CloudSyncState.LOCAL_ONLY_UNCONFIGURED,
            selectedUserFilter = null,
            currentUserId = "u1",
            onUserFilterChange = {},
            onManageAccount = {},
            hasDemoData = false,
            securityPreferences = SecurityPreferences(
                biometricLockEnabled = true,
                hideBalancesInRecents = true,
                hideBalancesOnDashboard = false,
                autoLockTimeout = AutoLockTimeout.ONE_MINUTE,
            ),
            biometricAvailability = BiometricAvailability.AVAILABLE,
        )
    }
}
