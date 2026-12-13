package com.lrds.finner.notifications

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

/**
 * Helpers for checking Android Notification Access grant status and deep-linking
 * users to the system Notification Listener settings screen.
 */
object NotificationAccessHelper {

    fun isNotificationAccessGranted(context: Context): Boolean =
        NotificationManagerCompat
            .getEnabledListenerPackages(context.applicationContext)
            .contains(context.packageName)

    fun createNotificationAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}
