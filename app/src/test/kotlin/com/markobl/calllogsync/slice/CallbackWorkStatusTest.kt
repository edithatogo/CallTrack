// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.work.WorkInfo
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test

class CallbackWorkStatusTest {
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
