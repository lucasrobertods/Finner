package com.lrds.finner

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lrds.finner.core.i18n.AppLocaleManager
import com.lrds.finner.ui.dashboard.MonthlyDashboardViewModel
import com.lrds.finner.ui.navigation.FinnerAppHost
import com.lrds.finner.ui.theme.FinnerTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as FinnerApplication).appContainer

        setContent {
            FinnerTheme {
                val dashboardViewModel: MonthlyDashboardViewModel = viewModel(
                    factory = MonthlyDashboardViewModel.provideFactory(
                        repository = appContainer.financeRepository,
                        observeMonthlyDashboardUseCase = appContainer.observeMonthlyDashboardUseCase,
                        authManager = appContainer.authManager,
                        userPreferencesRepository = appContainer.userPreferencesRepository
                    )
                )
                FinnerAppHost(viewModel = dashboardViewModel)
            }
        }
    }
}
