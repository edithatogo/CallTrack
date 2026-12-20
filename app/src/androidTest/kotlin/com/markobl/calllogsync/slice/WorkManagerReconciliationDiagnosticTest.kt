// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.annotation.SuppressLint
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.WorkInfo
import androidx.work.impl.WorkDatabase
import androidx.work.impl.WorkManagerImpl
import androidx.work.impl.background.systemjob.SystemJobScheduler
import androidx.work.impl.background.systemjob.SystemJobService
import androidx.work.impl.model.SystemIdInfo
import androidx.work.impl.model.WorkSpec
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Test-only direct invocation of the released WorkManager 2.12.0 reconciliation. All database rows
 * belong to a separate in-memory database. Requires a fresh, job-owned emulator, empty namespace
 * and explicit opt-in.
 */
@SuppressLint("RestrictedApi")
class WorkManagerReconciliationDiagnosticTest {
    @Test
    fun intactContentJobControl() {
        exercise(null)
    }

    @Test
    fun retainedTerminalMappingDoesNotResetValidContentJob() {
        exercise(WorkInfo.State.SUCCEEDED)
    }

    @Test
    fun missingUnfinishedJobResetsOnlyMissingWork() {
        exercise(WorkInfo.State.ENQUEUED)
    }

    private fun exercise(missingState: WorkInfo.State?) {
        val context = diagnosticContext()
        awaitStartupReconciliation(context)
        val scheduler =
            checkNotNull(context.getSystemService(JobScheduler::class.java)).forNamespace(NAMESPACE)
        check(scheduler.allPendingJobs.isEmpty()) { "Refuse a nonempty WorkManager namespace" }
        val configuration = Configuration.Builder().build()
        val db = WorkDatabase.create(context, Executor { it.run() }, configuration.clock, true)
        val active = UUID.randomUUID().toString()
        val missing = UUID.randomUUID().toString()
        var attempted = false
        try {
            insertFixtures(db, active, missing, missingState)
            attempted = true
            assertEquals(
                JobScheduler.RESULT_SUCCESS,
                scheduler.schedule(contentJob(context, active)),
            )
            assertEquals(listOf(ACTIVE_JOB_ID), scheduler.allPendingJobs.map { it.id })
            assertEquals(ACTIVE_TIMESTAMP, stored(db, active).scheduleRequestedAt)
            if (missingState != null) {
                assertEquals(MISSING_TIMESTAMP, stored(db, missing).scheduleRequestedAt)
            }

            // The released 2.12.0 binary exposes the two-argument method.
            val reconciled = SystemJobScheduler.reconcileJobs(context, db)
            val after = stored(db, active)
            val retained = if (missingState == null) null else stored(db, missing)
            recordMeasurement(missingState, reconciled, after, retained, scheduler.allPendingJobs)
            assertOutcome(db, scheduler, active, missing, missingState, reconciled)
        } finally {
            try {
                if (attempted) {
                    scheduler.cancel(ACTIVE_JOB_ID)
                }
                check(scheduler.allPendingJobs.isEmpty()) {
                    "Synthetic namespace cleanup not verified"
                }
            } finally {
                db.close()
            }
        }
    }

    private fun awaitStartupReconciliation(context: Context) {
        // Startup reconciles the same namespace against the app database. It can cancel
        // an unknown job backed by our in-memory database. Queue behind it before seeding.
        val startup = CountDownLatch(1)
        WorkManagerImpl.getInstance(context).workTaskExecutor.executeOnTaskThread {
            startup.countDown()
        }
        assertTrue(
            "WorkManager startup reconciliation did not finish",
            startup.await(STARTUP_TIMEOUT_SECONDS, TimeUnit.SECONDS),
        )
    }

