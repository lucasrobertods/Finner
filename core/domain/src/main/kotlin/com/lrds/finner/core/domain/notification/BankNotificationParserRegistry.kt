package com.lrds.finner.core.domain.notification

import com.lrds.finner.core.model.NotificationPayload
import com.lrds.finner.core.model.ParsedTransactionCandidate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Dispatches an allowlisted [NotificationPayload] to package-specific [BankNotificationParser]s
 * first, falling back to [GenericBankNotificationParser] if no dedicated parser matches.
 */
@Singleton
class BankNotificationParserRegistry(
    private val parsers: List<BankNotificationParser>,
) {
    @Inject
    constructor() : this(
        parsers = listOf(
            RevolutNotificationParser(),
            N26NotificationParser(),
            NubankNotificationParser(),
            GenericBankNotificationParser(),
        ),
    )

    fun parse(payload: NotificationPayload): ParsedTransactionCandidate? {
        if (payload.combinedBody.isBlank()) return null

        val dedicated = parsers.filter { payload.packageName in it.supportedPackages }
        for (parser in dedicated) {
            parser.parse(payload)?.let { return it }
        }

        val fallbacks = parsers.filter { it.supportedPackages.isEmpty() }
        for (parser in fallbacks) {
            parser.parse(payload)?.let { return it }
        }

        return null
    }
}
