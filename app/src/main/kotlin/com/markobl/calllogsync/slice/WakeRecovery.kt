// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import java.util.concurrent.atomic.AtomicInteger

private const val SETTLE_SECONDS = 30L
private const val BUSY_SECONDS = 60L

internal object WakeRecovery {
    private val pauses = AtomicInteger()

    fun permitted() = pauses.get() == 0

    fun pausing(block: () -> Unit) {
        pauses.incrementAndGet()
        try {
            block()
        } finally {
            pauses.decrementAndGet()
        }
    }

    fun shouldQueue(settings: ActivationControl.Settings?, access: Boolean) =
        permitted() && settings?.enabled == true && access

    fun name(settings: ActivationControl.Settings) =
        "calltrack.automatic.late.${settings.generation}"

    // A subscription hint affects only the delay. The provider determines attribution.
    private fun delay(context: Context, subscription: Int): Long {
        if (
            !SubscriptionManager.isValidSubscriptionId(subscription) ||
                context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) !=
                    PackageManager.PERMISSION_GRANTED
        ) {
            return SETTLE_SECONDS
        }
        return try {
            val state =
                context
                    .getSystemService(TelephonyManager::class.java)
                    ?.createForSubscriptionId(subscription)
                    ?.callStateForSubscription
            if (state == null || state == TelephonyManager.CALL_STATE_IDLE) {
                SETTLE_SECONDS
            } else {
                BUSY_SECONDS
            }
        } catch (_: RuntimeException) {
            SETTLE_SECONDS
        }
    }

    fun enqueue(context: Context, subscription: Int, deadline: Long) {
        AutomaticScheduling.remainingBudget(deadline)
        val settings = AndroidActivationStore(context).get() ?: return
        val access =
            context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) ==
                PackageManager.PERMISSION_GRANTED
        if (!shouldQueue(settings, access)) return
        val request = AutomaticScheduling.prompt(settings, delay(context, subscription))
        AutomaticScheduling.remainingBudget(deadline)
        val result =
            WorkManager.getInstance(context)
                .enqueueUniqueWork(name(settings), ExistingWorkPolicy.KEEP, request)
                .result
        AutomaticScheduling.awaitCommitted(arrayOf(result), deadline)
    }
}
