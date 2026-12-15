// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

internal enum class RouteChoice {
    OFF,
    AUTOMATIC,
    REVIEW,
}

/** An explicit edit can release a hold. Discovery can only add one. */
internal data class RouteDraft(
    val destinations: Map<Long, Set<String>> = emptyMap(),
    val bindings: Map<Long, String> = emptyMap(),
    val reviews: Map<Long, Set<String>> = emptyMap(),
    val held: Map<Long, Set<String>> = emptyMap(),
) {
    private fun Map<Long, Set<String>>.setMembership(
        calendar: Long,
        source: String,
        included: Boolean,
    ): Map<Long, Set<String>> {
        val old = this[calendar].orEmpty()
        val updated = if (included) old + source else old - source
        return if (updated.isEmpty()) this - calendar else this + (calendar to updated)
    }

    fun choice(calendar: Long, source: String): RouteChoice =
        when {
            source !in destinations[calendar].orEmpty() -> RouteChoice.OFF
            source in reviews[calendar].orEmpty() -> RouteChoice.REVIEW
            else -> RouteChoice.AUTOMATIC
        }

    fun edit(calendar: Long, binding: String?, source: String, choice: RouteChoice): RouteDraft {
        val adding = choice != RouteChoice.OFF
        val previous = bindings[calendar]
        if (adding && binding == null) return this
        if (adding && previous != null && binding != previous) return this
        val next = destinations.setMembership(calendar, source, adding)
        return RouteDraft(
            next,
            when {
                calendar !in next -> bindings - calendar
                adding -> bindings + (calendar to checkNotNull(binding))
                else -> bindings
            },
            reviews.setMembership(calendar, source, choice == RouteChoice.REVIEW),
            held.setMembership(calendar, source, false),
        )
    }

    fun reconcile(current: Map<Long, String>, unavailable: Set<String>): RouteDraft {
        val holds =
            destinations
                .mapValues { (id, sources) ->
                    if (id !in current || (id in bindings && bindings[id] != current[id])) {
                        sources
                    } else {
                        held[id].orEmpty() + sources.intersect(unavailable)
                    }
                }
                .filterValues { it.isNotEmpty() }
        return copy(held = holds)
    }
}

internal fun ActivationControl.Settings.toDraft() =
    RouteDraft(destinations, calendarBindings, reviewSources, heldSources)

internal fun ActivationControl.Settings.withUnavailableRoutes(
    current: Map<Long, String>,
    unavailable: Set<String>,
): ActivationControl.Settings {
    val held = toDraft().reconcile(current, unavailable).held
    if (held == heldSources) return this
    return ActivationControl.Settings(
        generation,
        enabled,
        destinations,
        timezone,
        start,
        incoming,
        outgoing,
        missed,
        calendarBindings,
        routingRules,
        reviewSources,
        held,
    )
}
