// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

/** User-authored rules stay in screen memory until explicit activation. */
internal data class RouteRuleDraft(
    val schedule: RouteSchedule = RouteSchedule.ALL,
    val callerDetails: CallerDetails = CallerDetails.FULL,
    val minimumSeconds: String = "0",
    val excludeHidden: Boolean = false,
    val excludedNumbers: String = "",
) {
    fun parse(): RouteRules {
        require(excludedNumbers.length <= MAXIMUM_EXCLUSION_TEXT) { "Exclusion list too long" }
        val rows =
            excludedNumbers.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
        require(rows.size <= RouteRules.MAXIMUM_EXCLUSIONS) { "Too many exclusions" }
        return RouteRules(
            schedule,
            callerDetails,
            requireNotNull(minimumSeconds.trim().toLongOrNull()) { "Invalid minimum duration" },
            excludeHidden,
            rows.toSet(),
        )
    }

    companion object {
        const val MAXIMUM_EXCLUSION_TEXT = 4096

        fun from(rules: RouteRules) =
            RouteRuleDraft(
                rules.schedule,
                rules.callerDetails,
                rules.minimumSeconds.toString(),
                rules.excludeHidden,
                rules.excludedNumbers.sorted().joinToString("\n"),
            )
    }
}

/** Counts only: never retains a raw call, cached name, number or source-record identifier. */
internal data class RoutingPreview(
    val capturedAt: Long,
    val timezone: String,
    val loaded: Int,
    val truncated: Boolean,
    val destinations: List<Destination>,
) {
    data class Destination(val calendar: Long, val selected: Int, val matched: Int)

    companion object {
        fun evaluate(
            snapshot: JournalSnapshot,
            routes: Map<Long, Set<String>>,
            rules: Map<Long, RouteRules>,
            incoming: Boolean,
            outgoing: Boolean,
            missed: Boolean,
            directory: AccountDirectory = AccountDirectory.EMPTY,
            held: Map<Long, Set<String>> = emptyMap(),
        ): RoutingPreview =
            RoutingPreview(
                snapshot.capturedAt,
                snapshot.timezone,
                snapshot.calls.size,
                snapshot.truncated,
                routes.toSortedMap().map { (calendar, sources) ->
                    val blocked = held[calendar].orEmpty()
                    val selected =
                        ScanDelivery.Policy(
                            0,
                            incoming,
                            outgoing,
                            missed,
                            sources,
                            heldSources = blocked,
                        )
                    val policy =
                        ScanDelivery.Policy(
                            0,
                            incoming,
                            outgoing,
                            missed,
                            sources,
                            rules[calendar] ?: RouteRules.DEFAULT,
                            snapshot.timezone,
                            heldSources = blocked,
                        )
                    Destination(
                        calendar,
                        reviewRows(snapshot.calls, selected, directory).size,
                        reviewRows(snapshot.calls, policy, directory).size,
                    )
                },
            )
    }
}
