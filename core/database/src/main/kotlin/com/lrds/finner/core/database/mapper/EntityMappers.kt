package com.lrds.finner.core.database.mapper

import com.lrds.finner.core.database.entity.BudgetBucketEntity
import com.lrds.finner.core.database.entity.CategoryEntity
import com.lrds.finner.core.database.entity.ExchangeRateEntity
import com.lrds.finner.core.database.entity.GoalEntity
import com.lrds.finner.core.database.entity.InstallmentContractEntity
import com.lrds.finner.core.database.entity.PendingTransactionSuggestionEntity
import com.lrds.finner.core.database.entity.TransactionEntity
import com.lrds.finner.core.model.BudgetBucket
import com.lrds.finner.core.model.Category
import com.lrds.finner.core.model.ExchangeRate
import com.lrds.finner.core.model.Goal
import com.lrds.finner.core.model.InstallmentContract
import com.lrds.finner.core.model.PendingTransactionSuggestion
import com.lrds.finner.core.model.Transaction

fun BudgetBucketEntity.toModel(): BudgetBucket = BudgetBucket(
    bucketName = bucketName,
    sortOrder = sortOrder,
    updatedAtEpochMillis = updatedAtEpochMillis,
    isDeleted = isDeleted,
    syncStatus = syncStatus,
)

fun BudgetBucket.toEntity(): BudgetBucketEntity = BudgetBucketEntity(
    bucketName = bucketName,
    sortOrder = sortOrder,
    updatedAtEpochMillis = updatedAtEpochMillis,
    isDeleted = isDeleted,
    syncStatus = syncStatus,
)

fun CategoryEntity.toModel(): Category = Category(
    id = id,
    seriesId = seriesId,
    year = year,
    month = month,
    name = name,
    type = type,
    envelopeName = envelopeName,
    plannedAmountCents = plannedAmountCents,
    plannedPercentage = plannedPercentage,
    currency = currency,
    iconKey = iconKey,
    colorHex = colorHex,
    sortOrder = sortOrder,
    updatedAtEpochMillis = updatedAtEpochMillis,
    isDeleted = isDeleted,
    syncStatus = syncStatus,
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    seriesId = seriesId,
    year = year,
    month = month,
    name = name,
    type = type,
    envelopeName = envelopeName,
    plannedAmountCents = plannedAmountCents,
    plannedPercentage = plannedPercentage,
    currency = currency,
    iconKey = iconKey,
    colorHex = colorHex,
    sortOrder = sortOrder,
    updatedAtEpochMillis = updatedAtEpochMillis,
    isDeleted = isDeleted,
    syncStatus = syncStatus,
)

fun TransactionEntity.toModel(): Transaction = Transaction(
    id = id,
    description = description,
    amountCents = amountCents,
    currency = currency,
    date = date,
    year = year,
    month = month,
    categoryId = categoryId,
    type = type,
    userId = userId,
    userDisplayName = userDisplayName,
    isPaid = isPaid,
    updatedAtEpochMillis = updatedAtEpochMillis,
    isDeleted = isDeleted,
    syncStatus = syncStatus,
)

fun Transaction.toEntity(): TransactionEntity = TransactionEntity(
    id = id,
    description = description,
    amountCents = amountCents,
    currency = currency,
    date = date,
    year = year,
    month = month,
    categoryId = categoryId,
    type = type,
    userId = userId,
    userDisplayName = userDisplayName,
    isPaid = isPaid,
    updatedAtEpochMillis = updatedAtEpochMillis,
    isDeleted = isDeleted,
    syncStatus = syncStatus,
)

fun InstallmentContractEntity.toModel(): InstallmentContract = InstallmentContract(
    id = id,
    description = description,
    monthlyAmountCents = monthlyAmountCents,
    currency = currency,
    startYear = startYear,
    startMonth = startMonth,
    initialInstallmentNumber = initialInstallmentNumber,
    totalInstallments = totalInstallments,
    dayOfMonth = dayOfMonth,
    categoryId = categoryId,
    type = type,
    userId = userId,
    userDisplayName = userDisplayName,
    paidMonths = paidMonths,
    updatedAtEpochMillis = updatedAtEpochMillis,
    isDeleted = isDeleted,
    syncStatus = syncStatus,
)

fun InstallmentContract.toEntity(): InstallmentContractEntity = InstallmentContractEntity(
    id = id,
    description = description,
    monthlyAmountCents = monthlyAmountCents,
    currency = currency,
    startYear = startYear,
    startMonth = startMonth,
    initialInstallmentNumber = initialInstallmentNumber,
    totalInstallments = totalInstallments,
    dayOfMonth = dayOfMonth,
    categoryId = categoryId,
    type = type,
    userId = userId,
    userDisplayName = userDisplayName,
    paidMonths = paidMonths,
    updatedAtEpochMillis = updatedAtEpochMillis,
    isDeleted = isDeleted,
    syncStatus = syncStatus,
)

fun ExchangeRateEntity.toModel(): ExchangeRate = ExchangeRate(
    year = year,
    month = month,
    eurToBrlRate = eurToBrlRate,
    lastUpdatedDate = lastUpdatedDate,
    updatedByUserId = updatedByUserId,
    updatedAtEpochMillis = updatedAtEpochMillis,
    syncStatus = syncStatus,
)

fun ExchangeRate.toEntity(): ExchangeRateEntity = ExchangeRateEntity(
    year = year,
    month = month,
    eurToBrlRate = eurToBrlRate,
    lastUpdatedDate = lastUpdatedDate,
    updatedByUserId = updatedByUserId,
    updatedAtEpochMillis = updatedAtEpochMillis,
    syncStatus = syncStatus,
)

fun GoalEntity.toModel(): Goal = Goal(
    id = id,
    title = title,
    targetAmountCents = targetAmountCents,
    currentSavedCents = currentSavedCents,
    currency = currency,
    targetDate = targetDate,
    notes = notes,
    priority = priority,
    bucketName = bucketName,
    updatedAtEpochMillis = updatedAtEpochMillis,
    isDeleted = isDeleted,
    syncStatus = syncStatus,
)

fun Goal.toEntity(): GoalEntity = GoalEntity(
    id = id,
    title = title,
    targetAmountCents = targetAmountCents,
    currentSavedCents = currentSavedCents,
    currency = currency,
    targetDate = targetDate,
    notes = notes,
    priority = priority,
    bucketName = bucketName,
    updatedAtEpochMillis = updatedAtEpochMillis,
    isDeleted = isDeleted,
    syncStatus = syncStatus,
)

fun PendingTransactionSuggestionEntity.toModel(): PendingTransactionSuggestion =
    PendingTransactionSuggestion(
        id = id,
        fingerprint = fingerprint,
        amountCents = amountCents,
        currency = currency,
        merchant = merchant,
        sourcePackage = sourcePackage,
        sourceAppName = sourceAppName,
        transactionType = transactionType,
        suggestedCategoryId = suggestedCategoryId,
        timestampEpochMillis = timestampEpochMillis,
        createdAtEpochMillis = createdAtEpochMillis,
    )

fun PendingTransactionSuggestion.toEntity(): PendingTransactionSuggestionEntity =
    PendingTransactionSuggestionEntity(
        id = id,
        fingerprint = fingerprint,
        amountCents = amountCents,
        currency = currency,
        merchant = merchant,
        sourcePackage = sourcePackage,
        sourceAppName = sourceAppName,
        transactionType = transactionType,
        suggestedCategoryId = suggestedCategoryId,
        timestampEpochMillis = timestampEpochMillis,
        createdAtEpochMillis = createdAtEpochMillis,
    )
