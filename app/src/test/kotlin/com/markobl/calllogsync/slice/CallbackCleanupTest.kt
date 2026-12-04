// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallbackCleanupTest {
    @Test
    fun notificationFailureKeepsCommittedCompletionAndRetriesWithoutReposting() = runTest {
        val fixture = CallbackTestFixture()
        fixture.coordinator.save(fixture.draft(), null)
        val original = fixture.store.records.values.single()
        fixture.coordinator.deliver(original.id, original.generation)
        fixture.notifications.failCancel = true
        val attempts = fixture.scheduler.cancelled.size
        assertEquals(CallbackChange.REMINDER_RETRY, fixture.coordinator.complete(original))
        val completed = requireNotNull(fixture.store.get(original.id))
        assertFalse(completed.pending)
        assertFalse(completed.reminderEnabled)
        assertEquals(CallbackReminderState.RETRY, completed.reminderState)
        assertEquals(attempts + 1, fixture.scheduler.cancelled.size)
        assertTrue(original.id in fixture.notifications.active)
        fixture.notifications.failCancel = false
        fixture.coordinator.reconcile()
        assertEquals(CallbackReminderState.OFF, fixture.store.get(original.id)?.reminderState)
        assertTrue(fixture.notifications.active.isEmpty())
        assertEquals(1, fixture.notifications.posts)
        assertEquals(1, fixture.scheduler.scheduled.size)
    }

    @Test
    fun workCancellationFailureKeepsTheDisabledReminderAndStillCancelsItsNotification() = runTest {
        val fixture = CallbackTestFixture()
        fixture.coordinator.save(fixture.draft(), null)
        val original = fixture.store.records.values.single()
        fixture.coordinator.deliver(original.id, original.generation)
        fixture.scheduler.failCancel = true
        assertEquals(
            CallbackChange.REMINDER_RETRY,
            fixture.coordinator.save(
                CallbackPolicy.edit(original).copy(reminderEnabled = false),
                original,
            ),
        )
        val disabled = requireNotNull(fixture.store.get(original.id))
        assertFalse(disabled.reminderEnabled)
        assertEquals(CallbackReminderState.RETRY, disabled.reminderState)
        assertTrue(fixture.notifications.active.isEmpty())
        fixture.scheduler.failCancel = false
        fixture.coordinator.reconcile()
        assertEquals(CallbackReminderState.OFF, fixture.store.get(original.id)?.reminderState)
        assertEquals(1, fixture.scheduler.scheduled.size)
        assertEquals(1, fixture.notifications.posts)
    }

    @Test
    fun failedDeletionKeepsItsDurableIdentityUntilBothCancellationsSucceed() = runTest {
        val fixture = CallbackTestFixture()
        fixture.coordinator.save(fixture.draft(), null)
        val original = fixture.store.records.values.single()
        fixture.notifications.failCancel = true
        val workAttempts = fixture.scheduler.cancelled.size
        assertEquals(CallbackChange.DELETION_RETRY, fixture.coordinator.delete(original))
        assertNotNull(fixture.store.get(original.id))
        assertFalse(checkNotNull(fixture.store.get(original.id)).reminderEnabled)
        assertEquals(
            CallbackDelivery.IGNORED,
            fixture.coordinator.deliver(original.id, original.generation),
        )
        assertEquals(workAttempts + 1, fixture.scheduler.cancelled.size)
        fixture.notifications.failCancel = false
        fixture.scheduler.failCancel = true
        val notificationAttempts = fixture.notifications.cancelAttempts
        assertEquals(CallbackChange.DELETION_RETRY, fixture.coordinator.delete(original))
        assertNotNull(fixture.store.get(original.id))
        assertEquals(notificationAttempts + 1, fixture.notifications.cancelAttempts)
        fixture.scheduler.failCancel = false
        assertEquals(CallbackChange.SAVED, fixture.coordinator.delete(original))
        assertTrue(fixture.store.records.isEmpty())
    }

    @Test
    fun failureAfterTheDurableSaveReturnsReminderRetryAndRetainsOneAuthoredRow() = runTest {
        val fixture = CallbackTestFixture()
        fixture.store.failMarkOnce = true
        val draft = fixture.draft()
        assertEquals(CallbackChange.REMINDER_RETRY, fixture.coordinator.save(draft, null))
        assertEquals(1, fixture.store.records.size)
        assertEquals(CallbackReminderState.RETRY, fixture.store.get(draft.id)?.reminderState)
        fixture.coordinator.reconcile()
        assertEquals(CallbackReminderState.WAITING, fixture.store.get(draft.id)?.reminderState)
    }

    @Test
    fun authoredModelStringsDoNotRevealLabelsNumbersOrIdentities() {
        val fixture = CallbackTestFixture()
        val draft = fixture.draft().copy(annotationId = UUID.randomUUID().toString())
        val record = CallbackPolicy.record(draft, null, fixture.now)
        val output = draft.toString() + record.toString()
        listOf(draft.label, draft.number, draft.id, requireNotNull(draft.annotationId)).forEach {
            assertFalse(output.contains(it))
        }
    }
}
