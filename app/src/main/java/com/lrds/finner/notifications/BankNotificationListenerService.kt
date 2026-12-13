package com.lrds.finner.notifications

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.lrds.finner.core.domain.notification.ProcessBankNotificationUseCase
import com.lrds.finner.core.domain.repository.UserPreferencesRepository
import com.lrds.finner.core.model.BankNotificationPreferences
import com.lrds.finner.core.model.NotificationPayload
import dagger.hilt.android.AndroidEntryPoint
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Opt-in Android [NotificationListenerService] enforcing ADR 0006 privacy-by-design invariants:
 *
 * 1. **Fail-closed package allowlist**: `sbn.packageName` is checked against the user's explicit
 *    allowlist *before* reading `Notification.extras` (`EXTRA_TITLE`, `EXTRA_TEXT`, `EXTRA_BIG_TEXT`).
 *    Non-allowlisted apps (messaging, email, 2FA/OTP, system) are dropped immediately in O(1).
 * 2. **100% on-device**: Payloads are parsed ephemerally in memory and never logged or sent off-device.
 * 3. **Human-in-the-loop**: Parsed candidates are only saved to the local-only pending suggestions
 *    table — never auto-inserted into the financial ledger.
 */
@AndroidEntryPoint
class BankNotificationListenerService : NotificationListenerService() {

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var processBankNotificationUseCase: ProcessBankNotificationUseCase

    @Inject
    lateinit var pendingSuggestionNotifier: PendingSuggestionNotifier

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Defaults to disabled with empty allowlist (fail-closed until DataStore emits).
    private val latestPreferences = AtomicReference(BankNotificationPreferences())

    override fun onCreate() {
        super.onCreate()
        serviceScope.launch {
            userPreferencesRepository.bankNotificationPreferences.collect { prefs ->
                latestPreferences.set(prefs)
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.isOngoing) return
        val sourcePackage = sbn.packageName ?: return
        if (sourcePackage == packageName) return

        // Fail-closed O(1) gate BEFORE accessing notification extras/text.
        val prefs = latestPreferences.get()
        if (!prefs.isPackageAllowed(sourcePackage)) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        if (title.isNullOrBlank() && text.isNullOrBlank() && bigText.isNullOrBlank()) return

        val payload = NotificationPayload(
            packageName = sourcePackage,
            title = title,
            text = text,
            bigText = bigText,
            postedAtEpochMillis = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis(),
        )

        serviceScope.launch {
            val createdSuggestion = runCatching {
                processBankNotificationUseCase(payload)
            }.getOrNull()

            if (createdSuggestion != null && latestPreferences.get().showActionableNotification) {
                pendingSuggestionNotifier.notifySuggestion(createdSuggestion)
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
