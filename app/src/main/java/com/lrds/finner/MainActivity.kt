package com.lrds.finner

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lrds.finner.core.i18n.AppLocaleManager
import com.lrds.finner.core.security.AppLockController
import com.lrds.finner.core.security.BiometricAuthenticator
import com.lrds.finner.core.security.BiometricAvailability
import com.lrds.finner.core.security.SecurityPreferences
import com.lrds.finner.ui.dashboard.MonthlyDashboardViewModel
import com.lrds.finner.ui.navigation.FinnerAppHost
import com.lrds.finner.ui.security.AppLockOverlay
import com.lrds.finner.ui.security.LocalHideBalances
import com.lrds.finner.ui.theme.FinnerTheme

class MainActivity : FragmentActivity() {

    private lateinit var appLockController: AppLockController
    private var biometricAvailability by mutableStateOf(BiometricAvailability.UNSUPPORTED)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as FinnerApplication).appContainer
        appLockController = appContainer.appLockController
        biometricAvailability = BiometricAuthenticator.checkAvailability(this)

        setContent {
            FinnerTheme {
                val dashboardViewModel: MonthlyDashboardViewModel = viewModel(
                    factory = MonthlyDashboardViewModel.provideFactory(
                        repository = appContainer.financeRepository,
                        observeMonthlyDashboardUseCase = appContainer.observeMonthlyDashboardUseCase,
                        authManager = appContainer.authManager,
                        userPreferencesRepository = appContainer.userPreferencesRepository,
                    )
                )

                val loadedSecurityPrefs by appContainer.userPreferencesRepository.securityPreferences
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

                val openSecuritySettings: () -> Unit = {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                            putExtra(
                                Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                            )
                        }
                    } else {
                        Intent(Settings.ACTION_SECURITY_SETTINGS)
                    }
                    runCatching { startActivity(intent) }
                        .onFailure {
                            runCatching { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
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
                                onBackBlocked = { moveTaskToBack(true) },
                            )
                        } else {
                            FinnerAppHost(
                                viewModel = dashboardViewModel,
                                biometricAvailability = biometricAvailability,
                                onBiometricLockToggle = handleBiometricLockToggle,
                                onOpenDeviceSecuritySettings = openSecuritySettings,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val availability = BiometricAuthenticator.checkAvailability(this)
        biometricAvailability = availability
        if (::appLockController.isInitialized) {
            appLockController.onForegrounded(availability)
        }
    }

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
