// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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
    fun restartProcessAndTriggerCallLogProbe() = runBlocking {
        check(Build.HARDWARE == "ranchu" && Build.VERSION.SDK_INT == 37)
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val account = fixture.account()
        val jobs = checkNotNull(context.getSystemService(JobScheduler::class.java))
        check(probeFile(context, account).isFile)
        val ui = RenderedUi(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation())
        ui.startActivity(CalendarSliceActivity::class.java)
        try {
            ui.await(
                { ui.find("open_callbacks", true) != null },
                "App did not render before process death",
            )
            val work = probeState(context, account, "awaitWork")
            assertEquals(WorkInfo.State.ENQUEUED.name, checkNotNull(work).getString("state"))
            awaitRegistration(jobs, Calls.CONTENT_URI)
            val workId = probeFile(context, account).readText()
            val beforeDeath = describeJob(jobs, workId)
            val original = checkNotNull(mainProcess(context))
            assertNotEquals(
                "Driver must use a separate process",
                android.os.Process.myPid(),
                original.pid,
            )
            assertTrue(ui.automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME))
            ui.await(
                {
                    val process = mainProcess(context)
                    process?.pid == original.pid &&
                        process.importance >=
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED
                },
                "App process did not become eligible for background death",
            )
            android.os.Process.killProcess(original.pid)
            ui.await({ mainProcess(context) == null }, "App process survived the background kill")
            awaitRegistration(jobs, Calls.CONTENT_URI)
            assertNull("App restarted before the provider change", mainProcess(context))
            insertFixture(context, account, unified = false)
            ui.await(
                { mainProcess(context)?.pid?.let { it != original.pid } == true },
                "Call-log change did not restart the app process",
            )
            val afterRestart = describeJob(jobs, workId)
            val exitReason = describeExit(context, original.pid)
            android.util.Log.i(
                "CallTrackProbe",
                "before=$beforeDeath; restarted=$afterRestart; exit=$exitReason",
            )
            assertProbeCompleted(
                context,
                account,
                jobs,
                workId,
                "before=$beforeDeath; restarted=$afterRestart; exit=$exitReason",
            )
        } finally {
            cleanup(context, account)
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

    private fun assertProbeCompleted(
        context: Context,
        account: String,
        jobs: JobScheduler,
        workId: String,
        diagnostics: String,
    ) {
        val completed = checkNotNull(probeState(context, account, "awaitCompletion"))
        val registered = isRegistered(jobs, Calls.CONTENT_URI)
        val after = describeJob(jobs, workId)
        android.util.Log.i("CallTrackProbe", "after=$after; state=${completed.getString("state")}")
        assertEquals(
            "Triggered work did not finish; matching jobs=$registered; $diagnostics; after=$after",
            WorkInfo.State.SUCCEEDED.name,
            completed.getString("state"),
        )
        assertTrue("WorkManager omitted the CallLog authority", completed.getBoolean("observed"))
    }

    private fun describeJob(jobs: JobScheduler, workId: String): String = runCatching {
        jobs.pendingJobsInAllNamespaces.entries
            .flatMap { (namespace, entries) ->
                val scheduler = if (namespace == null) jobs else jobs.forNamespace(namespace)
                entries
                    .filter { it.extras.getString("EXTRA_WORK_SPEC_ID") == workId }
                    .map { job ->
                        val reasons = scheduler.getPendingJobReasons(job.id).joinToString()
                        val stats = scheduler.getPendingJobReasonStats(job.id)
                        "namespace=$namespace,id=${job.id},reasons=[$reasons],stats=$stats"
                    }
            }
            .joinToString(prefix = "[", postfix = "]")
    }
        .getOrElse { "unavailable:${it.javaClass.simpleName}" }

    private fun describeExit(context: Context, pid: Int): String = runCatching {
        checkNotNull(context.getSystemService(ActivityManager::class.java))
            .getHistoricalProcessExitReasons(context.packageName, pid, 1)
            .joinToString { "reason=${it.reason},status=${it.status}" }
    }
        .getOrElse { "unavailable:${it.javaClass.simpleName}" }

    private suspend fun awaitRegistration(jobs: JobScheduler, uri: android.net.Uri) {
        withTimeout(10_000) { while (!isRegistered(jobs, uri)) delay(100) }
    }

    private fun probeFile(context: Context, account: String) =
        context.cacheDir.resolve("trigger-probe-" + account.substringAfterLast('.'))

    private fun probeState(context: Context, account: String, method: String) =
        context.contentResolver.call(
            android.net.Uri.parse("content://${context.packageName}.workmanager.fixture"),
            method,
            probeFile(context, account).readText(),
            null,
        )

    private fun mainProcess(context: Context): ActivityManager.RunningAppProcessInfo? =
        context.getSystemService(ActivityManager::class.java)?.runningAppProcesses?.firstOrNull {
            it.processName == context.packageName
        }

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
