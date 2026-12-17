package com.lrds.finner.core.model

class HouseholdAuthException(val reason: AuthFailureReason) : IllegalStateException(reason.name)

data class HouseholdSession(
    val userId: String,
    val userDisplayName: String,
    val userEmail: String? = null,
    val householdId: String,
    val householdName: String,
    val isFirebaseAuthenticated: Boolean = false,
) {
    companion object {
        const val DEFAULT_HOUSEHOLD_ID = "family_2026"
        const val DEFAULT_HOUSEHOLD_NAME = "Family Budget"
    }
}

data class GoogleIdTokenPayload(
    val idToken: String,
    val displayName: String? = null,
)

sealed interface AuthFeedback {
    data class SignedInWithEmail(val email: String) : AuthFeedback
    data class EmailAuthFailed(val errorDetail: String? = null) : AuthFeedback
    data class SignedInWithGoogle(val identity: String) : AuthFeedback
    data class GoogleSignInFailed(val errorDetail: String? = null) : AuthFeedback
    data object SignedOut : AuthFeedback
    data class KnownFailure(val reason: AuthFailureReason) : AuthFeedback
}

data class PeriodPreferences(
    val lastSelectedYear: Int? = null,
    val lastSelectedMonth: Int? = null,
    val lastVisitedMonthByYear: Map<Int, Int> = emptyMap(),
)

/**
 * User-configurable billing cycle (month start day) preferences persisted in DataStore.
 */
data class BillingCyclePreferences(
    val monthStartDay: Int = DEFAULT_MONTH_START_DAY,
    val shiftEarlierOnWeekends: Boolean = false,
) {
    val safeMonthStartDay: Int
        get() = monthStartDay.coerceIn(MIN_MONTH_START_DAY, MAX_MONTH_START_DAY)

    companion object {
        const val DEFAULT_MONTH_START_DAY = 1
        const val MIN_MONTH_START_DAY = 1
        const val MAX_MONTH_START_DAY = 28
    }
}

/**
 * User-configurable app lock and privacy preferences persisted in DataStore.
 */
data class SecurityPreferences(
    val biometricLockEnabled: Boolean = false,
    val hideBalancesInRecents: Boolean = false,
    val hideBalancesOnDashboard: Boolean = false,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.IMMEDIATELY,
)

/**
 * Typed authentication feedback surfaced on the lock screen so UI strings remain localized.
 */
sealed interface AppLockError {
    data object Cancelled : AppLockError
    data object NotRecognized : AppLockError
    data object Lockout : AppLockError
    data class SystemError(val detail: String?) : AppLockError
}
