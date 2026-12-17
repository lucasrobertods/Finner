package com.lrds.finner.feature.dashboard

import com.lrds.finner.core.model.ActiveInstallmentItem
import com.lrds.finner.core.model.BillingCycleCalculator
import com.lrds.finner.core.model.BillingCyclePreferences
import com.lrds.finner.core.model.InstallmentContract
import java.time.LocalDate
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

sealed interface InstallmentToggleFeedback {
    data class DateRestricted(
        val targetYear: Int,
        val targetMonth: Int,
        val isPastMonth: Boolean,
    ) : InstallmentToggleFeedback
}

private data class PendingToggleRequest(
    val item: ActiveInstallmentItem,
    val billingCyclePreferences: BillingCyclePreferences,
    val hasInflowForTargetMonth: Boolean,
)

class InstallmentPaidToggleController(
    private val onSaveContract: suspend (InstallmentContract) -> Unit,
) {
    private var pendingRequest: PendingToggleRequest? = null

    private val _pendingConfirmation = MutableStateFlow<ActiveInstallmentItem?>(null)
    val pendingConfirmation: StateFlow<ActiveInstallmentItem?> = _pendingConfirmation.asStateFlow()

    private val _feedbackEvents = Channel<InstallmentToggleFeedback>(Channel.BUFFERED)
    val feedbackEvents: Flow<InstallmentToggleFeedback> = _feedbackEvents.receiveAsFlow()

    fun requestToggle(
        item: ActiveInstallmentItem,
        today: LocalDate = LocalDate.now(),
        billingCyclePreferences: BillingCyclePreferences = BillingCyclePreferences(),
        hasInflowForTargetMonth: Boolean = false,
    ): Boolean {
        val targetYear = item.projection.targetYear
        val targetMonth = item.projection.targetMonth
        val eligible = BillingCycleCalculator.isInstallmentPaymentEligible(
            targetYear = targetYear,
            targetMonth = targetMonth,
            today = today,
            preferences = billingCyclePreferences,
            hasInflowForTargetMonth = hasInflowForTargetMonth,
        )
        if (!eligible) {
            _feedbackEvents.trySend(
                InstallmentToggleFeedback.DateRestricted(
                    targetYear = targetYear,
                    targetMonth = targetMonth,
                    isPastMonth = BillingCycleCalculator.isBeforeActiveBillingMonth(
                        targetYear = targetYear,
                        targetMonth = targetMonth,
                        today = today,
                        preferences = billingCyclePreferences,
                    ),
                ),
            )
            return false
        }
        pendingRequest = PendingToggleRequest(
            item = item,
            billingCyclePreferences = billingCyclePreferences,
            hasInflowForTargetMonth = hasInflowForTargetMonth,
        )
        _pendingConfirmation.value = item
        return true
    }

    fun dismissConfirmation() {
        pendingRequest = null
        _pendingConfirmation.value = null
    }

    suspend fun confirmToggle(
        today: LocalDate = LocalDate.now(),
        billingCyclePreferences: BillingCyclePreferences? = null,
        hasInflowForTargetMonth: Boolean? = null,
    ): Boolean {
        val request = pendingRequest ?: return false
        pendingRequest = null
        _pendingConfirmation.value = null
        return toggleDirectly(
            item = request.item,
            today = today,
            billingCyclePreferences = billingCyclePreferences ?: request.billingCyclePreferences,
            hasInflowForTargetMonth = hasInflowForTargetMonth ?: request.hasInflowForTargetMonth,
        )
    }

    suspend fun toggleDirectly(
        item: ActiveInstallmentItem,
        today: LocalDate = LocalDate.now(),
        billingCyclePreferences: BillingCyclePreferences = BillingCyclePreferences(),
        hasInflowForTargetMonth: Boolean = false,
    ): Boolean {
        val targetYear = item.projection.targetYear
        val targetMonth = item.projection.targetMonth
        val eligible = BillingCycleCalculator.isInstallmentPaymentEligible(
            targetYear = targetYear,
            targetMonth = targetMonth,
            today = today,
            preferences = billingCyclePreferences,
            hasInflowForTargetMonth = hasInflowForTargetMonth,
        )
        if (!eligible) return false
        val updated = item.projection.contract.withPaidForMonth(
            targetYear = targetYear,
            targetMonth = targetMonth,
            paid = !item.isPaid,
        )
        onSaveContract(updated)
        return true
    }
}
