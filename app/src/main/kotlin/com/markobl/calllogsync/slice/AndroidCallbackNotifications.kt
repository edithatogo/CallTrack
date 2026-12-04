// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.markobl.calllogsync.R

/** Notifications contain no callback label, number, note, source or annotation identifier. */
internal class AndroidCallbackNotifications(private val context: Context) : CallbackNotifications {
    private val manager = checkNotNull(context.getSystemService(NotificationManager::class.java))

    override fun permitted(): Boolean = access() == CallbackNotificationAccess.AVAILABLE

    override fun access(): CallbackNotificationAccess =
        when {
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED -> CallbackNotificationAccess.PERMISSION_REQUIRED

            !manager.areNotificationsEnabled() -> CallbackNotificationAccess.APP_BLOCKED

            manager.getNotificationChannel(CHANNEL)?.importance ==
                NotificationManager.IMPORTANCE_NONE -> CallbackNotificationAccess.CHANNEL_BLOCKED

            else -> CallbackNotificationAccess.AVAILABLE
        }

    override fun post(id: String): Boolean {
        require(CallbackPolicy.validId(id)) { "Invalid callback identifier" }
        if (!permitted()) return false
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                context.getString(R.string.callback_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val open =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, CallbackQueueActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(context.getString(R.string.callback_notification_title))
                .setContentText(context.getString(R.string.callback_notification_body))
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .setContentIntent(open)
                .setCategory(Notification.CATEGORY_REMINDER)
                .build()
        return submit(id, notification)
    }

    private fun submit(id: String, notification: Notification): Boolean {
        if (
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        if (!permitted()) return false
        return try {
            manager.notify(tag(id), NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    override fun cancel(id: String) {
        manager.cancel(tag(id), NOTIFICATION_ID)
    }

    companion object {
        const val CHANNEL = "calltrack.callbacks.v1"
        const val NOTIFICATION_ID = 1

        fun tag(id: String): String = "calltrack.callback.$id"
    }
}
