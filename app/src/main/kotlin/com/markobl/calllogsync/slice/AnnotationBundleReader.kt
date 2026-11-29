// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.util.JsonReader
import android.util.JsonToken
import java.io.StringReader
import org.json.JSONArray
import org.json.JSONObject

/**
 * Strict platform streaming parser: duplicate keys, coercions and unknown authority are rejected.
 */
internal class AnnotationBundleReader(text: String) {
    private val reader = JsonReader(StringReader(text)).apply { isLenient = false }

    fun read(): AnnotationBundle = reader.use {
        val fields = JSONObject()
        val seen = HashSet<String>()
        var records = emptyList<AnnotationRecord>()
        reader.beginObject()
        while (reader.hasNext()) {
            val name = reader.nextName()
            require(seen.add(name)) { "Duplicate bundle field" }
            when (name) {
                "schema" -> fields.put(name, readText(MAX_SCHEMA_LENGTH))

                "version",
                "exported_at_ms",
                "record_count" -> fields.put(name, readLong())

                "annotations" -> records = readRecords()

                else -> throw IllegalArgumentException("Unsupported bundle field")
            }
        }
        reader.endObject()
        require(reader.peek() == JsonToken.END_DOCUMENT) { "Trailing bundle content" }
        require(
            seen == setOf("schema", "version", "exported_at_ms", "record_count", "annotations"),
        ) {
            "Missing bundle field"
        }
        require(fields.getString("schema") == AnnotationBundleCodec.SCHEMA) {
            "Unsupported annotation format"
        }
        require(fields.getLong("version") == AnnotationBundleCodec.VERSION.toLong()) {
            "Unsupported annotation version"
        }
        require(fields.getLong("record_count") == records.size.toLong()) { "Record count mismatch" }
        AnnotationBundle(records, fields.getLong("exported_at_ms"))
    }

    private fun readRecords(): List<AnnotationRecord> {
        val records = ArrayList<AnnotationRecord>()
        val identities = HashSet<String>()
        reader.beginArray()
        while (reader.hasNext()) {
            require(records.size < AnnotationBundleCodec.MAX_RECORDS) { "Too many annotations" }
            val record = readRecord()
            require(identities.add(record.id)) { "Duplicate annotation identity" }
            records.add(record)
        }
        reader.endArray()
        return records
    }

    private fun readRecord(): AnnotationRecord {
        val fields = JSONObject()
        val seen = HashSet<String>()
        reader.beginObject()
        while (reader.hasNext()) {
            val name = reader.nextName()
            require(seen.add(name)) { "Duplicate annotation field" }
            when (name) {
                "id" -> fields.put(name, readText(UUID_LENGTH))

                "revision",
                "created_at_ms",
                "updated_at_ms" -> fields.put(name, readLong())

                "note" -> fields.put(name, readText(AnnotationContract.MAX_NOTE_LENGTH))

                "tags" -> fields.put(name, readTags())

                "outcome" -> fields.put(name, readText(MAX_OUTCOME_LENGTH))

                else -> throw IllegalArgumentException("Unsupported annotation field")
            }
        }
        reader.endObject()
        require(
            seen ==
                setOf(
                    "id",
                    "revision",
                    "created_at_ms",
                    "updated_at_ms",
                    "note",
                    "tags",
                    "outcome",
                ),
        ) {
            "Missing annotation field"
        }
        val tags = fields.getJSONArray("tags")
        val record =
            AnnotationRecord(
                fields.getString("id"),
                fields.getLong("revision"),
                fields.getLong("created_at_ms"),
                fields.getLong("updated_at_ms"),
                fields.getString("note"),
                List(tags.length()) { tags.getString(it) },
                AnnotationOutcome.valueOf(fields.getString("outcome")),
                reference = null,
            )
        AnnotationContract.validate(record)
        return record
    }

    private fun readTags(): JSONArray {
        val tags = JSONArray()
        reader.beginArray()
        while (reader.hasNext()) {
            require(tags.length() < AnnotationContract.MAX_TAGS) { "Too many tags" }
            tags.put(readText(AnnotationContract.MAX_TAG_LENGTH))
        }
        reader.endArray()
        return tags
    }

    private fun readText(maximum: Int): String {
        require(reader.peek() == JsonToken.STRING) { "Expected a JSON string" }
        val value = reader.nextString()
        require(value.length <= maximum) { "Annotation field exceeds size limit" }
        PortableText.validate(value)
        return value
    }

    private fun readLong(): Long {
        require(reader.peek() == JsonToken.NUMBER) { "Expected an integer" }
        val text = reader.nextString()
        val value = text.toLongOrNull()
        require(value != null && value >= 0 && value.toString() == text) { "Invalid integer" }
        return value
    }
}

private const val MAX_SCHEMA_LENGTH = 128
private const val UUID_LENGTH = 36
private const val MAX_OUTCOME_LENGTH = 32
