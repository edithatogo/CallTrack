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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
