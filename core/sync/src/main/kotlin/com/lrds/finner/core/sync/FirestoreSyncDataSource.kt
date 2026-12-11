package com.lrds.finner.core.sync

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.lrds.finner.core.domain.repository.HouseholdSessionRepository
import com.lrds.finner.core.model.BudgetBucket
import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.CloudSyncState
import com.lrds.finner.core.model.CurrencyCode
import com.lrds.finner.core.model.EnvelopeType
import com.lrds.finner.core.model.ExchangeRate
import com.lrds.finner.core.model.Goal
import com.lrds.finner.core.model.GoalPriority
import com.lrds.finner.core.model.InstallmentContract
import com.lrds.finner.core.model.SyncStatus
import com.lrds.finner.core.model.Transaction
import com.lrds.finner.core.model.TransactionType
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Singleton
@Suppress("TooGenericExceptionCaught")
class FirestoreSyncDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val sessionRepository: HouseholdSessionRepository,
    @param:FirebaseConfigured private val isFirebaseBuildConfigured: Boolean,
) {
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeListeners: List<ListenerRegistration> = emptyList()
    private var listeningHouseholdId: String? = null
    private var loggedLocalOnlyNotice: Boolean = false

    val isFirebaseConfigured: Boolean
        get() = isFirebaseBuildConfigured && runCatching {
            FirebaseApp.getApps(context).isNotEmpty()
        }.getOrDefault(false)

    private val firestoreOrNull: FirebaseFirestore?
        get() {
            if (!isFirebaseConfigured) {
                if (!loggedLocalOnlyNotice) {
                    loggedLocalOnlyNotice = true
                    Log.i(TAG, "Firebase not configured; running in local-only Room mode.")
                }
                return null
            }
            return try {
                FirebaseFirestore.getInstance()
            } catch (e: Exception) {
                Log.w(TAG, "Firebase Firestore unavailable; operating in offline Room mode: ${e.message}")
                null
            }
        }

    private val currentHouseholdId: String
        get() = sessionRepository.session.value.householdId

    val syncState: CloudSyncState
        get() = when {
            !isFirebaseConfigured -> CloudSyncState.LOCAL_ONLY_UNCONFIGURED
            firestoreOrNull != null -> CloudSyncState.CLOUD_CONNECTED
            else -> CloudSyncState.OFFLINE_LOCAL_ONLY
        }

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    fun attachRealtimeListeners(sink: RemoteSyncSink, householdId: String = currentHouseholdId) {
        val db = firestoreOrNull ?: return
        if (listeningHouseholdId == householdId && activeListeners.isNotEmpty()) return

        activeListeners.forEach { it.remove() }
        listeningHouseholdId = householdId

        val householdDoc = db.collection("households").document(householdId)

        val categoryListener = householdDoc.collection("categories")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val now = LocalDate.now()
                val remoteCategories = snapshot.documents.mapNotNull { doc ->
                    try {
                        val id = doc.getString("id") ?: doc.id
                        val type = TransactionType.valueOf(doc.getString("type") ?: "EXPENSE_LOCAL")
                        val rawEnvelopeName = doc.getString("envelopeName")
                            ?: doc.getString("envelopeType")?.let { rawEnum ->
                                runCatching { EnvelopeType.valueOf(rawEnum).displayName }.getOrDefault(rawEnum)
                            }
                        val resolvedEnvelope = if (type == TransactionType.INCOME) {
                            null
                        } else {
                            rawEnvelopeName?.takeIf { it.isNotBlank() } ?: EnvelopeType.BILLS.displayName
                        }
                        Category(
                            id = id,
                            seriesId = doc.getString("seriesId") ?: id,
                            year = (doc.getLong("year") ?: now.year.toLong()).toInt(),
                            month = (doc.getLong("month") ?: now.monthValue.toLong()).toInt(),
                            name = doc.getString("name") ?: "",
                            type = type,
                            envelopeName = resolvedEnvelope,
                            plannedAmountCents = doc.getLong("plannedAmountCents") ?: 0L,
                            plannedPercentage = doc.getDouble("plannedPercentage"),
                            currency = CurrencyCode.valueOf(doc.getString("currency") ?: "EUR"),
                            iconKey = doc.getString("iconKey") ?: "category",
                            colorHex = doc.getLong("colorHex") ?: 0xFF2E7D32L,
                            sortOrder = (doc.getLong("sortOrder") ?: 0L).toInt(),
                            updatedAtEpochMillis = doc.getLong("updatedAtEpochMillis") ?: 0L,
                            isDeleted = doc.getBoolean("isDeleted") ?: false,
                            syncStatus = SyncStatus.SYNCED,
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
                if (remoteCategories.isNotEmpty()) {
                    syncScope.launch { sink.onRemoteCategories(remoteCategories) }
                }
            }

        val bucketListener = householdDoc.collection("budget_buckets")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val remoteBuckets = snapshot.documents.mapNotNull { doc ->
                    try {
                        val name = doc.getString("bucketName")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        BudgetBucket(
                            bucketName = name,
                            sortOrder = (doc.getLong("sortOrder") ?: 0L).toInt(),
                            updatedAtEpochMillis = doc.getLong("updatedAtEpochMillis") ?: 0L,
                            isDeleted = doc.getBoolean("isDeleted") ?: false,
                            syncStatus = SyncStatus.SYNCED,
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
                if (remoteBuckets.isNotEmpty()) {
                    syncScope.launch { sink.onRemoteBuckets(remoteBuckets) }
                }
            }

        val txListener = householdDoc.collection("transactions")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val remoteTransactions = snapshot.documents.mapNotNull { doc ->
                    try {
                        val dateStr = doc.getString("date") ?: return@mapNotNull null
                        val date = LocalDate.parse(dateStr)
                        Transaction(
                            id = doc.getString("id") ?: doc.id,
                            description = doc.getString("description") ?: "",
                            amountCents = doc.getLong("amountCents") ?: 0L,
                            currency = CurrencyCode.valueOf(doc.getString("currency") ?: "EUR"),
                            date = date,
                            year = (doc.getLong("year") ?: date.year.toLong()).toInt(),
                            month = (doc.getLong("month") ?: date.monthValue.toLong()).toInt(),
                            categoryId = doc.getString("categoryId"),
                            type = TransactionType.valueOf(doc.getString("type") ?: "EXPENSE_LOCAL"),
                            userId = doc.getString("userId") ?: "shared",
                            userDisplayName = doc.getString("userDisplayName") ?: "",
                            isPaid = doc.getBoolean("isPaid") ?: true,
                            updatedAtEpochMillis = doc.getLong("updatedAtEpochMillis") ?: 0L,
                            isDeleted = doc.getBoolean("isDeleted") ?: false,
                            syncStatus = SyncStatus.SYNCED,
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
                if (remoteTransactions.isNotEmpty()) {
                    syncScope.launch { sink.onRemoteTransactions(remoteTransactions) }
                }
            }

        val contractListener = householdDoc.collection("installment_contracts")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val remoteContracts = snapshot.documents.mapNotNull { doc ->
                    try {
                        InstallmentContract(
                            id = doc.getString("id") ?: doc.id,
                            description = doc.getString("description") ?: "",
                            monthlyAmountCents = doc.getLong("monthlyAmountCents") ?: 0L,
                            currency = CurrencyCode.valueOf(doc.getString("currency") ?: "BRL"),
                            startYear = (doc.getLong("startYear") ?: 2026L).toInt(),
                            startMonth = (doc.getLong("startMonth") ?: 1L).toInt(),
                            initialInstallmentNumber = (doc.getLong("initialInstallmentNumber") ?: 1L).toInt(),
                            totalInstallments = (doc.getLong("totalInstallments") ?: 1L).toInt(),
                            dayOfMonth = (doc.getLong("dayOfMonth") ?: 10L).toInt(),
                            categoryId = doc.getString("categoryId"),
                            type = TransactionType.valueOf(doc.getString("type") ?: "EXPENSE_BRAZIL"),
                            userId = doc.getString("userId") ?: "shared",
                            userDisplayName = doc.getString("userDisplayName") ?: "",
                            paidMonths = doc.getString("paidMonths") ?: "",
                            updatedAtEpochMillis = doc.getLong("updatedAtEpochMillis") ?: 0L,
                            isDeleted = doc.getBoolean("isDeleted") ?: false,
                            syncStatus = SyncStatus.SYNCED,
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
                if (remoteContracts.isNotEmpty()) {
                    syncScope.launch { sink.onRemoteInstallmentContracts(remoteContracts) }
                }
            }

        val rateListener = householdDoc.collection("exchange_rates")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val remoteRates = snapshot.documents.mapNotNull { doc ->
                    try {
                        ExchangeRate(
                            year = (doc.getLong("year") ?: 2026L).toInt(),
                            month = (doc.getLong("month") ?: 1L).toInt(),
                            eurToBrlRate = doc.getDouble("eurToBrlRate") ?: 6.44,
                            lastUpdatedDate = doc.getString("lastUpdatedDate")?.let(LocalDate::parse)
                                ?: LocalDate.now(),
                            updatedByUserId = doc.getString("updatedByUserId") ?: "shared",
                            updatedAtEpochMillis = doc.getLong("updatedAtEpochMillis") ?: 0L,
                            syncStatus = SyncStatus.SYNCED,
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
                if (remoteRates.isNotEmpty()) {
                    syncScope.launch { sink.onRemoteExchangeRates(remoteRates) }
                }
            }

        val goalListener = householdDoc.collection("goals")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val remoteGoals = snapshot.documents.mapNotNull { doc ->
                    try {
                        Goal(
                            id = doc.getString("id") ?: doc.id,
                            title = doc.getString("title") ?: "",
                            targetAmountCents = doc.getLong("targetAmountCents") ?: 0L,
                            currentSavedCents = doc.getLong("currentSavedCents") ?: 0L,
                            currency = CurrencyCode.valueOf(doc.getString("currency") ?: "EUR"),
                            targetDate = doc.getString("targetDate")?.let(LocalDate::parse),
                            notes = doc.getString("notes") ?: "",
                            priority = GoalPriority.valueOf(doc.getString("priority") ?: "SHORT_TERM"),
                            bucketName = doc.getString("bucketName")?.takeIf { it.isNotBlank() },
                            updatedAtEpochMillis = doc.getLong("updatedAtEpochMillis") ?: 0L,
                            isDeleted = doc.getBoolean("isDeleted") ?: false,
                            syncStatus = SyncStatus.SYNCED,
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
                if (remoteGoals.isNotEmpty()) {
                    syncScope.launch { sink.onRemoteGoals(remoteGoals) }
                }
            }

        activeListeners = listOf(
            categoryListener,
            bucketListener,
            txListener,
            contractListener,
            rateListener,
            goalListener,
        )
    }

    suspend fun pushCategory(category: Category): Boolean {
        val db = firestoreOrNull ?: return false
        return try {
            val payload = mapOf(
                "id" to category.id,
                "seriesId" to category.seriesId,
                "year" to category.year,
                "month" to category.month,
                "name" to category.name,
                "type" to category.type.name,
                "envelopeName" to if (category.type == TransactionType.INCOME) null else category.envelopeName,
                "plannedAmountCents" to category.plannedAmountCents,
                "plannedPercentage" to category.plannedPercentage,
                "currency" to category.currency.name,
                "iconKey" to category.iconKey,
                "colorHex" to category.colorHex,
                "sortOrder" to category.sortOrder,
                "updatedAtEpochMillis" to category.updatedAtEpochMillis,
                "isDeleted" to category.isDeleted,
            )
            db.collection("households")
                .document(currentHouseholdId)
                .collection("categories")
                .document(category.id)
                .set(payload, SetOptions.merge())
                .await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Deferred Firestore category sync for ${category.id}", e)
            false
        }
    }

    suspend fun pushBudgetBucket(bucket: BudgetBucket): Boolean {
        val db = firestoreOrNull ?: return false
        return try {
            val docId = bucket.bucketName.trim().lowercase().replace(Regex("[^a-z0-9_]+"), "_")
                .ifEmpty { "bucket" }
            val payload = mapOf(
                "bucketName" to bucket.bucketName,
                "sortOrder" to bucket.sortOrder,
                "updatedAtEpochMillis" to bucket.updatedAtEpochMillis,
                "isDeleted" to bucket.isDeleted,
            )
            db.collection("households")
                .document(currentHouseholdId)
                .collection("budget_buckets")
                .document(docId)
                .set(payload, SetOptions.merge())
                .await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Deferred Firestore bucket sync for ${bucket.bucketName}", e)
            false
        }
    }

    suspend fun pushTransaction(transaction: Transaction): Boolean {
        val db = firestoreOrNull ?: return false
        return try {
            val payload = mapOf(
                "id" to transaction.id,
                "description" to transaction.description,
                "amountCents" to transaction.amountCents,
                "currency" to transaction.currency.name,
                "date" to transaction.date.toString(),
                "year" to transaction.year,
                "month" to transaction.month,
                "categoryId" to transaction.categoryId,
                "type" to transaction.type.name,
                "userId" to transaction.userId,
                "userDisplayName" to transaction.userDisplayName,
                "isPaid" to transaction.isPaid,
                "updatedAtEpochMillis" to transaction.updatedAtEpochMillis,
                "isDeleted" to transaction.isDeleted,
            )
            db.collection("households")
                .document(currentHouseholdId)
                .collection("transactions")
                .document(transaction.id)
                .set(payload, SetOptions.merge())
                .await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Deferred Firestore transaction sync for ${transaction.id}", e)
            false
        }
    }

    suspend fun pushInstallmentContract(contract: InstallmentContract): Boolean {
        val db = firestoreOrNull ?: return false
        return try {
            val payload = mapOf(
                "id" to contract.id,
                "description" to contract.description,
                "monthlyAmountCents" to contract.monthlyAmountCents,
                "currency" to contract.currency.name,
                "startYear" to contract.startYear,
                "startMonth" to contract.startMonth,
                "initialInstallmentNumber" to contract.initialInstallmentNumber,
                "totalInstallments" to contract.totalInstallments,
                "dayOfMonth" to contract.dayOfMonth,
                "categoryId" to contract.categoryId,
                "type" to contract.type.name,
                "userId" to contract.userId,
                "userDisplayName" to contract.userDisplayName,
                "paidMonths" to contract.paidMonths,
                "updatedAtEpochMillis" to contract.updatedAtEpochMillis,
                "isDeleted" to contract.isDeleted,
            )
            db.collection("households")
                .document(currentHouseholdId)
                .collection("installment_contracts")
                .document(contract.id)
                .set(payload, SetOptions.merge())
                .await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Deferred Firestore installment sync for ${contract.id}", e)
            false
        }
    }

    suspend fun pushExchangeRate(rate: ExchangeRate): Boolean {
        val db = firestoreOrNull ?: return false
        return try {
            val payload = mapOf(
                "year" to rate.year,
                "month" to rate.month,
                "eurToBrlRate" to rate.eurToBrlRate,
                "lastUpdatedDate" to rate.lastUpdatedDate.toString(),
                "updatedByUserId" to rate.updatedByUserId,
                "updatedAtEpochMillis" to rate.updatedAtEpochMillis,
            )
            db.collection("households")
                .document(currentHouseholdId)
                .collection("exchange_rates")
                .document(rate.documentId)
                .set(payload, SetOptions.merge())
                .await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Deferred Firestore exchange rate sync for ${rate.documentId}", e)
            false
        }
    }

    suspend fun pushGoal(goal: Goal): Boolean {
        val db = firestoreOrNull ?: return false
        return try {
            val payload = mapOf(
                "id" to goal.id,
                "title" to goal.title,
                "targetAmountCents" to goal.targetAmountCents,
                "currentSavedCents" to goal.currentSavedCents,
                "currency" to goal.currency.name,
                "targetDate" to goal.targetDate?.toString(),
                "notes" to goal.notes,
                "priority" to goal.priority.name,
                "bucketName" to goal.bucketName,
                "updatedAtEpochMillis" to goal.updatedAtEpochMillis,
                "isDeleted" to goal.isDeleted,
            )
            db.collection("households")
                .document(currentHouseholdId)
                .collection("goals")
                .document(goal.id)
                .set(payload, SetOptions.merge())
                .await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Deferred Firestore goal sync for ${goal.id}", e)
            false
        }
    }

    companion object {
        private const val TAG = "FirestoreSyncDataSource"
    }
}
