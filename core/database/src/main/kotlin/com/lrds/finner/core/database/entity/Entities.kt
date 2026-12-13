package com.lrds.finner.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lrds.finner.core.model.CurrencyCode
import com.lrds.finner.core.model.EnvelopeType
import com.lrds.finner.core.model.GoalPriority
import com.lrds.finner.core.model.SyncStatus
import com.lrds.finner.core.model.TransactionType
import java.time.LocalDate
import java.util.UUID

@Entity(tableName = "budget_buckets")
data class BudgetBucketEntity(
    @PrimaryKey
    @ColumnInfo(name = "bucket_name")
    val bucketName: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "updated_at")
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,
    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
)

@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["year", "month"]),
        Index(value = ["series_id"]),
        Index(value = ["envelope_name"]),
        Index(value = ["type"]),
    ],
)
data class CategoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "series_id")
    val seriesId: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "year")
    val year: Int = LocalDate.now().year,
    @ColumnInfo(name = "month")
    val month: Int = LocalDate.now().monthValue,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "type")
    val type: TransactionType = TransactionType.EXPENSE_LOCAL,
    @ColumnInfo(name = "envelope_name")
    val envelopeName: String? = if (type == TransactionType.INCOME) null else EnvelopeType.BILLS.displayName,
    @ColumnInfo(name = "planned_amount_cents")
    val plannedAmountCents: Long = 0L,
    @ColumnInfo(name = "planned_percentage")
    val plannedPercentage: Double? = null,
    @ColumnInfo(name = "currency")
    val currency: CurrencyCode = CurrencyCode.EUR,
    @ColumnInfo(name = "icon_key")
    val iconKey: String = "category",
    @ColumnInfo(name = "color_hex")
    val colorHex: Long = 0xFF2E7D32,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "updated_at")
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,
    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["year", "month"]),
        Index(value = ["category_id"]),
        Index(value = ["user_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "amount_cents")
    val amountCents: Long,
    @ColumnInfo(name = "currency")
    val currency: CurrencyCode,
    @ColumnInfo(name = "date")
    val date: LocalDate,
    @ColumnInfo(name = "year")
    val year: Int = date.year,
    @ColumnInfo(name = "month")
    val month: Int = date.monthValue,
    @ColumnInfo(name = "category_id")
    val categoryId: String?,
    @ColumnInfo(name = "type")
    val type: TransactionType,
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "user_display_name")
    val userDisplayName: String = "",
    @ColumnInfo(name = "is_paid")
    val isPaid: Boolean = true,
    @ColumnInfo(name = "updated_at")
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,
    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
)

@Entity(
    tableName = "installment_contracts",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["start_year", "start_month"]),
        Index(value = ["category_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class InstallmentContractEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "monthly_amount_cents")
    val monthlyAmountCents: Long,
    @ColumnInfo(name = "currency")
    val currency: CurrencyCode = CurrencyCode.BRL,
    @ColumnInfo(name = "start_year")
    val startYear: Int,
    @ColumnInfo(name = "start_month")
    val startMonth: Int,
    @ColumnInfo(name = "initial_installment_number")
    val initialInstallmentNumber: Int = 1,
    @ColumnInfo(name = "total_installments")
    val totalInstallments: Int,
    @ColumnInfo(name = "day_of_month")
    val dayOfMonth: Int = 10,
    @ColumnInfo(name = "category_id")
    val categoryId: String?,
    @ColumnInfo(name = "type")
    val type: TransactionType = TransactionType.EXPENSE_BRAZIL,
    @ColumnInfo(name = "user_id")
    val userId: String = "shared",
    @ColumnInfo(name = "user_display_name")
    val userDisplayName: String = "",
    @ColumnInfo(name = "paid_months")
    val paidMonths: String = "",
    @ColumnInfo(name = "updated_at")
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,
    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
)

@Entity(
    tableName = "exchange_rates",
    primaryKeys = ["year", "month"],
)
data class ExchangeRateEntity(
    @ColumnInfo(name = "year")
    val year: Int,
    @ColumnInfo(name = "month")
    val month: Int,
    @ColumnInfo(name = "eur_to_brl_rate")
    val eurToBrlRate: Double,
    @ColumnInfo(name = "last_updated_date")
    val lastUpdatedDate: LocalDate = LocalDate.now(),
    @ColumnInfo(name = "updated_by_user_id")
    val updatedByUserId: String = "lucas",
    @ColumnInfo(name = "updated_at")
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "target_amount_cents")
    val targetAmountCents: Long,
    @ColumnInfo(name = "current_saved_cents")
    val currentSavedCents: Long = 0L,
    @ColumnInfo(name = "currency")
    val currency: CurrencyCode = CurrencyCode.EUR,
    @ColumnInfo(name = "target_date")
    val targetDate: LocalDate? = null,
    @ColumnInfo(name = "notes")
    val notes: String = "",
    @ColumnInfo(name = "priority")
    val priority: GoalPriority = GoalPriority.SHORT_TERM,
    @ColumnInfo(name = "bucket_name")
    val bucketName: String? = null,
    @ColumnInfo(name = "updated_at")
    val updatedAtEpochMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,
    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
)

/**
 * Strictly local-only Room table for unreviewed bank notification transaction suggestions.
 * NEVER synced to Firestore and NEVER auto-inserted into `transactions`.
 */
@Entity(
    tableName = "pending_transaction_suggestions",
    indices = [
        Index(value = ["fingerprint"], unique = true),
        Index(value = ["timestamp_epoch_millis"]),
    ],
)
data class PendingTransactionSuggestionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "fingerprint")
    val fingerprint: String,
    @ColumnInfo(name = "amount_cents")
    val amountCents: Long,
    @ColumnInfo(name = "currency")
    val currency: CurrencyCode,
    @ColumnInfo(name = "merchant")
    val merchant: String,
    @ColumnInfo(name = "source_package")
    val sourcePackage: String,
    @ColumnInfo(name = "source_app_name")
    val sourceAppName: String,
    @ColumnInfo(name = "transaction_type")
    val transactionType: TransactionType,
    @ColumnInfo(name = "suggested_category_id")
    val suggestedCategoryId: String? = null,
    @ColumnInfo(name = "timestamp_epoch_millis")
    val timestampEpochMillis: Long,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
)
