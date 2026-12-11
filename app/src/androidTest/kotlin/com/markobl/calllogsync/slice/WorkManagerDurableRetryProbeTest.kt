// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.annotation.SuppressLint
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.app.job.JobWorkItem
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Constraints
import androidx.work.impl.WorkManagerImpl
import androidx.work.impl.background.systemjob.SystemJobScheduler
import androidx.work.impl.background.systemjob.SystemJobService
import androidx.work.impl.model.SystemIdInfo
import androidx.work.impl.model.WorkSpec
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic, opt-in fixture for a disposable Android 17 emulator only. */
@SuppressLint("RestrictedApi")
class WorkManagerDurableRetryProbeTest {
    @Test
    fun prepare() {
        val context = context()
        val manager = WorkManagerImpl.getInstance(context)
        val ready = CountDownLatch(1)
        manager.workTaskExecutor.executeOnTaskThread { ready.countDown() }
        check(ready.await(20, TimeUnit.SECONDS))
        val db = manager.workDatabase
        val scheduler = checkNotNull(context.getSystemService(JobScheduler::class.java))
        val workScheduler = scheduler.forNamespace(WORK_NAMESPACE)
        val retryScheduler = scheduler.forNamespace(RETRY_NAMESPACE)
        check(db.systemIdInfoDao().getWorkSpecIds().isEmpty())
        check(workScheduler.allPendingJobs.isEmpty())
        check(retryScheduler.allPendingJobs.isEmpty())

        val active =
            WorkSpec(ACTIVE_ID, NEVER_RUN_WORKER).apply {
                constraints = Constraints.Builder().addContentUriTrigger(FIXTURE_URI, false).build()
                scheduleRequestedAt = 2000L
            }
        val missing =
            WorkSpec(MISSING_ID, NEVER_RUN_WORKER).apply {
                lastEnqueueTime = System.currentTimeMillis()
                initialDelay = TimeUnit.DAYS.toMillis(365)
                scheduleRequestedAt = 1000L
            }
        db.workSpecDao().insertWorkSpec(active)
        db.workSpecDao().insertWorkSpec(missing)
        db.systemIdInfoDao().insertSystemIdInfo(SystemIdInfo(ACTIVE_ID, 0, ACTIVE_JOB))
        db.systemIdInfoDao().insertSystemIdInfo(SystemIdInfo(MISSING_ID, 0, MISSING_JOB))
        val extras =
            PersistableBundle().apply {
                putString("EXTRA_WORK_SPEC_ID", ACTIVE_ID)
                putInt("EXTRA_WORK_SPEC_GENERATION", 0)
            }
        val activeJob =
            JobInfo.Builder(ACTIVE_JOB, ComponentName(context, SystemJobService::class.java))
                .setExtras(extras)
                .addTriggerContentUri(JobInfo.TriggerContentUri(FIXTURE_URI, 0))
                .build()
        assertEquals(JobScheduler.RESULT_SUCCESS, workScheduler.schedule(activeJob))
        SystemJobScheduler.reconcileJobs(FailingInventoryContext(context, scheduler), db)
        val retry = retryScheduler.getPendingJob(0)
        assertNotNull(retry)
        assertTrue(checkNotNull(retry).isPersisted)
        assertEquals(60_000L, checkNotNull(retry).maxExecutionDelayMillis)
        assertEquals(
            2000L,
            checkNotNull(db.workSpecDao().getWorkSpec(ACTIVE_ID)).scheduleRequestedAt,
        )
        assertEquals(
            1000L,
            checkNotNull(db.workSpecDao().getWorkSpec(MISSING_ID)).scheduleRequestedAt,
        )
        if (InstrumentationRegistry.getArguments().getString("holdForProcessKill") == "true") {
            context.cacheDir.resolve("durable-retry-ready").writeText("ready")
            check(!CountDownLatch(1).await(45, TimeUnit.SECONDS))
            error("Host did not terminate the prepared fixture")
        }
    }

    private fun context(): Context {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        check(InstrumentationRegistry.getArguments().getString("durableRetryDiagnostic") == "true")
        check(Build.HARDWARE == "ranchu" && Build.VERSION.SDK_INT == 37)
        val context = instrumentation.targetContext
        check(context.packageName == "org.calltrack.community.dev")
        check(
            context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) ==
                PackageManager.PERMISSION_DENIED,
        )
        check(
            context.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) ==
                PackageManager.PERMISSION_DENIED,
        )
        return context
    }

    private class FailingInventoryContext(context: Context, scheduler: JobScheduler) :
        ContextWrapper(context) {
        private val wrapper = SwitchingScheduler(scheduler)

        override fun getSystemService(name: String): Any? =
            if (name == Context.JOB_SCHEDULER_SERVICE) wrapper else super.getSystemService(name)
    }

    private class SwitchingScheduler(private val real: JobScheduler) : JobScheduler() {
        override fun forNamespace(namespace: String): JobScheduler =
            if (namespace == WORK_NAMESPACE) {
                FailedInventoryScheduler(real.forNamespace(namespace))
            } else {
                real.forNamespace(namespace)
            }

        override fun schedule(job: JobInfo): Int = real.schedule(job)

        override fun enqueue(job: JobInfo, work: JobWorkItem): Int = real.enqueue(job, work)

        override fun cancel(jobId: Int) = real.cancel(jobId)

        override fun cancelAll() = real.cancelAll()

        override fun getAllPendingJobs(): List<JobInfo> = real.allPendingJobs

        override fun getPendingJob(jobId: Int): JobInfo? = real.getPendingJob(jobId)
    }

    private class FailedInventoryScheduler(private val real: JobScheduler) : JobScheduler() {
        override fun schedule(job: JobInfo): Int = real.schedule(job)

        override fun enqueue(job: JobInfo, work: JobWorkItem): Int = real.enqueue(job, work)

        override fun cancel(jobId: Int) = real.cancel(jobId)

        override fun cancelAll() = real.cancelAll()

        override fun getAllPendingJobs(): List<JobInfo> =
            throw IllegalStateException("synthetic failure")

        override fun getPendingJob(jobId: Int): JobInfo? = real.getPendingJob(jobId)
    }

    companion object {
        private const val WORK_NAMESPACE = "androidx.work.systemjobscheduler"
        private const val RETRY_NAMESPACE = "androidx.work.reconciliation"
        private const val ACTIVE_ID = "9a5e3162-7bf2-4ce1-9c4e-c47f66c74611"
        private const val MISSING_ID = "9a5e3162-7bf2-4ce1-9c4e-c47f66c74612"
        private const val NEVER_RUN_WORKER = "org.calltrack.frontier.fixture.NeverRun"
        private const val ACTIVE_JOB = 90731
        private const val MISSING_JOB = 90732
        private val FIXTURE_URI =
            Uri.parse("content://org.calltrack.frontier.reconciliation.fixture/untouched")
    }
}
