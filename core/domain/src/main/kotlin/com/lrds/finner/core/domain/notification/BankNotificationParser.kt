package com.lrds.finner.core.domain.notification

import com.lrds.finner.core.model.CurrencyCode
import com.lrds.finner.core.model.NotificationPayload
import com.lrds.finner.core.model.ParsedTransactionCandidate
import com.lrds.finner.core.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Pluggable contract for on-device bank notification parsers.
 * Implementations MUST be pure, deterministic, and free of network or logging side effects.
 */
interface BankNotificationParser {
    val id: String

    /**
     * Package names this parser specifically targets. An empty set denotes a generic fallback parser.
     */
    val supportedPackages: Set<String>

    fun parse(payload: NotificationPayload): ParsedTransactionCandidate?
}

internal data class ParsedAmount(
    val amountCents: Long,
    val currency: CurrencyCode,
    val matchedText: String,
    val startIndex: Int,
    val endIndex: Int,
)

internal object NotificationParsingSupport {

    private const val CENTS_MULTIPLIER = 100
    private const val MAX_MERCHANT_LENGTH = 80
    private const val MIN_MERCHANT_LENGTH = 2

    private val NON_TRANSACTION_PATTERNS = listOf(
        // Declined / failed / cancelled / reversed / insufficient funds
        Regex(
            """\b(declined|failed|rejected|cancelled|canceled|unsuccessful|insufficient\s+funds|not\s+enough|""" +
                """recusad[oa]|negad[oa]|cancelad[oa]|falhou|sem\s+saldo|estornad[oa]|reembols[oa]|refund(?:ed)?)\b""",
            RegexOption.IGNORE_CASE,
        ),
        // OTP / 2FA / verification / security codes
        Regex(
            """\b(verification\s+code|security\s+code|one[- ]time\s+(?:pass)?code|otp|2fa|confirm\s+your\s+identity|""" +
                """approve\s+in\s+app|c[oó]digo\s+de\s+verifica[cç][aã]o|c[oó]digo\s+de\s+seguran[cç]a|""" +
                """autorize\s+no\s+app|confirme\s+no\s+app|login\s+attempt)\b""",
            RegexOption.IGNORE_CASE,
        ),
        // Card frozen / PIN / promo / statement ready
        Regex(
            """\b(card\s+frozen|pin\s+changed|statement\s+is\s+ready|fatura\s+fechada|""" +
                """fatura\s+dispon[ií]vel|limite\s+dispon[ií]vel|cashback\s+offer|invite\s+friends)\b""",
            RegexOption.IGNORE_CASE,
        ),
    )

    private val INCOME_PATTERNS = listOf(
        Regex(
            """\b(received|you\s+received|incoming\s+transfer|deposited|credited|recebeu|""" +
                """voc[eê]\s+recebeu|pix\s+recebido|transfer[eê]ncia\s+recebida|dep[oó]sito\s+recebido)\b""",
            RegexOption.IGNORE_CASE,
        ),
    )

    /**
     * Matches supported currencies (EUR and BRL) in common prefix or suffix formats:
     * - €12.50, € 12,50, €1,250.99, €1.250,99, 12,50 €, 12.50 EUR, EUR 12.50
     * - R$ 45,90, R$45.90, R$ 1.234,56, 45,90 BRL, BRL 45.90
     */
    private val CURRENCY_AMOUNT_REGEX = Regex(
        pattern = """(?ix)
            (?:
                (?<prefixCur>R\$|€|EUR|BRL)\s*(?<prefixNum>\d{1,3}(?:[.,\s]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)
            )
            |
            (?:
                (?<suffixNum>\d{1,3}(?:[.,\s]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*(?<suffixCur>R\$|€|EUR|BRL)\b?
            )
        """,
    )

    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val TRAILING_PUNCTUATION_REGEX = Regex("""[\s.,;:!\-–—•|]+$""")
    private val LEADING_PUNCTUATION_REGEX = Regex("""^[\s.,;:!\-–—•|]+""")
    private val CARD_SUFFIX_REGEX = Regex(
        """(?i)\s*(?:with|using|via|on|com|no|na)\s+(?:your\s+|seu\s+|sua\s+)?""" +
            """(?:virtual\s+|disposable\s+)?(?:card|cart[aã]o|apple\s+pay|google\s+pay|revolut|n26|nubank).*$""",
    )
    private val GENERIC_TITLES = setOf(
        "revolut",
        "n26",
        "nubank",
        "wise",
        "itaú",
        "itau",
        "inter",
        "card payment",
        "payment",
        "purchase",
        "transaction",
        "compra aprovada",
        "compra no crédito aprovada",
        "compra no débito aprovada",
        "compra no crédito",
        "compra no débito",
        "pagamento realizado",
        "pagamento aprovado",
        "transferência enviada",
        "transferência recebida",
        "pix enviado",
        "pix recebido",
    )

