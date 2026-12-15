// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.net.Uri
import android.provider.CallLog.Calls
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkInfo
import java.time.Duration
import java.util.concurrent.TimeUnit

internal enum class TriggerReconcileAction {
    CANCEL,
    KEEP,
    ENQUEUE_REPLACE,
}

/**
 * Generation-bound WorkManager content-URI trigger policy for call-history updates. Supplements—and
 * never replaces—periodic catch-up recovery and durable per-calendar receipts.
 */
internal object CallHistoryTriggerPolicy {
    private const val UPDATE_DELAY_SECONDS = 2L
    private const val MAX_DELAY_SECONDS = 10L
    private const val BACKOFF_SECONDS = 10L
    private const val NAME_PREFIX = "calltrack.automatic.trigger."

    fun uniqueWorkName(generation: Long): String {
        require(generation > 0) { "Invalid trigger generation" }
        return NAME_PREFIX + generation
    }

    fun observedUri(settings: ActivationControl.Settings?, hasCallLogAccess: Boolean): Uri? {
        if (settings == null || !settings.enabled || !hasCallLogAccess) return null
        val usesThirdPartySources =
            settings.destinations.values.any { sources -> sources.any { it != CallRecord.PHONE } }
        return if (usesThirdPartySources) Calls.CONTENT_URI_WITH_VOIP_CALLS else Calls.CONTENT_URI
    }

    fun request(
        settings: ActivationControl.Settings?,
        hasCallLogAccess: Boolean,
    ): OneTimeWorkRequest? {
        val uri = observedUri(settings, hasCallLogAccess) ?: return null
        val active = checkNotNull(settings)
        val constraints =
            Constraints.Builder()
                .addContentUriTrigger(uri, true)
                .setTriggerContentUpdateDelay(Duration.ofSeconds(UPDATE_DELAY_SECONDS))
                .setTriggerContentMaxDelay(Duration.ofSeconds(MAX_DELAY_SECONDS))
                .build()
        return OneTimeWorkRequest.Builder(AutomaticLogWorker::class.java)
            .setInputData(AutomaticScheduling.input(active))
            .addTag(AutomaticScheduling.TAG)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.LINEAR, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    fun reconcileAction(
        settings: ActivationControl.Settings?,
        hasCallLogAccess: Boolean,
        existingStates: List<WorkInfo.State>,
    ): TriggerReconcileAction {
        if (settings == null || !settings.enabled || !hasCallLogAccess) {
            return TriggerReconcileAction.CANCEL
        }
        val activeExists = existingStates.any {
            it == WorkInfo.State.ENQUEUED || it == WorkInfo.State.RUNNING
        }
        return if (activeExists) {
            TriggerReconcileAction.KEEP
        } else {
            TriggerReconcileAction.ENQUEUE_REPLACE
        }
    }
}
