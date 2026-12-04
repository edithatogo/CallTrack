// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import android.provider.CallLog.Calls
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf

/** Qualification only. This worker records an Android trigger without reading or writing calls. */
class CallHistoryTriggerProbe(context: Context, parameters: WorkerParameters) :
    Worker(context, parameters) {
    override fun doWork(): Result =
        Result.success(
            workDataOf("observed" to (Calls.CONTENT_URI.authority in triggeredContentAuthorities)),
        )
}
