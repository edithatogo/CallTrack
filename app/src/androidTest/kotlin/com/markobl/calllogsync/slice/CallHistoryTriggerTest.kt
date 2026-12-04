// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.app.job.JobScheduler
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.CallLog.Calls
import androidx.work.Constraints
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.time.Duration
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallHistoryTriggerTest {
    @Test
    fun callLogProviderWakesRearmedWorkForPhoneAndUnifiedChanges() = runBlocking {
        check(Build.HARDWARE == "ranchu")
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val account = fixture.account()
        val manager = WorkManager.getInstance(context)
        val jobs = checkNotNull(context.getSystemService(JobScheduler::class.java))
        assertEquals(
            PackageManager.PERMISSION_GRANTED,
            context.checkSelfPermission(Manifest.permission.READ_CALL_LOG),
        )
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.WRITE_CALL_LOG),
        )
        assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
        try {
            observeChange(context, manager, jobs, account, unified = false)
            observeChange(context, manager, jobs, account, unified = true)
            assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
        } finally {
            FixtureCallLog.asShell {
                val where = "${Calls.PHONE_ACCOUNT_ID}=?"
                val args = arrayOf(account)
                context.contentResolver.delete(Calls.CONTENT_URI_WITH_VOIP_CALLS, where, args)
                context.contentResolver
                    .query(
                        Calls.CONTENT_URI_WITH_VOIP_CALLS,
                        arrayOf(Calls._ID),
                        where,
                        args,
                        null,
                    )
                    .use {
                        assertEquals(0, checkNotNull(it).count)
                    }
            }
        }
    }

    private suspend fun observeChange(
        context: Context,
        manager: WorkManager,
        jobs: JobScheduler,
        account: String,
        unified: Boolean,
    ) {
        val uri = if (unified) Calls.CONTENT_URI_WITH_VOIP_CALLS else Calls.CONTENT_URI
        val constraints =
            Constraints.Builder()
                .addContentUriTrigger(uri, true)
                .setTriggerContentUpdateDelay(Duration.ofSeconds(1))
                .setTriggerContentMaxDelay(Duration.ofSeconds(5))
                .build()
        val request =
            OneTimeWorkRequestBuilder<CallHistoryTriggerProbe>()
                .setConstraints(
                    constraints,
                )
                .build()
        try {
            manager.enqueue(request).result.get(10, TimeUnit.SECONDS)
            withTimeout(10_000) {
                while (
                    jobs.pendingJobsInAllNamespaces.values.flatten().none { job ->
                        job.triggerContentUris?.any { it.uri == uri } == true
                    }
                ) {
                    delay(100)
                }
            }
            assertEquals(
                WorkInfo.State.ENQUEUED,
                manager.getWorkInfoById(request.id).get(10, TimeUnit.SECONDS)?.state,
            )
            insertFixture(context, account, unified)
            val result =
                withTimeout(30_000) {
                    manager
                        .getWorkInfoByIdFlow(
                            request.id,
                        )
                        .filterNotNull()
                        .first { it.state.isFinished }
                }
            assertEquals(WorkInfo.State.SUCCEEDED, result.state)
            assertTrue(
                "WorkManager omitted the CallLog authority",
                result.outputData.getBoolean("observed", false),
            )
        } finally {
            manager.cancelWorkById(request.id).result.get(10, TimeUnit.SECONDS)
        }
    }

    private fun insertFixture(context: Context, account: String, unified: Boolean) {
        FixtureCallLog.asShell {
            val values =
                ContentValues().apply {
                    put(Calls.PHONE_ACCOUNT_ID, account)
                    put(Calls.NUMBER, "5550100")
                    put(Calls.DATE, System.currentTimeMillis())
                    put(Calls.TYPE, Calls.OUTGOING_TYPE)
                    put(Calls.DURATION, 2L)
                    put(Calls.NUMBER_PRESENTATION, Calls.PRESENTATION_ALLOWED)
                    if (unified) {
                        put(Calls.UUID, UUID.randomUUID().toString())
                        put(Calls.PHONE_ACCOUNT_COMPONENT_NAME, "org.calltrack.fixture/.Calls")
                    }
                }
            checkNotNull(FixtureCallLog.insert(context, values))
        }
    }
}
