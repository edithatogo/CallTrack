// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkInfo
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class CallHistoryTriggerCoordinatorTest {
    @Test
    fun keepsExistingActiveTriggerWithoutChurnOrCatchUp() {
        val scheduler =
            FakeScheduler(mapOf("calltrack.automatic.trigger.4" to listOf(WorkInfo.State.ENQUEUED)))
        var catchUps = 0
        val coordinator = CallHistoryTriggerCoordinator(scheduler) { catchUps++ }

        val outcome = coordinator.reconcile(settings(generation = 4L, enabled = true), true)

        assertEquals(TriggerReconcileOutcome.KEPT, outcome)
        assertTrue(scheduler.enqueued.isEmpty())
        assertTrue(scheduler.cancelled.isEmpty())
        assertEquals(0, catchUps)
    }

    @Test
    fun cancelledTriggerAcrossProcessRecoveryRearmsAndSchedulesCatchUp() {
        val scheduler =
            FakeScheduler(
                mapOf("calltrack.automatic.trigger.4" to listOf(WorkInfo.State.CANCELLED)),
            )
        var catchUps = 0
        val coordinator = CallHistoryTriggerCoordinator(scheduler) { catchUps++ }

        val outcome = coordinator.reconcile(settings(generation = 4L, enabled = true), true)

        assertEquals(TriggerReconcileOutcome.REARMED_WITH_CATCH_UP, outcome)
        assertEquals(1, scheduler.enqueued.size)
        assertEquals(ExistingWorkPolicy.REPLACE, scheduler.enqueued.single().second)
        assertEquals(1, catchUps)
    }

    @Test
    fun generationRotationCancelsPreviousTriggerAndArmsNewGeneration() {
        val scheduler = FakeScheduler()
        val coordinator = CallHistoryTriggerCoordinator(scheduler)

        val outcome =
            coordinator.reconcile(
                settings(generation = 5L, enabled = true),
                hasCallLogAccess = true,
                previousGeneration = 4L,
            )

        assertEquals(TriggerReconcileOutcome.REARMED, outcome)
        assertEquals(listOf("calltrack.automatic.trigger.4"), scheduler.cancelled)
        assertEquals("calltrack.automatic.trigger.5", scheduler.enqueued.single().first)
    }

    @Test
    fun pauseRevocationAndSchedulerFailuresFailSafely() {
        val scheduler = FakeScheduler()
        var catchUps = 0
        val coordinator = CallHistoryTriggerCoordinator(scheduler) { catchUps++ }

        assertEquals(
            TriggerReconcileOutcome.CANCELLED,
            coordinator.reconcile(settings(generation = 4L, enabled = false), true),
        )
        assertEquals(
            TriggerReconcileOutcome.CANCELLED,
            coordinator.reconcile(settings(generation = 4L, enabled = true), false),
        )
        assertEquals(0, catchUps)
        assertEquals(
            listOf("calltrack.automatic.trigger.4", "calltrack.automatic.trigger.4"),
            scheduler.cancelled,
        )

        scheduler.enqueueFailure = IllegalStateException("WorkManager unavailable")
        val failed = coordinator.reconcile(settings(generation = 4L, enabled = true), true)
        assertEquals(TriggerReconcileOutcome.FAILED_FALLBACK_REQUIRED, failed)
        assertEquals(1, catchUps)
    }

    @Test
    fun rearmAfterDeliveryReplacesActiveTriggerOrCancelsWhenPaused() {
        val scheduler = FakeScheduler()
        val coordinator = CallHistoryTriggerCoordinator(scheduler)

        assertEquals(
            TriggerReconcileOutcome.REARMED,
            coordinator.rearmAfterDelivery(settings(generation = 6L, enabled = true), true),
        )
        assertEquals("calltrack.automatic.trigger.6", scheduler.enqueued.single().first)
        assertEquals(ExistingWorkPolicy.REPLACE, scheduler.enqueued.single().second)

        assertEquals(
            TriggerReconcileOutcome.CANCELLED,
            coordinator.rearmAfterDelivery(settings(generation = 6L, enabled = false), true),
        )
        assertEquals(listOf("calltrack.automatic.trigger.6"), scheduler.cancelled)
    }

    @Test
    fun timedOutQueryAndFailedEnqueueEachRequestOneCatchUp() {
        val scheduler = FakeScheduler()
        val active = settings(generation = 4L, enabled = true)
        var catchUps = 0
        val coordinator = CallHistoryTriggerCoordinator(scheduler) { catchUps++ }

        scheduler.queryFailure = TimeoutException()
        assertEquals(
            TriggerReconcileOutcome.FAILED_FALLBACK_REQUIRED,
            coordinator.reconcile(active, true),
        )
        assertEquals(1, catchUps)
        scheduler.queryFailure = null
        scheduler.enqueueFailure = ExecutionException(IllegalStateException())
        assertEquals(
            TriggerReconcileOutcome.FAILED_FALLBACK_REQUIRED,
            coordinator.reconcile(active, true),
        )
        assertEquals(2, catchUps)
        assertEquals(
            TriggerReconcileOutcome.FAILED_FALLBACK_REQUIRED,
            coordinator.rearmAfterDelivery(active, true),
        )
        assertEquals(2, catchUps)
    }

    @Test
    fun timedOutCatchUpIsNotSubmittedTwice() {
        val scheduler =
            FakeScheduler(mapOf("calltrack.automatic.trigger.4" to listOf(WorkInfo.State.FAILED)))
        var attempts = 0
        val coordinator =
            CallHistoryTriggerCoordinator(scheduler) {
                attempts++
                throw TimeoutException()
            }
        assertEquals(
            TriggerReconcileOutcome.FAILED_FALLBACK_REQUIRED,
            coordinator.reconcile(settings(generation = 4L, enabled = true), true),
        )
        assertEquals(1, attempts)
    }

    @Test
    fun failedCancellationDoesNotScheduleWorkAfterRevocation() {
        val scheduler = FakeScheduler()
        val active = settings(generation = 4L, enabled = true)
        val coordinator =
            CallHistoryTriggerCoordinator(scheduler) { throw AssertionError("Unexpected catch-up") }
        scheduler.cancelFailure = ExecutionException(IllegalStateException())
        assertEquals(
            TriggerReconcileOutcome.FAILED_FALLBACK_REQUIRED,
            coordinator.reconcile(active, false),
        )
        scheduler.cancelFailure = TimeoutException()
        assertEquals(
            TriggerReconcileOutcome.CANCELLED,
            coordinator.rearmAfterDelivery(active, false),
        )
        assertTrue(scheduler.enqueued.isEmpty())
    }

    @Test
    fun interruptedWaitRestoresInterruptAndDoesNotStartAnotherWait() {
        val scheduler = FakeScheduler()
        val active = settings(generation = 4L, enabled = true)
        val coordinator =
            CallHistoryTriggerCoordinator(scheduler) { throw AssertionError("Unexpected catch-up") }
        scheduler.queryFailure = InterruptedException()
        try {
            assertEquals(
                TriggerReconcileOutcome.FAILED_FALLBACK_REQUIRED,
                coordinator.reconcile(active, true),
            )
            assertTrue(Thread.currentThread().isInterrupted)
        } finally {
            Thread.interrupted()
        }
    }

    private fun settings(generation: Long, enabled: Boolean) =
        ActivationControl.Settings(
            generation,
            enabled,
            mapOf(7L to setOf(CallRecord.PHONE)),
            "UTC",
            1_000L,
            true,
            true,
            true,
            mapOf(7L to "a".repeat(64)),
        )

    private class FakeScheduler(
        private val initial: Map<String, List<WorkInfo.State>> = emptyMap(),
    ) : CallHistoryTriggerScheduler {
        var queryFailure: Exception? = null
        var enqueueFailure: Exception? = null
        var cancelFailure: Exception? = null
        val enqueued = mutableListOf<Triple<String, ExistingWorkPolicy, OneTimeWorkRequest>>()
        val cancelled = mutableListOf<String>()

        override fun states(uniqueName: String): List<WorkInfo.State> {
            queryFailure?.let { throw it }
            return initial[uniqueName].orEmpty()
        }

        override fun enqueue(
            uniqueName: String,
            policy: ExistingWorkPolicy,
            request: OneTimeWorkRequest,
        ) {
            enqueueFailure?.let { throw it }
            enqueued.add(Triple(uniqueName, policy, request))
        }

        override fun cancel(uniqueName: String) {
            cancelFailure?.let { throw it }
            cancelled.add(uniqueName)
        }
    }
}
