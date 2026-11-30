// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalRelatedHistoryTest {
    @Test
    fun relatedCallsRequireExactNumberSourceAndNamespace() {
        val selected = call("9")
        val related = call("8")
        val rows =
            listOf(
                selected,
                related,
                call("7", number = "123"),
                call("6", source = "org.example.calls"),
                call("5", namespace = "other"),
                call("4", presentation = 2),
                call("3", number = null),
                call("2", source = null),
            )
        assertEquals(listOf(related), relatedJournalCalls(selected, rows))
    }

    @Test
    fun hiddenOrUnknownIdentitiesDoNotProduceRelatedHistory() {
        val rows = listOf(call("9"))
        for (selected in
            listOf(
                call("1", presentation = 2),
                call("2", number = " "),
                call("3", source = null),
                call("4", source = "unattributed"),
            )) {
            assertNull(relatedJournalCalls(selected, rows))
        }
    }

    @Test
    fun visibleKnownNumberWithNoOtherMatchIsAnEmptyResult() {
        val selected = call("1")
        assertEquals(emptyList<CallRecord>(), relatedJournalCalls(selected, listOf(selected)))
    }

    private fun call(
        id: String,
        number: String? = "00123",
        source: String? = CallRecord.PHONE,
        namespace: String = "fixture",
        presentation: Int = 1,
    ) = CallRecord(namespace, id, 1000, 20, 1, "Fixture", number, presentation, null, source)
}