    fun isNonTransactionNotification(text: String): Boolean =
        NON_TRANSACTION_PATTERNS.any { it.containsMatchIn(text) }

    fun detectTransactionType(text: String, currency: CurrencyCode): TransactionType =
        if (INCOME_PATTERNS.any { it.containsMatchIn(text) }) {
            TransactionType.INCOME
        } else {
            ParsedTransactionCandidate.defaultTransactionTypeFor(currency)
        }

    fun extractFirstAmount(text: String): ParsedAmount? {
        val match = CURRENCY_AMOUNT_REGEX.find(text) ?: return null
        val prefixCur = match.groups["prefixCur"]?.value
        val prefixNum = match.groups["prefixNum"]?.value
        val suffixCur = match.groups["suffixCur"]?.value
        val suffixNum = match.groups["suffixNum"]?.value

        val rawCurrency = (prefixCur ?: suffixCur)?.trim() ?: return null
        val rawNumber = (prefixNum ?: suffixNum)?.trim() ?: return null
        val currency = mapCurrency(rawCurrency) ?: return null
        val cents = parseLocalizedNumberToCents(rawNumber) ?: return null
        if (cents <= 0L) return null

        return ParsedAmount(
            amountCents = cents,
            currency = currency,
            matchedText = match.value,
            startIndex = match.range.first,
            endIndex = match.range.last + 1,
        )
    }

    fun parseLocalizedNumberToCents(raw: String): Long? {
        val compact = raw.replace(" ", "").trim()
        if (compact.isEmpty()) return null

        val lastComma = compact.lastIndexOf(',')
        val lastDot = compact.lastIndexOf('.')

        val normalized = when {
            lastComma >= 0 && lastDot >= 0 -> {
                if (lastComma > lastDot) {
                    compact.replace(".", "").replace(',', '.')
                } else {
                    compact.replace(",", "")
                }
            }
            lastComma >= 0 -> {
                val fractionalDigits = compact.length - lastComma - 1
                if (fractionalDigits in 1..2) {
                    compact.replace(',', '.')
                } else {
                    compact.replace(",", "")
                }
            }
            lastDot >= 0 -> {
                val fractionalDigits = compact.length - lastDot - 1
                if (fractionalDigits in 1..2) {
                    compact
                } else {
                    compact.replace(".", "")
                }
            }
            else -> compact
        }

        return normalized.toBigDecimalOrNull()
            ?.multiply(BigDecimal(CENTS_MULTIPLIER))
            ?.setScale(0, RoundingMode.HALF_UP)
            ?.toLong()
            ?.takeIf { it > 0L }
    }

    fun cleanMerchant(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw
            .replace(CARD_SUFFIX_REGEX, "")
            .replace(WHITESPACE_REGEX, " ")
            .replace(LEADING_PUNCTUATION_REGEX, "")
            .replace(TRAILING_PUNCTUATION_REGEX, "")
            .trim()
            .take(MAX_MERCHANT_LENGTH)
            .trim()

        if (cleaned.length < MIN_MERCHANT_LENGTH) return null
        if (cleaned.lowercase(Locale.ROOT) in GENERIC_TITLES) return null
        return cleaned
    }

    fun isGenericTitle(title: String?): Boolean {
        val normalized = title?.trim()?.lowercase(Locale.ROOT) ?: return true
        return normalized.isEmpty() || normalized in GENERIC_TITLES
    }

    private fun mapCurrency(symbolOrCode: String): CurrencyCode? =
        when (symbolOrCode.uppercase(Locale.ROOT)) {
            "€", "EUR" -> CurrencyCode.EUR
            "R$", "BRL" -> CurrencyCode.BRL
            else -> null
        }
}
