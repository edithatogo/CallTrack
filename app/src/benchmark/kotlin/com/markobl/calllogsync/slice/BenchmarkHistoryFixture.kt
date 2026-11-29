// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteException
import android.util.Log
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.concurrent.thread

/** Populate only the benchmark APK's private import history before measuring a scroll. */
class BenchmarkHistoryFixture : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        thread(name = "benchmark-history") {
            try {
                SqliteImportStore(context).use { store ->
                    repeat(SESSION_COUNT) { index ->
                        val session = fictionalSession(index)
                        if (store.get(session.id) == null) store.create(session)
                    }
                }
                result.resultCode = Activity.RESULT_OK
            } catch (error: SQLiteException) {
                Log.e("BenchmarkHistory", "Could not create fictional import history", error)
                result.resultCode = Activity.RESULT_CANCELED
            } finally {
                result.finish()
            }
        }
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

    private companion object {
        const val SESSION_COUNT = 12
    }
}
