// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Fresh-coordinator simulations of durable boundaries, not native process-death evidence. */
class CallbackCrashRecoveryTest {
    @Test
    fun interruptionBeforeEnqueuePreservesCleanStateForRecovery() = runTest {
        checkEnqueueInterruption(EnqueueBoundary.BEFORE)
    }

    @Test
    fun interruptionAfterEnqueuePreservesExistingWorkForRecovery() = runTest {
        checkEnqueueInterruption(EnqueueBoundary.AFTER)
    }

    @Test
    fun postBeforeMarkerRecoveryDoesNotCancelTheStableNotificationOrExistingWork() = runTest {
        val fixture = RecoveryFixture()
        val row = fixture.create()
        fixture.interruptDeliveryMarker(row)
        val notificationCancellations = fixture.notifications.cancelAttempts
        val workCancellations = fixture.memory.scheduler.cancelled.size
        assertEquals(0L, fixture.row(row.id).notifiedGeneration)
        assertEquals(setOf(row.id), fixture.notifications.active)

        val restarted = fixture.coordinator()
        restarted.reconcile()

        assertEquals(notificationCancellations, fixture.notifications.cancelAttempts)
        assertEquals(workCancellations, fixture.memory.scheduler.cancelled.size)
        assertEquals(setOf(row.id), fixture.notifications.active)
        assertEquals(setOf(row.id to row.generation), fixture.scheduler.activeWork)
        assertEquals(row, fixture.row(row.id))
        assertEquals(1, fixture.notifications.posts)
        assertEquals(CallbackDelivery.POSTED, restarted.deliver(row.id, row.generation))
        // The unmarked submission may repeat, but it retains the same active identity.
        assertEquals(2, fixture.notifications.posts)
        assertEquals(setOf(row.id), fixture.notifications.active)
        assertEquals(row.generation, fixture.row(row.id).notifiedGeneration)
        assertEquals(CallbackDelivery.IGNORED, restarted.deliver(row.id, row.generation))
        assertEquals(2, fixture.notifications.posts)
    }

    @Test
    fun enqueueFailureDuringRecoveryDoesNotReclassifyAnActiveReminderAsCleanup() = runTest {
        val fixture = RecoveryFixture()
        val row = fixture.create()
        fixture.interruptDeliveryMarker(row)
        val notificationCancellations = fixture.notifications.cancelAttempts
        val workCancellations = fixture.memory.scheduler.cancelled.size
        fixture.memory.scheduler.failSchedule = true

        try {
            fixture.coordinator().reconcile()
            fail("Unconfirmed scheduling must reach the caller's retry boundary")
        } catch (_: IllegalStateException) {
            // A retryable scheduling failure does not create a new cleanup intent.
        }

        assertEquals(CallbackReminderState.WAITING, fixture.row(row.id).reminderState)
        assertEquals(notificationCancellations, fixture.notifications.cancelAttempts)
        assertEquals(workCancellations, fixture.memory.scheduler.cancelled.size)
        assertEquals(setOf(row.id), fixture.notifications.active)
        assertEquals(setOf(row.id to row.generation), fixture.scheduler.activeWork)
        fixture.memory.scheduler.failSchedule = false
        val restarted = fixture.coordinator()
        restarted.reconcile()
        assertEquals(notificationCancellations, fixture.notifications.cancelAttempts)
        assertEquals(workCancellations, fixture.memory.scheduler.cancelled.size)
        assertEquals(CallbackDelivery.POSTED, restarted.deliver(row.id, row.generation))
        assertEquals(setOf(row.id), fixture.notifications.active)
    }

    @Test
    fun savedCleanupIntentCannotPostUntilBothCancellationsHaveSucceeded() = runTest {
        val fixture = RecoveryFixture()
        val draft = fixture.draft()
        fixture.store.interruptAfterSave = true
        interrupted { fixture.coordinator().save(draft, null) }
        val row = fixture.row(draft.id)
        assertEquals(CallbackReminderState.RETRY, row.reminderState)
        assertTrue(fixture.memory.scheduler.recoveries > 0)
        assertTrue(fixture.scheduler.activeWork.isEmpty())

        // Keep this expectation runnable against the old enum for a behavioral red test.
        assertEquals(
            "RECOVERY_REQUIRED",
            fixture.coordinator().deliver(row.id, row.generation).name,
        )
        for (notificationFailure in listOf(true, false)) {
            fixture.notifications.failCancel = notificationFailure
            fixture.memory.scheduler.failCancel = !notificationFailure
            val restarted = fixture.coordinator()
            restarted.reconcile()
            assertEquals(CallbackReminderState.RETRY, fixture.row(row.id).reminderState)
            assertEquals("RECOVERY_REQUIRED", restarted.deliver(row.id, row.generation).name)
            assertEquals(0, fixture.notifications.posts)
            assertTrue(fixture.scheduler.activeWork.isEmpty())
        }

        fixture.notifications.failCancel = false
        fixture.memory.scheduler.failCancel = false
        val recovered = fixture.coordinator()
        recovered.reconcile()
        assertEquals(CallbackReminderState.WAITING, fixture.row(row.id).reminderState)
        assertEquals(CallbackDelivery.POSTED, recovered.deliver(row.id, row.generation))
        assertEquals(1, fixture.notifications.posts)
        assertEquals(1, fixture.memory.store.records.size)
    }

