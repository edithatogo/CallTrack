// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.math.BigInteger

/** Whole recorded intervals for the applied selection, not observed work or billable time. */
internal data class RecordedCallIntervals(
    val coveredMillis: BigInteger,
    val excessMillis: BigInteger,
)

internal fun recordedCallIntervals(calls: List<CallRecord>): RecordedCallIntervals {
    var covered = BigInteger.ZERO
    var total = BigInteger.ZERO
    var end = BigInteger.ZERO
    for (call in calls.sortedBy { it.start }) {
        if (call.seconds == 0L) continue
        val start = BigInteger.valueOf(call.start)
        val duration = BigInteger.valueOf(call.seconds) * BigInteger.valueOf(1000L)
        val nextEnd = start + duration
        total += duration
        covered += (nextEnd - maxOf(start, end)).max(BigInteger.ZERO)
        end = maxOf(end, nextEnd)
    }
    return RecordedCallIntervals(covered, total - covered)
}
