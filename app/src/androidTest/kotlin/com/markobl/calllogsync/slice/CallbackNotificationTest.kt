// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallbackNotificationTest {
    @Test
    fun privateRemindersUseOneGenericNotificationAndCancelExactlyThatCallback() {
        check(Build.HARDWARE == "ranchu") { "Notification fixtures require an emulator" }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assertEquals(
            PackageManager.PERMISSION_GRANTED,
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS),
        )
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.READ_CALL_LOG),
        )
        val manager = checkNotNull(context.getSystemService(NotificationManager::class.java))
        val notifications = AndroidCallbackNotifications(context)
        val id = UUID.randomUUID().toString()
        val tag = AndroidCallbackNotifications.tag(id)
        val ui = RenderedUi(instrumentation)
        try {
            assertTrue(notifications.permitted())
            assertTrue(notifications.post(id))
            ui.await(
                { manager.activeNotifications.count { it.tag == tag } == 1 },
                "Callback reminder was not submitted",
            )
            val notification = manager.activeNotifications.single { it.tag == tag }.notification
            assertEquals(
                context.getString(R.string.callback_notification_title),
                notification.extras.getString(Notification.EXTRA_TITLE),
            )
            assertEquals(
                context.getString(R.string.callback_notification_body),
                notification.extras.getString(Notification.EXTRA_TEXT),
            )
            assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
            assertTrue(notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
            assertTrue(checkNotNull(notification.contentIntent).isImmutable)
            assertTrue(notifications.post(id))
            assertEquals(1, manager.activeNotifications.count { it.tag == tag })
            notifications.cancel(id)
            ui.await(
                { manager.activeNotifications.none { it.tag == tag } },
                "Completed callback notification survived cancellation",
            )
        } finally {
            notifications.cancel(id)
        }
    }

    @Test
    fun deniedNotificationPermissionProducesNoReminder() {
        check(Build.HARDWARE == "ranchu") { "Notification fixtures require an emulator" }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS),
        )
        val manager = checkNotNull(context.getSystemService(NotificationManager::class.java))
        val notifications = AndroidCallbackNotifications(context)
        val id = UUID.randomUUID().toString()
        try {
            assertFalse(notifications.permitted())
            assertFalse(notifications.post(id))
            assertTrue(
                manager.activeNotifications.none { it.tag == AndroidCallbackNotifications.tag(id) },
            )
        } finally {
            notifications.cancel(id)
        }
    }
}
