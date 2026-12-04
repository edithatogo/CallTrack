// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.text.Normalizer
import java.util.Locale
import java.util.UUID

internal enum class AnnotationOutcome {
    NONE,
    FOLLOW_UP,
    COMPLETED,
    NO_ACTION,
}

internal data class AnnotationDraft(
    val note: String,
    val tags: List<String> = emptyList(),
    val outcome: AnnotationOutcome = AnnotationOutcome.NONE,
) {
    override fun toString(): String = "AnnotationDraft(tags=${tags.size}, outcome=$outcome)"
}

/** Authored identity and revision never depend on the lifetime of a call-provider row. */
internal data class AnnotationRecord(
    override val id: String,
    val revision: Long,
    val createdAtMilliseconds: Long,
    val updatedAtMilliseconds: Long,
    val note: String,
    val tags: List<String>,
    val outcome: AnnotationOutcome,
    val reference: HistoricalCallReference? = null,
) : PortableAuthoredRecord {
    override fun toString(): String =
        "AnnotationRecord(revision=$revision, tags=${tags.size}, outcome=$outcome)"
}

internal object AnnotationContract {
    const val MAX_RECORDS = 10_000
    const val MAX_NOTE_LENGTH = 16_384
    const val MAX_TAGS = 20
    const val MAX_TAG_LENGTH = 64

    fun normalize(draft: AnnotationDraft): AnnotationDraft {
        require(draft.note.length <= MAX_NOTE_LENGTH) { "Note is too long" }
        require(draft.tags.size <= MAX_TAGS) { "Too many tags" }
        val tags = draft.tags.map(String::trim)
        require(tags.all { validTag(it) }) { "Invalid tag" }
        require(tags.map(::tagKey).distinct().size == tags.size) { "Duplicate tag" }
        require(
            draft.note.isNotBlank() || tags.isNotEmpty() || draft.outcome != AnnotationOutcome.NONE,
        ) {
            "Add a note, tag or outcome"
        }
        return draft.copy(tags = tags.sortedWith(compareBy(::tagKey)))
    }

    fun validate(record: AnnotationRecord) {
        require(UUID.fromString(record.id).toString() == record.id) { "Invalid annotation ID" }
        require(record.revision >= 0) { "Invalid revision" }
        require(
            record.createdAtMilliseconds >= 0 &&
                record.updatedAtMilliseconds >= record.createdAtMilliseconds,
        ) {
            "Invalid annotation timestamps"
        }
        val normalized = normalize(AnnotationDraft(record.note, record.tags, record.outcome))
        require(normalized.tags == record.tags) { "Tags must be normalized" }
        record.reference?.validate()
    }

    fun tagKey(tag: String): String =
        Normalizer.normalize(tag.trim(), Normalizer.Form.NFKC).lowercase(Locale.ROOT)

    private fun validTag(tag: String): Boolean =
        tag.isNotEmpty() && tag.length <= MAX_TAG_LENGTH && tag.none(Char::isISOControl)

    fun matches(record: AnnotationRecord, query: String): Boolean {
        val needle = journalSearchText(query.trim())
        return needle.isEmpty() ||
            journalSearchText(record.note).contains(needle) ||
            record.tags.any { journalSearchText(it).contains(needle) }
    }
}
