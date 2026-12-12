// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AuthoredNoteSummaryPolicyTest {
    @Test
    fun acceptsValidNonClinicalNoteWithinBoundsAndSupportedLanguage() {
        val record = note("Discussed delivery schedule for the community workshop on Friday.")
        val validated = checkNotNull(AuthoredNoteSummaryPolicy.validate(record, Locale.ENGLISH))
        assertEquals(record.id, validated.annotationId)
        assertEquals(record.revision, validated.sourceRevision)
        assertEquals("en", validated.languageTag)
        assertFalse(validated.toString().contains("workshop"))

        val german = AuthoredNoteSummaryPolicy.validate(record, Locale.GERMAN)
        assertNotNull(german)
        assertEquals("de", german?.languageTag)
    }

    @Test
    fun rejectsTooShortOversizedUnsupportedLanguageAndControlCharactersWithoutTruncating() {
        val shortNote = note("Too short")
        assertNull(AuthoredNoteSummaryPolicy.validate(shortNote, Locale.ENGLISH))

        val oversized = note("a".repeat(AuthoredNoteSummaryPolicy.MAX_INPUT_CHARS + 1))
        assertNull(AuthoredNoteSummaryPolicy.validate(oversized, Locale.ENGLISH))

        val validText = "Discussed delivery schedule for the community workshop on Friday."
        assertNull(AuthoredNoteSummaryPolicy.validate(note(validText), Locale.FRENCH))

        val withControl = note("Discussed delivery \u0007 schedule for the community workshop.")
        assertNull(AuthoredNoteSummaryPolicy.validate(withControl, Locale.ENGLISH))
    }

    @Test
    fun sanitizesGeneratedOutputBoundsAndRejectsInvalidText() {
        assertEquals(
            "Follow up on workshop timing.",
            AuthoredNoteSummaryPolicy.sanitizeOutput("  Follow up on workshop timing.  "),
        )
        assertNull(AuthoredNoteSummaryPolicy.sanitizeOutput("   "))
        assertNull(
            AuthoredNoteSummaryPolicy.sanitizeOutput(
                "x".repeat(AuthoredNoteSummaryPolicy.MAX_OUTPUT_CHARS + 1),
            ),
        )
        assertNull(AuthoredNoteSummaryPolicy.sanitizeOutput("Bad\u0000control"))
    }

    private fun note(text: String) =
        AnnotationRecord(
            id = "00000000-0000-4000-8000-000000000010",
            revision = 2L,
            createdAtMilliseconds = 1_000L,
            updatedAtMilliseconds = 2_000L,
            note = text,
            tags = listOf("Logistics"),
            outcome = AnnotationOutcome.FOLLOW_UP,
        )
}
