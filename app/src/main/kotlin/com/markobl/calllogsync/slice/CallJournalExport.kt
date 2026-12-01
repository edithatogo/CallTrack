// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.json.JSONObject

internal enum class JournalExportFormat(val mimeType: String, val extension: String) {
    CSV("text/csv", "csv"),
    JSON("application/json", "json"),
    ICS("text/calendar", "ics"),
}

internal data class JournalExportOptions(
    val includeNames: Boolean = false,
    val includeNumbers: Boolean = false,
)

internal data class JournalExportMetadata(
    val capturedAtMilliseconds: Long,
    val exportedAtMilliseconds: Long,
    val truncated: Boolean,
    val timezone: String,
)

/**
 * Deliberate journal files, never a backup or authority to replay calendar writes. Encode before
 * opening a destination so invalid input cannot produce a partially generated document.
 */
internal object CallJournalExport {
    const val MAX_CALLS = 10_000
    const val MAX_BYTES = 5 * 1024 * 1024
    const val SCHEMA_VERSION = 1

    private const val MAX_TEXT_LENGTH = 16_384
    private const val MAX_NAMESPACE_LENGTH = 1_024
    private const val MAX_TIMEZONE_LENGTH = 128
    private const val MAX_ICAL_YEAR = 9_999
    private const val ICAL_LINE_OCTETS = 75
    private const val MILLISECONDS_PER_SECOND = 1_000L
    private const val SCHEMA = "io.github.edithatogo.calltrack.journal"
    private val icalDate =
        DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss'Z'", Locale.ROOT).withZone(ZoneOffset.UTC)

    fun encode(
        format: JournalExportFormat,
        calls: List<CallRecord>,
        options: JournalExportOptions,
        metadata: JournalExportMetadata,
    ): ByteArray {
        require(calls.size <= MAX_CALLS) { "Too many calls to export" }
        require(metadata.timezone.length <= MAX_TIMEZONE_LENGTH) { "Invalid timezone" }
        ZoneId.of(metadata.timezone)
        ExportTime.validate(metadata.capturedAtMilliseconds)
        ExportTime.validate(metadata.exportedAtMilliseconds)
        val identities = HashSet<String>()
        val rows =
            calls.toList().map { call ->
                require(call.namespace.length <= MAX_NAMESPACE_LENGTH) {
                    "Invalid source namespace"
                }
                val id = call.id.toLongOrNull()
                require(id != null && id >= 0 && id.toString() == call.id) {
                    "Invalid source identity"
                }
                require(identities.add(call.key())) { "Duplicate source identity" }
                ExportRow(call, options)
            }
        val output = BoundedOutput()
        when (format) {
            JournalExportFormat.CSV -> csv(output, rows, options, metadata)
            JournalExportFormat.JSON -> json(output, rows, options, metadata)
            JournalExportFormat.ICS -> ics(output, rows, options, metadata)
        }
        return output.bytes()
    }

    private fun csv(
        output: BoundedOutput,
        rows: List<ExportRow>,
        options: JournalExportOptions,
        metadata: JournalExportMetadata,
    ) {
        val headers =
            mutableListOf(
                "schema_version",
                "snapshot_captured_at_ms",
                "exported_at_ms",
                "timezone",
                "source_snapshot_capped",
                "record_id",
                "source",
                "call_type",
                "direction",
                "started_at_ms",
                "duration_seconds",
            )
        if (options.includeNames) headers.add("cached_name")
        if (options.includeNumbers) headers.add("number")
        output.append(headers.joinToString(",", postfix = "\r\n", transform = ::csvCell))
        for (row in rows) {
            val values =
                mutableListOf(
                    SCHEMA_VERSION.toString(),
                    metadata.capturedAtMilliseconds.toString(),
                    metadata.exportedAtMilliseconds.toString(),
                    metadata.timezone,
                    metadata.truncated.toString(),
                    row.id,
                    row.source,
                    row.type.toString(),
                    row.direction,
                    row.start.toString(),
                    row.seconds.toString(),
                )
            // Identity cells are explicitly text, including leading zero/+ phone numbers.
            // JSON retains exact text; CSV spreadsheet rewrites are not a lossless round trip.
            if (options.includeNames) values.add(csvIdentity(row.name))
            if (options.includeNumbers) values.add(csvIdentity(row.number))
            output.append(values.joinToString(",", postfix = "\r\n", transform = ::csvCell))
        }
    }

