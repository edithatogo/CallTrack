// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/** A captured historical reference. Equality never authorizes attaching it to a current row. */
internal data class HistoricalCallReference(
    val version: Int,
    val sourceKeyHash: String,
    val binding: String,
    val startedAtMilliseconds: Long,
    val durationSeconds: Long,
    val type: Int,
    val source: String?,
    val capturedAtMilliseconds: Long,
) {
    fun validate() {
        require(version == VERSION && isHash(sourceKeyHash) && isHash(binding)) {
            "Invalid historical reference"
        }
        require(startedAtMilliseconds >= 0 && durationSeconds >= 0 && capturedAtMilliseconds >= 0) {
            "Invalid historical time"
        }
        require(source == null || source == CallRecord.PHONE || CallRecord.isAppSource(source)) {
            "Invalid historical source"
        }
    }

    companion object {
        const val VERSION = 1
        private val HASH = Regex("[0-9a-f]{64}")

        fun isHash(value: String): Boolean = HASH.matches(value)

        fun capture(call: CallRecord, capturedAt: Long): HistoricalCallReference =
            HistoricalCallReference(
                    VERSION,
                    hash(call.key()),
                    fingerprint(call),
                    call.start,
                    call.seconds,
                    call.type,
                    call.source,
                    capturedAt,
                )
                .also { it.validate() }

        fun fingerprint(call: CallRecord): String {
            val account = call.phoneAccountId?.let { "${it.length}:$it" } ?: "-1:"
            return hash("annotation-reference-v1|${PagedCalls.binding(call)}|$account")
        }

        private fun hash(value: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray(StandardCharsets.UTF_8))
                .toHexString()
    }
}
