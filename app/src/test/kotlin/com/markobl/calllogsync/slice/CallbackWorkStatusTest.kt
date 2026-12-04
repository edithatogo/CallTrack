// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.work.WorkInfo
import com.markobl.calllogsync.R
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test

class CallbackWorkStatusTest {
    @Test
    fun eligibilityOnlyAppliesToEnqueuedWorkAndPriorStopIsReported() {
        val earliest = 1_800_000_000_000L
        val queued =
            WorkInfo(
                UUID.randomUUID(),
                WorkInfo.State.ENQUEUED,
                emptySet(),
                nextScheduleTimeMillis = earliest,
                stopReason = WorkInfo.STOP_REASON_QUOTA,
            )
        val blocked =
            WorkInfo(
                UUID.randomUUID(),
                WorkInfo.State.BLOCKED,
                emptySet(),
                nextScheduleTimeMillis = earliest,
            )
        assertEquals(
            WorkDiagnostics(CallbackWorkStatus.ENQUEUED, earliest, R.string.work_stop_quota),
            workDiagnostics(listOf(queued)),
        )
        assertEquals(WorkDiagnostics(CallbackWorkStatus.BLOCKED), workDiagnostics(listOf(blocked)))
        assertEquals(WorkDiagnostics(), workDiagnostics(listOf(queued, blocked)))
    }

    @Test
    fun mapsOnlyAnExactKnownUniqueWorkItem() {
        WorkInfo.State.entries.forEach { state ->
            assertEquals(
                state.name,
                expected(state),
                callbackWorkStatus(listOf(WorkInfo(UUID.randomUUID(), state, emptySet()))),
            )
        }
        assertEquals(CallbackWorkStatus.UNAVAILABLE, callbackWorkStatus(emptyList()))
        assertEquals(
            CallbackWorkStatus.UNAVAILABLE,
            callbackWorkStatus(
                listOf(
                    WorkInfo(UUID.randomUUID(), WorkInfo.State.ENQUEUED, emptySet()),
                    WorkInfo(UUID.randomUUID(), WorkInfo.State.RUNNING, emptySet()),
                ),
            ),
        )
    }

    private fun expected(state: WorkInfo.State): CallbackWorkStatus =
        when (state) {
            WorkInfo.State.ENQUEUED -> CallbackWorkStatus.ENQUEUED
            WorkInfo.State.BLOCKED -> CallbackWorkStatus.BLOCKED
            WorkInfo.State.RUNNING -> CallbackWorkStatus.RUNNING
            WorkInfo.State.SUCCEEDED -> CallbackWorkStatus.SUCCEEDED
            WorkInfo.State.FAILED -> CallbackWorkStatus.FAILED
            WorkInfo.State.CANCELLED -> CallbackWorkStatus.CANCELLED
        }
}
