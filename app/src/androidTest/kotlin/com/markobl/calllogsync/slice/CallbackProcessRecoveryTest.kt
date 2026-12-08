// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Saved queue state across actual main-process death; no reminder or reboot qualification. */
class CallbackProcessRecoveryTest {
    @Test
    fun savedCallbackSurvivesProcessDeathWithoutRestoringDeleteApproval() {
        check(Build.HARDWARE == "ranchu") { "Callback process fixture requires an emulator" }
        val token = InstrumentationRegistry.getArguments().getString("fixtureToken").orEmpty()
        check(token.matches(Regex("[a-f0-9]{32}"))) { "Owned fixture token required" }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val ui = RenderedUi(instrumentation)
        val label = "Synthetic process callback $token"
        assertNoAccess(context)
        assertTrue(snapshot(context, label).isEmpty())
        val journey = runCatching { verifyRestoration(context, ui, label) }
        journey.exceptionOrNull()?.let { failure ->
            runCatching { ui.capture("callback-process-recovery-failure") }
                .exceptionOrNull()
                ?.let(failure::addSuppressed)
        }
        val cleanup = runCatching { cleanupOwned(context, label) }
        journey.exceptionOrNull()?.let { failure ->
            cleanup.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
        cleanup.getOrThrow()
    }

    private fun verifyRestoration(context: Context, ui: RenderedUi, label: String) {
        ui.startActivity(CalendarSliceActivity::class.java)
        ui.tapId("open_callbacks")
        ui.tapId("callback_add")
        ui.setTextId("callback_label", label)
        ui.setTextId("callback_date", "2030-01-15")
        ui.setTextId("callback_time", "12:00")
        ui.dismissKeyboard()
        ui.revealId("callback_save")
        ui.tapId("callback_save")
        awaitSaved(context, ui)
        val saved = snapshot(context, label).single()
        assertEquals(label, saved.label)
        assertNull(saved.number)
        assertNull(saved.annotationId)
        assertFalse(saved.reminderEnabled)
        assertEquals(CallbackReminderState.OFF, saved.reminderState)
        assertTrue(saved.pending)

        openDeleteReview(ui, saved.id)
        assertEquals(saved, snapshot(context, label).single())
        ui.capture("callback-before-process-death")
        // The separate runner survives; this asserts cached/stopped state, old PID death,
        // a new application PID and restoration of the original retained task.
        ui.killStoppedProcessAndReturn(CalendarSliceActivity::class.java)
        ui.await(
            { ui.shown("callback_row_${saved.id}", true) != null },
            "Saved callback did not return after process death",
            90_000,
        )
        assertNull("Delete approval must not be restored", ui.find("callback_confirm", true))
        assertNull(ui.find("callback_dismiss", true))
        assertNull(ui.find("callback_label", true))
        assertEquals(saved, snapshot(context, label).single())
        assertNoAccess(context)
        ui.capture("callback-after-process-death")

        openDeleteReview(ui, saved.id)
        ui.tapId("callback_confirm")
        ui.await({ snapshot(context, label).isEmpty() }, "Explicit callback cleanup did not finish")
        awaitSaved(context, ui)
        assertNoAccess(context)
        ui.capture("callback-process-recovery-cleaned")
    }

    private fun openDeleteReview(ui: RenderedUi, id: String) {
        val delete = "callback_delete_$id"
        ui.revealStableTouchTarget(delete)
        ui.tapIdWithinViewport(delete, "calltrack_screen")
        ui.await(
            { ui.find("callback_confirm", true) != null },
            "Explicit delete review did not open",
        )
        assertNotNull(ui.find("callback_dismiss", true))
    }

    private fun awaitSaved(context: Context, ui: RenderedUi) {
        ui.await(
            { ui.shown("callback_add", true)?.isEnabled == true },
            "Callback editor or save did not finish",
        )
        assertEquals(
            context.getString(R.string.callback_saved),
            ui.shown("callback_status", true)?.text?.toString(),
        )
    }

    // Every observation opens and closes Room. The driver owns no production coordinator,
    // WorkManager or live cross-process Flow subscription.
    private fun snapshot(context: Context, label: String): List<CallbackRecord> =
        withStore(context) { store -> store.observe().first().filter { it.label == label } }

    private fun cleanupOwned(context: Context, label: String) {
        withStore(context) { store ->
            store
                .observe()
                .first()
                .filter { it.label == label }
                .forEach { row ->
                    // This fixture never enables reminders or authors a number. A direct fallback
                    // delete is scoped to those owned rows and cannot leave its own reminder work.
                    assertFalse(row.reminderEnabled)
                    assertNull(row.number)
                    assertNull(row.annotationId)
                    assertTrue(
                        "Owned callback cleanup conflicted",
                        store.delete(row.id, row.revision),
                    )
                }
        }
        assertTrue("Owned callback remains after cleanup", snapshot(context, label).isEmpty())
    }

    private fun <T> withStore(context: Context, action: suspend (CallbackStore) -> T): T =
        runBlocking {
            val database = AnnotationStorage.open(context)
            try {
                action(RoomCallbackStore(database.callbackDao()))
            } finally {
                database.close()
            }
        }

    private fun assertNoAccess(context: Context) {
        for (permission in
            listOf(
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
                Manifest.permission.POST_NOTIFICATIONS,
            )) {
            assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(permission))
        }
    }
}
