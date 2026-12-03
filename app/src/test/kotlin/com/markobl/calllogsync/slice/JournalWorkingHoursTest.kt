// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.math.BigInteger
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalWorkingHoursTest {
    @Test
    fun editorAcceptsOnlyStrictTwentyFourHourHourMinuteValues() {
        assertEquals(LocalTime.MIDNIGHT, parseJournalTime("00:00"))
        assertEquals(LocalTime.of(23, 59), parseJournalTime("23:59"))
        listOf("", "1:00", "24:00", "12:60", "12-30", " 12:30", "12:30 ").forEach {
            assertNull(parseJournalTime(it))
        }
    }

    @Test
    fun configurationAbsenceAndConfiguredEmptySelectionRemainDistinct() {
        assertNull(JournalSummary.of(listOf(call()), "UTC").workingHours)
        assertNull(JournalSummary.of(emptyList(), "UTC").workingHours)
        val hours = hours()
        val counts = requireNotNull(JournalSummary.of(emptyList(), "UTC", hours).workingHours)
        assertCounts(counts, selected = 0, outside = 0)
        assertSame(hours, counts.hours)
        assertEquals("UTC", counts.timezone)
    }

    @Test
    fun configuredDaysAndMinuteBoundariesAreStartInclusiveAndEndExclusive() {
        val hours = hours(start = "09:15", end = "17:45")
        val counts =
            counts(
                hours,
                "2026-11-30T09:14:59.999Z",
                "2026-11-30T09:15:00Z",
                "2026-11-30T17:44:59.999Z",
                "2026-11-30T17:45:00Z",
                "2026-12-01T10:00:00Z",
            )
        assertCounts(counts, selected = 5, outside = 3)
    }

    @Test
    fun overnightIntervalsBelongToTheirStartDayAcrossWeekendAndWeekBoundaries() {
        val hours = hours(setOf(DayOfWeek.FRIDAY, DayOfWeek.SUNDAY), "22:00", "06:00")
        val counts =
            counts(
                hours,
                "2026-11-27T21:59:59.999Z",
                "2026-11-27T22:00:00Z",
                "2026-11-28T05:59:59.999Z",
                "2026-11-28T06:00:00Z",
                "2026-11-28T22:00:00Z",
                "2026-11-29T05:59:59.999Z",
                "2026-11-29T22:00:00Z",
                "2026-11-30T05:59:59.999Z",
                "2026-11-30T06:00:00Z",
            )
        assertCounts(counts, selected = 9, outside = 5)
    }

    @Test
    fun capturedZoneControlsLocalDayIndependentlyOfTheDeviceDefault() {
        val calls = listOf(call(at = "2026-11-29T23:30:00Z"))
        val previous = TimeZone.getDefault()
        try {
            for (deviceZone in listOf("America/Los_Angeles", "Asia/Tokyo")) {
                TimeZone.setDefault(TimeZone.getTimeZone(deviceZone))
                val summary = JournalSummary.of(calls, "Australia/Brisbane", hours())
                assertCounts(requireNotNull(summary.workingHours), selected = 1, outside = 0)
                assertEquals("Australia/Brisbane", summary.workingHours.timezone)
                assertEquals("2026-11-30", summary.days.single().label)
                assertCounts(
                    requireNotNull(JournalSummary.of(calls, "UTC", hours()).workingHours),
                    selected = 1,
                    outside = 1,
                )
            }
        } finally {
            TimeZone.setDefault(previous)
        }
        assertThrows(DateTimeException::class.java) {
            JournalSummary.of(emptyList(), "invalid-zone", hours())
        }
    }

    @Test
    fun daylightSavingGapAndRepeatedHourUseActualRecordedInstants() {
        val sunday = setOf(DayOfWeek.SUNDAY)
        val spring =
            counts(
                hours(sunday, "01:30", "03:30"),
                "2026-03-08T06:29:59.999Z",
                "2026-03-08T06:30:00Z",
                "2026-03-08T06:59:59.999Z",
                "2026-03-08T07:00:00Z",
                "2026-03-08T07:29:59.999Z",
                "2026-03-08T07:30:00Z",
                zone = "America/New_York",
            )
        assertCounts(spring, selected = 6, outside = 2)
        val repeated =
            counts(
                hours(sunday, "01:15", "01:45"),
                "2026-11-01T05:14:59.999Z",
                "2026-11-01T05:15:00Z",
                "2026-11-01T05:44:59.999Z",
                "2026-11-01T05:45:00Z",
                "2026-11-01T06:14:59.999Z",
                "2026-11-01T06:15:00Z",
                "2026-11-01T06:44:59.999Z",
                "2026-11-01T06:45:00Z",
                zone = "America/New_York",
            )
        assertCounts(repeated, selected = 8, outside = 4)
        val gap =
            counts(
                hours(sunday, "02:00", "03:00"),
                "2026-03-08T06:59:59.999Z",
                "2026-03-08T07:00:00Z",
                zone = "America/New_York",
            )
        assertCounts(gap, selected = 2, outside = 2)
    }

    @Test
    fun denominatorUsesEveryAppliedMatchBeyondOnePageWithinTheFrozenSnapshot() {
        val inside = (1..51).map { call(it, at = "2026-11-29T23:30:00Z") }
        val outside = listOf(call(52, at = "2026-11-30T07:00:00Z"), call(53))
        val excluded =
            listOf(
                call(54, at = "2026-11-29T13:59:59.999Z"),
                call(55, at = "2026-11-30T14:00:00Z"),
                call(56, source = "org.calltrack.fixture"),
                call(57, type = CallRecord.OUTGOING),
            )
        val original = (inside + outside + excluded).toMutableList()
        val snapshot =
            JournalSnapshot(
                original,
                Instant.parse("2026-11-30T14:00:00Z").toEpochMilli(),
                "Australia/Brisbane",
                true,
            )
        original.clear()
        val filter =
            JournalFilter(
                fromDate = "2026-11-30",
                toDate = "2026-12-01",
                outgoing = false,
                source = CallRecord.PHONE,
            )
        val matched = snapshot.matching(filter)
        val summary = JournalSummary.of(matched, snapshot.timezone, hours())
        assertTrue(matched.size > CallJournal.PAGE_SIZE)
        assertEquals(53, summary.count)
        assertCounts(requireNotNull(summary.workingHours), selected = 53, outside = 2)
        assertEquals(57, snapshot.calls.size)
        assertTrue(snapshot.truncated)
        assertEquals((1..53).map(Int::toString), matched.map { it.id })
        assertEquals(matched, snapshot.matching(filter))
    }

    @Test
    fun classificationIgnoresCallEndsAndPreservesExactUnallocatedSeconds() {
        val calls =
            listOf(
                call(1, "2026-11-30T16:59:59Z", seconds = 3_661),
                call(2, "2026-11-30T08:59:59Z", seconds = 3_661),
                call(3, "2026-11-30T09:00:00Z", seconds = Long.MAX_VALUE),
                call(4, "2026-11-30T18:00:00Z", seconds = Long.MAX_VALUE),
                call(5, "2026-11-30T18:00:00Z", seconds = 0, type = CallRecord.MISSED),
            )
        val baseline = JournalSummary.of(calls, "UTC")
        val summary = JournalSummary.of(calls, "UTC", hours())
        assertCounts(requireNotNull(summary.workingHours), selected = 5, outside = 3)
        assertEquals(
            BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TWO) + 7_322L.toBigInteger(),
            summary.seconds,
        )
        assertEquals(baseline.seconds, summary.seconds)
        assertEquals(baseline.days, summary.days)
        assertEquals(baseline.sources, summary.sources)
        assertEquals(baseline.incoming, summary.incoming)
        assertEquals(baseline.missed, summary.missed)
        assertEquals(
            listOf(3_661L, 3_661L, Long.MAX_VALUE, Long.MAX_VALUE, 0),
            calls.map { it.seconds },
        )
    }

    @Test
    fun selectedHiddenMissedAndUnattributedCallsRemainInTheCount() {
        val calls =
            listOf(
                call(1, seconds = 0, type = CallRecord.MISSED),
                call(2, presentation = 2),
                call(3, source = null),
                call(4, source = "org.calltrack.fixture", type = 7),
            )
        val counts = requireNotNull(JournalSummary.of(calls, "UTC", hours()).workingHours)
        assertCounts(counts, selected = 4, outside = 0)
        assertFalse(counts.toString().contains("Synthetic caller"))
        assertFalse(counts.toString().contains("+12025550123"))
        assertFalse(counts.toString().contains("fixture-account"))
    }

    @Test
    fun hoursRejectAmbiguousIntervalsAndDefensivelyCopySelectedDays() {
        assertThrows(IllegalArgumentException::class.java) { hours(emptySet()) }
        assertThrows(IllegalArgumentException::class.java) { hours(start = "09:00", end = "09:00") }
        val days = mutableSetOf(DayOfWeek.MONDAY)
        val hours = hours(days)
        days.clear()
        days.add(DayOfWeek.TUESDAY)
        assertEquals(setOf(DayOfWeek.MONDAY), hours.startDays)
        assertThrows(UnsupportedOperationException::class.java) {
            (hours.startDays as MutableSet<DayOfWeek>).add(DayOfWeek.TUESDAY)
        }
        assertCounts(counts(hours, "2026-11-30T10:00:00Z"), selected = 1, outside = 0)
        assertCounts(counts(hours, "2026-12-01T10:00:00Z"), selected = 1, outside = 1)
    }

    private fun hours(
        days: Set<DayOfWeek> = setOf(DayOfWeek.MONDAY),
        start: String = "09:00",
        end: String = "17:00",
    ) = JournalWorkingHours(days, LocalTime.parse(start), LocalTime.parse(end))

    private fun counts(
        hours: JournalWorkingHours,
        vararg starts: String,
        zone: String = "UTC",
    ): JournalWorkingHoursSummary {
        val calls = starts.mapIndexed { index, start -> call(index + 1, start) }
        return requireNotNull(JournalSummary.of(calls, zone, hours).workingHours)
    }

    private fun assertCounts(counts: JournalWorkingHoursSummary, selected: Int, outside: Int) {
        assertEquals(selected, counts.selectedCount)
        assertEquals(outside, counts.outsideCount)
        assertEquals(selected - outside, counts.insideCount)
    }

    private fun call(
        id: Int = 1,
        at: String = "2026-11-30T10:00:00Z",
        seconds: Long = 60,
        type: Int = CallRecord.INCOMING,
        presentation: Int = 1,
        source: String? = CallRecord.PHONE,
    ) =
        CallRecord(
            "analytics-fixture",
            id.toString(),
            Instant.parse(at).toEpochMilli(),
            seconds,
            type,
            "Synthetic caller",
            "+12025550123",
            presentation,
            "fixture-account",
            source,
        )
}
