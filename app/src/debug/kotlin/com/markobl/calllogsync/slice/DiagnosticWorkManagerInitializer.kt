// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import androidx.startup.Initializer
import androidx.work.Configuration
import androidx.work.WorkManager

internal const val NATIVE_DIAGNOSTIC_JOB_ID = Int.MAX_VALUE

/** Keep eager App Startup initialization in both diagnostic arms; reserve just the last job ID. */
class DiagnosticWorkManagerInitializer : Initializer<WorkManager> {
    override fun create(context: Context): WorkManager {
        WorkManager.initialize(
            context,
            Configuration.Builder()
                .setJobSchedulerJobIdRange(0, NATIVE_DIAGNOSTIC_JOB_ID - 1)
                .build(),
        )
        return WorkManager.getInstance(context)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}