    private fun csvCell(value: String): String = '"' + value.replace("\"", "\"\"") + '"'

    private fun csvIdentity(value: String?): String = if (value == null) "" else "'$value"

    private fun json(
        output: BoundedOutput,
        rows: List<ExportRow>,
        options: JournalExportOptions,
        metadata: JournalExportMetadata,
    ) {
        val envelope =
            JSONObject()
                .put("schema", SCHEMA)
                .put("schema_version", SCHEMA_VERSION)
                .put("snapshot_captured_at_ms", metadata.capturedAtMilliseconds)
                .put("exported_at_ms", metadata.exportedAtMilliseconds)
                .put("timezone", metadata.timezone)
                .put("source_snapshot_capped", metadata.truncated)
                .put("names_included", options.includeNames)
                .put("numbers_included", options.includeNumbers)
                .put("record_count", rows.size)
        output.append(envelope.toString().dropLast(1))
        output.append(",\"calls\":[")
        rows.forEachIndexed { index, row ->
            if (index != 0) output.append(",")
            val record =
                JSONObject()
                    .put("id", row.id)
                    .put("source", row.source)
                    .put("call_type", row.type)
                    .put("direction", row.direction)
                    .put("started_at_ms", row.start)
                    .put("duration_seconds", row.seconds)
            if (row.name != null) record.put("cached_name", row.name)
            if (row.number != null) record.put("number", row.number)
            output.append(record.toString())
        }
        output.append("]}\n")
    }

    private fun ics(
        output: BoundedOutput,
        rows: List<ExportRow>,
        options: JournalExportOptions,
        metadata: JournalExportMetadata,
    ) {
        listOf(
                "BEGIN:VCALENDAR",
                "VERSION:2.0",
                "PRODID:-//CallTrack//Call Journal 1//EN",
                "CALSCALE:GREGORIAN",
                "X-CALLTRACK-SCHEMA-VERSION:$SCHEMA_VERSION",
                "X-CALLTRACK-CAPTURED-AT-MS:${metadata.capturedAtMilliseconds}",
                "X-CALLTRACK-EXPORTED-AT-MS:${metadata.exportedAtMilliseconds}",
                "X-CALLTRACK-SOURCE-SNAPSHOT-CAPPED:${metadata.truncated}",
                "X-CALLTRACK-DISPLAY-TIMEZONE:${icalText(metadata.timezone)}",
                "X-CALLTRACK-NAMES-INCLUDED:${options.includeNames}",
                "X-CALLTRACK-NUMBERS-INCLUDED:${options.includeNumbers}",
            )
            .forEach { icalLine(output, it) }
        val stamp = icalDate.format(Instant.ofEpochMilli(metadata.exportedAtMilliseconds))
        for (row in rows) {
            icalLine(output, "BEGIN:VEVENT")
            icalLine(output, "UID:${row.id}@calltrack.invalid")
            icalLine(output, "DTSTAMP:$stamp")
            icalLine(output, "DTSTART:${icalDate.format(Instant.ofEpochMilli(row.start))}")
            if (row.seconds > 0) {
                icalLine(output, "DTEND:${icalDate.format(Instant.ofEpochMilli(row.end))}")
            }
            // With a DATE-TIME DTSTART and no DTEND/DURATION, RFC 5545 specifies zero duration.
            icalLine(output, "X-CALLTRACK-STARTED-AT-MS:${row.start}")
            icalLine(output, "X-CALLTRACK-DURATION-SECONDS:${row.seconds}")
            icalLine(output, "CLASS:PRIVATE")
            icalLine(output, "TRANSP:TRANSPARENT")
            icalLine(output, "SUMMARY:${icalText(row.summary())}")
            icalLine(output, "DESCRIPTION:${icalText(row.description())}")
            icalLine(output, "END:VEVENT")
        }
        icalLine(output, "END:VCALENDAR")
    }

