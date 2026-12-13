package com.lrds.finner.core.domain.repository

import com.lrds.finner.core.model.PendingTransactionSuggestion
import kotlinx.coroutines.flow.Flow

/**
 * Local-only storage for unreviewed bank notification transaction suggestions.
 * Implementations MUST NOT sync suggestions to any remote backend.
 */
interface PendingTransactionSuggestionRepository {
    fun observePendingSuggestions(): Flow<List<PendingTransactionSuggestion>>

    suspend fun getById(id: String): PendingTransactionSuggestion?

    suspend fun existsByFingerprint(fingerprint: String): Boolean

    /**
     * Persists a suggestion if its deduplication fingerprint does not already exist.
     * Returns `true` when inserted, `false` when ignored as a duplicate.
     */
    suspend fun insertIfNew(suggestion: PendingTransactionSuggestion): Boolean

    suspend fun dismiss(id: String)

    suspend fun clearAll()
}
