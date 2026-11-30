// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalDatePickerTest {
    @Test
    fun selectedUtcCalendarDateDoesNotShiftWithLocalTimezones() {
        val date = LocalDate.parse("2026-11-30")
        val selected = journalPickerInitialMillis(date.toString(), date)
        assertEquals("2026-11-30", journalPickerDate(requireNotNull(selected)))
    }

    @Test
    fun blankInvalidAndUnsupportedDatesFallBackToTheSnapshotDay() {
        val reference = LocalDate.parse("2024-02-29")
        for (value in listOf("", "not a date", "1899-01-01", "2101-01-01")) {
            val selected = journalPickerInitialMillis(value, reference)
            assertEquals(reference.toString(), journalPickerDate(requireNotNull(selected)))
        }
    }

    @Test
    fun outOfRangeSnapshotDoesNotInventASelection() {
        assertNull(journalPickerInitialMillis("", LocalDate.parse("1800-01-01")))
    }
}
