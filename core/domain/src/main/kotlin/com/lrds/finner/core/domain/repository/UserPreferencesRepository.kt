package com.lrds.finner.core.domain.repository

import com.lrds.finner.core.model.AutoLockTimeout
import com.lrds.finner.core.model.BankNotificationPreferences
import com.lrds.finner.core.model.BillingCycleMode
import com.lrds.finner.core.model.BillingCyclePreferences
import com.lrds.finner.core.model.PeriodPreferences
import com.lrds.finner.core.model.SecurityPreferences
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface UserPreferencesRepository {
    val periodPreferences: Flow<PeriodPreferences>

    val billingCyclePreferences: Flow<BillingCyclePreferences>

    val securityPreferences: Flow<SecurityPreferences>

    val bankNotificationPreferences: Flow<BankNotificationPreferences>

    suspend fun saveSelectedPeriod(year: Int, month: Int)

    suspend fun clearVisitedMonthForYear(year: Int)

    suspend fun setBillingCycleMode(mode: BillingCycleMode)

    suspend fun setMonthStartDay(day: Int)

    suspend fun setShiftEarlierOnWeekends(enabled: Boolean)

    suspend fun setCustomBillingCycleRange(startDate: LocalDate, endDate: LocalDate)

    suspend fun setBiometricLockEnabled(enabled: Boolean)

    suspend fun setHideBalancesInRecents(enabled: Boolean)

    suspend fun setHideBalancesOnDashboard(enabled: Boolean)

    suspend fun setAutoLockTimeout(timeout: AutoLockTimeout)

    suspend fun setBankNotificationsEnabled(enabled: Boolean)

    suspend fun setBankAppAllowed(packageName: String, allowed: Boolean)

    suspend fun setShowActionableSuggestionNotification(enabled: Boolean)
}
