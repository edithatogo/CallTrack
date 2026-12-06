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
import android.os.PersistableBundle
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.WorkInfo
import androidx.work.impl.WorkDatabase
import androidx.work.impl.background.systemjob.SystemJobScheduler
import androidx.work.impl.background.systemjob.SystemJobService
import androidx.work.impl.model.SystemIdInfo
import androidx.work.impl.model.WorkSpec
import java.util.UUID
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Test-only direct invocation of the published WorkManager reconciliation implementation.
 * All database rows are in an isolated in-memory database, never the app WorkManager DB.
 * Requires a fresh, job-owned emulator, empty WorkManager namespace and explicit opt-in.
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
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        check(InstrumentationRegistry.getArguments().getString("workManagerReconciliationDiagnostic") == "true")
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
        val scheduler = checkNotNull(context.getSystemService(JobScheduler::class.java))
            .forNamespace("androidx.work.systemjobscheduler")
        check(scheduler.allPendingJobs.isEmpty()) { "Refuse a nonempty WorkManager namespace" }
        val configuration = Configuration.Builder().setJobSchedulerPersistenceEnabled(false).build()
        val db = WorkDatabase.create(context, Executor { it.run() }, configuration.clock, true)
        val active = UUID.randomUUID().toString()
        val missing = UUID.randomUUID().toString()
        val uri = Uri.parse("content://org.calltrack.frontier.reconciliation.fixture/untouched")
        val activeJobId = 90731
        val absentJobId = 90732
        var scheduled = false
        try {
            val activeSpec =
                WorkSpec(active, "org.calltrack.frontier.fixture.NeverRun").apply {
                    constraints = Constraints.Builder().addContentUriTrigger(uri, false).build()
                    scheduleRequestedAt = 2000L
                }
            db.workSpecDao().insertWorkSpec(activeSpec)
            db.systemIdInfoDao().insertSystemIdInfo(SystemIdInfo(active, 0, activeJobId))
            if (missingState != null) {
                val missingSpec =
                    WorkSpec(missing, "org.calltrack.frontier.fixture.NeverRun").apply {
                        state = missingState
                        scheduleRequestedAt = 1000L
                    }
                db.workSpecDao().insertWorkSpec(missingSpec)
                db.systemIdInfoDao().insertSystemIdInfo(SystemIdInfo(missing, 0, absentJobId))
            }
            val extras =
                PersistableBundle().apply {
                    putString("EXTRA_WORK_SPEC_ID", active)
                    putInt("EXTRA_WORK_SPEC_GENERATION", 0)
                }
            val job =
                JobInfo.Builder(activeJobId, ComponentName(context, SystemJobService::class.java))
                    .setExtras(extras)
                    .setPersisted(false)
                    .addTriggerContentUri(JobInfo.TriggerContentUri(uri, 0))
                    .setTriggerContentUpdateDelay(1000L)
                    .setTriggerContentMaxDelay(5000L)
                    .build()
            scheduled = true
            assertEquals(JobScheduler.RESULT_SUCCESS, scheduler.schedule(job))
            assertEquals(listOf(activeJobId), scheduler.allPendingJobs.map { it.id })
            assertEquals(2000L, checkNotNull(db.workSpecDao().getWorkSpec(active)).scheduleRequestedAt)
            if (missingState != null) {
                assertEquals(1000L, checkNotNull(db.workSpecDao().getWorkSpec(missing)).scheduleRequestedAt)
            }

            val reconciled = SystemJobScheduler.reconcileJobs(context, db, configuration)
            val after = checkNotNull(db.workSpecDao().getWorkSpec(active))
            val retained = if (missingState == null) null else checkNotNull(db.workSpecDao().getWorkSpec(missing))
            val pending = scheduler.allPendingJobs
            // Emit measurements before assertions, so a RED test retains the observed state.
            val evidence =
                android.os.Bundle().apply {
                    putString(
                        "stream",
                        "\nWM_RECONCILE state=$missingState reconciled=$reconciled " +
                            "activeSchedule=${after.scheduleRequestedAt} " +
                            "missingSchedule=${retained?.scheduleRequestedAt} jobs=${pending.map { it.id }}\n",
                    )
                }
            instrumentation.sendStatus(2, evidence)
            assertEquals(WorkInfo.State.ENQUEUED, after.state)
            assertEquals(listOf(activeJobId), pending.map { it.id })
            assertEquals(active, pending.single().extras.getString("EXTRA_WORK_SPEC_ID"))
            if (missingState != null) {
                assertEquals(missingState, retained?.state)
                assertEquals(absentJobId, db.systemIdInfoDao().getSystemIdInfo(missing, 0)?.systemId)
            }
            if (missingState == WorkInfo.State.ENQUEUED) {
                assertTrue("Missing unfinished work must be detected", reconciled)
                assertEquals(WorkSpec.SCHEDULE_NOT_REQUESTED_YET, retained?.scheduleRequestedAt)
            }
            assertEquals("Valid content job must retain its schedule timestamp", 2000L, after.scheduleRequestedAt)
            if (missingState != WorkInfo.State.ENQUEUED) {
                assertFalse("No unfinished job is missing", reconciled)
            }
        } finally {
            try {
                if (scheduled) {
                    scheduler.cancel(activeJobId)
                }
                check(scheduler.allPendingJobs.isEmpty()) { "Synthetic namespace cleanup not verified" }
            } finally {
                db.close()
            }
        }
    }
}
