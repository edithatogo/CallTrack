// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowUpPreviewTest {
    @Test
    fun onlyMissedCallsInSnapshotOrderWithinBound() {
        assertTrue(missedFollowUpRows(emptyList()).isEmpty())
        assertTrue(missedFollowUpRows(listOf(row(4, CallRecord.INCOMING))).isEmpty())
        val rows = missedFollowUpRows((1..20).reversed().map { row(it) })
        assertEquals(10, rows.size)
        assertEquals((11..20).reversed().map(Int::toLong), rows.map { it.whenMillis })
    }

    @Test
    fun labelsRespectPresentationAndNeverFallBackToPhoneNumber() {
        val hidden = missedFollowUpRows(listOf(row(2, visible = false))).single()
        assertNull(hidden.label)
        assertNull(missedFollowUpRows(listOf(row(3, name = "  "))).single().label)
        val long = missedFollowUpRows(listOf(row(3, name = "x".repeat(1000)))).single()
        assertEquals(160, long.label?.length)
        val visible = missedFollowUpRows(listOf(row(4))).single()
        assertEquals("Caller4", visible.label)
        assertFalse(visible.toString().contains("Caller4"))
        assertFalse(visible.toString().contains("12025550123"))
    }

    @Test
    fun previewStateDefensivelyCopiesRowsAndCanDiscardCallerLane() {
        val mutable = mutableListOf(FollowUpPreviewRow(1000, "Synthetic"))
        val previews = FollowUpPreviews(mutable, mutable, mutable)
        mutable.clear()
        assertEquals(1, previews.calls?.size)
        assertEquals(1, previews.notes?.size)
        assertEquals(1, previews.callbacks?.size)
        val restricted = previews.withoutCalls()
        assertNull(restricted.calls)
        assertEquals(previews.notes, restricted.notes)
        assertEquals(previews.callbacks, restricted.callbacks)
    }

    private fun row(
        id: Int,
        type: Int = CallRecord.MISSED,
        visible: Boolean = true,
        name: String? = "Caller$id",
    ) =
        CallRecord(
            "synthetic",
            id.toString(),
            id.toLong(),
            0,
            type,
            name,
            "+12025550123",
            visible,
            null,
        )
}
