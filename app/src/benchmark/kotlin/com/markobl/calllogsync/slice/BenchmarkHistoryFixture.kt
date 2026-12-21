// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteException
import android.os.Trace
import android.util.Log
import androidx.work.Data
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.markobl.calllogsync.settings.PendingReview
import com.markobl.calllogsync.settings.RouteReceipt
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Populate only the benchmark APK's private import history before measuring a scroll. */
class BenchmarkHistoryFixture : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra("report", false)) {
            resultData = PreviewProfile.latest
            resultCode = Activity.RESULT_OK
            return
        }
        if (intent.getBooleanExtra("sample", false)) {
            resultData = latestSample
            resultCode = Activity.RESULT_OK
            return
        }
        val result = goAsync()
        thread(name = "benchmark-history") {
            try {
                SqliteImportStore(context).use { store ->
                    val checkpoint = intent.getStringExtra("checkpoint")
                    if (checkpoint != null) {
                        // An explicit acknowledgement distinguishes older APKs that ignore extras.
                        checkUpgrade(context, store, checkpoint)
                        result.resultData = checkpoint
                    } else if (intent.getBooleanExtra("preview", false)) {
                        Trace.beginSection("CallTrack.importHistory")
                        try {
                            measurePreview(store)
                        } finally {
                            Trace.endSection()
                        }
                    } else {
                        repeat(SESSION_COUNT) { index ->
                            val session = fictionalSession(index)
                            if (store.get(session.id) == null) store.create(session)
                        }
                    }
                }
                result.resultCode = Activity.RESULT_OK
            } catch (error: IllegalStateException) {
                Log.e("BenchmarkHistory", "Benchmark checkpoint failed", error)
                result.resultCode = Activity.RESULT_CANCELED
            } catch (error: SQLiteException) {
                Log.e("BenchmarkHistory", "Could not create fictional import history", error)
                result.resultCode = Activity.RESULT_CANCELED
            } finally {
                result.finish()
            }
        }
    }

    // DUMP-protected and benchmark-only. Never enable logging or access a provider.
    private fun checkUpgrade(context: Context, store: SqliteImportStore, step: String) {
        val phone = CallRecord.PHONE
        val app = "org.calltrack.fictional"
        val paused =
            ActivationControl.Settings(
                generation = 1,
                enabled = false,
                destinations = mapOf(1L to setOf(phone, app)),
                timezone = "UTC",
                start = 0,
                incoming = true,
                outgoing = false,
                missed = false,
                bindings = mapOf(1L to "a".repeat(64)),
                reviewSources = mapOf(1L to setOf(phone)),
                heldSources = mapOf(1L to setOf(app)),
            )
        val settings = AndroidActivationStore(context)
        val session = fictionalSession(SESSION_COUNT)
        if (step == "seed") {
            check(settings.get() == null && store.get(session.id) == null)
            store.create(session)
            settings.put(paused)
        }
        val restored = checkNotNull(store.get(session.id))
        check(
            restored.from == session.from &&
                restored.to == session.to &&
                restored.phase == session.phase,
        )
        check(paused.same(settings.get()))
        checkPendingReview(context, paused, step)
        if (step == "seed") return
        val statuses = AndroidWorkStatusStore(context)
        if (step == "verify") {
            check(statuses.read(paused.generation) == null)
            verifyWorker(context, paused.generation)
        } else {
            check(step == "reopen")
        }
        val status = checkNotNull(statuses.read(paused.generation))
        check(status.code == WorkStatus.Code.PAUSED && status.delivered == 0 && status.review == 0)
        check(paused.same(settings.get()))
    }

    private fun checkPendingReview(
        context: Context,
        paused: ActivationControl.Settings,
        step: String,
    ) {
        val store = AndroidSettingsStore(context)
        val call = CallRecord("benchmark", "1", 1L, 10L, 1, null, null, 1, null)
        val review =
            PendingReview.newBuilder()
                .setVersion(1)
                .setGeneration(paused.generation)
                .setCalendar(1L)
                .setBinding(paused.calendarBindings.getValue(1L))
                .setRowId(1L)
                .setStart(call.start)
                .setFingerprint(reviewFingerprint(call))
                .setSource(CallRecord.PHONE)
                .build()
        val receipt =
            RouteReceipt.newBuilder()
                .setGeneration(paused.generation)
                .setCalendar(1L)
                .setSource("org.calltrack.fictional")
                .build()
        if (step == "seed") {
            store.update { state ->
                check(state.reviewsCount == 0 && state.routeReceiptsCount == 0)
                state.toBuilder().addReviews(review).addRouteReceipts(receipt).build()
            }
        } else {
            check(RouteReviewStore(context).approve(review) == DeliveryEvidence.UNRESOLVED)
        }
        val saved = store.read()
        check(saved.reviewsList.single() == review && saved.routeReceiptsList.single() == receipt)
    }

    private fun verifyWorker(context: Context, generation: Long) = runBlocking {
        val work =
            OneTimeWorkRequest.Builder(AutomaticLogWorker::class.java)
                .setInputData(
                    Data.Builder().putLong(AutomaticLogWorker.GENERATION, generation).build(),
                )
                .build()
        val manager = WorkManager.getInstance(context)
        manager.enqueue(work)
        val info =
            withTimeout(WORK_TIMEOUT_MS) {
                manager.getWorkInfoByIdFlow(work.id).first { it?.state?.isFinished == true }
            }
        check(
            info?.state == WorkInfo.State.SUCCEEDED &&
                info.outputData.getString("status") == "PAUSED",
        )
    }

    private fun fictionalSession(index: Int): HistoricalImport.Session {
        val day = Instant.parse("2026-01-01T00:00:00Z").plus(Duration.ofDays(index.toLong()))
        return HistoricalImport.Session(
            id = UUID.nameUUIDFromBytes("benchmark-import-$index".toByteArray()).toString(),
            calendar = 1L,
            timezone = "UTC",
            from = day.toEpochMilli(),
            to = day.plus(Duration.ofDays(1)).toEpochMilli(),
            incoming = true,
            outgoing = true,
            missed = true,
            phase = HistoricalImport.Phase.BUILDING,
            checkpoint = PagedCalls.Checkpoint("benchmark", -1, null, -1, null),
            revision = 0,
            count = 0,
            processedId = -1,
            saved = 0,
            review = 0,
            stopped = null,
        )
    }

    companion object {
        @Volatile internal var latestSample: String? = null

        internal fun measurePreview(store: SqliteImportStore, profile: PreviewProfile? = null) {
            val source =
                object : PagedCalls.Source {
                    override fun namespace() = "benchmark"

                    override fun upper() = at(ROWS)

                    override fun at(id: Long) =
                        CallRecord(namespace(), id.toString(), id, 10L, 1, null, null, 1, null)

                    override fun page(afterExclusive: Long, upperInclusive: Long, limit: Int) =
                        (maxOf(1L, afterExclusive + 1)..minOf(
                                    upperInclusive,
                                    maxOf(1L, afterExclusive + 1) + limit - 1,
                                ))
                            .map(::at)
                }
            val importer = HistoricalImport(store, source, null, null)
            var session = importer.start(1L, "UTC", 0, ROWS + 1, true, true, true)
            repeat((ROWS / PAGE_SIZE).toInt()) { index ->
                session = importer.preview(session.id, PAGE_SIZE)
                profile?.page(index + 1)
            }
            check(session.count == ROWS && session.phase == HistoricalImport.Phase.PREVIEW)
            importer.cancel(session.id)
        }

        private const val WORK_TIMEOUT_MS = 7000L
        private const val PAGE_SIZE = 500
        private const val ROWS = 10000L
        private const val SESSION_COUNT = 12
    }
}
