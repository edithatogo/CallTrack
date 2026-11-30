// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

/** Exact observed number and source within one loaded snapshot, never a person identifier. */
internal fun relatedJournalCalls(
    selected: CallRecord,
    calls: List<CallRecord>,
): List<CallRecord>? {
    val number = selected.number
    val source = selected.source ?: return null
    if (!selected.identityAllowed || number.isNullOrBlank()) return null
    if (source != CallRecord.PHONE && !CallRecord.isAppSource(source)) return null
    return calls.filter {
        it.key() != selected.key() &&
            it.namespace == selected.namespace &&
            it.identityAllowed &&
            it.source == source &&
            it.number == number
    }
}
