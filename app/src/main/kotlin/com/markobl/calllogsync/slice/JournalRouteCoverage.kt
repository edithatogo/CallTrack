// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

internal enum class CurrentRouteMatch {
    RULE_MATCH,
    RULE_EXCLUDED,
    PAUSED,
}

/** No raw destination IDs, caller identities or permission to repeat delivery. */
internal data class JournalRouteCoverageRow(
    val ordinal: Int,
    val match: CurrentRouteMatch,
    val localState: DurableDelivery.State?,
)

internal data class JournalRouteCoverage(
    val routes: List<JournalRouteCoverageRow>,
    val outsideCurrent: Int,
    val incompleteLocalEvidence: Boolean,
)

/** Compare the current saved activation with already identity-matched historical local evidence. */
internal fun currentJournalRouteCoverage(
    settings: ActivationControl.Settings?,
    call: CallRecord,
    review: JournalDeliveryReview,
): JournalRouteCoverage? {
    if (settings == null || review.problem != null) return null
    val routes = settings.destinations.keys.sorted()
    if (routes.size > JOURNAL_DELIVERY_LIMIT) return null
    val retained = review.records.associate { it.calendar to it.state }
    if (retained.size != review.records.size) return null
    val rows = routes.mapIndexed { index, calendar ->
        val match =
            when {
                !settings.enabled -> CurrentRouteMatch.PAUSED
                settings.policy(calendar).includes(call) -> CurrentRouteMatch.RULE_MATCH
                else -> CurrentRouteMatch.RULE_EXCLUDED
            }
        JournalRouteCoverageRow(index + 1, match, retained[calendar])
    }
    return JournalRouteCoverage(
        rows,
        retained.keys.count { it !in settings.destinations },
        review.truncated || review.excluded > 0,
    )
}
