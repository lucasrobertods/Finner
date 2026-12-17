package com.lrds.finner.core.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lrds.finner.core.domain.repository.UserPreferencesRepository
import com.lrds.finner.core.model.AutoLockTimeout
import com.lrds.finner.core.model.BankNotificationPreferences
import com.lrds.finner.core.model.BillingCycleMode
import com.lrds.finner.core.model.BillingCyclePreferences
import com.lrds.finner.core.model.PeriodPreferences
import com.lrds.finner.core.model.SecurityPreferences
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private const val USER_PREFERENCES_NAME = "finner_user_preferences"

val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = USER_PREFERENCES_NAME,
)

@Singleton
class DataStoreUserPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : UserPreferencesRepository {

    override val periodPreferences: Flow<PeriodPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val lastYear = preferences[KEY_LAST_SELECTED_YEAR]
            val lastMonth = preferences[KEY_LAST_SELECTED_MONTH]?.takeIf { it in 1..12 }
            val visitedByYear = decodeVisitedMonthMap(preferences[KEY_LAST_VISITED_MONTH_BY_YEAR])
            PeriodPreferences(
                lastSelectedYear = lastYear,
                lastSelectedMonth = lastMonth,
                lastVisitedMonthByYear = visitedByYear,
            )
        }

    override suspend fun saveSelectedPeriod(year: Int, month: Int) {
        val safeMonth = month.coerceIn(1, DECEMBER_MONTH)
        dataStore.edit { preferences ->
            val updatedMap = decodeVisitedMonthMap(preferences[KEY_LAST_VISITED_MONTH_BY_YEAR])
                .toMutableMap()
            updatedMap[year] = safeMonth
            preferences[KEY_LAST_SELECTED_YEAR] = year
            preferences[KEY_LAST_SELECTED_MONTH] = safeMonth
            preferences[KEY_LAST_VISITED_MONTH_BY_YEAR] = encodeVisitedMonthMap(updatedMap)
        }
    }

    override suspend fun clearVisitedMonthForYear(year: Int) {
        dataStore.edit { preferences ->
            val updatedMap = decodeVisitedMonthMap(preferences[KEY_LAST_VISITED_MONTH_BY_YEAR])
                .toMutableMap()
            updatedMap.remove(year)
            if (updatedMap.isEmpty()) {
                preferences.remove(KEY_LAST_VISITED_MONTH_BY_YEAR)
            } else {
                preferences[KEY_LAST_VISITED_MONTH_BY_YEAR] = encodeVisitedMonthMap(updatedMap)
            }
            if (preferences[KEY_LAST_SELECTED_YEAR] == year) {
                preferences.remove(KEY_LAST_SELECTED_YEAR)
                preferences.remove(KEY_LAST_SELECTED_MONTH)
            }
        }
    }

    override val billingCyclePreferences: Flow<BillingCyclePreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val rawDay = preferences[KEY_MONTH_START_DAY]
                ?: BillingCyclePreferences.DEFAULT_MONTH_START_DAY
            BillingCyclePreferences(
                mode = BillingCycleMode.fromKey(preferences[KEY_BILLING_CYCLE_MODE]),
                monthStartDay = rawDay.coerceIn(
                    BillingCyclePreferences.MIN_MONTH_START_DAY,
                    BillingCyclePreferences.MAX_MONTH_START_DAY,
                ),
                shiftEarlierOnWeekends = preferences[KEY_SHIFT_EARLIER_ON_WEEKENDS] ?: false,
                customStartDateEpochDay = preferences[KEY_CUSTOM_CYCLE_START_EPOCH_DAY],
                customEndDateEpochDay = preferences[KEY_CUSTOM_CYCLE_END_EPOCH_DAY],
            )
        }

    override suspend fun setBillingCycleMode(mode: BillingCycleMode) {
        dataStore.edit { preferences ->
            preferences[KEY_BILLING_CYCLE_MODE] = mode.key
        }
    }

    override suspend fun setMonthStartDay(day: Int) {
        val safeDay = day.coerceIn(
            BillingCyclePreferences.MIN_MONTH_START_DAY,
            BillingCyclePreferences.MAX_MONTH_START_DAY,
        )
        dataStore.edit { preferences ->
            preferences[KEY_MONTH_START_DAY] = safeDay
        }
    }

    override suspend fun setShiftEarlierOnWeekends(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_SHIFT_EARLIER_ON_WEEKENDS] = enabled
        }
    }

    override suspend fun setCustomBillingCycleRange(startDate: LocalDate, endDate: LocalDate) {
        val safeEnd = if (endDate.isBefore(startDate)) startDate else endDate
        dataStore.edit { preferences ->
            preferences[KEY_BILLING_CYCLE_MODE] = BillingCycleMode.CUSTOM_RANGE.key
            preferences[KEY_CUSTOM_CYCLE_START_EPOCH_DAY] = startDate.toEpochDay()
            preferences[KEY_CUSTOM_CYCLE_END_EPOCH_DAY] = safeEnd.toEpochDay()
        }
    }

    override val securityPreferences: Flow<SecurityPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            SecurityPreferences(
                biometricLockEnabled = preferences[KEY_BIOMETRIC_LOCK_ENABLED] ?: false,
                hideBalancesInRecents = preferences[KEY_HIDE_BALANCES_IN_RECENTS] ?: false,
                hideBalancesOnDashboard = preferences[KEY_HIDE_BALANCES_ON_DASHBOARD] ?: false,
                autoLockTimeout = AutoLockTimeout.fromKey(preferences[KEY_AUTO_LOCK_TIMEOUT]),
            )
        }

    override suspend fun setBiometricLockEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_BIOMETRIC_LOCK_ENABLED] = enabled
        }
    }

    override suspend fun setHideBalancesInRecents(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_HIDE_BALANCES_IN_RECENTS] = enabled
        }
    }

    override suspend fun setHideBalancesOnDashboard(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_HIDE_BALANCES_ON_DASHBOARD] = enabled
        }
    }

    override suspend fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        dataStore.edit { preferences ->
            preferences[KEY_AUTO_LOCK_TIMEOUT] = timeout.key
        }
    }

    override val bankNotificationPreferences: Flow<BankNotificationPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            BankNotificationPreferences(
                enabled = preferences[KEY_BANK_NOTIF_ENABLED] ?: false,
                allowedPackages = preferences[KEY_BANK_NOTIF_ALLOWED_PACKAGES] ?: emptySet(),
                showActionableNotification = preferences[KEY_BANK_NOTIF_ACTIONABLE] ?: true,
            )
        }

    override suspend fun setBankNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_BANK_NOTIF_ENABLED] = enabled
        }
    }

    override suspend fun setBankAppAllowed(packageName: String, allowed: Boolean) {
        val cleanPkg = packageName.trim()
        if (cleanPkg.isEmpty()) return
        dataStore.edit { preferences ->
            val current = (preferences[KEY_BANK_NOTIF_ALLOWED_PACKAGES] ?: emptySet()).toMutableSet()
            if (allowed) {
                current.add(cleanPkg)
            } else {
                current.remove(cleanPkg)
            }
            preferences[KEY_BANK_NOTIF_ALLOWED_PACKAGES] = current
        }
    }

    override suspend fun setShowActionableSuggestionNotification(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_BANK_NOTIF_ACTIONABLE] = enabled
        }
    }

    companion object {
        private val KEY_LAST_SELECTED_YEAR = intPreferencesKey("last_selected_year")
        private val KEY_LAST_SELECTED_MONTH = intPreferencesKey("last_selected_month")
        private val KEY_LAST_VISITED_MONTH_BY_YEAR = stringPreferencesKey("last_visited_month_by_year")
        private val KEY_BILLING_CYCLE_MODE = stringPreferencesKey("billing_cycle_mode")
        private val KEY_MONTH_START_DAY = intPreferencesKey("billing_month_start_day")
        private val KEY_SHIFT_EARLIER_ON_WEEKENDS = booleanPreferencesKey("billing_shift_earlier_on_weekends")
        private val KEY_CUSTOM_CYCLE_START_EPOCH_DAY = longPreferencesKey("billing_custom_start_epoch_day")
        private val KEY_CUSTOM_CYCLE_END_EPOCH_DAY = longPreferencesKey("billing_custom_end_epoch_day")
        private val KEY_BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        private val KEY_HIDE_BALANCES_IN_RECENTS = booleanPreferencesKey("hide_balances_in_recents")
        private val KEY_HIDE_BALANCES_ON_DASHBOARD = booleanPreferencesKey("hide_balances_on_dashboard")
        private val KEY_AUTO_LOCK_TIMEOUT = stringPreferencesKey("auto_lock_timeout")
        private val KEY_BANK_NOTIF_ENABLED = booleanPreferencesKey("bank_notif_enabled")
        private val KEY_BANK_NOTIF_ALLOWED_PACKAGES = stringSetPreferencesKey("bank_notif_allowed_packages")
        private val KEY_BANK_NOTIF_ACTIONABLE = booleanPreferencesKey("bank_notif_actionable")
        private const val DECEMBER_MONTH = 12

        internal fun encodeVisitedMonthMap(map: Map<Int, Int>): String =
            map.entries
                .filter { (_, month) -> month in 1..12 }
                .sortedBy { (year, _) -> year }
                .joinToString(",") { (year, month) -> "$year:$month" }

        internal fun decodeVisitedMonthMap(raw: String?): Map<Int, Int> {
            if (raw.isNullOrBlank()) return emptyMap()
            return buildMap {
                raw.split(",").forEach { entry ->
                    val parts = entry.split(":")
                    if (parts.size == 2) {
                        val year = parts[0].trim().toIntOrNull()
                        val month = parts[1].trim().toIntOrNull()
                        if (year != null && month != null && month in 1..12) {
                            put(year, month)
                        }
                    }
                }
            }
        }
    }
}
