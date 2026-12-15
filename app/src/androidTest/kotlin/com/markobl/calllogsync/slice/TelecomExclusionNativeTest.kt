// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import android.provider.CallLog.Calls
import androidx.test.platform.app.InstrumentationRegistry
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** An isolated Android 17 guest running the test-only peer in qualification/telecom-fixture. */
class TelecomExclusionNativeTest {
    private val peer = "org.calltrack.qualification.voip"
    private val fixture = ParityProviderTest()

    @Test
    fun callbackRegistrationAloneDoesNotProveHistory() {
        check(Build.HARDWARE == "ranchu")
        val context = fixture.context()
        val candidate = AndroidCallSources.apps(context).single { it.packageName == peer }
        assertTrue(candidate.installed)
        assertFalse(candidate.observed)
        assertNull(AndroidCallLogSource.forApp(context, peer).upper())
    }

    @Test
    fun onlyIncludedCallsCanBeReviewedAndDelivered() {
        check(Build.HARDWARE == "ranchu")
        val context = fixture.context()
        val args = InstrumentationRegistry.getArguments()
        val token = checkNotNull(args.getString("fixtureToken"))
        val targets = listOf("first", "excluded", "last").map { checkNotNull(args.getString(it)) }
        check(targets.toSet().size == 3 && targets.all { it.matches(Regex("[0-9a-f]{64}")) })
        val source = AndroidCallLogSource(context, true)
        val calls = source.page(-1, Long.MAX_VALUE, 10)
        assertEquals(2, calls.size)
        assertTrue(calls.all { it.source == peer })
        val actual = calls.map { digest(token, checkNotNull(it.telecomUuid)) }
        assertTrue(actual == listOf(targets.first(), targets.last()))
        assertFalse(targets[1] in actual)
        calls.forEach { assertNull(AndroidCallLogSource(context).at(it.id.toLong())) }
        val app = AndroidCallSources.apps(context).single { it.packageName == peer }
        assertTrue(app.installed && app.observed)
        val latest = checkNotNull(AndroidCallLogSource.forApp(context, peer).upper())
        assertEquals(calls.last().id, latest.id)
        verifyReview(calls.map { it.id.toLong() }.reversed())
    }

    @Test
    fun cleanupPeerHistory() {
        check(Build.HARDWARE == "ranchu")
        val args = InstrumentationRegistry.getArguments()
        val token = checkNotNull(args.getString("fixtureToken"))
        val ids = listOf("first", "excluded", "last").map { checkNotNull(args.getString(it)) }
        val resolver = fixture.context().contentResolver
        val uri = Calls.CONTENT_URI_WITH_VOIP_CALLS
        val rows = AndroidCallLogSource(fixture.context(), true).page(-1, Long.MAX_VALUE, 10)
        FixtureCallLog.asShell {
            for (row in rows) {
                val id = row.telecomUuid ?: continue
                if (row.source == peer && digest(token, id) in ids) {
                    val count =
                        resolver.delete(
                            uri,
                            "${Calls._ID}=? AND ${Calls.UUID}=?",
                            arrayOf(row.id, id),
                        )
                    assertEquals(1, count)
                }
            }
        }
        assertNull(AndroidCallLogSource(fixture.context(), true).upper())
    }

    private fun digest(token: String, id: String): String =
        MessageDigest.getInstance("SHA-256").digest((token + id).toByteArray()).toHexString()

    private fun verifyReview(ids: List<Long>) {
        val context = fixture.context()
        val calendar = fixture.insertCalendar("Synthetic review")
        try {
            val binding = checkNotNull(AndroidCalendarSink(context).writableBinding(calendar))
            val writer = ReviewedCallWriter(context)
            runBlocking {
                val plan = writer.preview(setOf(peer), calendar, binding, false)
                assertEquals(ids, plan.rows.map { it.id })
                assertEquals(0, fixture.events(calendar))
                repeat(2) {
                    assertEquals(2, writer.confirm(plan))
                    assertEquals(2, fixture.events(calendar))
                }
            }
        } finally {
            fixture.cleanupFixture()
        }
    }
}
