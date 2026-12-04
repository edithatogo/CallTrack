// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import android.content.ClipData
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class LauncherShortcutActivityTest {
    @Test
    fun reviewShortcutsForwardOnlyTheirFixedInternalDestinations() {
        val destinations =
            mapOf(
                OPEN_CALLBACKS_SHORTCUT to CallbackShortcutActivity::class.java,
                OPEN_RECOVERY_SHORTCUT to RecoveryShortcutActivity::class.java,
            )
        for ((action, destination) in destinations) {
            val incoming = Intent(action).putExtra("callbackId", "synthetic-only")
            val controller =
                Robolectric.buildActivity(LauncherShortcutActivity::class.java, incoming)
            val activity = controller.create().get()
            val launched = checkNotNull(shadowOf(activity).nextStartedActivity)
            assertTrue(activity.isFinishing)
            assertEquals(ComponentName(activity, destination), launched.component)
            assertEquals(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                launched.flags,
            )
            assertNull(launched.extras)
            controller.destroy()
        }
    }

    @Test
    fun genericEntryDiscardsCallerDataAndTaskClearingFlags() {
        val incoming =
            Intent(OPEN_JOURNAL_SHORTCUT).apply {
                setDataAndType(Uri.parse("content://synthetic.invalid/not-a-call"), "text/plain")
                addCategory("com.markobl.calllogsync.SYNTHETIC")
                selector = Intent("synthetic.selection")
                putExtra("annotationId", "synthetic-only")
                putExtra("write", true)
                clipData = ClipData.newPlainText("fixture", "synthetic-only")
                flags =
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            }
        val controller = Robolectric.buildActivity(LauncherShortcutActivity::class.java, incoming)
        val activity = controller.create().get()
        val launched = checkNotNull(shadowOf(activity).nextStartedActivity)

        assertTrue(activity.isFinishing)
        assertEquals(
            ComponentName(activity, JournalShortcutActivity::class.java),
            launched.component,
        )
        assertEquals(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            launched.flags,
        )
        assertNull(launched.action)
        assertNull(launched.data)
        assertNull(launched.type)
        assertNull(launched.extras)
        assertNull(launched.clipData)
        assertNull(launched.selector)
        assertNull(launched.categories)
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.destroy()
    }

    @Test
    fun unknownActionsDoNotOpenAScreen() {
        for (action in listOf(null, Intent.ACTION_VIEW, Intent.ACTION_DIAL, "unknown")) {
            val controller =
                Robolectric.buildActivity(LauncherShortcutActivity::class.java, Intent(action))
            val activity = controller.create().get()
            assertTrue(activity.isFinishing)
            assertNull(shadowOf(activity).nextStartedActivity)
            controller.destroy()
        }
    }

    @Test
    fun recreatedTrampolineDoesNotReplayTheEntry() {
        val controller =
            Robolectric.buildActivity(
                LauncherShortcutActivity::class.java,
                Intent(OPEN_JOURNAL_SHORTCUT),
            )
        val activity = controller.create(Bundle()).get()
        assertTrue(activity.isFinishing)
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.destroy()
    }
}