    @Test
    fun completedAndDisabledRowsRemainIneligibleAfterAnInterruptedSave() = runTest {
        for (complete in listOf(true, false)) {
            val fixture = RecoveryFixture()
            val original = fixture.create()
            fixture.coordinator().deliver(original.id, original.generation)
            val posted = fixture.row(original.id)
            fixture.store.interruptAfterSave = true
            interrupted {
                if (complete) {
                    fixture.coordinator().complete(posted)
                } else {
                    fixture
                        .coordinator()
                        .save(
                            CallbackPolicy.edit(posted).copy(reminderEnabled = false),
                            posted,
                        )
                }
            }
            val saved = fixture.row(posted.id)
            assertEquals(CallbackReminderState.RETRY, saved.reminderState)
            assertFalse(saved.reminderEnabled)
            assertEquals(!complete, saved.pending)
            val restarted = fixture.coordinator()
            assertEquals(CallbackDelivery.IGNORED, restarted.deliver(saved.id, posted.generation))
            assertEquals(CallbackDelivery.IGNORED, restarted.deliver(saved.id, saved.generation))
            restarted.reconcile()
            assertEquals(
                saved.copy(reminderState = CallbackReminderState.OFF),
                fixture.row(saved.id),
            )
            assertEquals(CallbackDelivery.IGNORED, restarted.deliver(saved.id, saved.generation))
            assertTrue(fixture.notifications.active.isEmpty())
            assertTrue(fixture.scheduler.activeWork.isEmpty())
            assertEquals(1, fixture.notifications.posts)
            assertEquals(1, fixture.memory.scheduler.scheduled.size)
        }
    }

    @Test
    fun interruptedSnoozeRejectsTheOldGenerationAndRetainsItsFutureDueTime() = runTest {
        val fixture = RecoveryFixture()
        val original = fixture.create()
        fixture.coordinator().deliver(original.id, original.generation)
        fixture.store.interruptAfterSave = true
        interrupted { fixture.coordinator().snooze(fixture.row(original.id)) }
        val saved = fixture.row(original.id)
        assertEquals(CallbackReminderState.RETRY, saved.reminderState)
        assertEquals(original.generation + 1, saved.generation)
        assertEquals(
            fixture.memory.now + CallbackPolicy.SNOOZE_MILLISECONDS,
            saved.dueAtMilliseconds,
        )

        val restarted = fixture.coordinator()
        assertEquals(CallbackDelivery.IGNORED, restarted.deliver(saved.id, original.generation))
        restarted.reconcile()
        assertEquals(
            saved.copy(reminderState = CallbackReminderState.WAITING),
            fixture.row(saved.id),
        )
        assertEquals(CallbackDelivery.EARLY, restarted.deliver(saved.id, saved.generation))
        assertEquals(setOf(saved.id to saved.generation), fixture.scheduler.activeWork)
        assertTrue(fixture.notifications.active.isEmpty())
        assertEquals(1, fixture.notifications.posts)
    }

    @Test
    fun deniedPermissionDuringRecoveryDoesNotTurnCleanStateIntoCleanup() = runTest {
        val fixture = RecoveryFixture()
        val row = fixture.create()
        fixture.interruptDeliveryMarker(row)
        val notificationCancellations = fixture.notifications.cancelAttempts
        val workCancellations = fixture.memory.scheduler.cancelled.size
        fixture.notifications.allowed = false
        val denied = fixture.coordinator()
        denied.reconcile()
        assertEquals(CallbackReminderState.BLOCKED, fixture.row(row.id).reminderState)
        assertEquals(CallbackDelivery.BLOCKED, denied.deliver(row.id, row.generation))
        assertEquals(1, fixture.notifications.posts)
        assertEquals(notificationCancellations, fixture.notifications.cancelAttempts)
        assertEquals(workCancellations, fixture.memory.scheduler.cancelled.size)

        fixture.notifications.allowed = true
        val restored = fixture.coordinator()
        restored.reconcile()
        assertEquals(CallbackDelivery.POSTED, restored.deliver(row.id, row.generation))
        assertEquals(setOf(row.id to row.generation), fixture.scheduler.activeWork)
        assertEquals(notificationCancellations, fixture.notifications.cancelAttempts)
        assertEquals(workCancellations, fixture.memory.scheduler.cancelled.size)
    }

