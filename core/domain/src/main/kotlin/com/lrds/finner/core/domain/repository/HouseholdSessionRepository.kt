package com.lrds.finner.core.domain.repository

import com.lrds.finner.core.model.GoogleIdTokenPayload
import com.lrds.finner.core.model.HouseholdSession
import kotlinx.coroutines.flow.StateFlow

interface HouseholdSessionRepository {
    val session: StateFlow<HouseholdSession>
    val isFirebaseConfigured: Boolean

    fun getConfiguredWebClientId(): String?

    fun updateProfileAndWorkspace(
        displayName: String,
        householdId: String,
        householdName: String,
    )

    suspend fun signInOrRegisterWithEmail(
        email: String,
        password: String,
        displayName: String,
        householdId: String,
    ): Result<HouseholdSession>

    suspend fun signInWithGoogle(
        customWebClientId: String?,
        displayName: String,
        householdId: String,
        fetchGoogleIdToken: suspend (webClientId: String) -> Result<GoogleIdTokenPayload>,
    ): Result<HouseholdSession>

    fun signOut()

    fun loadAvailableYears(): List<Int>

    fun saveAvailableYears(years: List<Int>)

    fun getStartMonthForYear(year: Int): Int
}
