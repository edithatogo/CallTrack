// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteStatement
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal fun interface JournalDeliveryDataSource {
    suspend fun read(call: CallRecord): JournalDeliveryReview
}

/** Reads only the selected source and local identity/state columns; never invokes recovery. */
internal class AndroidJournalDeliveryDataSource
@Inject
constructor(@ApplicationContext private val context: Context) : JournalDeliveryDataSource {
    override suspend fun read(call: CallRecord): JournalDeliveryReview =
        withContext(Dispatchers.IO) {
            checkAccess()
            if (CallJournal.source(call) == CallJournal.UNKNOWN_SOURCE) {
                return@withContext JournalDeliveryReview(
                    emptyList(),
                    problem = JournalDeliveryProblem.UNKNOWN_SOURCE,
                )
            }
            val id = call.id.toLongOrNull()
            if (id == null || id < 0 || id.toString() != call.id) {
                return@withContext JournalDeliveryReview(
                    emptyList(),
                    problem = JournalDeliveryProblem.SOURCE_CHANGED,
                )
            }
            val source = AndroidCallLogSource(context, true)
            val current = source.at(id)
            checkAccess()
            val identity = matchJournalDeliveries(call, current, emptyList())
            if (identity.problem != null) return@withContext identity
            currentCoroutineContext().ensureActive()
            val records =
                SqliteLedger(context).use { ledger ->
                    readJournalDeliveryRecords(ledger.room, call.key())
                }
            currentCoroutineContext().ensureActive()
            checkAccess()
            // A concurrent provider change while reading the ledger invalidates the review too.
            val checked = source.at(id)
            checkAccess()
            currentCoroutineContext().ensureActive()
            matchJournalDeliveries(call, checked, records)
        }

    private fun checkAccess() {
        if (
            context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) !=
                PackageManager.PERMISSION_GRANTED
        ) {
            throw SecurityException("Call-log permission required")
        }
    }
}

/** Do not use SqliteLedger.readIntent/recoveryPage here: both can expire retained payloads. */
internal suspend fun readJournalDeliveryRecords(
    room: RoomLedgerDatabase,
    sourceKey: String,
): List<JournalDeliveryRecord> = room.useReaderConnection { connection ->
    val running = currentCoroutineContext()
    connection.usePrepared(JOURNAL_DELIVERY_QUERY) { statement ->
        statement.bindText(1, sourceKey)
        statement.bindText(2, sourceKey)
        statement.bindLong(3, JOURNAL_DELIVERY_LIMIT.toLong() + 1)
        buildList {
            while (statement.step()) {
                running.ensureActive()
                check(size <= JOURNAL_DELIVERY_LIMIT) { "Delivery review bound exceeded" }
                add(
                    JournalDeliveryRecord(
                        statement.getText(0),
                        statement.getLong(1),
                        DurableDelivery.State.valueOf(statement.getText(2)),
                        if (statement.isNull(3)) null else statement.getText(3),
                        statement.journalSourceFacts(),
                    ),
                )
            }
        }
    }
}

private fun SQLiteStatement.journalSourceFacts(): DurableDelivery.SourceFacts? {
    if (listOf(4, 5, 6, 8).any(::isNull)) return null
    val supplied = getLong(8)
    if (supplied !in 0L..1L) return null
    return DurableDelivery.SourceFacts(
        getLong(4),
        getLong(5),
        journalInt(6),
        if (isNull(7)) null else journalInt(7),
        supplied == 1L,
    )
}

private fun SQLiteStatement.journalInt(column: Int): Int {
    val value = getLong(column)
    check(value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) { "Invalid source fact" }
    return value.toInt()
}

private const val JOURNAL_DELIVERY_QUERY =
    """
    SELECT source, calendar, state, signature, source_start, source_seconds, source_type,
        source_presentation, source_presentation_supplied
    FROM outbox WHERE source = ?
    UNION ALL
    SELECT r.source, r.calendar, 'LEGACY', NULL, NULL, NULL, NULL, NULL, NULL
    FROM receipts r WHERE r.source = ? AND NOT EXISTS (
        SELECT 1 FROM outbox o WHERE o.source = r.source AND o.calendar = r.calendar
    )
    ORDER BY calendar ASC LIMIT ?
"""
