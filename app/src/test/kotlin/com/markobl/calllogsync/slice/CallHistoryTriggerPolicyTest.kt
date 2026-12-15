// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import android.provider.CallLog.Calls
import androidx.work.WorkInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class CallHistoryTriggerPolicyTest {
    @Test
    fun pausedDisabledOrRevokedAccessRefusesTriggerAndCancelsWork() {
        val active = settings(enabled = true, sources = setOf(CallRecord.PHONE))
        val paused = settings(enabled = false, sources = setOf(CallRecord.PHONE))

        assertNull(CallHistoryTriggerPolicy.request(null, hasCallLogAccess = true))
        assertNull(CallHistoryTriggerPolicy.request(paused, hasCallLogAccess = true))
        assertNull(CallHistoryTriggerPolicy.request(active, hasCallLogAccess = false))

        assertEquals(
            TriggerReconcileAction.CANCEL,
            CallHistoryTriggerPolicy.reconcileAction(
                null,
                hasCallLogAccess = true,
                existingStates = listOf(WorkInfo.State.ENQUEUED),
            ),
        )
        assertEquals(
            TriggerReconcileAction.CANCEL,
            CallHistoryTriggerPolicy.reconcileAction(
                paused,
                hasCallLogAccess = true,
                existingStates = listOf(WorkInfo.State.ENQUEUED),
            ),
        )
        assertEquals(
            TriggerReconcileAction.CANCEL,
            CallHistoryTriggerPolicy.reconcileAction(
                active,
                hasCallLogAccess = false,
                existingStates = listOf(WorkInfo.State.ENQUEUED),
            ),
        )
    }

    @Test
    fun selectsPhoneOrUnifiedUriAndBindsRequestToGenerationOnly() {
        val phoneOnly = settings(enabled = true, sources = setOf(CallRecord.PHONE))
        val withApp =
            settings(enabled = true, sources = setOf(CallRecord.PHONE, "org.example.calls"))

        assertEquals(
            Calls.CONTENT_URI,
            CallHistoryTriggerPolicy.observedUri(phoneOnly, hasCallLogAccess = true),
        )
        assertEquals(
            Calls.CONTENT_URI_WITH_VOIP_CALLS,
            CallHistoryTriggerPolicy.observedUri(withApp, hasCallLogAccess = true),
        )

        val request =
            checkNotNull(CallHistoryTriggerPolicy.request(withApp, hasCallLogAccess = true))
        assertEquals("calltrack.automatic.trigger.4", CallHistoryTriggerPolicy.uniqueWorkName(4L))
        assertTrue(AutomaticScheduling.TAG in request.tags)
        assertEquals(
            setOf(AutomaticLogWorker.GENERATION),
            request.workSpec.input.keyValueMap.keys,
        )
        assertEquals(4L, request.workSpec.input.getLong(AutomaticLogWorker.GENERATION, -1L))
        val triggers = request.workSpec.constraints.contentUriTriggers
        assertEquals(1, triggers.size)
        assertEquals(Calls.CONTENT_URI_WITH_VOIP_CALLS, triggers.single().uri)
        assertTrue(triggers.single().isTriggeredForDescendants)
    }

    @Test
    fun reconciliationKeepsActiveJobAndRearmsOnlyWhenNoActiveTriggerExists() {
        val active = settings(enabled = true, sources = setOf(CallRecord.PHONE))

        assertEquals(
            TriggerReconcileAction.KEEP,
            CallHistoryTriggerPolicy.reconcileAction(
                active,
                hasCallLogAccess = true,
                existingStates = listOf(WorkInfo.State.ENQUEUED),
            ),
        )
        assertEquals(
            TriggerReconcileAction.KEEP,
            CallHistoryTriggerPolicy.reconcileAction(
                active,
                hasCallLogAccess = true,
                existingStates = listOf(WorkInfo.State.RUNNING),
            ),
        )
        assertEquals(
            TriggerReconcileAction.ENQUEUE_REPLACE,
            CallHistoryTriggerPolicy.reconcileAction(
                active,
                hasCallLogAccess = true,
                existingStates = emptyList(),
            ),
        )
        assertEquals(
            TriggerReconcileAction.ENQUEUE_REPLACE,
            CallHistoryTriggerPolicy.reconcileAction(
                active,
                hasCallLogAccess = true,
                existingStates = listOf(WorkInfo.State.SUCCEEDED, WorkInfo.State.CANCELLED),
            ),
        )
    }

    private fun settings(enabled: Boolean, sources: Set<String>): ActivationControl.Settings =
        ActivationControl.Settings(
            4L,
            enabled,
            mapOf(7L to sources),
            "UTC",
            1_000L,
            true,
            true,
            true,
            mapOf(7L to "a".repeat(64)),
        )
}
