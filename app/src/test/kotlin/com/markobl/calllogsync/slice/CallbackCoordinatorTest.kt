// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CallbackCoordinatorTest {
    @Test
    fun optInCommitsRecoveryBeforeTheRowAndDeduplicatesACompletedNotification() = runBlocking {
        val fixture = Fixture()
        val row = fixture.create()
        assertEquals("recovery", fixture.events.first())
        assertTrue(fixture.events.indexOf("save") > fixture.events.indexOf("recovery"))
        assertEquals(CallbackDelivery.POSTED, fixture.coordinator.deliver(row.id, row.generation))
        assertEquals(CallbackDelivery.IGNORED, fixture.coordinator.deliver(row.id, row.generation))
        assertEquals(1, fixture.notifications.posts)
        assertEquals(row.generation, fixture.store.rows.getValue(row.id).notifiedGeneration)
    }

    @Test
    fun deniedNotificationsKeepTheQueueAndRegrantRequiresOnlyReminderRecovery() = runBlocking {
        val fixture = Fixture()
        fixture.notifications.allowed = false
        val row = fixture.create()
        assertEquals(
            CallbackReminderState.BLOCKED,
            fixture.store.rows.getValue(row.id).reminderState,
        )
        assertEquals(CallbackDelivery.BLOCKED, fixture.coordinator.deliver(row.id, row.generation))
        assertEquals(0, fixture.notifications.posts)
        fixture.notifications.allowed = true
        fixture.coordinator.reconcile()
        assertEquals(CallbackDelivery.POSTED, fixture.coordinator.deliver(row.id, row.generation))
        assertEquals(1, fixture.store.rows.size)
    }

    @Test
    fun snoozeAndCompletionInvalidateOldWorkAndRemovePreviouslyPostedNotification() = runBlocking {
        val fixture = Fixture()
        val original = fixture.create()
        fixture.coordinator.deliver(original.id, original.generation)
        assertEquals(CallbackChange.SAVED, fixture.coordinator.snooze(original))
        val snoozed = fixture.store.rows.getValue(original.id)
        assertEquals(NOW + CallbackPolicy.SNOOZE_MILLISECONDS, snoozed.dueAtMilliseconds)
        assertEquals(
            CallbackDelivery.IGNORED,
            fixture.coordinator.deliver(original.id, original.generation),
        )
        assertEquals(
            CallbackDelivery.EARLY,
            fixture.coordinator.deliver(snoozed.id, snoozed.generation),
        )
        assertTrue(fixture.notifications.active.isEmpty())
        assertEquals(CallbackChange.SAVED, fixture.coordinator.complete(snoozed))
        assertEquals(
            CallbackDelivery.IGNORED,
            fixture.coordinator.deliver(snoozed.id, snoozed.generation),
        )
        assertFalse(fixture.store.rows.getValue(original.id).pending)
    }

    @Test
    fun completionDuringPostingFinishesWithNoNotificationAndACompletedRecord() = runBlocking {
        val fixture = Fixture()
        val row = fixture.create()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        fixture.store.beforeGet = {
            entered.complete(Unit)
            release.await()
        }
        val delivery = launch { fixture.coordinator.deliver(row.id, row.generation) }
        entered.await()
        val completion = launch { fixture.coordinator.complete(row) }
        yield()
        assertFalse(completion.isCompleted)
        release.complete(Unit)
        delivery.join()
        completion.join()
        assertFalse(fixture.store.rows.getValue(row.id).pending)
        assertTrue(fixture.notifications.active.isEmpty())
    }

    @Test
    fun postBeforeMarkerFailureRetriesTheSameTagAndNeverInventsExactlyOnceDelivery() = runBlocking {
        val fixture = Fixture()
        val row = fixture.create()
        fixture.store.failMarkOnce = true
        try {
            fixture.coordinator.deliver(row.id, row.generation)
            fail("Marker failure must reach the worker retry boundary")
        } catch (_: IllegalStateException) {
            assertEquals(1, fixture.notifications.active.size)
        }
        fixture.coordinator.deliver(row.id, row.generation)
        assertEquals(2, fixture.notifications.posts)
        assertEquals(setOf(row.id), fixture.notifications.active)
    }

    @Test
    fun schedulingFailurePreservesAuthoredQueueAndStableDraftPreventsDuplicateCreation() =
        runBlocking {
            val fixture = Fixture()
            fixture.scheduler.fail = true
            val draft = fixture.draft()
            assertEquals(CallbackChange.REMINDER_RETRY, fixture.coordinator.save(draft, null))
            assertEquals(
                CallbackReminderState.RETRY,
                fixture.store.rows.getValue(draft.id).reminderState,
            )
            assertEquals(CallbackChange.CONFLICT, fixture.coordinator.save(draft, null))
            assertEquals(1, fixture.store.rows.size)
            fixture.scheduler.fail = false
            fixture.coordinator.reconcile()
            assertEquals(CallbackDelivery.POSTED, fixture.coordinator.deliver(draft.id, 1))
        }

    @Test
    fun staleEditsCannotUndoCompletionAndDeletingLinkedCallbackOnlyDeletesItself() = runBlocking {
        val fixture = Fixture()
        val row = fixture.create()
        fixture.coordinator.complete(row)
        assertEquals(
            CallbackChange.CONFLICT,
            fixture.coordinator.save(CallbackPolicy.edit(row), row),
        )
        val completed = fixture.store.rows.getValue(row.id)
        assertEquals(ANNOTATION, completed.annotationId)
        assertEquals(CallbackChange.SAVED, fixture.coordinator.delete(completed))
        assertTrue(fixture.store.rows.isEmpty())
        assertEquals(CallbackDelivery.IGNORED, fixture.coordinator.deliver(row.id, row.generation))
    }

    @Test
    fun disabledReminderNeverPostsAndCancelledExecutionStopsBeforePosting() = runBlocking {
        val fixture = Fixture()
        val draft = fixture.draft().copy(reminderEnabled = false)
        fixture.coordinator.save(draft, null)
        assertEquals(CallbackDelivery.IGNORED, fixture.coordinator.deliver(draft.id, 1))
        assertEquals(0, fixture.notifications.posts)
        val row = fixture.create()
        try {
            fixture.coordinator.deliver(row.id, row.generation) {
                throw IllegalStateException("Stopped")
            }
            fail("Stopped execution must not post")
        } catch (_: IllegalStateException) {
            assertEquals(0, fixture.notifications.posts)
        }
    }

    private class Fixture {
        val events = mutableListOf<String>()
        val store = MemoryStore(events)
        val scheduler = Scheduler(events)
        val notifications = Notifications()
        val coordinator = CallbackCoordinator(store, scheduler, notifications) { NOW }

        fun draft() =
            CallbackDraft(
                label = "Private fixture",
                number = "5550100",
                date = "2026-11-29",
                time = "10:00",
                timezone = "UTC",
                reminderEnabled = true,
                annotationId = ANNOTATION,
            )

        suspend fun create(): CallbackRecord {
            val draft = draft()
            assertEquals(CallbackChange.SAVED, coordinator.save(draft, null))
            return store.rows.getValue(draft.id)
        }
    }

    private class MemoryStore(private val events: MutableList<String>) : CallbackStore {
        val rows = linkedMapOf<String, CallbackRecord>()
        var beforeGet: suspend () -> Unit = {}
        var failMarkOnce = false

        override fun observe(): Flow<List<CallbackRecord>> = MutableStateFlow(rows.values.toList())

        override suspend fun get(id: String): CallbackRecord? {
            beforeGet()
            return rows[id]
        }

        override suspend fun save(record: CallbackRecord, expectedRevision: Long?): Boolean {
            if (rows[record.id]?.revision != expectedRevision) return false
            events.add("save")
            rows[record.id] = record
            return true
        }

        override suspend fun delete(id: String, revision: Long): Boolean {
            if (rows[id]?.revision != revision) return false
            rows.remove(id)
            return true
        }

        override suspend fun mark(
            id: String,
            generation: Long,
            state: CallbackReminderState,
            delivered: Boolean,
        ): Boolean {
            if (failMarkOnce) {
                failMarkOnce = false
                error("Synthetic durable marker failure")
            }
            val row = rows[id] ?: return false
            val mayMark = !delivered || (row.pending && row.reminderEnabled)
            return if (row.generation == generation && mayMark) {
                rows[id] =
                    row.copy(
                        reminderState = state,
                        notifiedGeneration = if (delivered) generation else row.notifiedGeneration,
                    )
                true
            } else {
                false
            }
        }

        override suspend fun pendingReminders(): List<CallbackRecord> =
            rows.values.filter {
                it.needsReminder() || it.reminderState == CallbackReminderState.RETRY
            }
    }

    private class Scheduler(private val events: MutableList<String>) : CallbackScheduler {
        var fail = false

        override suspend fun schedule(record: CallbackRecord) {
            events.add("schedule")
            check(!fail)
        }

        override suspend fun cancel(id: String) {
            events.add("cancel")
            check(!fail)
        }

        override suspend fun ensureRecovery() {
            events.add("recovery")
            check(!fail)
        }

        override suspend fun cancelRecovery() {
            events.add("stop recovery")
        }
    }

    private class Notifications : CallbackNotifications {
        var allowed = true
        var posts = 0
        val active = mutableSetOf<String>()

        override fun permitted(): Boolean = allowed

        override fun post(id: String): Boolean {
            if (!allowed) return false
            posts++
            active.add(id)
            return true
        }

        override fun cancel(id: String) {
            active.remove(id)
        }
    }

    private companion object {
        val NOW = Instant.parse("2026-11-29T11:00:00Z").toEpochMilli()
        const val ANNOTATION = "c0ffee12-abcd-4abc-8def-123456abcdef"
    }
}
