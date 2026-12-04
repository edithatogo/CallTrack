// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Duration
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthoredErasureTest {
    @Test
    fun ageAndBulkEraseKeepAnEditedRevisionAndTheOtherRecordKind() = runBlocking {
        withRoom { room ->
            val notes = RoomAnnotationRepository(room)
            val store = RoomCallbackStore(room.callbackDao())
            val erasure = AuthoredErasure(room, coordinator(store, Scheduler()))
            val cutoff = NOW - Duration.ofDays(30).toMillis()
            val unchanged = annotation(cutoff - 1)
            val edited = annotation(cutoff - 2)
            val boundary = annotation(cutoff)
            notes.restore(listOf(unchanged, edited, boundary))
            val callback = callback()
            assertTrue(store.save(callback, null))
            val reviewed =
                erasure.preview(ErasureScope(AuthoredKind.ANNOTATIONS, RetentionRange.MONTH), NOW)
            assertEquals(setOf(unchanged.id, edited.id), reviewed.records.map { it.id }.toSet())
            assertNotNull(
                notes.update(edited.id, edited.revision, AnnotationDraft("Edited fixture")),
            )
            assertEquals(ErasureResult(1, 1), erasure.erase(reviewed))
            assertNull(notes.get(unchanged.id))
            assertNotNull(notes.get(edited.id))
            assertNotNull(notes.get(boundary.id))
            val all =
                erasure.preview(ErasureScope(AuthoredKind.ANNOTATIONS, RetentionRange.ALL), NOW)
            assertEquals(ErasureResult(2, 0), erasure.erase(all))
            assertEquals(callback, store.get(callback.id))
            assertTrue(notes.snapshot().isEmpty())
        }
    }

    @Test
    fun ageReviewExcludesPendingCallbacksAndBulkEraseRetainsFailedCleanup() = runBlocking {
        withRoom { room ->
            val store = RoomCallbackStore(room.callbackDao())
            val scheduler = Scheduler()
            val erasure = AuthoredErasure(room, coordinator(store, scheduler))
            val pending = callback()
            val completed = callback().copy(completedAtMilliseconds = 2L, reminderEnabled = false)
            assertTrue(store.save(pending, null))
            assertTrue(store.save(completed, null))
            val age =
                erasure.preview(ErasureScope(AuthoredKind.CALLBACKS, RetentionRange.MONTH), NOW)
            assertEquals(listOf(completed.id), age.records.map { it.id })
            assertEquals(ErasureResult(1, 0), erasure.erase(age))
            val all = ErasureScope(AuthoredKind.CALLBACKS, RetentionRange.ALL)
            scheduler.unavailable = true
            assertEquals(ErasureResult(0, 0, 1), erasure.erase(erasure.preview(all, NOW)))
            val retained = checkNotNull(store.get(pending.id))
            assertFalse(retained.reminderEnabled)
            assertEquals(CallbackReminderState.RETRY, retained.reminderState)
            scheduler.unavailable = false
            assertEquals(ErasureResult(1, 0), erasure.erase(erasure.preview(all, NOW)))
            assertNull(store.get(pending.id))
        }
    }

    private suspend fun withRoom(action: suspend (AnnotationRoomDatabase) -> Unit) {
        check(Build.HARDWARE == "ranchu")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "authored-erasure-${UUID.randomUUID()}.db"
        val room = AnnotationStorage.open(context, name)
        try {
            action(room)
        } finally {
            room.close()
            assertTrue(context.deleteDatabase(name))
        }
    }

    private fun coordinator(store: CallbackStore, scheduler: CallbackScheduler) =
        CallbackCoordinator(
            store,
            scheduler,
            object : CallbackNotifications {
                override fun permitted() = false

                override fun post(id: String): Boolean =
                    error("Erasure does not post notifications")

                override fun cancel(id: String) = Unit
            },
        )

    private fun annotation(updated: Long) =
        AnnotationRecord(
            UUID.randomUUID().toString(),
            0,
            1,
            updated,
            "Fictional note",
            listOf("fixture"),
            AnnotationOutcome.NONE,
        )

    private fun callback(): CallbackRecord =
        CallbackPolicy.record(
            CallbackDraft(
                label = "Fictional callback",
                date = "2032-01-05",
                time = "12:00",
                timezone = "UTC",
                reminderEnabled = true,
            ),
            null,
            1,
        )

    private class Scheduler : CallbackScheduler {
        var unavailable = false

        override suspend fun schedule(record: CallbackRecord): Unit =
            error("Erasure does not schedule reminders")

        override suspend fun cancel(id: String) {
            check(!unavailable) { "Synthetic cleanup failure" }
        }

        override suspend fun ensureRecovery() = Unit

        override suspend fun cancelRecovery() = Unit
    }

    private companion object {
        const val NOW = 1_800_000_000_000L
    }
}
