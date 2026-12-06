// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.job.JobParameters
import android.app.job.JobService
import android.os.Build
import android.provider.CallLog.Calls
import java.util.UUID

/** Debug-only native comparator. It never reads calls, writes calendars or rearms work. */
class NativeCallHistoryTriggerProbe : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        if (Build.HARDWARE != "ranchu" || Build.VERSION.SDK_INT != 37 || params.jobId != NATIVE_DIAGNOSTIC_JOB_ID) return false
        val token = params.extras.getString("token") ?: return false
        val probe = params.extras.getString("probe") ?: return false
        if (!token.matches(Regex("[a-f0-9]{32}"))) return false
        if (runCatching { UUID.fromString(probe).toString() }.getOrNull() != probe) return false
        if (cacheDir.resolve("trigger-probe-$token").takeIf { it.isFile }?.readText() != probe) return false
        val observed = Calls.CONTENT_URI.authority in params.triggeredContentAuthorities.orEmpty()
        cacheDir.resolve("native-trigger-result-$token").writeText("$probe:$observed")
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}
