// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteStatement
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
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
            val settingsBefore = readActivation()
            val records =
                SqliteLedger(context).use { ledger ->
                    readJournalDeliveryRecords(ledger.room, call.key())
                }
            currentCoroutineContext().ensureActive()
            checkAccess()
            val settingsAfter = readActivation()
            // A concurrent provider change while reading the ledger invalidates the review too.
            val checked = source.at(id)
            checkAccess()
            currentCoroutineContext().ensureActive()
            val review = matchJournalDeliveries(call, checked, records)
            val stableSettings = settingsBefore?.takeIf { it.same(settingsAfter) }
            val coverage =
                currentJournalRouteCoverage(
                    stableSettings,
                    call,
                    review,
                    AccountDirectory.read(context),
                )
            review.copy(routeCoverage = coverage)
        }

    private suspend fun readActivation(): ActivationControl.Settings? =
        try {
            AndroidActivationStore(context).get()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            currentCoroutineContext().ensureActive()
            null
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
        statement.bindLong(JOURNAL_LIMIT_PARAMETER, JOURNAL_DELIVERY_LIMIT.toLong() + 1)
        buildList {
            while (statement.step()) {
                running.ensureActive()
                check(size <= JOURNAL_DELIVERY_LIMIT) { "Delivery review bound exceeded" }
                add(
                    JournalDeliveryRecord(
                        statement.getText(JournalDeliveryColumns.SOURCE),
                        statement.getLong(JournalDeliveryColumns.CALENDAR),
                        DurableDelivery.State.valueOf(
                            statement.getText(JournalDeliveryColumns.STATE),
                        ),
                        if (statement.isNull(JournalDeliveryColumns.SIGNATURE)) {
                            null
                        } else {
                            statement.getText(JournalDeliveryColumns.SIGNATURE)
                        },
                        statement.journalSourceFacts(),
                    ),
                )
            }
        }
    }
}

private fun SQLiteStatement.journalSourceFacts(): DurableDelivery.SourceFacts? {
    val required =
        listOf(
            JournalDeliveryColumns.START,
            JournalDeliveryColumns.SECONDS,
            JournalDeliveryColumns.TYPE,
            JournalDeliveryColumns.PRESENTATION_SUPPLIED,
        )
    if (required.any(::isNull)) return null
    val supplied = getLong(JournalDeliveryColumns.PRESENTATION_SUPPLIED)
    if (supplied !in 0L..1L) return null
    return DurableDelivery.SourceFacts(
        getLong(JournalDeliveryColumns.START),
        getLong(JournalDeliveryColumns.SECONDS),
        journalInt(JournalDeliveryColumns.TYPE),
        if (isNull(JournalDeliveryColumns.PRESENTATION)) {
            null
        } else {
            journalInt(JournalDeliveryColumns.PRESENTATION)
        },
        supplied == 1L,
    )
}

private fun SQLiteStatement.journalInt(column: Int): Int {
    val value = getLong(column)
    check(value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) { "Invalid source fact" }
    return value.toInt()
}

private object JournalDeliveryColumns {
    const val SOURCE = 0
    const val CALENDAR = 1
    const val STATE = 2
    const val SIGNATURE = 3
    const val START = 4
    const val SECONDS = 5
    const val TYPE = 6
    const val PRESENTATION = 7
    const val PRESENTATION_SUPPLIED = 8
}

private const val JOURNAL_LIMIT_PARAMETER = 3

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
