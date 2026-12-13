package com.lrds.finner

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lrds.finner.core.designsystem.theme.FinnerTheme
import com.lrds.finner.core.domain.repository.UserPreferencesRepository
import com.lrds.finner.core.model.BiometricAvailability
import com.lrds.finner.core.model.SecurityPreferences
import com.lrds.finner.core.security.AppLockController
import com.lrds.finner.core.security.BiometricAuthenticator
import com.lrds.finner.core.ui.AppLocaleManager
import com.lrds.finner.core.ui.AppLockOverlay
import com.lrds.finner.core.ui.LocalHideBalances
import com.lrds.finner.feature.dashboard.MonthlyDashboardViewModel
import com.lrds.finner.notifications.NotificationAccessHelper
import com.lrds.finner.notifications.PendingSuggestionNotifier
import com.lrds.finner.ui.navigation.FinnerAppHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var appLockController: AppLockController

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var pendingSuggestionNotifier: PendingSuggestionNotifier

    private var biometricAvailability by mutableStateOf(BiometricAvailability.UNSUPPORTED)
    private var isNotificationAccessGranted by mutableStateOf(false)
    private var pendingSuggestionDeepLinkId by mutableStateOf<String?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        biometricAvailability = BiometricAuthenticator.checkAvailability(this)
        isNotificationAccessGranted = NotificationAccessHelper.isNotificationAccessGranted(this)
        extractPendingSuggestionId(intent)?.let { pendingSuggestionDeepLinkId = it }

        setContent {
            FinnerTheme {
                val dashboardViewModel: MonthlyDashboardViewModel = hiltViewModel()

                val loadedSecurityPrefs by userPreferencesRepository.securityPreferences
                    .collectAsStateWithLifecycle(initialValue = null)
                val isLocked by appLockController.isLocked.collectAsStateWithLifecycle()
                val authError by appLockController.authError.collectAsStateWithLifecycle()
                val shouldAutoPrompt by appLockController.shouldAutoPrompt.collectAsStateWithLifecycle()

                LaunchedEffect(loadedSecurityPrefs, biometricAvailability) {
                    val prefs = loadedSecurityPrefs ?: return@LaunchedEffect
                    appLockController.updatePreferences(prefs, biometricAvailability)
                }

                // Apply or clear FLAG_SECURE for Recents screenshot privacy & locked states
                val effectivePrefs = loadedSecurityPrefs ?: SecurityPreferences()
                val shouldSecureWindow = effectivePrefs.hideBalancesInRecents || isLocked
                LaunchedEffect(shouldSecureWindow) {
                    applyWindowPrivacyFlag(secure = shouldSecureWindow)
                }

                val triggerUnlockPrompt: () -> Unit = {
                    appLockController.onPromptLaunched()
                    BiometricAuthenticator.authenticate(
                        activity = this@MainActivity,
                        title = getString(R.string.biometric_prompt_unlock_title),
                        subtitle = getString(R.string.biometric_prompt_unlock_subtitle),
                        onSuccess = appLockController::onAuthSucceeded,
                        onError = appLockController::onAuthError,
                        onFailed = appLockController::onAuthFailed,
                    )
                }

                LaunchedEffect(isLocked, shouldAutoPrompt) {
                    if (isLocked && shouldAutoPrompt) {
                        triggerUnlockPrompt()
                    }
                }

                val handleBiometricLockToggle: (Boolean) -> Unit = { enable ->
                    if (!enable) {
                        dashboardViewModel.setBiometricLockEnabled(false)
                    } else {
                        val latestAvailability = BiometricAuthenticator.checkAvailability(this@MainActivity)
                        biometricAvailability = latestAvailability
                        if (latestAvailability == BiometricAvailability.AVAILABLE) {
                            BiometricAuthenticator.authenticate(
                                activity = this@MainActivity,
                                title = getString(R.string.biometric_prompt_enable_title),
                                subtitle = getString(R.string.biometric_prompt_enable_subtitle),
                                onSuccess = {
                                    dashboardViewModel.setBiometricLockEnabled(true)
                                },
                                onError = { _, _ -> /* Keep disabled when user cancels or errors */ },
                                onFailed = { /* BiometricPrompt keeps dialog open for retry */ },
                            )
                        }
                    }
                }

                CompositionLocalProvider(
                    LocalHideBalances provides effectivePrefs.hideBalancesOnDashboard,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (loadedSecurityPrefs == null) {
                            // Hold blank themed background for a few milliseconds until DataStore
                            // emits security preferences so financial data never flashes before lock.
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(FinnerTheme.colors.background),
                            )
                        } else if (isLocked) {
                            AppLockOverlay(
                                authError = authError,
                                onUnlockClick = triggerUnlockPrompt,
                                onBackBlock = { moveTaskToBack(true) },
                            )
                        } else {
                            FinnerAppHost(
                                viewModel = dashboardViewModel,
                                biometricAvailability = biometricAvailability,
                                onBiometricLockToggle = handleBiometricLockToggle,
                                onOpenDeviceSecuritySettings = ::openDeviceSecuritySettings,
                                isNotificationAccessGranted = isNotificationAccessGranted,
                                onOpenNotificationAccessSettings = ::openNotificationAccessSettings,
                                pendingSuggestionIdToOpen = pendingSuggestionDeepLinkId,
                                onHandlePendingSuggestion = ::handlePendingSuggestion,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractPendingSuggestionId(intent)?.let { pendingSuggestionDeepLinkId = it }
    }

    override fun onStart() {
        super.onStart()
        val availability = BiometricAuthenticator.checkAvailability(this)
        biometricAvailability = availability
        isNotificationAccessGranted = NotificationAccessHelper.isNotificationAccessGranted(this)
        if (::appLockController.isInitialized) {
            appLockController.onForegrounded(availability)
        }
    }

    private fun openDeviceSecuritySettings() {
        runCatching { startActivity(BiometricAuthenticator.createSecuritySettingsIntent()) }
            .onFailure {
                runCatching { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
            }
    }

    private fun openNotificationAccessSettings() {
        runCatching { startActivity(NotificationAccessHelper.createNotificationAccessSettingsIntent()) }
    }

    private fun handlePendingSuggestion(suggestionId: String?) {
        pendingSuggestionDeepLinkId = null
        if (suggestionId != null) {
            pendingSuggestionNotifier.cancelSuggestionNotification(suggestionId)
        }
    }

    private fun extractPendingSuggestionId(intent: Intent?): String? =
        intent?.getStringExtra(PendingSuggestionNotifier.EXTRA_PENDING_SUGGESTION_ID)
            ?.takeIf { it.isNotBlank() }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && ::appLockController.isInitialized) {
            appLockController.onBackgrounded()
        }
    }

    private fun applyWindowPrivacyFlag(secure: Boolean) {
        if (secure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