    private fun diagnosticContext(): Context {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        check(
            InstrumentationRegistry.getArguments()
                .getString("workManagerReconciliationDiagnostic") == "true",
        )
        check(Build.HARDWARE == "ranchu" && Build.VERSION.SDK_INT == 37)
        val context = instrumentation.targetContext
        check(context.packageName == "org.calltrack.community.dev")
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.READ_CALL_LOG),
        )
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.WRITE_CALENDAR),
        )
        return context
    }

    private fun insertFixtures(
        db: WorkDatabase,
        active: String,
        missing: String,
        missingState: WorkInfo.State?,
    ) {
        val activeSpec =
            WorkSpec(active, NEVER_RUN_WORKER).apply {
                constraints = Constraints.Builder().addContentUriTrigger(FIXTURE_URI, false).build()
                scheduleRequestedAt = ACTIVE_TIMESTAMP
            }
        db.workSpecDao().insertWorkSpec(activeSpec)
        db.systemIdInfoDao().insertSystemIdInfo(SystemIdInfo(active, 0, ACTIVE_JOB_ID))
        if (missingState != null) {
            val missingSpec =
                WorkSpec(missing, NEVER_RUN_WORKER).apply {
                    state = missingState
                    scheduleRequestedAt = MISSING_TIMESTAMP
                }
            db.workSpecDao().insertWorkSpec(missingSpec)
            db.systemIdInfoDao().insertSystemIdInfo(SystemIdInfo(missing, 0, ABSENT_JOB_ID))
        }
    }

    private fun contentJob(context: Context, active: String): JobInfo {
        val extras =
            PersistableBundle().apply {
                putString("EXTRA_WORK_SPEC_ID", active)
                putInt("EXTRA_WORK_SPEC_GENERATION", 0)
            }
        return JobInfo.Builder(ACTIVE_JOB_ID, ComponentName(context, SystemJobService::class.java))
            .setExtras(extras)
            .setPersisted(false)
            .addTriggerContentUri(JobInfo.TriggerContentUri(FIXTURE_URI, 0))
            .setTriggerContentUpdateDelay(1000L)
            .setTriggerContentMaxDelay(5000L)
            .build()
    }

    private fun stored(db: WorkDatabase, id: String): WorkSpec =
        checkNotNull(db.workSpecDao().getWorkSpec(id))

    private fun recordMeasurement(
        state: WorkInfo.State?,
        reconciled: Boolean,
        active: WorkSpec,
        missing: WorkSpec?,
        pending: List<JobInfo>,
    ) {
        val jobIds = pending.map { it.id }
        val evidence =
            Bundle().apply {
                putString(
                    "stream",
                    "\nWM_RECONCILE state=$state reconciled=$reconciled " +
                        "activeSchedule=${active.scheduleRequestedAt} " +
                        "missingSchedule=${missing?.scheduleRequestedAt} jobs=$jobIds\n",
                )
            }
        InstrumentationRegistry.getInstrumentation().sendStatus(2, evidence)
    }

    private fun assertOutcome(
        db: WorkDatabase,
        scheduler: JobScheduler,
        active: String,
        missing: String,
        missingState: WorkInfo.State?,
        reconciled: Boolean,
    ) {
        val after = stored(db, active)
        val pending = scheduler.allPendingJobs
        assertEquals(WorkInfo.State.ENQUEUED, after.state)
        assertEquals(listOf(ACTIVE_JOB_ID), pending.map { it.id })
        assertEquals(active, pending.single().extras.getString("EXTRA_WORK_SPEC_ID"))
        if (missingState != null) {
            assertEquals(missingState, stored(db, missing).state)
            assertEquals(ABSENT_JOB_ID, db.systemIdInfoDao().getSystemIdInfo(missing, 0)?.systemId)
        }
        if (missingState == WorkInfo.State.ENQUEUED) {
            assertTrue("Missing unfinished work must be detected", reconciled)
            assertEquals(
                WorkSpec.SCHEDULE_NOT_REQUESTED_YET,
                stored(db, missing).scheduleRequestedAt,
            )
        }
        assertEquals(
            "Valid content job must retain its schedule timestamp",
            ACTIVE_TIMESTAMP,
            after.scheduleRequestedAt,
        )
        if (missingState != WorkInfo.State.ENQUEUED) {
            assertFalse("No unfinished job is missing", reconciled)
        }
    }

    companion object {
        private const val NAMESPACE = "androidx.work.systemjobscheduler"
        private const val NEVER_RUN_WORKER = "org.calltrack.frontier.fixture.NeverRun"
        private const val STARTUP_TIMEOUT_SECONDS = 30L
        private const val ACTIVE_JOB_ID = 90731
        private const val ABSENT_JOB_ID = 90732
        private const val ACTIVE_TIMESTAMP = 2000L
        private const val MISSING_TIMESTAMP = 1000L
        private val FIXTURE_URI =
            Uri.parse("content://org.calltrack.frontier.reconciliation.fixture/untouched")
    }
}
