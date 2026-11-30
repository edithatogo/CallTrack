// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class JournalSavedPresetTest {
    @Test
    fun captureAndRecallRelativeDatesWithoutPersistingSearchFields() {
        val original = snapshot("2026-11-30T12:00:00Z")
        val selected =
            original.dateFilter(
                JournalDatePreset.WEEK,
                JournalFilter(
                    text = "Synthetic transient query",
                    source = "org.example.calls",
                    incoming = false,
                    searchNumbers = false,
                ),
            )
        val preset = requireNotNull(JournalSavedPreset.capture(1, original, selected))
        val expected =
            JournalSavedPreset(
                1,
                JournalDatePreset.WEEK,
                "org.example.calls",
                false,
                true,
                true,
                true,
            )
        assertEquals(expected, preset)
        val draft = JournalFilter(text = "A new transient query", searchNames = false)
        assertEquals(
            draft.copy(
                fromDate = "2026-12-07",
                toDate = "2026-12-14",
                source = "org.example.calls",
                incoming = false,
            ),
            preset.applyTo(snapshot("2026-12-08T12:00:00Z"), draft),
        )
    }

    @Test
    fun customRangeDoesNotSilentlyBecomeARelativePreset() {
        val original = snapshot("2026-11-30T12:00:00Z")
        assertNull(
            JournalSavedPreset.capture(
                2,
                original,
                JournalFilter(fromDate = "2026-11-15", toDate = "2026-12-13"),
            ),
        )
        assertEquals(
            JournalDatePreset.ALL,
            JournalSavedPreset.capture(3, original, JournalFilter())?.date,
        )
    }

    @Test
    fun invalidSlotAndCallerNumberCannotBecomePersistedSource() {
        val preset = JournalSavedPreset(1, JournalDatePreset.ALL, null, true, true, true, true)
        assertThrows(IllegalArgumentException::class.java) { preset.copy(slot = 4) }
        assertThrows(IllegalArgumentException::class.java) { preset.copy(source = "001234567") }
        assertThrows(IllegalArgumentException::class.java) {
            preset.copy(source = "a." + "b".repeat(255))
        }
    }

    private fun snapshot(at: String) =
        JournalSnapshot(emptyList(), Instant.parse(at).toEpochMilli(), "UTC", false)
}