    private suspend fun checkEnqueueInterruption(boundary: EnqueueBoundary) {
        val fixture = RecoveryFixture()
        val draft = fixture.draft()
        fixture.scheduler.interruptAt = boundary
        interrupted { fixture.coordinator().save(draft, null) }
        val saved = fixture.row(draft.id)
        assertEquals(CallbackReminderState.WAITING, saved.reminderState)
        assertEquals(0L, saved.notifiedGeneration)
        assertTrue(fixture.memory.scheduler.recoveries > 0)
        val identity = saved.id to saved.generation
        assertEquals(
            if (boundary == EnqueueBoundary.AFTER) setOf(identity) else emptySet(),
            fixture.scheduler.activeWork,
        )
        val notificationCancellations = fixture.notifications.cancelAttempts
        val workCancellations = fixture.memory.scheduler.cancelled.size

        val restarted = fixture.coordinator()
        restarted.reconcile()
        restarted.reconcile()

        assertEquals(saved, fixture.row(saved.id))
        assertEquals(setOf(identity), fixture.scheduler.activeWork)
        assertEquals(
            setOf(identity),
            fixture.memory.scheduler.scheduled.map { it.id to it.generation }.toSet(),
        )
        assertEquals(notificationCancellations, fixture.notifications.cancelAttempts)
        assertEquals(workCancellations, fixture.memory.scheduler.cancelled.size)
        assertEquals(0, fixture.notifications.posts)
        assertEquals(CallbackDelivery.POSTED, restarted.deliver(saved.id, saved.generation))
        assertEquals(CallbackDelivery.IGNORED, restarted.deliver(saved.id, saved.generation))
        assertEquals(1, fixture.notifications.posts)
    }

    private class RecoveryFixture {
        val memory = CallbackTestFixture()
        val store = InterruptedStore(memory.store)
        val scheduler = InterruptedScheduler(memory.scheduler)
        val notifications = memory.notifications

        fun coordinator() = CallbackCoordinator(store, scheduler, notifications) { memory.now }

        fun draft() = memory.draft().copy(number = "")

        fun row(id: String) = memory.store.records.getValue(id)

        suspend fun create(): CallbackRecord {
            val draft = draft()
            assertEquals(CallbackChange.SAVED, coordinator().save(draft, null))
            return row(draft.id)
        }

        suspend fun interruptDeliveryMarker(row: CallbackRecord) {
            store.interruptBeforeDeliveryMarker = true
            interrupted { coordinator().deliver(row.id, row.generation) }
        }
    }

    private class InterruptedStore(private val backing: CallbackStore) : CallbackStore by backing {
        var interruptAfterSave = false
        var interruptBeforeDeliveryMarker = false

        override suspend fun save(record: CallbackRecord, expectedRevision: Long?): Boolean {
            val saved = backing.save(record, expectedRevision)
            if (saved && interruptAfterSave) {
                interruptAfterSave = false
                throw SimulatedInterruption()
            }
            return saved
        }

        override suspend fun mark(
            id: String,
            generation: Long,
            state: CallbackReminderState,
            delivered: Boolean,
        ): Boolean {
            if (delivered && interruptBeforeDeliveryMarker) {
                interruptBeforeDeliveryMarker = false
                throw SimulatedInterruption()
            }
            return backing.mark(id, generation, state, delivered)
        }
    }

    private class InterruptedScheduler(private val backing: CallbackScheduler) :
        CallbackScheduler by backing {
        // Model the scheduler's unique callback/generation identity, not Android execution.
        val activeWork = mutableSetOf<Pair<String, Long>>()
        var interruptAt: EnqueueBoundary? = null

        override suspend fun schedule(record: CallbackRecord) {
            interrupt(EnqueueBoundary.BEFORE)
            backing.schedule(record)
            activeWork.add(record.id to record.generation)
            interrupt(EnqueueBoundary.AFTER)
        }

        override suspend fun cancel(id: String) {
            backing.cancel(id)
            activeWork.removeAll { it.first == id }
        }

        private fun interrupt(boundary: EnqueueBoundary) {
            if (interruptAt == boundary) {
                interruptAt = null
                throw SimulatedInterruption()
            }
        }
    }

    private enum class EnqueueBoundary {
        BEFORE,
        AFTER,
    }

    private class SimulatedInterruption : CancellationException("Synthetic durable boundary")

    private companion object {
        suspend fun interrupted(operation: suspend () -> Unit) {
            try {
                operation()
                fail("The selected boundary must interrupt this coordinator")
            } catch (_: SimulatedInterruption) {
                // Only the simulated interruption is expected; assertion failures still escape.
            }
        }
    }
}
