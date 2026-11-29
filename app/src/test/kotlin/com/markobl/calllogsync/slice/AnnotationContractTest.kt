// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnotationContractTest {
    @Test
    fun tagsAreNormalizedWithoutChangingTheAuthoredNote() {
        val draft =
            AnnotationContract.normalize(AnnotationDraft("  Private note  ", listOf(" Z ", "a")))
        assertEquals("  Private note  ", draft.note)
        assertEquals(listOf("a", "Z"), draft.tags)
        assertThrows(IllegalArgumentException::class.java) {
            AnnotationContract.normalize(AnnotationDraft("note", listOf("A", "a")))
        }
        assertThrows(IllegalArgumentException::class.java) {
            AnnotationContract.normalize(AnnotationDraft("note", listOf("Ａ", "a")))
        }
    }

    @Test
    fun invalidBoundsIdentityAndTimestampsAreRefused() {
        val record = record()
        AnnotationContract.validate(record)
        val invalid =
            listOf(
                record.copy(id = "not-a-uuid"),
                record.copy(revision = -1),
                record.copy(updatedAtMilliseconds = 0),
                record.copy(note = "x".repeat(AnnotationContract.MAX_NOTE_LENGTH + 1)),
                record.copy(tags = listOf("line\nbreak")),
            )
        invalid.forEach {
            assertThrows(IllegalArgumentException::class.java) { AnnotationContract.validate(it) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            AnnotationContract.normalize(AnnotationDraft("  "))
        }
        assertEquals(
            AnnotationOutcome.COMPLETED,
            AnnotationContract.normalize(AnnotationDraft("", outcome = AnnotationOutcome.COMPLETED))
                .outcome,
        )
    }

    @Test
    fun historicalFingerprintDistinguishesAccountAndPresentationButNotCachedName() {
        val original = call(null, 1, "Before")
        assertEquals(
            HistoricalCallReference.fingerprint(original),
            HistoricalCallReference.fingerprint(call(null, 1, "After")),
        )
        assertNotEquals(
            HistoricalCallReference.fingerprint(original),
            HistoricalCallReference.fingerprint(call("", 1, "Before")),
        )
        assertNotEquals(
            HistoricalCallReference.fingerprint(original),
            HistoricalCallReference.fingerprint(call(null, null, "Before")),
        )
        val reference = HistoricalCallReference.capture(original, 10)
        assertFalse(reference.sourceKeyHash.contains("fixture"))
        assertEquals(10L, reference.capturedAtMilliseconds)
    }

    @Test
    fun literalAuthoredSearchDoesNotSearchHistoricalIdentifiersAndToStringIsRedacted() {
        val record = record().copy(note = "Émilie 100%", tags = listOf("Review"))
        assertTrue(AnnotationContract.matches(record, "emilie"))
        assertTrue(AnnotationContract.matches(record, "100%"))
        assertTrue(AnnotationContract.matches(record, "REVIEW"))
        assertFalse(AnnotationContract.matches(record, "_"))
        assertFalse(record.toString().contains("Émilie"))
        assertFalse(AnnotationDraft(record.note, record.tags).toString().contains("Review"))
    }

    private fun call(account: String?, presentation: Int?, name: String) =
        CallRecord("fixture", "1", 1, 60, 1, name, "00123", presentation, account)

    private fun record() =
        AnnotationRecord(
            "00000000-0000-4000-8000-000000000001",
            0,
            1,
            1,
            "note",
            emptyList(),
            AnnotationOutcome.NONE,
        )
}
