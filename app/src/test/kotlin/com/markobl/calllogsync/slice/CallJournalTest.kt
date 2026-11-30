// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.math.BigInteger
import java.time.Instant
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CallJournalTest {
    @Test
    fun snapshotUsesDateThenIdAndDetectsTruncationWithoutAnExtraVisibleRow() {
        val calls = (CallJournal.MAX_CALLS downTo 0).map { call(it.toLong(), it.toLong()) }
        val snapshot = read(calls)
        assertEquals(CallJournal.MAX_CALLS, snapshot.calls.size)
        assertEquals(CallJournal.MAX_CALLS.toString(), snapshot.calls.first().id)
        assertEquals("1", snapshot.calls.last().id)
        assertTrue(snapshot.truncated)
        assertFalse(read(calls.dropLast(1)).truncated)
    }

    @Test
    fun providerMustHonorPageSizeOrderAndSourceIdentity() {
        assertThrows(IllegalStateException::class.java) {
            read(listOf(call(1, 1), call(2, 2)))
        }
        assertThrows(IllegalStateException::class.java) {
            read(listOf(call(1, 1), call(1, 1)))
        }
        assertThrows(IllegalStateException::class.java) {
            CallJournal.read({ _, _ -> List(501) { call(it.toLong()) } }, NOW, "UTC")
        }
        val wrongNamespace = CallRecord("other", "0", 0, 0, "Incoming", null, null, false)
        assertThrows(IllegalStateException::class.java) { read(listOf(call(1), wrongNamespace)) }
    }

    @Test
    fun searchHandlesCanonicalUnicodeCaseAndLiteralWildcardsWithoutHiddenIdentity() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val snapshot =
                read(listOf(call(3, name = "Édith 👩🏽‍⚕️ 100%_"), call(2, name = "EDITH")))
            assertEquals(2, snapshot.matching(JournalFilter(text = "edith")).size)
            assertEquals(1, snapshot.matching(JournalFilter(text = "e\u0301dith 👩🏽‍⚕️")).size)
            assertEquals(1, snapshot.matching(JournalFilter(text = "%_")).size)
            val hidden = CallRecord("test", "1", 1, 0, 1, "Secret", "999", 2, null)
            val privateSnapshot = read(listOf(hidden))
            assertTrue(privateSnapshot.matching(JournalFilter(text = "Secret")).isEmpty())
            assertTrue(privateSnapshot.matching(JournalFilter(text = "999")).isEmpty())
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun filtersUseExclusiveLocalDateBoundaryAndSelectedSourceTypesAndFields() {
        val before = Instant.parse("2026-11-01T03:59:59Z").toEpochMilli()
        val first = Instant.parse("2026-11-01T04:00:00Z").toEpochMilli()
        val end = Instant.parse("2026-11-02T05:00:00Z").toEpochMilli()
        val snapshot =
            read(listOf(call(3, end), call(2, first), call(1, before)), "America/New_York")
        val filter = JournalFilter(fromDate = "2026-11-01", toDate = "2026-11-02")
        assertEquals(listOf("2"), snapshot.matching(filter).map { it.id })
        assertTrue(snapshot.matching(filter.copy(incoming = false)).isEmpty())
        assertTrue(snapshot.matching(filter.copy(source = "com.example.calls")).isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            snapshot.matching(filter.copy(fromDate = "2026-11-03"))
        }
        val named = read(listOf(call(1, name = "123", number = "456")))
        assertTrue(named.matching(JournalFilter(text = "123", searchNames = false)).isEmpty())
        assertTrue(named.matching(JournalFilter(text = "456", searchNumbers = false)).isEmpty())
    }

    @Test
    fun dateShortcutsUseTheCapturedZoneAndCalendarBoundariesWithoutChangingOtherFilters() {
        val selected =
            JournalFilter(
                text = "Fixture",
                fromDate = "invalid",
                toDate = "invalid",
                incoming = false,
                source = "org.calltrack.fixture",
                searchNumbers = false,
            )
        val snapshot =
            JournalSnapshot(
                emptyList(),
                Instant.parse("2026-11-29T15:00:00Z").toEpochMilli(),
                "Australia/Brisbane",
                false,
            )
        val expected =
            mapOf(
                JournalDatePreset.TODAY to ("2026-11-30" to "2026-12-01"),
                JournalDatePreset.YESTERDAY to ("2026-11-29" to "2026-11-30"),
                JournalDatePreset.WEEK to ("2026-11-30" to "2026-12-07"),
                JournalDatePreset.MONTH to ("2026-11-01" to "2026-12-01"),
                JournalDatePreset.ALL to ("" to ""),
            )
        for ((preset, dates) in expected) {
            assertEquals(
                selected.copy(fromDate = dates.first, toDate = dates.second),
                snapshot.dateFilter(preset, selected),
            )
        }
        fun dates(at: String, preset: JournalDatePreset): Pair<String, String> {
            val loaded =
                JournalSnapshot(emptyList(), Instant.parse(at).toEpochMilli(), "UTC", false)
            val filter = loaded.dateFilter(preset, JournalFilter())
            return filter.fromDate to filter.toDate
        }
        assertEquals(
            "2024-02-01" to "2024-03-01",
            dates("2024-02-29T12:00:00Z", JournalDatePreset.MONTH),
        )
        assertEquals(
            "2026-12-31" to "2027-01-01",
            dates("2027-01-01T12:00:00Z", JournalDatePreset.YESTERDAY),
        )
        assertEquals(
            "2026-12-28" to "2027-01-04",
            dates("2027-01-03T12:00:00Z", JournalDatePreset.WEEK),
        )
    }

    @Test
    fun dateShortcutsKeepBothDstDayLengthsAndTheExclusiveEnd() {
        for ((start, end) in
            listOf(
                "2026-03-08T05:00:00Z" to "2026-03-09T04:00:00Z",
                "2026-11-01T04:00:00Z" to "2026-11-02T05:00:00Z",
            )) {
            val first = Instant.parse(start).toEpochMilli()
            val after = Instant.parse(end).toEpochMilli()
            val calls =
                listOf(call(4, after), call(3, after - 1), call(2, first), call(1, first - 1))
            val snapshot = JournalSnapshot(calls, first, "America/New_York", false)
            val today = snapshot.dateFilter(JournalDatePreset.TODAY, JournalFilter())
            assertEquals(listOf("3", "2"), snapshot.matching(today).map { it.id })
            val all = snapshot.dateFilter(JournalDatePreset.ALL, today)
            assertEquals(calls, snapshot.matching(all))
        }
    }

    @Test
    fun summaryUsesEachSourceCallOnceAndNeverRoundsZeroOrOverflows() {
        val calls =
            listOf(call(3, seconds = Long.MAX_VALUE), call(2, seconds = 2), call(1, seconds = 0))
        val summary = JournalSummary.of(calls, "UTC")
        assertEquals(3, summary.count)
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.TWO), summary.seconds)
        assertEquals(0, summary.missed)
        assertEquals(3, summary.incoming)
        assertEquals(summary.seconds, summary.days.single().seconds)
        assertEquals(summary.seconds, summary.sources.single().seconds)
    }

    @Test
    fun unknownTypesAndUnattributedAppsRemainVisibleWithoutGuessingPhoneIdentity() {
        val call = CallRecord("test", "1", 1, 0, 7, null, null, null, null, null)
        val snapshot = read(listOf(call))
        assertEquals(1, snapshot.matching(JournalFilter()).size)
        assertTrue(snapshot.matching(JournalFilter(other = false)).isEmpty())
        assertTrue(snapshot.matching(JournalFilter(source = CallRecord.PHONE)).isEmpty())
        assertEquals(1, snapshot.matching(JournalFilter(source = CallJournal.UNKNOWN_SOURCE)).size)
    }

    private fun read(calls: List<CallRecord>, zone: String = "UTC") =
        CallJournal.read(
            { before, limit ->
                calls
                    .filter { before == null || JournalCursor.of(it).olderThan(before) }
                    .take(limit)
            },
            NOW,
            zone,
        )

    private fun call(
        id: Long,
        start: Long = id,
        name: String? = null,
        number: String? = null,
        seconds: Long = 0,
    ) = CallRecord("test", id.toString(), start, seconds, "Incoming", name, number, true)

    private companion object {
        const val NOW = 1_800_000_000_000L
    }
}
