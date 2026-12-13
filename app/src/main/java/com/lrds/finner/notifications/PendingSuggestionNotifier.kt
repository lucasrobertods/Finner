package com.lrds.finner.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.lrds.finner.MainActivity
import com.lrds.finner.R
import com.lrds.finner.core.currency.CurrencyConverter
import com.lrds.finner.core.model.PendingTransactionSuggestion
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts an optional local actionable notification when an allowlisted bank notification
 * is parsed on-device into a [PendingTransactionSuggestion]. Tapping it opens Finner's
 * pre-filled QuickTransactionModal for explicit user review and confirmation.
 */
@Singleton
class PendingSuggestionNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    fun notifySuggestion(suggestion: PendingTransactionSuggestion) {
        if (!canPostNotifications()) return
        ensureChannel()

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_REVIEW_PENDING_SUGGESTION
            putExtra(EXTRA_PENDING_SUGGESTION_ID, suggestion.id)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            suggestion.id.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val formattedAmount = CurrencyConverter.formatCents(
            amountCents = suggestion.amountCents,
            currency = suggestion.currency,
            locale = Locale.getDefault(),
        )
        val title = context.getString(R.string.notification_suggestion_title)
        val contentText = context.getString(
            R.string.notification_suggestion_body,
            suggestion.sourceAppName,
            formattedAmount,
            suggestion.merchant,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(
                0,
                context.getString(R.string.notification_suggestion_action_review),
                pendingIntent,
            )
            .build()

        try {
            NotificationManagerCompat.from(context).notify(suggestion.id.hashCode(), notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS may be revoked concurrently; silently skip optional alert.
        }
    }

    fun cancelSuggestionNotification(suggestionId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(suggestionId.hashCode())
        }
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun ensureChannel() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_suggestions_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_suggestions_desc)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "finner_bank_transaction_suggestions"
        const val ACTION_REVIEW_PENDING_SUGGESTION = "com.lrds.finner.action.REVIEW_PENDING_SUGGESTION"
        const val EXTRA_PENDING_SUGGESTION_ID = "extra_pending_suggestion_id"
    }
}
