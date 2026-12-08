package com.lrds.finner.core.security

/**
 * Configurable inactivity grace period before Finner requires biometric/device-credential
 * verification upon returning from the background.
 */
enum class AutoLockTimeout(val key: String, val durationMs: Long) {
    IMMEDIATELY(key = "immediately", durationMs = 0L),
    ONE_MINUTE(key = "1m", durationMs = 60_000L),
    FIVE_MINUTES(key = "5m", durationMs = 300_000L),
    FIFTEEN_MINUTES(key = "15m", durationMs = 900_000L);

    companion object {
        fun fromKey(key: String?): AutoLockTimeout =
            entries.firstOrNull { it.key == key } ?: IMMEDIATELY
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
