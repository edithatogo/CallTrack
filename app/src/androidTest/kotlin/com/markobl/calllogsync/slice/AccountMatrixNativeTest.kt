// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import org.junit.Assert.assertEquals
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
            val replacement =
                AccountDirectory("0", listOf(first.copy(subscription = 3), second, chat, other))
            assertEquals(DeliveryMode.HELD, settings.policy(shared).mode(rows.first(), replacement))
            val held = settings.withUnavailableRoutes(bindings, setOf(first.token))
            SqliteLedger(context).use { ledger ->
                val writer =
                    DurableDelivery(ledger.outbox(), AndroidCalendarSink(context, bindings))
                repeat(2) {
                    deliver(held, rows + missing, writer)
                    assertEquals(1, fixture.events(shared))
                    assertEquals(2, fixture.events(separate))
                    assertEquals(0, fixture.events(untouched))
                }
                assertEquals(0, sink.find(shared, CallEvent.from(rows.first(), "UTC").marker).size)
                assertEquals(1, sink.find(shared, CallEvent.from(rows[2], "UTC").marker).size)
            }
        } finally {
            fixture.cleanupFixture()
        }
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
