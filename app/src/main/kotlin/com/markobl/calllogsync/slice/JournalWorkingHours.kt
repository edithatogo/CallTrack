// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Collections

/**
 * Explicit analytics hours, independent of calendar routing. Each selected day starts
 * one [startInclusive, endExclusive) interval in the journal snapshot's captured timezone. When the
 * end precedes the start, the interval continues into the following day. Equal endpoints are
 * rejected rather than interpreted as an empty or all-day interval.
 */
internal class JournalWorkingHours(
    startDays: Set<DayOfWeek>,
    val startInclusive: LocalTime,
    val endExclusive: LocalTime,
) {
    val startDays: Set<DayOfWeek> = Collections.unmodifiableSet(HashSet(startDays))

    init {
        require(startDays.isNotEmpty()) { "Choose at least one start day" }
        require(startInclusive != endExclusive) { "Choose distinct start and end times" }
    }

    fun includes(start: Long, zone: ZoneId): Boolean {
        // Convert the recorded instant, so both occurrences of a repeated local time keep their
        // actual offset.
        // https://developer.android.com/reference/java/time/Instant#atZone(java.time.ZoneId)
        val local = Instant.ofEpochMilli(start).atZone(zone)
        val time = local.toLocalTime()
        return if (startInclusive < endExclusive) {
            local.dayOfWeek in startDays && time >= startInclusive && time < endExclusive
        } else {
            (local.dayOfWeek in startDays && time >= startInclusive) ||
                (local.dayOfWeek.minus(1) in startDays && time < endExclusive)
        }
    }
}

/**
 * Calls starting outside configured hours, with all selected calls as the denominator. This class
 * retains no source rows and does not allocate recorded seconds across hour boundaries. Display
 * with the journal's applied window, captured zone and existing coverage warnings.
 */
internal class JournalWorkingHoursSummary(
    calls: List<CallRecord>,
    zone: ZoneId,
    val hours: JournalWorkingHours,
) {
    val timezone: String = zone.id
    val selectedCount: Int = calls.size
    val outsideCount: Int = calls.count { !hours.includes(it.start, zone) }
    val insideCount: Int = selectedCount - outsideCount
}
