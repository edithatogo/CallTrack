// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.math.BigInteger
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordedCallIntervalsTest {
    @Test
    fun zeroNestedAdjacentAndPartlyOverlappingIntervals() {
        checkIntervals(emptyList(), 0, 0)
        checkIntervals(calls(1000L to 0L), 0, 0)
        checkIntervals(calls(2000L to 2L, 0L to 3L), 4000, 1000)
        checkIntervals(calls(100L to 2L, 200L to 1L, 300L to 1L), 2000, 2000)
        checkIntervals(calls(0L to 1L, 1000L to 1L, 3000L to 2L), 4000, 0)
        checkIntervals(calls(1L to 1L, 502L to 1L), 1501, 499)
    }

    @Test
    fun largeRecordedDurationsDoNotOverflow() {
        val big = BigInteger.valueOf(Long.MAX_VALUE) * BigInteger.valueOf(1000L)
        val result =
            recordedCallIntervals(
                calls(Long.MAX_VALUE to Long.MAX_VALUE, Long.MAX_VALUE to Long.MAX_VALUE),
            )
        assertEquals(big, result.coveredMillis)
        assertEquals(big, result.excessMillis)
    }

    @Test
    fun independentlyEnumeratedOccupancyAgreesForUnsortedSelections() {
        val random = Random(42)
        repeat(250) {
            val rows =
                calls(
                    *Array(random.nextInt(0, 10)) {
                        random.nextLong(0, 20) * 1000L to random.nextLong(0, 8)
                    },
                )
            val occupancy =
                rows.flatMap { row -> (row.start / 1000 until row.start / 1000 + row.seconds).toList() }
            val covered = occupancy.distinct().size.toLong() * 1000
            val total = occupancy.size.toLong() * 1000
            checkIntervals(rows.shuffled(random), covered, total - covered)
        }
    }

    private fun checkIntervals(calls: List<CallRecord>, covered: Long, excess: Long) {
        val result = recordedCallIntervals(calls)
        assertEquals(BigInteger.valueOf(covered), result.coveredMillis)
        assertEquals(BigInteger.valueOf(excess), result.excessMillis)
    }

    private fun calls(vararg rows: Pair<Long, Long>) =
        rows.mapIndexed { index, row ->
            CallRecord(
                "fixture",
                index.toString(),
                row.first,
                row.second,
                CallRecord.INCOMING,
                null,
                null,
                false,
                null,
            )
        }
}
