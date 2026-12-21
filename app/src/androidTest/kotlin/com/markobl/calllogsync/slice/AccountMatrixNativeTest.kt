// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Synthetic handles and rows, with real calendar and durable-ledger readback. */
class AccountMatrixNativeTest {
    private val first = CallSourceIdentity("0", "phone.sim/.Calls", "a", CallRecord.PHONE, 1)
    private val second = first.copy(opaqueId = "b", subscription = 2)
    private val chat = CallSourceIdentity("0", "chat.one/.Calls", "a", "chat.one", null)
    private val other = chat.copy(component = "chat.two/.Calls", group = "chat.two")
    private val accounts = listOf(first, second, chat, other)
    private val directory =
        AccountDirectory("0", accounts, accounts.associate { it.token to "Work" })

    @Test
    fun twoSimsAndTwoAppsShareCalendarsWithoutReplayingAHeldSim() {
        check(Build.HARDWARE == "ranchu")
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val shared = fixture.insertCalendar("Shared")
        val separate = fixture.insertCalendar("Separate")
        val untouched = fixture.insertCalendar("Excluded")
        try {
            val sink = AndroidCalendarSink(context)
            val bindings =
                listOf(shared, separate).associateWith { checkNotNull(sink.writableBinding(it)) }
            val settings =
                ActivationControl.Settings(
                    1,
                    true,
                    mapOf(
                        shared to setOf(first.token, chat.token, chat.group),
                        separate to setOf(second.token, other.token),
                    ),
                    "UTC",
                    0,
                    true,
                    true,
                    false,
                    bindings,
                )
            val rows = accounts.mapIndexed { index, account ->
                row(fixture.account(), index, account)
            }
            val missing = row(fixture.account(), 5, first.copy(opaqueId = ""))
            assertNull(directory.match(missing))
            assertEquals(DeliveryMode.HELD, settings.policy(shared).mode(missing, directory))
            verifySameLabel(settings, shared, rows.first())
            val held = settings.withUnavailableRoutes(bindings, setOf(first.token))
            SqliteLedger(context).use { ledger ->
                val writer =
                    DurableDelivery(ledger.outbox(), AndroidCalendarSink(context, bindings))
                repeat(2) {
                    deliver(held, rows + rows + missing, writer)
                    assertEquals(1, fixture.events(shared))
                    assertEquals(2, fixture.events(separate))
                    assertEquals(0, fixture.events(untouched))
                }
                assertEquals(0, sink.find(shared, CallEvent.from(rows.first(), "UTC").marker).size)
                assertEquals(1, sink.find(shared, CallEvent.from(rows[2], "UTC").marker).size)
                verifyReplacementCalendar(fixture, ledger, held, rows, untouched)
            }
        } finally {
            fixture.cleanupFixture()
        }
    }

    private fun verifySameLabel(
        settings: ActivationControl.Settings,
        shared: Long,
        row: CallRecord,
    ) {
        val changed = first.copy(subscription = 3)
        val replacementAccounts = listOf(changed, second, chat, other)
        val replacement =
            AccountDirectory(
                "0",
                replacementAccounts,
                replacementAccounts.associate { it.token to "Work" },
            )
        assertEquals(
            directory.labels.getValue(first.token),
            replacement.labels.getValue(changed.token),
        )
        assertNotEquals(first.token, changed.token)
        assertEquals(DeliveryMode.HELD, settings.policy(shared).mode(row, replacement))
    }

    private fun verifyReplacementCalendar(
        fixture: ParityProviderTest,
        ledger: SqliteLedger,
        held: ActivationControl.Settings,
        rows: List<CallRecord>,
        untouched: Long,
    ) {
        val shared = held.destinations.entries.single { first.token in it.value }.key
        val separate = held.destinations.entries.single { second.token in it.value }.key
        val sink = AndroidCalendarSink(fixture.context())
        val writer =
            DurableDelivery(
                ledger.outbox(),
                AndroidCalendarSink(fixture.context(), held.calendarBindings),
            )
        val eventId = checkNotNull(ledger.outbox().get(rows[2].key(), shared)).eventId
        fixture.removeCalendar(separate)
        val newCalendar = fixture.insertCalendar("Separate")
        assertNotEquals(separate, newCalendar)
        assertNull(sink.writableBinding(separate))
        val current =
            listOf(shared, newCalendar).associateWith {
                checkNotNull(sink.writableBinding(it))
            }
        val unavailable = held.withUnavailableRoutes(current, emptySet())
        assertEquals(
            held.destinations.getValue(separate),
            unavailable.heldSources[separate],
        )
        assertEquals(setOf(first.token), unavailable.heldSources[shared])
        deliver(unavailable, rows + rows, writer)
        assertEquals(1, fixture.events(shared))
        assertEquals(0, fixture.events(newCalendar))
        assertEquals(0, fixture.events(untouched))
        assertEquals(
            eventId,
            checkNotNull(ledger.outbox().get(rows[2].key(), shared)).eventId,
        )
    }

    private fun deliver(
        settings: ActivationControl.Settings,
        rows: List<CallRecord>,
        writer: DurableDelivery,
    ) {
        for (calendar in settings.destinations.keys) {
            val policy = settings.policy(calendar)
            for (row in rows) {
                if (policy.mode(row, directory) == DeliveryMode.AUTOMATIC) {
                    val result = writer.deliver(row, calendar, "UTC") { true }
                    assertEquals(DeliveryEvidence.LOCAL_READBACK, result.evidence())
                }
            }
        }
    }

    private fun row(namespace: String, index: Int, source: CallSourceIdentity) =
        CallRecord(
            namespace,
            (index + 1).toString(),
            System.currentTimeMillis() + index,
            10,
            1,
            null,
            null,
            1,
            source.opaqueId,
            source.group,
            source.component,
        )
}
