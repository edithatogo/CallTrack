// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

internal enum class TriggerReconcileOutcome {
    CANCELLED,
    KEPT,
    REARMED,
    REARMED_WITH_CATCH_UP,
    FAILED_FALLBACK_REQUIRED,
}

internal interface CallHistoryTriggerScheduler {
    fun states(uniqueName: String): List<WorkInfo.State>

    fun enqueue(uniqueName: String, policy: ExistingWorkPolicy, request: OneTimeWorkRequest)

    fun cancel(uniqueName: String)
}

internal class WorkManagerCallHistoryTriggerScheduler(private val context: Context) :
    CallHistoryTriggerScheduler {
    override fun states(uniqueName: String): List<WorkInfo.State> =
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork(uniqueName)
            .get(WORK_QUERY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .map { it.state }

    override fun enqueue(
        uniqueName: String,
        policy: ExistingWorkPolicy,
        request: OneTimeWorkRequest,
    ) {
        WorkManager.getInstance(context)
            .enqueueUniqueWork(uniqueName, policy, request)
            .result
            .get(WORK_QUERY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    override fun cancel(uniqueName: String) {
        WorkManager.getInstance(context)
            .cancelUniqueWork(uniqueName)
            .result
            .get(WORK_QUERY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    }

    private companion object {
        const val WORK_QUERY_TIMEOUT_SECONDS = 10L
    }
}

/**
 * Generation-bound trigger coordinator that never prunes unrelated work history. When a prior
 * trigger was cancelled or finished across process recovery, schedules a bounded catch-up callback
 * alongside rearming so a dropped content-URI signal is not lost.
 */
internal class CallHistoryTriggerCoordinator(
    private val scheduler: CallHistoryTriggerScheduler,
    private val triggerCatchUp: (ActivationControl.Settings) -> Unit = {},
) {
    fun reconcile(
        settings: ActivationControl.Settings?,
        hasCallLogAccess: Boolean,
        previousGeneration: Long? = null,
    ): TriggerReconcileOutcome =
        try {
            cancelStaleGeneration(settings, previousGeneration)
            reconcileActive(settings, hasCallLogAccess)
        } catch (_: RuntimeException) {
            if (settings != null && settings.enabled && hasCallLogAccess) {
                ignoreFailure { triggerCatchUp(settings) }
            }
            TriggerReconcileOutcome.FAILED_FALLBACK_REQUIRED
        }

    fun rearmAfterDelivery(
        settings: ActivationControl.Settings?,
        hasCallLogAccess: Boolean,
    ): TriggerReconcileOutcome {
        val request = CallHistoryTriggerPolicy.request(settings, hasCallLogAccess)
        if (request == null) {
            settings
                ?.generation
                ?.takeIf { it > 0 }
                ?.let {
                    ignoreFailure { scheduler.cancel(CallHistoryTriggerPolicy.uniqueWorkName(it)) }
                }
            return TriggerReconcileOutcome.CANCELLED
        }
        return try {
            val active = checkNotNull(settings)
            val name = CallHistoryTriggerPolicy.uniqueWorkName(active.generation)
            scheduler.enqueue(name, ExistingWorkPolicy.REPLACE, request)
            TriggerReconcileOutcome.REARMED
        } catch (_: RuntimeException) {
            TriggerReconcileOutcome.FAILED_FALLBACK_REQUIRED
        }
    }

    private fun ignoreFailure(action: () -> Unit) {
        try {
            action()
        } catch (_: RuntimeException) {
            // Periodic recovery remains authoritative when a trigger call fails.
        }
    }

    private fun cancelStaleGeneration(
        settings: ActivationControl.Settings?,
        previousGeneration: Long?,
    ) {
        if (previousGeneration != null && previousGeneration > 0) {
            if (settings == null || settings.generation != previousGeneration) {
                scheduler.cancel(CallHistoryTriggerPolicy.uniqueWorkName(previousGeneration))
            }
        }
    }

    private fun reconcileActive(
        settings: ActivationControl.Settings?,
        hasCallLogAccess: Boolean,
    ): TriggerReconcileOutcome {
        val generation = settings?.generation
        if (settings == null || !settings.enabled || !hasCallLogAccess) {
            if (generation != null && generation > 0) {
                scheduler.cancel(CallHistoryTriggerPolicy.uniqueWorkName(generation))
            }
            return TriggerReconcileOutcome.CANCELLED
        }
        val name = CallHistoryTriggerPolicy.uniqueWorkName(settings.generation)
        val states = scheduler.states(name)
        return when (CallHistoryTriggerPolicy.reconcileAction(settings, hasCallLogAccess, states)) {
            TriggerReconcileAction.CANCEL -> {
                scheduler.cancel(name)
                TriggerReconcileOutcome.CANCELLED
            }

            TriggerReconcileAction.KEEP -> TriggerReconcileOutcome.KEPT

            TriggerReconcileAction.ENQUEUE_REPLACE -> {
                val request = checkNotNull(CallHistoryTriggerPolicy.request(settings, true))
                scheduler.enqueue(name, ExistingWorkPolicy.REPLACE, request)
                if (states.any { it == WorkInfo.State.CANCELLED || it == WorkInfo.State.FAILED }) {
                    triggerCatchUp(settings)
                    TriggerReconcileOutcome.REARMED_WITH_CATCH_UP
                } else {
                    TriggerReconcileOutcome.REARMED
                }
            }
        }
    }
}
