// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Collections
import org.json.JSONArray
import org.json.JSONObject

/** Supported filter choices only; no device identity, delivery settings or activation authority. */
internal class PortableSettingsBundle(
    presets: List<JournalSavedPreset>,
    val exportedAtMilliseconds: Long,
) {
    val presets: List<JournalSavedPreset> = PortableSettingsContract.freeze(presets)

    init {
        require(exportedAtMilliseconds >= 0) { "Invalid export time" }
    }
}

internal object PortableSettingsCodec {
    const val SCHEMA = "io.github.edithatogo.calltrack.saved-filters"
    const val VERSION = 1
    const val SOURCE_VERSION = 2
    const val MAX_BYTES = 16 * 1024
    const val MIME_TYPE = "application/json"
    const val FILE_NAME = "calltrack-saved-filters.json"

    fun encode(presets: List<JournalSavedPreset>, exportedAtMilliseconds: Long): ByteArray {
        val bundle = PortableSettingsBundle(presets, exportedAtMilliseconds)
        val rows = JSONArray()
        for (preset in bundle.presets) {
            rows.put(
                JSONObject()
                    .put("slot", preset.slot)
                    .put("date_preset", preset.date.name)
                    .put("incoming", preset.incoming)
                    .put("outgoing", preset.outgoing)
                    .put("missed", preset.missed)
                    .put("other", preset.other)
                    .apply { preset.source?.let { put("source", it) } },
            )
        }
        val document =
            JSONObject()
                .put("schema", SCHEMA)
                .put(
                    "version",
                    if (bundle.presets.any { it.source != null }) SOURCE_VERSION else VERSION,
                )
                .put("exported_at_ms", bundle.exportedAtMilliseconds)
                .put("record_count", bundle.presets.size)
                .put("saved_filters", rows)
        return (document.toString() + "\n").toByteArray(StandardCharsets.UTF_8).also {
            require(it.size <= MAX_BYTES) { "Settings file exceeds size limit" }
        }
    }

    fun decode(bytes: ByteArray): PortableSettingsBundle {
        require(bytes.size <= MAX_BYTES) { "Settings file exceeds size limit" }
        val text =
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        return PortableSettingsReader(text).read()
    }
}

internal object PortableSettingsContract {
    /** Freeze the reviewed slots before suspension. */
    fun freeze(presets: List<JournalSavedPreset>): List<JournalSavedPreset> {
        val snapshot = ArrayList(presets)
        require(snapshot.size <= JournalSavedPreset.SLOTS.count()) { "Too many saved filters" }
        val slots = HashSet<Int>()
        for (preset in snapshot) {
            require(preset.slot in JournalSavedPreset.SLOTS) { "Invalid saved filter slot" }
            require(slots.add(preset.slot)) { "Duplicate saved filter slot" }
        }
        return Collections.unmodifiableList(snapshot.sortedBy { it.slot })
    }
}
