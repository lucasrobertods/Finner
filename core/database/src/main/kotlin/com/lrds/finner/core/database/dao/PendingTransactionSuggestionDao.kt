package com.lrds.finner.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.lrds.finner.core.database.entity.PendingTransactionSuggestionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingTransactionSuggestionDao {

    @Query(
        """
        SELECT * FROM pending_transaction_suggestions
        ORDER BY timestamp_epoch_millis DESC, created_at_epoch_millis DESC
        """,
    )
    fun observeAll(): Flow<List<PendingTransactionSuggestionEntity>>

    @Query("SELECT * FROM pending_transaction_suggestions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PendingTransactionSuggestionEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM pending_transaction_suggestions WHERE fingerprint = :fingerprint)")
    suspend fun existsByFingerprint(fingerprint: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: PendingTransactionSuggestionEntity): Long

    @Query("DELETE FROM pending_transaction_suggestions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM pending_transaction_suggestions")
    suspend fun deleteAll()
}
