// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Collections
import org.json.JSONArray
import org.json.JSONObject

/** Authored content only. Local call identities and delivery authority never enter this format. */
internal class AnnotationBundle(records: List<AnnotationRecord>, val exportedAtMilliseconds: Long) {
    val records: List<AnnotationRecord> = Collections.unmodifiableList(ArrayList(records))
}

internal object AnnotationBundleCodec {
    const val SCHEMA = "io.github.edithatogo.calltrack.annotations"
    const val VERSION = 1
    const val MAX_RECORDS = 1_000
    const val MAX_BYTES = 5 * 1024 * 1024
    const val MIME_TYPE = "application/json"
    const val FILE_NAME = "calltrack-annotations.json"

    fun encode(records: List<AnnotationRecord>, exportedAtMilliseconds: Long): ByteArray {
        require(records.size <= MAX_RECORDS) { "Too many annotations" }
        require(exportedAtMilliseconds >= 0) { "Invalid export time" }
        val seen = HashSet<String>()
        val output = PortableOutput()
        val envelope =
            JSONObject()
                .put("schema", SCHEMA)
                .put("version", VERSION)
                .put("exported_at_ms", exportedAtMilliseconds)
                .put("record_count", records.size)
        output.append(envelope.toString().dropLast(1))
        output.append(",\"annotations\":[")
        records.forEachIndexed { index, record ->
            AnnotationContract.validate(record)
            require(seen.add(record.id)) { "Duplicate annotation identity" }
            PortableText.validate(record.note)
            record.tags.forEach(PortableText::validate)
            if (index != 0) output.append(",")
            output.append(
                JSONObject()
                    .put("id", record.id)
                    .put("revision", record.revision)
                    .put("created_at_ms", record.createdAtMilliseconds)
                    .put("updated_at_ms", record.updatedAtMilliseconds)
                    .put("note", record.note)
                    .put("tags", JSONArray(record.tags))
                    .put("outcome", record.outcome.name)
                    .toString(),
            )
        }
        output.append("]}\n")
        return output.bytes()
    }

    fun decode(bytes: ByteArray): AnnotationBundle {
        require(bytes.size <= MAX_BYTES) { "Annotation file exceeds size limit" }
        val text =
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        return AnnotationBundleReader(text).read()
    }
}

internal object AnnotationAuthoredContent {
    fun same(first: AnnotationRecord, second: AnnotationRecord): Boolean =
        first.id == second.id &&
            first.revision == second.revision &&
            first.createdAtMilliseconds == second.createdAtMilliseconds &&
            first.updatedAtMilliseconds == second.updatedAtMilliseconds &&
            first.note == second.note &&
            first.tags == second.tags &&
            first.outcome == second.outcome
}

internal object PortableText {
    fun validate(value: String) {
        var index = 0
        while (index < value.length) {
            val character = value[index]
            require(!character.isISOControl() || character in "\r\n\t") {
                "Invalid control character in authored content"
            }
            if (Character.isHighSurrogate(character)) {
                require(index + 1 < value.length && Character.isLowSurrogate(value[index + 1])) {
                    "Invalid Unicode in authored content"
                }
                index++
            } else {
                require(!Character.isLowSurrogate(character)) {
                    "Invalid Unicode in authored content"
                }
            }
            index++
        }
    }
}

private class PortableOutput {
    private val output = ByteArrayOutputStream()

    fun append(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= AnnotationBundleCodec.MAX_BYTES - output.size()) {
            "Annotation file exceeds size limit"
        }
        output.write(bytes)
    }

    fun bytes(): ByteArray = output.toByteArray()
}
