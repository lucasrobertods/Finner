package com.lrds.finner.core.model

import java.util.Locale

enum class CurrencyCode(val symbol: String, val code: String) {
    EUR("€", "EUR"),
    BRL("R$", "BRL"),
}

enum class TransactionType {
    INCOME,
    EXPENSE_LOCAL,
    EXPENSE_BRAZIL,
}

enum class EnvelopeType(
    val displayName: String,
    val defaultPercentage: Int,
) {
    BILLS("Bills", 50),
    RESERVE("Reserve", 20),
    JOINT("Joint", 15),
    PERSONAL("Personal", 15);

    companion object {
        val DEFAULT_BUCKET_NAMES: List<String> = entries.map { it.displayName }
    }
}

enum class GoalPriority {
    LONG_TERM,
    MEDIUM_TERM,
    SHORT_TERM,
}

enum class SyncStatus {
    SYNCED,
    PENDING_UPLOAD,
    PENDING_DELETE,
}

enum class CloudSyncState {
    LOCAL_ONLY_UNCONFIGURED,
    OFFLINE_LOCAL_ONLY,
    CLOUD_CONNECTED,
}

enum class AuthFailureReason {
    FIREBASE_NOT_CONFIGURED,
    MISSING_WEB_CLIENT_ID,
    INVALID_GOOGLE_CREDENTIAL,
}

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
 * Device capability state for biometric + device-credential authentication.
 */
enum class BiometricAvailability {
    AVAILABLE,
    NOT_ENROLLED,
    HARDWARE_UNAVAILABLE,
    UNSUPPORTED,
}

enum class AppLanguageOption(val languageTag: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    PORTUGUESE_BRAZIL("pt-BR");

    companion object {
        fun fromLanguageTag(tag: String?): AppLanguageOption {
            if (tag.isNullOrBlank()) return SYSTEM
            val normalized = tag.replace('_', '-').lowercase(Locale.ROOT)
            return when {
                normalized.startsWith("pt") -> PORTUGUESE_BRAZIL
                normalized.startsWith("en") -> ENGLISH
                else -> SYSTEM
            }
        }
    }
}
