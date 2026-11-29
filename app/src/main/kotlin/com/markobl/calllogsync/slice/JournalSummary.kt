// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.math.BigInteger
import java.time.Instant
import java.time.ZoneId

internal data class JournalGroup(val label: String, val count: Int, val seconds: BigInteger)

/** Source durations, including zero, never calendar marker lengths or per-destination receipts. */
internal class JournalSummary private constructor(calls: List<CallRecord>, zone: ZoneId) {
    val count = calls.size
    val incoming = calls.count { it.type == CallRecord.INCOMING }
    val outgoing = calls.count { it.type == CallRecord.OUTGOING }
    val missed = calls.count { it.type == CallRecord.MISSED }
    val other = count - incoming - outgoing - missed
    val seconds: BigInteger = totalSeconds(calls)
    val days: List<JournalGroup> =
        groups(calls) { Instant.ofEpochMilli(it.start).atZone(zone).toLocalDate().toString() }
            .sortedByDescending { it.label }
    val sources: List<JournalGroup> = groups(calls, CallJournal::source).sortedBy { it.label }

    companion object {
        fun of(calls: List<CallRecord>, timezone: String) =
            JournalSummary(calls, ZoneId.of(timezone))

        private fun groups(calls: List<CallRecord>, key: (CallRecord) -> String) =
            calls.groupBy(key).map { (label, values) ->
                JournalGroup(label, values.size, totalSeconds(values))
            }

        private fun totalSeconds(calls: List<CallRecord>): BigInteger =
            calls.fold(BigInteger.ZERO) { total, call ->
                total.add(BigInteger.valueOf(call.seconds))
            }
    }
}
