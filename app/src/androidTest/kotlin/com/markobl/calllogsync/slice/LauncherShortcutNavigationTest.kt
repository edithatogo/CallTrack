// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutManager
import android.os.Build
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleCallback
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.work.WorkManager
import com.markobl.calllogsync.R
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Run only through the existing guarded harness on a fresh, dedicated API 37 emulator. */
class LauncherShortcutNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<JournalShortcutActivity>()

    @Test
    fun packagedShortcutOpensWithoutAccessOrAutomaticWorkAndSurvivesRecreation() {
        requireFixture()
        compose.enableAccessibilityChecks()
        val context = compose.activity
        val shortcut =
            checkNotNull(context.getSystemService(ShortcutManager::class.java))
                .manifestShortcuts
                .single { it.id == "open_journal" }
        assertEquals(
            context.getString(R.string.shortcut_journal_short),
            shortcut.shortLabel.toString(),
        )
        assertEquals(
            context.getString(R.string.shortcut_journal_long),
            shortcut.longLabel.toString(),
        )
        val entry = checkNotNull(shortcut.intents).single()
        assertEquals(ComponentName(context, LauncherShortcutActivity::class.java), entry.component)
        assertEquals(OPEN_JOURNAL_SHORTCUT, entry.action)
        assertNull(entry.extras)
        assertNull(entry.data)
        val settings = SettingsTestFixture.snapshot(context)
        assertFalse(settings.hasAutomatic())
        val counts = deliveryCounts()
        assertJournalNeedsExplicitRead()
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        assertEquals(context.packageName, ui.automation.rootInActiveWindow?.packageName?.toString())
        ui.capture("launcher-shortcut-journal")

        reopenShortcut()
        assertJournalNeedsExplicitRead()
        compose.activityRule.scenario.recreate()
        assertJournalNeedsExplicitRead()
        requireFixture()
        assertEquals(settings, SettingsTestFixture.snapshot(compose.activity))
        assertEquals(counts, deliveryCounts())
        val work = WorkManager.getInstance(context)
        assertTrue(
            work.getWorkInfosByTag(AutomaticScheduling.TAG).get(10, TimeUnit.SECONDS).isEmpty(),
        )
        assertTrue(
            work
                .getWorkInfosForUniqueWork(CallbackWork.RECOVERY_NAME)
                .get(10, TimeUnit.SECONDS)
                .isEmpty(),
        )
    }

    @Test
    fun repeatedShortcutResumesTheSameJournalTaskWithoutOtherWorkflowEntryPoints() {
        requireFixture()
        val original = compose.activity
        val task = original.taskId
        assertJournalNeedsExplicitRead()
        assertNoOtherWorkflowEntryPoints()

        reopenShortcut()

        assertJournalNeedsExplicitRead()
        assertNoOtherWorkflowEntryPoints()
        compose.runOnIdle {
            val resumed =
                ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED)
                    .filterIsInstance<JournalShortcutActivity>()
            assertSame(original, resumed.single())
            assertEquals(task, resumed.single().taskId)
        }
        assertFalse(SettingsTestFixture.snapshot(compose.activity).hasAutomatic())
    }

    private fun assertNoOtherWorkflowEntryPoints() {
        compose.onNodeWithTag("open_annotations").assertDoesNotExist()
        compose.onNodeWithTag("open_callbacks").assertDoesNotExist()
        compose.onNodeWithTag("open_annotation_callbacks").assertDoesNotExist()
        compose.onNodeWithTag("home_open_recovery").assertDoesNotExist()
    }

    private fun requireFixture() {
        check(Build.HARDWARE == "ranchu" && Build.VERSION.SDK_INT == 37) {
            "Launcher qualification requires the dedicated Android 17 emulator"
        }
        for (permission in
            listOf(
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
                Manifest.permission.POST_NOTIFICATIONS,
            )) {
            assertEquals(
                PackageManager.PERMISSION_DENIED,
                compose.activity.checkSelfPermission(permission),
            )
        }
    }

    private fun assertJournalNeedsExplicitRead() {
        compose.waitUntilExactlyOneExists(hasTestTag("journal_read"), timeoutMillis = 10_000)
        compose
            .onNodeWithTag("journal_read")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
        compose
            .onNodeWithTag("journal_status")
            .assertTextEquals(compose.activity.getString(R.string.journal_permission_needed))
        compose.onNodeWithTag("journal_export_csv").assertDoesNotExist()
    }

    private fun reopenShortcut() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val finished = CountDownLatch(1)
        val monitor = ActivityLifecycleMonitorRegistry.getInstance()
        val callback = ActivityLifecycleCallback { activity, stage ->
            if (activity is LauncherShortcutActivity && stage == Stage.DESTROYED) {
                finished.countDown()
            }
        }
        monitor.addLifecycleCallback(callback)
        try {
            instrumentation.runOnMainSync {
                compose.activity.startActivity(
                    Intent(compose.activity, LauncherShortcutActivity::class.java)
                        .setAction(OPEN_JOURNAL_SHORTCUT)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                )
            }
            assertTrue("Shortcut trampoline must finish", finished.await(10, TimeUnit.SECONDS))
            instrumentation.waitForIdleSync()
            compose.waitForIdle()
        } finally {
            monitor.removeLifecycleCallback(callback)
        }
    }

    private fun deliveryCounts(): List<Long> =
        SqliteLedger(compose.activity).use {
            val counts = it.counts()
            listOf(counts.pending, counts.verified, counts.review, counts.suppressed)
        }
}
