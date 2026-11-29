// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.time.Instant
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class CallbackPolicyTest {
    @Test
    fun remindersDefaultOffAndAuthoredIdentityDoesNotDependOnACall() {
        val draft =
            CallbackDraft(label = "Fixture", date = "2026-11-29", time = "10:00", timezone = "UTC")
        val row = CallbackPolicy.record(draft, null, NOW)
        assertEquals(draft.id, row.id)
        assertEquals(null, row.annotationId)
        assertEquals(null, row.number)
        assertFalse(row.reminderEnabled)
        assertEquals(CallbackReminderState.OFF, row.reminderState)
    }

    @Test
    fun dueInstantSurvivesDeviceTimezoneChangesAndRejectsDstGapsAndAmbiguity() {
        val draft =
            CallbackDraft(date = "2026-11-29", time = "10:00", timezone = "Australia/Brisbane")
        val prior = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            val expected = Instant.parse("2026-11-29T00:00:00Z").toEpochMilli()
            assertEquals(expected, CallbackPolicy.due(draft))
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
            assertEquals(expected, CallbackPolicy.due(draft))
            for ((date, time) in listOf("2026-03-08" to "02:30", "2026-11-01" to "01:30")) {
                assertThrows(IllegalArgumentException::class.java) {
                    CallbackPolicy.due(
                        draft.copy(date = date, time = time, timezone = "America/New_York"),
                    )
                }
            }
        } finally {
            TimeZone.setDefault(prior)
        }
    }

    @Test
    fun dialerAcceptsOnlyAnExplicitOrdinaryNumberAndNeverAServiceCodeOrUri() {
        assertEquals("+61400123456", CallbackPolicy.dialable("+61 (400) 123-456"))
        for (value in
            listOf("*21#", "tel:5550100", "555\n0100", "++123", "12", "123;456", "١٢٣٤")) {
            assertThrows(IllegalArgumentException::class.java) { CallbackPolicy.dialable(value) }
        }
    }

    @Test
    fun editingKeepsIdentityAndCreationTimeButAdvancesRevisionAndGeneration() {
        val draft =
            CallbackDraft(label = "Fixture", date = "2026-11-29", time = "10:00", timezone = "UTC")
        val original = CallbackPolicy.record(draft, null, NOW)
        val edited =
            CallbackPolicy.record(
                CallbackPolicy.edit(original).copy(label = "Reviewed"),
                original,
                NOW + 1,
            )
        assertEquals(original.id, edited.id)
        assertEquals(original.createdAtMilliseconds, edited.createdAtMilliseconds)
        assertEquals(2, edited.revision)
        assertEquals(2, edited.generation)
        assertEquals(original.dueAtMilliseconds, edited.dueAtMilliseconds)
    }

    private companion object {
        const val NOW = 1_796_000_000_000L
    }
}
