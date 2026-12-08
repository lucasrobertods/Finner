package com.lrds.finner.ui.dashboard

import com.lrds.finner.data.local.entity.InstallmentContractEntity
import com.lrds.finner.domain.model.ActiveInstallmentItem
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

/**
 * Coordinates date-restriction validation, confirmation state, and persistence
 * when toggling an installment's paid status for a given month.
 */
class InstallmentPaidToggleController(
    private val onSaveContract: suspend (InstallmentContractEntity) -> Unit,
) {
    private val _pendingConfirmation = MutableStateFlow<ActiveInstallmentItem?>(null)
    val pendingConfirmation: StateFlow<ActiveInstallmentItem?> = _pendingConfirmation.asStateFlow()

    private val _feedbackEvents = Channel<InstallmentToggleFeedback>(Channel.BUFFERED)
    val feedbackEvents: Flow<InstallmentToggleFeedback> = _feedbackEvents.receiveAsFlow()

    /**
     * Evaluates whether [item] can be toggled on [today].
     * - Outside the current calendar month: emits [InstallmentToggleFeedback.DateRestricted] and returns `false`.
     * - Inside the current calendar month: stages [item] in [pendingConfirmation] and returns `true`.
     */
    fun requestToggle(
        item: ActiveInstallmentItem,
        today: LocalDate = LocalDate.now(),
    ): Boolean {
        val targetYear = item.projection.targetYear
        val targetMonth = item.projection.targetMonth
        if (targetYear != today.year || targetMonth != today.monthValue) {
            val targetYm = targetYear * 12 + (targetMonth - 1)
            val todayYm = today.year * 12 + (today.monthValue - 1)
            _feedbackEvents.trySend(
                InstallmentToggleFeedback.DateRestricted(
                    targetYear = targetYear,
                    targetMonth = targetMonth,
                    isPastMonth = targetYm < todayYm,
                )
            )
            return false
        }
        _pendingConfirmation.value = item
        return true
    }

    fun dismissConfirmation() {
        _pendingConfirmation.value = null
    }

    suspend fun confirmToggle(today: LocalDate = LocalDate.now()): Boolean {
        val item = _pendingConfirmation.value ?: return false
        _pendingConfirmation.value = null
        return toggleDirectly(item, today)
    }

    suspend fun toggleDirectly(
        item: ActiveInstallmentItem,
        today: LocalDate = LocalDate.now(),
    ): Boolean {
        val targetYear = item.projection.targetYear
        val targetMonth = item.projection.targetMonth
        if (targetYear != today.year || targetMonth != today.monthValue) return false
        val updated = item.projection.contract.withPaidForMonth(
            targetYear = targetYear,
            targetMonth = targetMonth,
            paid = !item.isPaid,
        )
        onSaveContract(updated)
        return true
    }
}
