// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.util.JsonReader
import android.util.JsonToken
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import org.json.JSONArray
import org.json.JSONObject

internal object CallbackBundleCodec {
    const val MAX_BYTES = 2 * 1024 * 1024
    const val FILE_NAME = "calltrack-callbacks.jwe"
    private const val SCHEMA = "io.github.edithatogo.calltrack.callbacks"
    private const val VERSION = 1

    fun encode(records: List<PortableCallback>, exportedAt: Long): ByteArray {
        require(exportedAt >= 0) { "Invalid export time" }
        val ordered = freeze(records)
        val document =
            JSONObject()
                .put("schema", SCHEMA)
                .put("version", VERSION)
                .put("exported_at_ms", exportedAt)
                .put("record_count", ordered.size)
                .put("callbacks", JSONArray(ordered.map(::encodeRecord)))
        return (document.toString() + "\n").toByteArray(StandardCharsets.UTF_8).also {
            require(it.size <= MAX_BYTES) { "Callback file exceeds size limit" }
        }
    }

    fun decode(bytes: ByteArray): List<PortableCallback> {
        require(bytes.size <= MAX_BYTES) { "Callback file exceeds size limit" }
        val text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        return JsonReader(StringReader(text)).use { reader ->
            val fields = JSONObject()
            var records = emptyList<PortableCallback>()
            val seen = reader.readFields { name ->
                when (name) {
                    "schema" -> fields.put(name, reader.text(SCHEMA.length))

                    "version",
                    "exported_at_ms",
                    "record_count" -> fields.put(name, reader.integer())

                    "callbacks" -> records = reader.callbacks()

                    else -> throw IllegalArgumentException("Unknown callback bundle field")
                }
            }
            require(
                seen == setOf("schema", "version", "exported_at_ms", "record_count", "callbacks"),
            ) {
                "Missing callback bundle field"
            }
            require(reader.peek() == JsonToken.END_DOCUMENT) { "Trailing callback bundle content" }
            require(
                fields.getString("schema") == SCHEMA &&
                    fields.getLong("version") == VERSION.toLong(),
            ) {
                "Unsupported callback bundle"
            }
            require(fields.getLong("record_count") == records.size.toLong()) {
                "Callback count mismatch"
            }
            freeze(records)
        }
    }

    fun freeze(records: List<PortableCallback>): List<PortableCallback> {
        val ordered = records.sortedBy { it.id }
        require(ordered.size <= CallbackPolicy.MAX_RECORDS) { "Too many callbacks" }
        require(ordered.zipWithNext().none { (first, second) -> first.id == second.id }) {
            "Duplicate callback identity"
        }
        return ordered
    }

    private fun encodeRecord(row: PortableCallback) =
        JSONObject()
            .put("id", row.id)
            .put("revision", row.revision)
            .put("created_at_ms", row.createdAt)
            .put("updated_at_ms", row.updatedAt)
            .put("label", row.label)
            .put("number", row.number ?: JSONObject.NULL)
            .put("due_at_ms", row.dueAt)
            .put("timezone", row.timezone)
            .put("completed_at_ms", row.completedAt ?: JSONObject.NULL)

    private fun JsonReader.callbacks(): List<PortableCallback> = buildList {
        require(peek() == JsonToken.BEGIN_ARRAY) { "Expected callback records" }
        beginArray()
        while (hasNext()) {
            require(size < CallbackPolicy.MAX_RECORDS) { "Too many callbacks" }
            add(callback())
        }
        endArray()
    }

    private fun JsonReader.callback(): PortableCallback {
        val fields = JSONObject()
        val seen = readFields { name ->
            val value =
                when (name) {
                    "id" -> text(UUID_LENGTH)

                    "label" -> text(CallbackPolicy.MAX_LABEL)

                    "timezone" -> text(MAX_CALLBACK_TIMEZONE)

                    "number" -> optional { text(CallbackPolicy.MAX_NUMBER) }

                    "completed_at_ms" -> optional { integer() }

                    "revision",
                    "created_at_ms",
                    "updated_at_ms",
                    "due_at_ms" -> integer()

                    else -> throw IllegalArgumentException("Unknown callback record field")
                }
            fields.put(name, value)
        }
        require(seen == RECORD_FIELDS) { "Missing callback record field" }
        return PortableCallback(
            id = fields.getString("id"),
            revision = fields.getLong("revision"),
            createdAt = fields.getLong("created_at_ms"),
            updatedAt = fields.getLong("updated_at_ms"),
            label = fields.getString("label"),
            number = fields.get("number") as? String,
            dueAt = fields.getLong("due_at_ms"),
            timezone = fields.getString("timezone"),
            completedAt = fields.get("completed_at_ms") as? Long,
        )
    }

    private inline fun JsonReader.readFields(read: (String) -> Unit): Set<String> {
        require(peek() == JsonToken.BEGIN_OBJECT) { "Expected a JSON object" }
        val seen = HashSet<String>()
        beginObject()
        while (hasNext()) {
            val name = nextName()
            require(seen.add(name)) { "Duplicate callback field" }
            read(name)
        }
        endObject()
        return seen
    }

    private inline fun JsonReader.optional(read: () -> Any): Any {
        if (peek() != JsonToken.NULL) return read()
        nextNull()
        return JSONObject.NULL
    }

    private fun JsonReader.text(maximum: Int): String {
        require(peek() == JsonToken.STRING) { "Expected a string" }
        return nextString().also {
            require(it.length <= maximum) { "Callback text exceeds size limit" }
            PortableText.validate(it)
        }
    }

    private fun JsonReader.integer(): Long {
        require(peek() == JsonToken.NUMBER) { "Expected an integer" }
        val literal = nextString()
        val number = literal.toLongOrNull()
        require(number != null && number >= 0 && number.toString() == literal) { "Invalid integer" }
        return number
    }

    private val RECORD_FIELDS =
        setOf(
            "id",
            "revision",
            "created_at_ms",
            "updated_at_ms",
            "label",
            "number",
            "due_at_ms",
            "timezone",
            "completed_at_ms",
        )

    private const val UUID_LENGTH = 36
}
