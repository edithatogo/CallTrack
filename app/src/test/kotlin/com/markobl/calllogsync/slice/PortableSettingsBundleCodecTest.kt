// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import java.io.IOException
import java.nio.charset.StandardCharsets
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class PortableSettingsBundleCodecTest {
    @Test
    fun roundTripsOnlySupportedFiltersInSlotOrder() {
        val presets = listOf(preset(3), preset(1).copy(date = JournalDatePreset.YESTERDAY))
        val bytes = PortableSettingsCodec.encode(presets, 300)
        val text = String(bytes, StandardCharsets.UTF_8)
        val document = JSONObject(text)
        assertEquals(PortableSettingsCodec.SCHEMA, document.getString("schema"))
        assertEquals(1, document.getInt("version"))
        assertEquals(2, document.getInt("record_count"))
        assertEquals(5, document.length())
        assertEquals(6, document.getJSONArray("saved_filters").getJSONObject(0).length())
        for (excluded in listOf("source", "calendar", "automatic", "reminder", "execution")) {
            assertFalse(text.contains(excluded))
        }
        val decoded = PortableSettingsCodec.decode(bytes)
        assertEquals(300L, decoded.exportedAtMilliseconds)
        assertEquals(presets.sortedBy { it.slot }, decoded.presets)
        assertTrue(decoded.presets.all { it.source == null })
    }

    @Test
    fun bundleAndDecodedListsAreImmutableSnapshots() {
        val original = mutableListOf(preset(3), preset(1))
        val bundle = PortableSettingsBundle(original, 0)
        original.clear()
        assertEquals(listOf(preset(1), preset(3)), bundle.presets)
        assertThrows(UnsupportedOperationException::class.java) {
            (bundle.presets as MutableList<JournalSavedPreset>).clear()
        }
        val decoded = PortableSettingsCodec.decode(PortableSettingsCodec.encode(bundle.presets, 0))
        assertThrows(UnsupportedOperationException::class.java) {
            (decoded.presets as MutableList<JournalSavedPreset>).clear()
        }
    }

    @Test
    fun version2PreservesSourcesAndVersion1RejectsSourceFields() {
        for (source in listOf(CallRecord.PHONE, CallJournal.UNKNOWN_SOURCE, "org.example.calls")) {
            val scoped = preset(1).copy(source = source)
            val encoded = PortableSettingsCodec.encode(listOf(scoped, preset(2)), 0)
            assertEquals(2, JSONObject(String(encoded, StandardCharsets.UTF_8)).getInt("version"))
            assertEquals(listOf(scoped, preset(2)), PortableSettingsCodec.decode(encoded).presets)
        }
        for (source in listOf<Any>(JSONObject.NULL, "phone", "org.example.calls")) {
            val document = document()
            document.getJSONArray("saved_filters").getJSONObject(0).put("source", source)
            assertRejected(document.toString())
        }
        for (source in listOf<Any>(JSONObject.NULL, "", "all", "not a package", 1)) {
            val document = document().put("version", 2)
            document.getJSONArray("saved_filters").getJSONObject(0).put("source", source)
            assertRejected(document.toString())
        }
    }

    @Test
    fun rejectsOtherFormatsVersionsAndAuthorityFields() {
        for (change in
            listOf<(JSONObject) -> Unit>(
                { it.put("schema", AnnotationBundleCodec.SCHEMA) },
                { it.put("version", 3) },
                { it.put("automatic", JSONObject().put("enabled", true)) },
                { it.put("calendars", JSONArray()) },
                { it.put("reminder_enabled", true) },
            )) {
            val document = document()
            change(document)
            assertRejected(document.toString())
        }
    }

    @Test
    fun rejectsDuplicateKeysDuplicateSlotsAndMissingFields() {
        val encoded = document().toString()
        for (name in listOf("version", "slot")) {
            val field = "\"$name\":1"
            assertRejected(encoded.replace(field, "$field,$field"))
        }
        val duplicate = document()
        duplicate.getJSONArray("saved_filters").put(row())
        duplicate.put("record_count", 2)
        assertRejected(duplicate.toString())
        for (name in
            listOf("schema", "version", "exported_at_ms", "record_count", "saved_filters")) {
            val missing = document()
            missing.remove(name)
            assertRejected(missing.toString())
        }
        for (name in listOf("slot", "date_preset", "incoming", "outgoing", "missed", "other")) {
            val missing = document()
            missing.getJSONArray("saved_filters").getJSONObject(0).remove(name)
            assertRejected(missing.toString())
        }
    }

    @Test
    fun rejectsIntegerBooleanAndStringCoercions() {
        val encoded = document().toString()
        for (number in listOf("\"1\"", "1.0", "1e0", "-0", "-1", "9223372036854775808")) {
            assertRejected(encoded.replace("\"slot\":1", "\"slot\":$number"))
            assertRejected(encoded.replace("\"version\":1", "\"version\":$number"))
        }
        for (value in listOf("\"true\"", "1", "null", "[]", "{}")) {
            assertRejected(encoded.replace("\"incoming\":true", "\"incoming\":$value"))
        }
        for (value in listOf("true", "1", "null", "[]", "{}")) {
            assertRejected(encoded.replace(""""date_preset":"WEEK"""", """"date_preset":$value"""))
        }
    }

    @Test
    fun rejectsInvalidDatesSlotsCountsAndExportTimes() {
        for (change in
            listOf<(JSONObject) -> Unit>(
                { it.put("slot", 0) },
                { it.put("slot", 4) },
                { it.put("slot", Long.MAX_VALUE) },
                { it.put("date_preset", "CUSTOM") },
                { it.put("date_preset", "week") },
            )) {
            val document = document()
            change(document.getJSONArray("saved_filters").getJSONObject(0))
            assertRejected(document.toString())
        }
        assertRejected(document().put("record_count", 2).toString())
        assertRejected(document().put("exported_at_ms", -1).toString())
        assertThrows(IllegalArgumentException::class.java) {
            PortableSettingsCodec.encode(listOf(preset(1)), -1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            PortableSettingsCodec.encode(listOf(preset(1), preset(1)), 0)
        }
    }

    @Test
    fun rejectsMalformedUtf8AndLenientOrTrailingJson() {
        assertThrows(IOException::class.java) {
            PortableSettingsCodec.decode(byteArrayOf(0xc3.toByte(), 0x28))
        }
        val encoded = document().toString()
        for (invalid in
            listOf(
                encoded + " false",
                encoded.replace("\"schema\"", "'schema'"),
                encoded.replace("\"version\":1", "\"version\":01"),
                encoded.replace("WEEK", "bad\\uD800"),
                encoded.replace("WEEK", "bad\\u0000"),
                encoded.dropLast(1),
            )) {
            assertRejected(invalid)
        }
    }

    @Test
    fun enforcesFileAndRecordBoundsAndAcceptsEmptyBundles() {
        assertThrows(IllegalArgumentException::class.java) {
            PortableSettingsCodec.decode(ByteArray(PortableSettingsCodec.MAX_BYTES + 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            PortableSettingsCodec.encode(List(4) { preset(1) }, 0)
        }
        val tooMany = document()
        tooMany.put("saved_filters", JSONArray(List(4) { row() }))
        tooMany.put("record_count", 4)
        assertRejected(tooMany.toString())
        val encoded = PortableSettingsCodec.encode(emptyList(), Long.MAX_VALUE)
        val decoded = PortableSettingsCodec.decode(encoded)
        assertEquals(Long.MAX_VALUE, decoded.exportedAtMilliseconds)
        assertTrue(decoded.presets.isEmpty())
        val padded = String(encoded, StandardCharsets.UTF_8).padEnd(PortableSettingsCodec.MAX_BYTES)
        assertTrue(
            PortableSettingsCodec.decode(padded.toByteArray(StandardCharsets.UTF_8))
                .presets
                .isEmpty(),
        )
    }

    private fun assertRejected(text: String) {
        val failure = runCatching {
            PortableSettingsCodec.decode(text.toByteArray(StandardCharsets.UTF_8))
        }
            .exceptionOrNull()
        assertTrue(failure is IllegalArgumentException || failure is IOException)
    }

    private fun document(): JSONObject =
        JSONObject()
            .put("schema", "io.github.edithatogo.calltrack.saved-filters")
            .put("version", 1)
            .put("exported_at_ms", 100)
            .put("record_count", 1)
            .put("saved_filters", JSONArray().put(row()))

    private fun row(): JSONObject =
        JSONObject()
            .put("slot", 1)
            .put("date_preset", "WEEK")
            .put("incoming", true)
            .put("outgoing", false)
            .put("missed", true)
            .put("other", false)

    private fun preset(slot: Int) =
        JournalSavedPreset(slot, JournalDatePreset.WEEK, null, true, false, true, false)
}
