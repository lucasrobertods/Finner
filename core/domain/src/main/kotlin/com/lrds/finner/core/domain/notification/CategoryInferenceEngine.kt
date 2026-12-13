package com.lrds.finner.core.domain.notification

import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.ParsedTransactionCandidate
import com.lrds.finner.core.model.Transaction
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure on-device category inference engine that maps a [ParsedTransactionCandidate] to the
 * best matching [Category.id] for the candidate's target month using historical transactions
 * first, followed by lightweight keyword matching against existing category names.
 */
@Singleton
class CategoryInferenceEngine @Inject constructor() {

    fun inferCategoryId(
        candidate: ParsedTransactionCandidate,
        pastTransactions: List<Transaction>,
        allCategories: List<Category>,
        targetYear: Int,
        targetMonth: Int,
    ): String? {
        val targetCategories = allCategories.filter {
            !it.isDeleted &&
                it.year == targetYear &&
                it.month == targetMonth &&
                it.type == candidate.transactionType
        }
        if (targetCategories.isEmpty()) return null

        val normalizedMerchant = normalize(candidate.merchant)
        if (normalizedMerchant.isBlank()) return null

        // 1. History-based inference: match merchant against past transactions of the same type
        val historyMatchCategoryId = inferFromPastTransactions(
            normalizedMerchant = normalizedMerchant,
            candidate = candidate,
            pastTransactions = pastTransactions,
            allCategories = allCategories,
            targetCategories = targetCategories,
        )
        if (historyMatchCategoryId != null) return historyMatchCategoryId

        // 2. Direct category name / keyword heuristic against the user's own categories
        return inferFromCategoryKeywords(
            normalizedMerchant = normalizedMerchant,
            targetCategories = targetCategories,
        )
    }

    private fun inferFromPastTransactions(
        normalizedMerchant: String,
        candidate: ParsedTransactionCandidate,
        pastTransactions: List<Transaction>,
        allCategories: List<Category>,
        targetCategories: List<Category>,
    ): String? {
        val merchantTokens = tokenize(normalizedMerchant)
        val categoriesById = allCategories.associateBy { it.id }

        val scoredCategoryCounts = mutableMapOf<String, Int>()
        pastTransactions
            .asSequence()
            .filter { !it.isDeleted && it.type == candidate.transactionType && it.categoryId != null }
            .forEach { tx ->
                val score = similarityScore(normalizedMerchant, merchantTokens, normalize(tx.description))
                if (score > 0) {
                    val resolvedTargetId = resolveToTargetMonthCategory(
                        historicalCategoryId = tx.categoryId!!,
                        categoriesById = categoriesById,
                        targetCategories = targetCategories,
                    )
                    if (resolvedTargetId != null) {
                        scoredCategoryCounts[resolvedTargetId] =
                            (scoredCategoryCounts[resolvedTargetId] ?: 0) + score
                    }
                }
            }

        return scoredCategoryCounts.maxByOrNull { it.value }?.key
    }

    private fun inferFromCategoryKeywords(
        normalizedMerchant: String,
        targetCategories: List<Category>,
    ): String? {
        // Direct match if merchant contains a category name (e.g., merchant="Continente" vs category="Groceries")
        val directMatch = targetCategories.firstOrNull { cat ->
            val catNorm = normalize(cat.name)
            catNorm.length >= MIN_TOKEN_LENGTH &&
                (normalizedMerchant.contains(catNorm) || catNorm.contains(normalizedMerchant))
        }
        if (directMatch != null) return directMatch.id

        // Keyword group lookup (both English & Portuguese common merchants/categories)
        for ((merchantKeywords, categoryKeywords) in KEYWORD_GROUPS) {
            val merchantMatches = merchantKeywords.any { keyword -> normalizedMerchant.contains(keyword) }
            if (merchantMatches) {
                val matchedCategory = targetCategories.firstOrNull { cat ->
                    val catNorm = normalize(cat.name)
                    categoryKeywords.any { catKeyword -> catNorm.contains(catKeyword) }
                }
                if (matchedCategory != null) return matchedCategory.id
            }
        }
        return null
    }

    private fun resolveToTargetMonthCategory(
        historicalCategoryId: String,
        categoriesById: Map<String, Category>,
        targetCategories: List<Category>,
    ): String? {
        targetCategories.firstOrNull { it.id == historicalCategoryId }?.let { return it.id }
        val historical = categoriesById[historicalCategoryId] ?: return null
        return targetCategories.firstOrNull { target ->
            target.seriesId == historical.seriesId ||
                target.name.equals(historical.name, ignoreCase = true)
        }?.id
    }

    private fun similarityScore(
        normalizedMerchant: String,
        merchantTokens: Set<String>,
        normalizedTxDesc: String,
    ): Int {
        if (normalizedTxDesc.isBlank()) return 0
        if (normalizedMerchant == normalizedTxDesc) return SCORE_EXACT
        if (normalizedMerchant.contains(normalizedTxDesc) || normalizedTxDesc.contains(normalizedMerchant)) {
            return SCORE_SUBSTRING
        }
        val txTokens = tokenize(normalizedTxDesc)
        val overlap = merchantTokens.intersect(txTokens).size
        return if (overlap > 0) overlap * SCORE_TOKEN else 0
    }

    private fun normalize(value: String): String =
        value
            .trim()
            .lowercase(Locale.ROOT)
            .replace(NON_ALPHANUMERIC_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()

    private fun tokenize(normalized: String): Set<String> =
        normalized
            .split(' ')
            .filter { it.length >= MIN_TOKEN_LENGTH }
            .toSet()

    private companion object {
        const val MIN_TOKEN_LENGTH = 3
        const val SCORE_EXACT = 10
        const val SCORE_SUBSTRING = 5
        const val SCORE_TOKEN = 2

        val NON_ALPHANUMERIC_REGEX = Regex("""[^\p{L}\p{N}]+""")
        val WHITESPACE_REGEX = Regex("""\s+""")

        val KEYWORD_GROUPS: List<Pair<List<String>, List<String>>> = listOf(
            listOf(
                "lidl", "aldi", "rewe", "continente", "pingo doce",
                "carrefour", "supermercado", "mercado", "extra", "grocery",
            ) to listOf("grocer", "supermerc", "mercado", "food", "alimenta"),
            listOf(
                "starbucks", "cafe", "coffee", "padaria", "ifood",
                "ubereats", "deliveroo", "glovo", "restaurant", "mcdonald", "burger",
            ) to listOf("dining", "restaurant", "food", "coffee", "caf", "eat", "alimenta", "lazer"),
            listOf(
                "uber", "bolt", "metro", "bus", "train",
                "shell", "galp", "bp", "fuel", "gas", "posto",
            ) to listOf("transport", "commute", "mobility", "fuel", "car", "carro", "transporte"),
            listOf(
                "netflix", "spotify", "disney", "apple",
                "youtube", "amazon prime", "hbo", "icloud",
            ) to listOf("subscri", "stream", "entertain", "assinat", "lazer"),
            listOf(
                "farmacia", "pharmacy", "drogaria", "apotheke", "clinic", "hospital", "doctor",
            ) to listOf("health", "medic", "pharm", "saude", "saúde", "farm"),
        )
    }
}
