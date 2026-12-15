// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

internal const val JOURNAL_DELIVERY_LIMIT = 50

/** Identity evidence only: no event payload or authority to repair or repeat delivery. */
internal data class JournalDeliveryRecord(
    val sourceKey: String,
    val calendar: Long,
    val state: DurableDelivery.State,
    val sourceSignature: String?,
    val facts: DurableDelivery.SourceFacts?,
) {
    override fun toString(): String = "JournalDeliveryRecord(state=$state)"
}

internal data class JournalDeliveryReview(
    val records: List<JournalDeliveryRecord>,
    val excluded: Int = 0,
    val truncated: Boolean = false,
    val problem: JournalDeliveryProblem? = null,
    val routeCoverage: JournalRouteCoverage? = null,
)

internal enum class JournalDeliveryProblem {
    UNKNOWN_SOURCE,
    SOURCE_MISSING,
    SOURCE_CHANGED,
}

/** Match retained source identity to an unchanged selected row, never to similar call facts. */
internal fun matchJournalDeliveries(
    selected: CallRecord,
    current: CallRecord?,
    records: List<JournalDeliveryRecord>,
): JournalDeliveryReview {
    require(records.size <= JOURNAL_DELIVERY_LIMIT + 1) { "Delivery review limit exceeded" }
    require(records.map { it.calendar }.distinct().size == records.size) {
        "Duplicate delivery destination"
    }
    val source = selected.source
    val problem =
        when {
            source == null || (source != CallRecord.PHONE && !CallRecord.isAppSource(source)) ->
                JournalDeliveryProblem.UNKNOWN_SOURCE

            current == null -> JournalDeliveryProblem.SOURCE_MISSING

            HistoricalCallReference.fingerprint(selected) !=
                HistoricalCallReference.fingerprint(current) ->
                JournalDeliveryProblem.SOURCE_CHANGED

            else -> null
        }
    if (problem != null) return JournalDeliveryReview(emptyList(), problem = problem)

    val key = selected.key()
    val signature = CallIdentity.signature(selected)
    val bounded = records.take(JOURNAL_DELIVERY_LIMIT)
    val matched = bounded.filter { it.matchesJournalCall(selected, key, signature) }
    return JournalDeliveryReview(
        records = matched,
        excluded = bounded.size - matched.size,
        truncated = records.size > JOURNAL_DELIVERY_LIMIT,
    )
}

private fun JournalDeliveryRecord.matchesJournalCall(
    selected: CallRecord,
    key: String,
    signature: String,
): Boolean {
    if (sourceKey != key || calendar < 0 || state == DurableDelivery.State.LEGACY) return false
    if (sourceSignature != signature) return false
    val retained = facts ?: return false
    val sameFacts =
        retained.start == selected.start &&
            retained.seconds == selected.seconds &&
            retained.type == selected.type
    val samePresentation =
        retained.presentationSupplied == selected.presentationSupplied &&
            retained.presentation == selected.numberPresentation
    return sameFacts && samePresentation
}
