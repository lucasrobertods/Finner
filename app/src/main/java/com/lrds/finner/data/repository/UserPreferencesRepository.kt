package com.lrds.finner.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lrds.finner.core.security.AutoLockTimeout
import com.lrds.finner.core.security.SecurityPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private const val USER_PREFERENCES_NAME = "finner_user_preferences"

val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = USER_PREFERENCES_NAME,
)

data class PeriodPreferences(
    val lastSelectedYear: Int? = null,
    val lastSelectedMonth: Int? = null,
    val lastVisitedMonthByYear: Map<Int, Int> = emptyMap(),
)

interface UserPreferencesRepository {
    val periodPreferences: Flow<PeriodPreferences>

    val securityPreferences: Flow<SecurityPreferences>

    suspend fun saveSelectedPeriod(year: Int, month: Int)

    suspend fun clearVisitedMonthForYear(year: Int)

    suspend fun setBiometricLockEnabled(enabled: Boolean)

    suspend fun setHideBalancesInRecents(enabled: Boolean)

    suspend fun setHideBalancesOnDashboard(enabled: Boolean)

    suspend fun setAutoLockTimeout(timeout: AutoLockTimeout)
}

class DataStoreUserPreferencesRepository(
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
        val safeMonth = month.coerceIn(1, 12)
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

    companion object {
        private val KEY_LAST_SELECTED_YEAR = intPreferencesKey("last_selected_year")
        private val KEY_LAST_SELECTED_MONTH = intPreferencesKey("last_selected_month")
        private val KEY_LAST_VISITED_MONTH_BY_YEAR = stringPreferencesKey("last_visited_month_by_year")
        private val KEY_BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        private val KEY_HIDE_BALANCES_IN_RECENTS = booleanPreferencesKey("hide_balances_in_recents")
        private val KEY_HIDE_BALANCES_ON_DASHBOARD = booleanPreferencesKey("hide_balances_on_dashboard")
        private val KEY_AUTO_LOCK_TIMEOUT = stringPreferencesKey("auto_lock_timeout")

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
