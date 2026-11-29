// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Collections
import java.util.Locale

/** Read-only pagination, independent of calendar receipts, routing and delivery checkpoints. */
internal data class JournalCursor(val start: Long, val id: Long) {
    fun olderThan(other: JournalCursor): Boolean =
        start < other.start || (start == other.start && id < other.id)

    companion object {
        fun of(call: CallRecord) = JournalCursor(call.start, PagedCalls.id(call))
    }
}

internal class JournalSnapshot(
    calls: List<CallRecord>,
    val capturedAt: Long,
    val timezone: String,
    val truncated: Boolean,
) {
    val calls: List<CallRecord> = Collections.unmodifiableList(ArrayList(calls))
    val localDate: LocalDate =
        Instant.ofEpochMilli(capturedAt).atZone(ZoneId.of(timezone)).toLocalDate()

    fun dateFilter(preset: JournalDatePreset, filter: JournalFilter): JournalFilter {
        val from =
            when (preset) {
                JournalDatePreset.TODAY -> localDate

                JournalDatePreset.YESTERDAY -> localDate.minusDays(1)

                JournalDatePreset.WEEK ->
                    localDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

                JournalDatePreset.MONTH -> localDate.withDayOfMonth(1)

                JournalDatePreset.ALL -> return filter.copy(fromDate = "", toDate = "")
            }
        val to =
            when (preset) {
                JournalDatePreset.WEEK -> from.plusWeeks(1)
                JournalDatePreset.MONTH -> from.plusMonths(1)
                else -> from.plusDays(1)
            }
        return filter.copy(fromDate = from.toString(), toDate = to.toString())
    }

    fun matching(filter: JournalFilter): List<CallRecord> {
        val zone = ZoneId.of(timezone)
        val from = filter.fromDate.dateBoundary(zone)
        val to = filter.toDate.dateBoundary(zone)
        require(from == null || to == null || from < to) { "Invalid journal date range" }
        require(filter.text.length <= CallJournal.MAX_QUERY_LENGTH) { "Search is too long" }
        val needle = journalSearchText(filter.text.trim())
        return calls.filter { call ->
            (from == null || call.start >= from) &&
                (to == null || call.start < to) &&
                filter.includesType(call.type) &&
                (filter.source == null || filter.source == CallJournal.source(call)) &&
                filter.matchesText(call, needle)
        }
    }

    private fun String.dateBoundary(zone: ZoneId): Long? {
        if (isBlank()) return null
        val date = LocalDate.parse(trim())
        val start = date.atStartOfDay(zone)
        require(start.toLocalDate() == date) { "Date is unavailable in this timezone" }
        return start.toInstant().toEpochMilli()
    }
}

internal enum class JournalDatePreset {
    TODAY,
    YESTERDAY,
    WEEK,
    MONTH,
    ALL,
}

internal data class JournalFilter(
    val text: String = "",
    val fromDate: String = "",
    val toDate: String = "",
    val incoming: Boolean = true,
    val outgoing: Boolean = true,
    val missed: Boolean = true,
    val other: Boolean = true,
    val source: String? = null,
    val searchNames: Boolean = true,
    val searchNumbers: Boolean = true,
) {
    fun includesType(type: Int): Boolean =
        when (type) {
            CallRecord.INCOMING -> incoming
            CallRecord.OUTGOING -> outgoing
            CallRecord.MISSED -> missed
            else -> other
        }

    fun matchesText(call: CallRecord, needle: String): Boolean =
        needle.isEmpty() ||
            (call.identityAllowed &&
                ((searchNames && journalSearchText(call.name.orEmpty()).contains(needle)) ||
                    (searchNumbers && journalSearchText(call.number.orEmpty()).contains(needle))))
}

internal object CallJournal {
    const val MAX_CALLS = 10_000
    const val PAGE_SIZE = 50
    const val MAX_QUERY_LENGTH = 256
    const val UNKNOWN_SOURCE = "unattributed"

    fun source(call: CallRecord): String =
        call.source?.takeIf { it == CallRecord.PHONE || CallRecord.isAppSource(it) }
            ?: UNKNOWN_SOURCE

    fun read(
        page: (JournalCursor?, Int) -> List<CallRecord>,
        capturedAt: Long,
        timezone: String,
        checkActive: () -> Unit = {},
    ): JournalSnapshot {
        ZoneId.of(timezone)
        val calls = ArrayList<CallRecord>()
        val identities = HashSet<String>()
        var before: JournalCursor? = null
        while (calls.size <= MAX_CALLS) {
            checkActive()
            val limit = minOf(PagedCalls.MAX_PAGE_SIZE, MAX_CALLS + 1 - calls.size)
            val rows = page(before, limit)
            check(rows.size <= limit) { "Call provider ignored journal page size" }
            for (call in rows) {
                val position = JournalCursor.of(call)
                check(before == null || position.olderThan(before)) { "Call order changed" }
                check(calls.isEmpty() || call.namespace == calls.first().namespace) {
                    "Call source changed"
                }
                check(identities.add(call.key())) { "Call identity changed" }
                calls.add(call)
                before = position
            }
            if (rows.size < limit) break
        }
        checkActive()
        return JournalSnapshot(calls.take(MAX_CALLS), capturedAt, timezone, calls.size > MAX_CALLS)
    }
}

internal fun journalSearchText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD)
        .filterNot { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }
        .uppercase(Locale.ROOT)
        .lowercase(Locale.ROOT)
