// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallbackCleanupStoreTest {
    @Test
    fun completedCleanupSurvivesReopenWithoutPermittingAnotherNotification() = runBlocking {
        check(Build.HARDWARE == "ranchu") { "Callback cleanup requires an emulator" }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "callback-cleanup-${UUID.randomUUID()}.db"
        var room = AnnotationStorage.open(context, name)
        try {
            val completed = completedFixture()
            val store = RoomCallbackStore(room.callbackDao())
            assertTrue(store.save(completed, null))
            room.close()
            room = AnnotationStorage.open(context, name)
            val reopened = RoomCallbackStore(room.callbackDao())
            assertEquals(listOf(completed), reopened.pendingReminders())
            assertFalse(
                reopened.mark(
                    completed.id,
                    completed.generation,
                    CallbackReminderState.POSTED,
                    true,
                ),
            )
            assertTrue(
                reopened.mark(completed.id, completed.generation, CallbackReminderState.OFF, false),
            )
            assertTrue(reopened.pendingReminders().isEmpty())
            val retained = requireNotNull(reopened.get(completed.id))
            assertFalse(retained.pending)
            assertFalse(retained.reminderEnabled)
            assertEquals(CallbackReminderState.OFF, retained.reminderState)
        } finally {
            room.close()
            assertTrue(context.deleteDatabase(name))
        }
    }

    private fun completedFixture(): CallbackRecord =
        CallbackPolicy.record(
                CallbackDraft(
                    label = "Synthetic cleanup",
                    date = "2026-11-29",
                    time = "12:00",
                    timezone = "UTC",
                ),
                null,
                1,
            )
            .copy(completedAtMilliseconds = 2, reminderState = CallbackReminderState.RETRY)
}