    private fun icalText(value: String): String =
        value
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\n", "\\n")

    private fun icalLine(output: BoundedOutput, line: String) {
        var start = 0
        var index = 0
        var octets = 0
        while (index < line.length) {
            val codePoint = Character.codePointAt(line, index)
            val width = Character.charCount(codePoint)
            val bytes =
                line.substring(index, index + width).toByteArray(StandardCharsets.UTF_8).size
            if (octets + bytes > ICAL_LINE_OCTETS) {
                output.append(line.substring(start, index))
                output.append("\r\n ")
                start = index
                octets = 1
            }
            octets += bytes
            index += width
        }
        output.append(line.substring(start))
        output.append("\r\n")
    }

    private object ExportTime {
        fun validate(milliseconds: Long) {
            require(milliseconds >= 0) { "Invalid export time" }
            require(
                Instant.ofEpochMilli(milliseconds).atOffset(ZoneOffset.UTC).year <= MAX_ICAL_YEAR,
            ) {
                "Export time is outside the supported calendar range"
            }
        }
    }

    private class ExportRow(call: CallRecord, options: JournalExportOptions) {
        val source = call.source ?: "unattributed"
        val type = call.type
        val direction = CallRecord.directionOf(call.type)
        val start = call.start
        val seconds = call.seconds
        val end = Math.addExact(start, Math.multiplyExact(seconds, MILLISECONDS_PER_SECOND))
        val name =
            if (options.includeNames && call.identityAllowed) selectedText(call.name) else null
        val number =
            if (options.includeNumbers && call.identityAllowed) selectedText(call.number) else null
        val id: String

        init {
            require(source.length <= MAX_TEXT_LENGTH) { "Source attribution exceeds field limit" }
            require(
                source == "unattributed" ||
                    source == CallRecord.PHONE ||
                    CallRecord.isAppSource(source),
            ) {
                "Invalid source attribution"
            }
            ExportTime.validate(start)
            ExportTime.validate(end)
            val material = "journal-export-v1|${call.key()}|$start|$seconds|$type|$source"
            id =
                MessageDigest.getInstance("SHA-256")
                    .digest(material.toByteArray(StandardCharsets.UTF_8))
                    .toHexString()
        }

        fun summary(): String {
            val label = name ?: number
            return "$direction call" + if (label == null) "" else ": $label"
        }

        fun description(): String = buildString {
            append("Source: $source\nCall duration: $seconds seconds.")
            if (name != null) append("\nCached name: $name")
            if (number != null) append("\nNumber: $number")
            append("\nExported call history; not a calendar delivery receipt or backup.")
        }

        private fun selectedText(value: String?): String? {
            if (value == null) return null
            require(value.length <= MAX_TEXT_LENGTH) { "Export text exceeds field limit" }
            var index = 0
            while (index < value.length) {
                val character = value[index]
                require(!character.isISOControl() || character in "\r\n\t") {
                    "Invalid control character in export text"
                }
                if (Character.isHighSurrogate(character)) {
                    require(
                        index + 1 < value.length && Character.isLowSurrogate(value[index + 1]),
                    ) {
                        "Invalid Unicode in export text"
                    }
                    index++
                } else {
                    require(!Character.isLowSurrogate(character)) {
                        "Invalid Unicode in export text"
                    }
                }
                index++
            }
            return value
        }
    }

    private class BoundedOutput {
        private val output = ByteArrayOutputStream()

        fun append(text: String) {
            val bytes = text.toByteArray(StandardCharsets.UTF_8)
            require(bytes.size <= MAX_BYTES - output.size()) { "Export exceeds byte limit" }
            output.write(bytes)
        }

        fun bytes(): ByteArray = output.toByteArray()
    }
}
