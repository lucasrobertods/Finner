package com.lrds.finner.core.domain.notification

import com.lrds.finner.core.model.ParsedTransactionCandidate
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Generates deterministic deduplication fingerprints for parsed bank notifications so
 * updated or re-posted status-bar notifications (e.g., pending -> settled within a short window)
 * do not create duplicate pending suggestions.
 */
@Singleton
class SuggestionDeduplicator @Inject constructor() {

    fun fingerprint(
        candidate: ParsedTransactionCandidate,
        windowMillis: Long = DEFAULT_DEDUPE_WINDOW_MILLIS,
    ): String {
        val safeWindow = windowMillis.coerceAtLeast(1L)
        val bucket = candidate.timestampEpochMillis / safeWindow
        val normalizedMerchant = normalizeMerchant(candidate.merchant)
        val canonical = buildString {
            append(candidate.sourcePackage.trim().lowercase(Locale.ROOT))
            append('|')
            append(candidate.amountCents)
            append('|')
            append(candidate.currency.code)
            append('|')
            append(normalizedMerchant)
            append('|')
            append(bucket)
        }
        return sha256Hex(canonical)
    }

    internal fun normalizeMerchant(merchant: String): String =
        merchant
            .trim()
            .lowercase(Locale.ROOT)
            .replace(NON_ALPHANUMERIC_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return buildString(digest.size * 2) {
            digest.forEach { byte ->
                val unsigned = byte.toInt() and BYTE_MASK
                append(HEX_CHARS[unsigned ushr HEX_SHIFT])
                append(HEX_CHARS[unsigned and NIBBLE_MASK])
            }
        }
    }

    companion object {
        /** 5-minute deduplication window for re-posted/updated bank notifications. */
        const val DEFAULT_DEDUPE_WINDOW_MILLIS: Long = 5L * 60L * 1_000L

        private const val BYTE_MASK = 0xFF
        private const val HEX_SHIFT = 4
        private const val NIBBLE_MASK = 0x0F
        private val HEX_CHARS = charArrayOf(
            '0', '1', '2', '3', '4', '5', '6', '7',
            '8', '9', 'a', 'b', 'c', 'd', 'e', 'f',
        )
        private val NON_ALPHANUMERIC_REGEX = Regex("""[^\p{L}\p{N}]+""")
        private val WHITESPACE_REGEX = Regex("""\s+""")
    }
}
