package com.lrds.finner.core.data.repository

import com.lrds.finner.core.database.dao.PendingTransactionSuggestionDao
import com.lrds.finner.core.database.mapper.toEntity
import com.lrds.finner.core.database.mapper.toModel
import com.lrds.finner.core.domain.repository.PendingTransactionSuggestionRepository
import com.lrds.finner.core.model.PendingTransactionSuggestion
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Strictly local-only Room-backed repository for pending bank transaction suggestions.
 * Intentionally has zero dependency on remote sync / Firestore (ADR 0006).
 */
@Singleton
class LocalPendingTransactionSuggestionRepository @Inject constructor(
    private val dao: PendingTransactionSuggestionDao,
) : PendingTransactionSuggestionRepository {

    override fun observePendingSuggestions(): Flow<List<PendingTransactionSuggestion>> =
        dao.observeAll().map { entities -> entities.map { it.toModel() } }

    override suspend fun getById(id: String): PendingTransactionSuggestion? =
        dao.getById(id)?.toModel()

    override suspend fun existsByFingerprint(fingerprint: String): Boolean =
        dao.existsByFingerprint(fingerprint)

    override suspend fun insertIfNew(suggestion: PendingTransactionSuggestion): Boolean =
        dao.insertIgnore(suggestion.toEntity()) != INSERT_IGNORED_ROW_ID

    override suspend fun dismiss(id: String) {
        dao.deleteById(id)
    }

    override suspend fun clearAll() {
        dao.deleteAll()
    }

    private companion object {
        const val INSERT_IGNORED_ROW_ID = -1L
    }
}
