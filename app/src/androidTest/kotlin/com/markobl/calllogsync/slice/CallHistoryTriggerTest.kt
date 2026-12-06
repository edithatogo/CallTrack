// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PersistableBundle
import android.provider.CallLog.Calls
import androidx.startup.AppInitializer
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
        assertTrue(AppInitializer.getInstance(context).isEagerlyInitialized(DiagnosticWorkManagerInitializer::class.java))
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
            cleanup(context, account)
        }
    }

    @Test
    fun prepareCallLogTriggerForProcessDeath() = runBlocking {
        check(Build.HARDWARE == "ranchu" && Build.VERSION.SDK_INT == 37)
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
        val file = probeFile(context, account)
        check(!file.exists())
        assertFalse("Unexpected existing call-log trigger", isRegistered(jobs, Calls.CONTENT_URI))
        val request =
            OneTimeWorkRequestBuilder<CallHistoryTriggerProbe>()
                .setConstraints(constraints(false))
                .build()
        try {
            manager.enqueue(request).result.get(10, TimeUnit.SECONDS)
            awaitRegistration(jobs, Calls.CONTENT_URI)
            assertTrue(jobs.pendingJobsInAllNamespaces.values.flatten().none { it.id == NATIVE_DIAGNOSTIC_JOB_ID })
            assertEquals(
                WorkInfo.State.ENQUEUED,
                manager.getWorkInfoById(request.id).get(10, TimeUnit.SECONDS)?.state,
            )
            file.writeText(request.id.toString())
        } catch (failure: Throwable) {
            manager.cancelWorkById(request.id).result.get(10, TimeUnit.SECONDS)
            file.delete()
            throw failure
        }
    }

    @Test
    fun verifyCallLogTriggerAfterProcessDeath() = runBlocking {
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val file = probeFile(context, fixture.account())
        val manager = WorkManager.getInstance(context)
        val id = UUID.fromString(file.readText())
        try {
            val result =
                withTimeout(30_000) {
                    manager.getWorkInfoByIdFlow(id).filterNotNull().first { it.state.isFinished }
                }
            assertEquals(WorkInfo.State.SUCCEEDED, result.state)
            assertTrue(
                "WorkManager omitted the CallLog authority",
                result.outputData.getBoolean("observed", false),
            )
            assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
        } finally {
            manager.cancelWorkById(id).result.get(10, TimeUnit.SECONDS)
            check(file.delete())
        }
    }

    @Test
    fun cleanupCallLogProcessDeathProbe() {
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val file = probeFile(context, fixture.account())
        try {
            if (file.isFile) {
                val id = UUID.fromString(file.readText())
                WorkManager.getInstance(context).cancelWorkById(id).result.get(10, TimeUnit.SECONDS)
                check(file.delete())
            }
        } finally {
            cleanup(context, fixture.account())
        }
    }

    @Test
    fun prepareNativeTriggerForProcessDeath() {
        check(Build.HARDWARE == "ranchu" && Build.VERSION.SDK_INT == 37)
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val account = fixture.account()
        val token = account.substringAfterLast('.')
        val file = probeFile(context, account)
        val result = context.cacheDir.resolve("native-trigger-result-$token")
        val jobs = nativeJobs(context)
        assertEquals("calltrack.trigger.diagnostic", jobs.namespace)
        assertEquals(
            PackageManager.PERMISSION_GRANTED,
            context.checkSelfPermission(Manifest.permission.READ_CALL_LOG),
        )
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.WRITE_CALL_LOG),
        )
        assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
        check(!file.exists() && !result.exists() && jobs.allPendingJobs.isEmpty())
        val id = UUID.randomUUID().toString()
        val extras =
            PersistableBundle().apply {
                putString("token", token)
                putString("probe", id)
            }
        val job =
            JobInfo.Builder(NATIVE_DIAGNOSTIC_JOB_ID, ComponentName(context, NativeCallHistoryTriggerProbe::class.java))
                .setExtras(extras)
                .addTriggerContentUri(
                    JobInfo.TriggerContentUri(
                        Calls.CONTENT_URI,
                        JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS,
                    ),
                )
                .setTriggerContentUpdateDelay(1000)
                .setTriggerContentMaxDelay(5000)
                .build()
        try {
            file.writeText(id)
            assertEquals(JobScheduler.RESULT_SUCCESS, jobs.schedule(job))
            val pending = checkNotNull(jobs.getPendingJob(NATIVE_DIAGNOSTIC_JOB_ID))
            assertEquals(job.service, pending.service)
            assertTrue(
                checkNotNull(context.getSystemService(JobScheduler::class.java))
                    .pendingJobsInAllNamespaces
                    .filterKeys { it != jobs.namespace }
                    .values.flatten().none { it.id == NATIVE_DIAGNOSTIC_JOB_ID },
            )
            assertEquals(id, pending.extras.getString("probe"))
            assertEquals(Calls.CONTENT_URI, checkNotNull(pending.triggerContentUris).single().uri)
            assertFalse(result.exists())
        } catch (failure: Throwable) {
            jobs.cancel(NATIVE_DIAGNOSTIC_JOB_ID)
            file.delete()
            result.delete()
            throw failure
        }
    }

    @Test
    fun verifyNativeTriggerAfterProcessDeath() {
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val account = fixture.account()
        val id = probeFile(context, account).readText()
        val result = context.cacheDir.resolve("native-trigger-result-" + account.substringAfterLast('.'))
        assertEquals("$id:true", result.readText())
        assertTrue(nativeJobs(context).allPendingJobs.isEmpty())
        assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
    }

    @Test
    fun cleanupNativeProcessDeathProbe() {
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val account = fixture.account()
        val jobs = nativeJobs(context)
        try {
            jobs.cancel(NATIVE_DIAGNOSTIC_JOB_ID)
            assertTrue(jobs.allPendingJobs.isEmpty())
            for (file in listOf(
                probeFile(context, account),
                context.cacheDir.resolve("native-trigger-result-" + account.substringAfterLast('.')),
            )) {
                check(!file.exists() || file.delete())
            }
        } finally {
            cleanup(context, account)
        }
    }

    private fun nativeJobs(context: Context): JobScheduler =
        checkNotNull(context.getSystemService(JobScheduler::class.java))
            .forNamespace("calltrack.trigger.diagnostic")

    private suspend fun observeChange(
        context: Context,
        manager: WorkManager,
        jobs: JobScheduler,
        account: String,
        unified: Boolean,
    ) {
        val uri = if (unified) Calls.CONTENT_URI_WITH_VOIP_CALLS else Calls.CONTENT_URI
        val request =
            OneTimeWorkRequestBuilder<CallHistoryTriggerProbe>()
                .setConstraints(
                    constraints(unified),
                )
                .build()
        try {
            manager.enqueue(request).result.get(10, TimeUnit.SECONDS)
            awaitRegistration(jobs, uri)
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

    private fun constraints(unified: Boolean): Constraints =
        Constraints.Builder()
            .addContentUriTrigger(
                if (unified) Calls.CONTENT_URI_WITH_VOIP_CALLS else Calls.CONTENT_URI,
                true,
            )
            .setTriggerContentUpdateDelay(Duration.ofSeconds(1))
            .setTriggerContentMaxDelay(Duration.ofSeconds(5))
            .build()

    private fun isRegistered(jobs: JobScheduler, uri: android.net.Uri): Boolean =
        jobs.pendingJobsInAllNamespaces.values.flatten().any { job ->
            job.triggerContentUris?.any { it.uri == uri } == true
        }

    private suspend fun awaitRegistration(jobs: JobScheduler, uri: android.net.Uri) {
        withTimeout(10_000) { while (!isRegistered(jobs, uri)) delay(100) }
    }

    private fun probeFile(context: Context, account: String) =
        context.cacheDir.resolve("trigger-probe-" + account.substringAfterLast('.'))

    private fun cleanup(context: Context, account: String) {
        FixtureCallLog.asShell {
            val where = "${Calls.PHONE_ACCOUNT_ID}=?"
            val args = arrayOf(account)
            context.contentResolver.delete(Calls.CONTENT_URI_WITH_VOIP_CALLS, where, args)
            context.contentResolver
                .query(Calls.CONTENT_URI_WITH_VOIP_CALLS, arrayOf(Calls._ID), where, args, null)
                .use { assertEquals(0, checkNotNull(it).count) }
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
