// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class CallJournalExportTest {
    private val captured = Instant.parse("2026-11-29T08:00:00Z").toEpochMilli()
    private val metadata =
        JournalExportMetadata(captured, captured + 2_000, true, "Australia/Brisbane")

    @Test
    fun everyFormatDefaultsToNoNamesOrNumbersAndNoPrivateSourceIdentity() {
        for (format in JournalExportFormat.entries) {
            val text = encode(format, listOf(call()))
            assertFalse(text.contains("Fixture Person"))
            assertFalse(text.contains("00123456789"))
            assertFalse(text.contains("private-namespace"))
            assertFalse(text.contains("private-account"))
        }
    }

    @Test
    fun presentationRestrictionOverridesEveryIdentityOption() {
        val restricted =
            CallRecord("private-namespace", "1", captured, 3, 1, "Secret", "123456", 2, null)
        for (format in JournalExportFormat.entries) {
            val text = encode(format, listOf(restricted), JournalExportOptions(true, true))
            assertFalse(text.contains("Secret"))
            assertFalse(text.contains("123456"))
        }
        val json = JSONObject(encode(JournalExportFormat.JSON, listOf(restricted)))
        val row = json.getJSONArray("calls").getJSONObject(0)
        assertFalse(row.has("cached_name"))
        assertFalse(row.has("number"))
    }

    @Test
    fun nameAndNumberChoicesAreIndependent() {
        val namesOnly = encode(JournalExportFormat.JSON, listOf(call()), JournalExportOptions(true))
        assertTrue(namesOnly.contains("Fixture Person"))
        assertFalse(namesOnly.contains("00123456789"))
        val numbersOnly =
            encode(
                JournalExportFormat.JSON,
                listOf(call()),
                JournalExportOptions(includeNumbers = true),
            )
        assertFalse(numbersOnly.contains("Fixture Person"))
        assertTrue(numbersOnly.contains("00123456789"))
    }

    @Test
    fun jsonRoundTripsSelectedTextAndRetainsExplicitCoverageAndMilliseconds() {
        val name = """Renée, "Fixture"; 東京 😀""" + "\r\n" + """next\line"""
        val call = call(name = name)
        val document =
            JSONObject(
                encode(JournalExportFormat.JSON, listOf(call), JournalExportOptions(true, true)),
            )
        assertEquals("io.github.edithatogo.calltrack.journal", document.getString("schema"))
        assertEquals(1, document.getInt("schema_version"))
        assertEquals(captured, document.getLong("snapshot_captured_at_ms"))
        assertTrue(document.getBoolean("source_snapshot_capped"))
        assertEquals("Australia/Brisbane", document.getString("timezone"))
        assertEquals(1, document.getInt("record_count"))
        val row = document.getJSONArray("calls").getJSONObject(0)
        assertEquals(name, row.getString("cached_name"))
        assertEquals("00123456789", row.getString("number"))
        assertEquals(call.start, row.getLong("started_at_ms"))
        assertEquals(45, row.getLong("duration_seconds"))
    }

    @Test
    fun readableDurationKeepsZeroAndWholeHoursMinutesAndSecondsWithoutOverflow() {
        assertEquals("0 sec", journalDuration(0L.toBigInteger(), Locale.US))
        assertEquals("59 sec", journalDuration(59L.toBigInteger(), Locale.US))
        assertEquals("1 min", journalDuration(60L.toBigInteger(), Locale.US))
        assertEquals("1 hr", journalDuration(3_600L.toBigInteger(), Locale.US))
        assertEquals("1 hr, 1 min, 1 sec", journalDuration(3_661L.toBigInteger(), Locale.US))
        val hugeHours = "123456789012345678901234567890".toBigInteger()
        val hugeSeconds = hugeHours * 3_600L.toBigInteger() + 61L.toBigInteger()
        assertEquals(
            "123,456,789,012,345,678,901,234,567,890 hr, 1 min, 1 sec",
            journalDuration(hugeSeconds, Locale.US),
        )
        assertNotEquals(
            journalDuration(3_661L.toBigInteger(), Locale.US),
            journalDuration(3_661L.toBigInteger(), Locale.GERMANY),
        )
    }

    @Test
    fun readablePresentationDoesNotChangeAnyExportDuration() {
        val row = CallRecord("fixture", "1", captured, 3_661, 1, null, null, 1, null)
        assertEquals("1 hr, 1 min, 1 sec", journalDuration(row.seconds.toBigInteger(), Locale.US))
        val json = JSONObject(encode(JournalExportFormat.JSON, listOf(row)))
        assertEquals(
            3_661L,
            json.getJSONArray("calls").getJSONObject(0).getLong("duration_seconds"),
        )
        val csvLines = encode(JournalExportFormat.CSV, listOf(row)).trim().split("\r\n")
        val headers = csvLines.first().split(',').map { it.trim('"') }
        val values = csvLines.last().split(',').map { it.trim('"') }
        assertEquals("3661", values[headers.indexOf("duration_seconds")])
        val ics = unfold(encode(JournalExportFormat.ICS, listOf(row)))
        assertTrue(ics.contains("X-CALLTRACK-DURATION-SECONDS:3661\r\n"))
        assertTrue(ics.contains("DTEND:20261129T090101Z\r\n"))
        assertEquals(3_661L.toBigInteger(), JournalSummary.of(listOf(row), "UTC").seconds)
    }

    @Test
    fun jsonRowsReproduceMixedSummaryTotalsAcrossLocalMidnight() {
        val appSource = "org.calltrack.fixture"
        val reviewed = mixedSummaryRows(appSource)
        val summary = JournalSummary.of(reviewed, metadata.timezone)
        val document = JSONObject(encode(JournalExportFormat.JSON, reviewed))
        val array = document.getJSONArray("calls")
        val rows = List(array.length()) { array.getJSONObject(it) }
        val zone = ZoneId.of(document.getString("timezone"))
        val sources =
            summary.sources.associate { it.label to (it.count to it.seconds.longValueExact()) }
        val days = summary.days.associate { it.label to (it.count to it.seconds.longValueExact()) }
        assertEquals(4, summary.count)
        assertEquals(240L.toBigInteger(), summary.seconds)
        assertEquals(
            listOf(1, 1, 1, 1),
            listOf(summary.incoming, summary.outgoing, summary.missed, summary.other),
        )
        assertEquals(
            mapOf("phone" to (2 to 120L), appSource to (1 to 90L), "unattributed" to (1 to 30L)),
            sources,
        )
        assertEquals(mapOf("2026-11-28" to (2 to 210L), "2026-11-29" to (2 to 30L)), days)
        assertEquals("Australia/Brisbane", zone.id)
        assertEquals(summary.count, document.getInt("record_count"))
        assertEquals(summary.count, rows.size)
        assertEquals(
            summary.seconds.longValueExact(),
            rows.sumOf { it.getLong("duration_seconds") },
        )
        assertEquals(
            mapOf(
                1 to summary.incoming,
                2 to summary.outgoing,
                3 to summary.missed,
                7 to summary.other,
            ),
            rows.groupingBy { it.getInt("call_type") }.eachCount(),
        )
        assertEquals(sources, exportedGroups(rows) { it.getString("source") })
        assertEquals(
            days,
            exportedGroups(rows) {
                Instant.ofEpochMilli(it.getLong("started_at_ms"))
                    .atZone(zone)
                    .toLocalDate()
                    .toString()
            },
        )
    }

    @Test
    fun csvQuotesSeparatorsAndNeutralizesEveryIdentityCellAsText() {
        val name = " \t=1+2," + '"' + "fixture" + '"' + "\r\n@formula"
        val text =
            encode(
                JournalExportFormat.CSV,
                listOf(call(name = name)),
                JournalExportOptions(true, true),
            )
        val quote = '"'
        assertTrue(
            text.endsWith(
                "$quote' " +
                    '\t' +
                    "=1+2,$quote$quote" +
                    "fixture$quote$quote\r\n" +
                    "@formula$quote,$quote'00123456789$quote\r\n",
            ),
        )
        for (prefix in listOf("=", "+", "-", "@", "\t", "\r", "\n", "＝", "＋", "－", "＠")) {
            val encoded =
                encode(
                    JournalExportFormat.CSV,
                    listOf(call(name = prefix + "value")),
                    JournalExportOptions(true),
                )
            assertTrue(encoded.endsWith('"' + "'$prefix" + "value\"\r\n"))
        }
        assertFalse(encode(JournalExportFormat.CSV, emptyList()).contains("cached_name"))
    }

    @Test
    fun icsUsesUtcActualDurationAndZeroLengthCallsWithoutInventedMinutes() {
        val start = Instant.parse("2024-02-29T23:59:59.123Z").toEpochMilli()
        val positive = CallRecord("fixture", "1", start, 2, 1, null, null, 1, null)
        val zero = CallRecord("fixture", "2", start, 0, 3, null, null, 1, null)
        val text = unfold(encode(JournalExportFormat.ICS, listOf(positive, zero)))
        assertTrue(text.contains("DTSTAMP:20261129T080002Z\r\n"))
        assertTrue(text.contains("DTSTART:20240229T235959Z\r\n"))
        assertTrue(text.contains("DTEND:20240301T000001Z\r\n"))
        assertEquals(1, Regex("DTEND:").findAll(text).count())
        assertTrue(text.contains("X-CALLTRACK-STARTED-AT-MS:$start\r\n"))
        assertTrue(text.contains("X-CALLTRACK-DURATION-SECONDS:0\r\n"))
        assertFalse(text.contains("ATTENDEE:"))
        assertFalse(text.contains("ORGANIZER:"))
        assertFalse(text.contains("VALARM"))
        assertFalse(text.contains("METHOD:"))
        assertEquals(2, Regex("CLASS:PRIVATE").findAll(text).count())
        assertEquals(2, Regex("TRANSP:TRANSPARENT").findAll(text).count())
    }

    @Test
    fun icsEscapesNewlinesAndFoldsUtf8WithoutSplittingCharacters() {
        val name = "😀".repeat(25) + ",;\\\r\nATTENDEE:mailto:fixture@example.invalid"
        val bytes =
            CallJournalExport.encode(
                JournalExportFormat.ICS,
                listOf(call(name = name)),
                JournalExportOptions(true),
                metadata,
            )
        val text =
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        assertFalse(text.replace("\r\n", "").contains('\n'))
        val lines = text.split("\r\n")
        assertTrue(lines.all { it.toByteArray(StandardCharsets.UTF_8).size <= 75 })
        assertTrue(lines.any { it.startsWith(" ") })
        val unfolded = unfold(text)
        assertTrue(
            unfolded.contains(
                "😀".repeat(25) + """\,\;\\\nATTENDEE:mailto:fixture@example.invalid""",
            ),
        )
        assertFalse(unfolded.contains("\r\nATTENDEE:"))
        assertEquals(1, Regex("BEGIN:VEVENT").findAll(unfolded).count())
    }

    @Test
    fun exportedIdsRemainStableAcrossIdentityChoicesAndRenameButNotReusedRows() {
        val first = id(call())
        assertEquals(first, id(call(name = "Renamed"), JournalExportOptions(true, true)))
        assertNotEquals(
            first,
            id(CallRecord("private-namespace", "54321", captured, 0, 3, null, null, 1, null)),
        )
        assertNotEquals(
            first,
            id(CallRecord("other-namespace", "54321", captured, 45, 1, null, null, 1, null)),
        )
        assertEquals(64, first.length)
        assertTrue(first.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun rejectsDuplicateIdentitiesMalformedIdsInvalidTextAndTimeOverflow() {
        assertThrows(IllegalArgumentException::class.java) {
            encode(JournalExportFormat.CSV, listOf(call(), call()))
        }
        assertThrows(IllegalArgumentException::class.java) {
            encode(
                JournalExportFormat.CSV,
                listOf(CallRecord("fixture", "01", captured, 0, 1, null, null, 1, null)),
            )
        }
        for (invalid in listOf("bad\u0000text", "bad\uD800text", "bad\uDC00text")) {
            assertThrows(IllegalArgumentException::class.java) {
                encode(
                    JournalExportFormat.JSON,
                    listOf(call(name = invalid)),
                    JournalExportOptions(true),
                )
            }
            // Redacted fields are never read into the serialized document.
            encode(JournalExportFormat.JSON, listOf(call(name = invalid)))
        }
        assertThrows(ArithmeticException::class.java) {
            encode(
                JournalExportFormat.ICS,
                listOf(CallRecord("fixture", "1", Long.MAX_VALUE, 1, 1, null, null, 1, null)),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            encode(
                JournalExportFormat.ICS,
                listOf(CallRecord("fixture", "1", 253_402_300_800_000, 0, 1, null, null, 1, null)),
            )
        }
    }

    @Test
    fun rejectsCountAndByteLimitBeforeReturningADocument() {
        assertThrows(IllegalArgumentException::class.java) {
            encode(JournalExportFormat.CSV, List(CallJournalExport.MAX_CALLS + 1) { call() })
        }
        val name = "x".repeat(16_384)
        val large =
            (1..1_000).map {
                CallRecord("fixture", it.toString(), captured, 0, 1, name, null, 1, null)
            }
        assertThrows(IllegalArgumentException::class.java) {
            encode(JournalExportFormat.CSV, large, JournalExportOptions(true))
        }
    }

    private fun mixedSummaryRows(appSource: String): List<CallRecord> {
        val midnight = Instant.parse("2026-11-28T14:00:00Z").toEpochMilli()
        fun row(id: String, offset: Long, seconds: Long, type: Int, source: String?) =
            CallRecord(
                "fixture",
                id,
                midnight + offset * 1_000,
                seconds,
                type,
                null,
                null,
                1,
                null,
                source,
            )
        // The first two calls cross midnight and overlap; each duration belongs to its start day.
        return listOf(
            row("1", -30, 120, 1, "phone"),
            row("2", -15, 90, 2, appSource),
            row("3", 0, 0, 3, "phone"),
            row("4", 15, 30, 7, null),
        )
    }

    private fun exportedGroups(
        rows: List<JSONObject>,
        key: (JSONObject) -> String,
    ): Map<String, Pair<Int, Long>> {
        val totals = mutableMapOf<String, Pair<Int, Long>>()
        for (row in rows) {
            val label = key(row)
            val previous = totals[label] ?: (0 to 0L)
            totals[label] =
                (previous.first + 1) to (previous.second + row.getLong("duration_seconds"))
        }
        return totals
    }

    private fun call(name: String = "Fixture Person"): CallRecord =
        CallRecord(
            "private-namespace",
            "54321",
            captured - 60_123,
            45,
            1,
            name,
            "00123456789",
            1,
            "private-account",
        )

    private fun encode(
        format: JournalExportFormat,
        calls: List<CallRecord>,
        options: JournalExportOptions = JournalExportOptions(),
    ): String =
        String(CallJournalExport.encode(format, calls, options, metadata), StandardCharsets.UTF_8)

    private fun id(
        call: CallRecord,
        options: JournalExportOptions = JournalExportOptions(),
    ): String =
        JSONObject(encode(JournalExportFormat.JSON, listOf(call), options))
            .getJSONArray("calls")
            .getJSONObject(0)
            .getString("id")

    private fun unfold(value: String): String = value.replace("\r\n ", "")
}
