// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.util.JsonReader
import android.util.JsonToken
import java.io.StringReader
import org.json.JSONObject

/**
 * Exact allowlist: unknown fields and type coercions cannot import device or delivery authority.
 */
internal class PortableSettingsReader(text: String) {
    private val reader = JsonReader(StringReader(text)).apply { isLenient = false }

    fun read(): PortableSettingsBundle = reader.use {
        val fields = JSONObject()
        val seen = HashSet<String>()
        var presets = emptyList<JournalSavedPreset>()
        require(reader.peek() == JsonToken.BEGIN_OBJECT) { "Expected a settings bundle" }
        reader.beginObject()
        while (reader.hasNext()) {
            val name = reader.nextName()
            require(seen.add(name)) { "Duplicate settings bundle field" }
            when (name) {
                "schema" -> fields.put(name, readText(MAX_SCHEMA_LENGTH))

                "version",
                "exported_at_ms",
                "record_count" -> fields.put(name, readLong())

                "saved_filters" -> presets = readPresets()

                else -> throw IllegalArgumentException("Unsupported settings bundle field")
            }
        }
        reader.endObject()
        require(reader.peek() == JsonToken.END_DOCUMENT) { "Trailing settings bundle content" }
        require(
            seen == setOf("schema", "version", "exported_at_ms", "record_count", "saved_filters"),
        ) {
            "Missing settings bundle field"
        }
        require(fields.getString("schema") == PortableSettingsCodec.SCHEMA) {
            "Unsupported settings format"
        }
        when (fields.getLong("version")) {
            PortableSettingsCodec.VERSION.toLong() -> {
                require(presets.none { it.source != null }) { "Version 1 does not support sources" }
            }

            PortableSettingsCodec.SOURCE_VERSION.toLong() -> Unit

            else -> throw IllegalArgumentException("Unsupported settings version")
        }
        require(fields.getLong("record_count") == presets.size.toLong()) {
            "Saved filter count mismatch"
        }
        PortableSettingsBundle(presets, fields.getLong("exported_at_ms"))
    }

    private fun readPresets(): List<JournalSavedPreset> {
        val presets = ArrayList<JournalSavedPreset>()
        val slots = HashSet<Int>()
        require(reader.peek() == JsonToken.BEGIN_ARRAY) { "Expected saved filters" }
        reader.beginArray()
        while (reader.hasNext()) {
            require(presets.size < JournalSavedPreset.SLOTS.count()) { "Too many saved filters" }
            val preset = readPreset()
            require(slots.add(preset.slot)) { "Duplicate saved filter slot" }
            presets.add(preset)
        }
        reader.endArray()
        return presets
    }

    private fun readPreset(): JournalSavedPreset {
        val fields = JSONObject()
        val seen = HashSet<String>()
        require(reader.peek() == JsonToken.BEGIN_OBJECT) { "Expected a saved filter" }
        reader.beginObject()
        while (reader.hasNext()) {
            val name = reader.nextName()
            require(seen.add(name)) { "Duplicate saved filter field" }
            when (name) {
                "slot" -> fields.put(name, readLong())

                "date_preset" -> fields.put(name, readText(MAX_DATE_LENGTH))

                "source" -> fields.put(name, readText(MAX_PRESET_SOURCE_LENGTH))

                "incoming",
                "outgoing",
                "missed",
                "other" -> fields.put(name, readBoolean())

                else -> throw IllegalArgumentException("Unsupported saved filter field")
            }
        }
        reader.endObject()
        require(
            seen - "source" ==
                setOf("slot", "date_preset", "incoming", "outgoing", "missed", "other"),
        ) {
            "Missing saved filter field"
        }
        val slot = fields.getLong("slot")
        require(
            slot in JournalSavedPreset.SLOTS.first.toLong()..JournalSavedPreset.SLOTS.last.toLong(),
        ) {
            "Invalid saved filter slot"
        }
        return JournalSavedPreset(
            slot.toInt(),
            JournalDatePreset.valueOf(fields.getString("date_preset")),
            fields.optString("source").takeIf { fields.has("source") },
            fields.getBoolean("incoming"),
            fields.getBoolean("outgoing"),
            fields.getBoolean("missed"),
            fields.getBoolean("other"),
        )
    }

    private fun readText(maximum: Int): String {
        require(reader.peek() == JsonToken.STRING) { "Expected a JSON string" }
        val value = reader.nextString()
        require(value.length <= maximum) { "Saved filter field exceeds size limit" }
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

    private fun readBoolean(): Boolean {
        require(reader.peek() == JsonToken.BOOLEAN) { "Expected a JSON boolean" }
        return reader.nextBoolean()
    }
}

private const val MAX_SCHEMA_LENGTH = 128
private const val MAX_DATE_LENGTH = 32
