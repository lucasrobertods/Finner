package com.lrds.finner.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lrds.finner.core.database.converter.FinnerTypeConverters
import com.lrds.finner.core.database.dao.BudgetBucketDao
import com.lrds.finner.core.database.dao.CategoryDao
import com.lrds.finner.core.database.dao.ExchangeRateDao
import com.lrds.finner.core.database.dao.GoalDao
import com.lrds.finner.core.database.dao.InstallmentContractDao
import com.lrds.finner.core.database.dao.PendingTransactionSuggestionDao
import com.lrds.finner.core.database.dao.TransactionDao
import com.lrds.finner.core.database.entity.BudgetBucketEntity
import com.lrds.finner.core.database.entity.CategoryEntity
import com.lrds.finner.core.database.entity.ExchangeRateEntity
import com.lrds.finner.core.database.entity.GoalEntity
import com.lrds.finner.core.database.entity.InstallmentContractEntity
import com.lrds.finner.core.database.entity.PendingTransactionSuggestionEntity
import com.lrds.finner.core.database.entity.TransactionEntity

@Database(
    entities = [
        CategoryEntity::class,
        TransactionEntity::class,
        InstallmentContractEntity::class,
        ExchangeRateEntity::class,
        BudgetBucketEntity::class,
        GoalEntity::class,
        PendingTransactionSuggestionEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
@TypeConverters(FinnerTypeConverters::class)
abstract class FinnerDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun installmentContractDao(): InstallmentContractDao
    abstract fun exchangeRateDao(): ExchangeRateDao
    abstract fun budgetBucketDao(): BudgetBucketDao
    abstract fun goalDao(): GoalDao
    abstract fun pendingTransactionSuggestionDao(): PendingTransactionSuggestionDao

    companion object {
        const val DATABASE_NAME = "finner_2026.db"

        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE installment_contracts ADD COLUMN paid_months TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pending_transaction_suggestions` (
                        `id` TEXT NOT NULL,
                        `fingerprint` TEXT NOT NULL,
                        `amount_cents` INTEGER NOT NULL,
                        `currency` TEXT NOT NULL,
                        `merchant` TEXT NOT NULL,
                        `source_package` TEXT NOT NULL,
                        `source_app_name` TEXT NOT NULL,
                        `transaction_type` TEXT NOT NULL,
                        `suggested_category_id` TEXT,
                        `timestamp_epoch_millis` INTEGER NOT NULL,
                        `created_at_epoch_millis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS `index_pending_transaction_suggestions_fingerprint`
                    ON `pending_transaction_suggestions` (`fingerprint`)
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_pending_transaction_suggestions_timestamp_epoch_millis`
                    ON `pending_transaction_suggestions` (`timestamp_epoch_millis`)
                    """.trimIndent(),
                )
            }
        }

        fun buildDatabase(context: Context): FinnerDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                FinnerDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_6_7, MIGRATION_7_8)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
