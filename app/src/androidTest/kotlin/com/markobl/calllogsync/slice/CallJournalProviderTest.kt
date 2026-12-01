// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.CallLog.Calls
import java.math.BigInteger
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallJournalProviderTest {
    @Test
    fun unifiedJournalReadsPhoneAndAppCallsWithoutCalendarPermission() = runBlocking {
        check(Build.HARDWARE == "ranchu") { "Journal provider fixture requires an emulator" }
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val account = fixture.account()
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.READ_CALENDAR),
        )
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.WRITE_CALENDAR),
        )
        assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
        val ledger = counts(context)
        val imports = SqliteImportStore(context).use { it.sessions(-1, 10).size }
        try {
            val ids = seedCalls(context, account)
            val snapshot = AndroidJournalDataSource(context).read()
            val owned = snapshot.calls.filter { it.phoneAccountId == account }
            assertEquals(ids.reversed().map(Long::toString), owned.map { it.id })
            assertEquals(listOf(null, APP, CallRecord.PHONE), owned.map { it.source })
            assertFalse(owned.first().identityAllowed)
            assertEquals(
                1,
                snapshot.matching(JournalFilter(source = APP)).count {
                    it.phoneAccountId == account
                },
            )
            assertEquals(
                BigInteger.valueOf(60),
                JournalSummary.of(owned, snapshot.timezone).seconds,
            )
            verifyReadOnlyDeliveryRecords(context, owned.last())
            val deliveries = AndroidJournalDeliveryDataSource(context)
            assertNull(deliveries.read(owned.last()).problem)
            assertEquals(
                JournalDeliveryProblem.UNKNOWN_SOURCE,
                deliveries.read(owned.first()).problem,
            )
            assertEquals(ledger, counts(context))
            assertEquals(imports, SqliteImportStore(context).use { it.sessions(-1, 10).size })
            assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
        } finally {
            FixtureCallLog.asShell {
                val where = "${Calls.PHONE_ACCOUNT_ID}=?"
                val args = arrayOf(account)
                context.contentResolver.delete(Calls.CONTENT_URI_WITH_VOIP_CALLS, where, args)
                context.contentResolver
                    .query(Calls.CONTENT_URI_WITH_VOIP_CALLS, arrayOf(Calls._ID), where, args, null)
                    .use { assertEquals(0, checkNotNull(it).count) }
            }
        }
        assertTrue(AndroidJournalDataSource(context).hasAccess())
    }

    private suspend fun verifyReadOnlyDeliveryRecords(context: Context, call: CallRecord) {
        val name = "journal-delivery-fixture-${UUID.randomUUID()}.db"
        val clock = AtomicLong(10_000L)
        try {
            SqliteLedger(context, name, clock::get).use { ledger ->
                seedDeliveryRecords(ledger, call)
                clock.addAndGet(PayloadRetention.WINDOW_MILLIS + 1)
                val pending = checkNotNull(ledger.room.ledgerDao().intent(call.key(), 1))
                assertEquals(DurableDelivery.State.READY.name, pending.state)
                assertNotNull(pending.payloadTitle)
                assertTrue(PayloadRetention.expired(pending.payloadSavedAt, clock.get()))
                val before = storedDeliveryRows(ledger)

                val records = readJournalDeliveryRecords(ledger.room, call.key())
                assertEquals(listOf(1L, 2L), records.map { it.calendar })
                assertTrue(records.all { it.sourceKey == call.key() })
                assertEquals(
                    listOf(DurableDelivery.State.READY, DurableDelivery.State.LEGACY),
                    records.map { it.state },
                )
                val matched = matchJournalDeliveries(call, call, records)
                assertEquals(listOf(1L), matched.records.map { it.calendar })
                assertEquals(1, matched.excluded)
                assertEquals(before, storedDeliveryRows(ledger))

                repeat(JOURNAL_DELIVERY_LIMIT + 1) { offset ->
                    RoomFixtures.seedLegacyReceipt(
                        ledger,
                        call.key(),
                        offset + 10L,
                        offset + 100L,
                        "Synthetic legacy evidence",
                    )
                }
                val boundedBefore = storedDeliveryRows(ledger)
                val bounded = readJournalDeliveryRecords(ledger.room, call.key())
                assertEquals(JOURNAL_DELIVERY_LIMIT + 1, bounded.size)
                assertTrue(matchJournalDeliveries(call, call, bounded).truncated)
                assertEquals(boundedBefore, storedDeliveryRows(ledger))
            }
        } finally {
            assertTrue(!context.getDatabasePath(name).exists() || context.deleteDatabase(name))
            assertFalse(context.getDatabasePath(name).exists())
        }
    }

    private fun seedDeliveryRecords(ledger: SqliteLedger, call: CallRecord) {
        val event = CallEvent.from(call, "UTC")
        ledger
            .outbox()
            .put(
                DurableDelivery.Intent(
                    DurableDelivery.State.READY,
                    call.key(),
                    1,
                    CallIdentity.signature(call),
                    event.marker,
                    event.fingerprint(),
                    -1,
                    event,
                    DurableDelivery.Operation("journal-fixture", 1),
                    DurableDelivery.SourceFacts.from(call),
                ),
            )
        RoomFixtures.seedLegacyReceipt(ledger, call.key(), 1, 21, "Synthetic retained receipt")
        RoomFixtures.seedLegacyReceipt(ledger, call.key(), 2, 22, "Synthetic legacy receipt")
        RoomFixtures.seedLegacyReceipt(ledger, "unrelated-fixture-source", 3, 23, "Unrelated")
        RoomFixtures.execute(
            ledger,
            "INSERT INTO scan_cursors " +
                "(owner,generation,namespace,upper_id,upper_binding,last_id,last_binding) " +
                "VALUES (?,?,?,?,?,?,?)",
            "journal-fixture",
            1L,
            call.namespace,
            1L,
            "Synthetic upper binding",
            0L,
            "Synthetic last binding",
        )
    }

    private fun storedDeliveryRows(ledger: SqliteLedger): List<List<List<String?>>> =
        listOf("outbox", "receipts", "scan_cursors").map { table ->
            val query = "SELECT rowid, * FROM $table ORDER BY rowid"
            RoomFixtures.query(ledger, query, null).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            (0 until cursor.columnCount).map { column ->
                                if (cursor.isNull(column)) null else cursor.getString(column)
                            },
                        )
                    }
                }
            }
        }

    private fun seedCalls(context: Context, account: String): List<Long> {
        val now = System.currentTimeMillis()
        val ids = ArrayList<Long>()
        FixtureCallLog.asShell {
            repeat(3) { index ->
                val values =
                    ContentValues().apply {
                        put(Calls.PHONE_ACCOUNT_ID, account)
                        put(Calls.TYPE, index + 1)
                        put(Calls.DATE, now)
                        put(Calls.DURATION, if (index == 2) 0L else 30L)
                        put(Calls.NUMBER, "5550100")
                        put(Calls.CACHED_NAME, "Journal fixture")
                        put(
                            Calls.NUMBER_PRESENTATION,
                            if (index == 2) {
                                Calls.PRESENTATION_RESTRICTED
                            } else {
                                Calls.PRESENTATION_ALLOWED
                            },
                        )
                        if (index > 0) {
                            put(Calls.UUID, UUID.randomUUID().toString())
                            if (index == 1) put(Calls.PHONE_ACCOUNT_COMPONENT_NAME, "$APP/.Calls")
                        }
                    }
                ids.add(
                    ContentUris.parseId(checkNotNull(FixtureCallLog.insert(context, values))),
                )
            }
        }
        return ids
    }

    private fun counts(context: Context): List<Long> =
        SqliteLedger(context).use {
            val count = it.counts()
            listOf(count.pending, count.verified, count.review, count.suppressed)
        }

    private companion object {
        const val APP = "org.calltrack.example.journal"
    }
}
