// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import java.io.IOException
import java.nio.charset.StandardCharsets
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class AnnotationBundleCodecTest {
    @Test
    fun authoredContentRoundTripsWithoutSourceLinksOrDeliveryAuthority() {
        val source =
            CallRecord(
                "private-installation",
                "1",
                100,
                3,
                1,
                "Private caller",
                "001234",
                1,
                "private-account",
            )
        val original =
            record()
                .copy(
                    note = """Fixture Renée, "quoted"; 東京 😀""" + '\n' + "second line",
                    tags = listOf("Alpha", "βeta"),
                    reference = HistoricalCallReference.capture(source, 200),
                )
        val bytes = AnnotationBundleCodec.encode(listOf(original), 300)
        val text = String(bytes, StandardCharsets.UTF_8)
        val document = JSONObject(text)
        assertEquals(AnnotationBundleCodec.SCHEMA, document.getString("schema"))
        assertEquals(1, document.getInt("version"))
        assertEquals(1, document.getInt("record_count"))
        assertFalse(text.contains("private-installation"))
        assertFalse(text.contains("private-account"))
        assertFalse(text.contains("001234"))
        assertFalse(text.contains("sourceKeyHash"))
        assertFalse(text.contains("reference"))
        val decoded = AnnotationBundleCodec.decode(bytes)
        assertEquals(300, decoded.exportedAtMilliseconds)
        val restored = decoded.records.single()
        assertTrue(AnnotationAuthoredContent.same(original, restored))
        assertEquals(original.id, restored.id)
        assertEquals(3, restored.revision)
        assertNull(restored.reference)
        assertFalse(decoded.toString().contains("Renée"))
    }

    @Test
    fun rejectsJournalDocumentsUnknownVersionsAndUnknownAuthorityFields() {
        for (change in
            listOf<(JSONObject) -> Unit>(
                { it.put("schema", "io.github.edithatogo.calltrack.journal") },
                { it.put("version", 2) },
                { it.put("activation", true) },
                { it.put("calendars", JSONArray()) },
            )) {
            val document = document()
            change(document)
            assertThrows(IllegalArgumentException::class.java) { decode(document) }
        }
        val linked = document()
        linked.getJSONArray("annotations").getJSONObject(0).put("reference", JSONObject())
        assertThrows(IllegalArgumentException::class.java) { decode(linked) }
    }

    @Test
    fun rejectsDuplicateObjectKeysAndAuthoredIdentities() {
        val encoded = document().toString()
        for (ambiguous in
            listOf(
                encoded.replace(""""version":1""", """"version":1,"version":1"""),
                encoded.replace(
                    """"note":"Fixture note"""",
                    """"note":"Fixture note","note":"replacement"""",
                ),
            )) {
            assertThrows(IllegalArgumentException::class.java) { decode(ambiguous) }
        }
        val duplicate = document()
        val rows = duplicate.getJSONArray("annotations")
        rows.put(rows.getJSONObject(0))
        duplicate.put("record_count", 2)
        assertThrows(IllegalArgumentException::class.java) { decode(duplicate) }
    }

    @Test
    fun rejectsNumericCoercionsAndOutOfRangeAuthoredValues() {
        val encoded = document().toString()
        for (number in listOf("\"3\"", "3.0", "3e0", "-1", "9223372036854775808")) {
            assertThrows(IllegalArgumentException::class.java) {
                decode(encoded.replace("\"revision\":3", "\"revision\":$number"))
            }
        }
        val wrongOrder = document()
        wrongOrder.getJSONArray("annotations").getJSONObject(0).put("updated_at_ms", 1)
        assertThrows(IllegalArgumentException::class.java) { decode(wrongOrder) }
        val wrongCount = document().put("record_count", 2)
        assertThrows(IllegalArgumentException::class.java) { decode(wrongCount) }
    }

    @Test
    fun rejectsMalformedUtf8UnpairedSurrogatesAndLenientJsonSyntax() {
        assertThrows(IOException::class.java) {
            AnnotationBundleCodec.decode(byteArrayOf(0xc3.toByte(), 0x28))
        }
        val encoded = document().toString()
        for (invalid in listOf("bad\\uD800", "bad\\uDC00", "bad\\u0000")) {
            assertThrows(IllegalArgumentException::class.java) {
                decode(encoded.replace("Fixture note", invalid))
            }
        }
        assertThrows(IOException::class.java) { decode(encoded + " false") }
        assertThrows(IOException::class.java) { decode(encoded.replace("\"schema\"", "'schema'")) }
    }

    @Test
    fun rejectsNoncanonicalUuidsOutcomesTagsAndMissingFields() {
        for (change in
            listOf<(JSONObject) -> Unit>(
                { it.put("id", "1-1-1-1-1") },
                { it.put("outcome", "WRITE_CALENDAR") },
                { it.put("tags", JSONArray(listOf("Work", "work"))) },
                { it.put("tags", JSONArray(listOf(" leading"))) },
                { it.remove("note") },
            )) {
            val document = document()
            change(document.getJSONArray("annotations").getJSONObject(0))
            assertThrows(IllegalArgumentException::class.java) { decode(document) }
        }
    }

    @Test
    fun countFieldAndFileLimitsAreEnforcedBeforeReturningAResult() {
        assertThrows(IllegalArgumentException::class.java) {
            AnnotationBundleCodec.decode(ByteArray(AnnotationBundleCodec.MAX_BYTES + 1))
        }
        val tooMany = List(AnnotationBundleCodec.MAX_RECORDS + 1) { record(it + 1) }
        assertThrows(IllegalArgumentException::class.java) {
            AnnotationBundleCodec.encode(tooMany, 300)
        }
        val oversized = record().copy(note = "x".repeat(AnnotationContract.MAX_NOTE_LENGTH + 1))
        assertThrows(IllegalArgumentException::class.java) {
            AnnotationBundleCodec.encode(listOf(oversized), 300)
        }
        val large =
            List(AnnotationBundleCodec.MAX_RECORDS) {
                record(it + 1).copy(note = "x".repeat(AnnotationContract.MAX_NOTE_LENGTH))
            }
        assertThrows(IllegalArgumentException::class.java) {
            AnnotationBundleCodec.encode(large, 300)
        }
        val document = document()
        val rows = document.getJSONArray("annotations")
        val first = rows.getJSONObject(0)
        for (index in 1..AnnotationBundleCodec.MAX_RECORDS) {
            rows.put(JSONObject(first.toString()).put("id", record(index + 1).id))
        }
        document.put("record_count", rows.length())
        assertThrows(IllegalArgumentException::class.java) { decode(document) }
    }

    @Test
    fun emptyDocumentsAreValidAndNeverInventAuthoredRecords() {
        val decoded = AnnotationBundleCodec.decode(AnnotationBundleCodec.encode(emptyList(), 0))
        assertTrue(decoded.records.isEmpty())
        assertEquals(0, decoded.exportedAtMilliseconds)
    }

    private fun record(index: Int = 1): AnnotationRecord =
        AnnotationRecord(
            "00000000-0000-4000-8000-" + index.toString().padStart(12, '0'),
            3,
            100,
            200,
            "Fixture note",
            listOf("Work"),
            AnnotationOutcome.FOLLOW_UP,
        )

    private fun document(): JSONObject =
        JSONObject(
            String(AnnotationBundleCodec.encode(listOf(record()), 300), StandardCharsets.UTF_8),
        )

    private fun decode(document: JSONObject): AnnotationBundle = decode(document.toString())

    private fun decode(text: String): AnnotationBundle =
        AnnotationBundleCodec.decode(text.toByteArray(StandardCharsets.UTF_8))
}
