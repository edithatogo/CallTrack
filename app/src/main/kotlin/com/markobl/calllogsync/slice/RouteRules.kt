// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.util.Collections

enum class CallerDetails {
    FULL,
    NAME_ONLY,
    NONE,
}

enum class RouteSchedule {
    ALL,
    WEEKDAYS,
    WEEKENDS,
    WORK_HOURS,
}

/** One destination's restrictive filters; source/type selection remains the outer boundary. */
class RouteRules(
    val schedule: RouteSchedule = RouteSchedule.ALL,
    val callerDetails: CallerDetails = CallerDetails.FULL,
    val minimumSeconds: Long = 0,
    val excludeHidden: Boolean = false,
    excludedNumbers: Set<String> = emptySet(),
) {
    val excludedNumbers: Set<String>

    init {
        require(minimumSeconds in 0..MAXIMUM_MINIMUM_SECONDS) { "Invalid minimum duration" }
        require(excludedNumbers.size <= MAXIMUM_EXCLUSIONS) { "Too many excluded numbers" }
        this.excludedNumbers =
            Collections.unmodifiableSet(
                excludedNumbers.map { requireNotNull(dialNumber(it)) { "Invalid number" } }.toSet(),
            )
    }

    fun includes(call: CallRecord, timezone: String): Boolean {
        if (call.seconds < minimumSeconds || (excludeHidden && !call.identityAllowed)) return false
        if (!numberAllowed(call)) return false
        return timeAllowed(call.start, timezone)
    }

    private fun numberAllowed(call: CallRecord): Boolean {
        if (excludedNumbers.isEmpty()) return true
        if (!call.identityAllowed) return false
        val number = dialNumber(call.number) ?: return false
        return number !in excludedNumbers
    }

    private fun timeAllowed(start: Long, timezone: String): Boolean {
        if (schedule == RouteSchedule.ALL) return true
        val local = Instant.ofEpochMilli(start).atZone(ZoneId.of(timezone, ZoneId.SHORT_IDS))
        val weekend = local.dayOfWeek == DayOfWeek.SATURDAY || local.dayOfWeek == DayOfWeek.SUNDAY
        return when (schedule) {
            RouteSchedule.ALL -> true

            RouteSchedule.WEEKDAYS -> !weekend

            RouteSchedule.WEEKENDS -> weekend

            RouteSchedule.WORK_HOURS ->
                !weekend && local.hour in WORK_START_HOUR until WORK_END_HOUR
        }
    }

    fun copy(
        schedule: RouteSchedule = this.schedule,
        callerDetails: CallerDetails = this.callerDetails,
        minimumSeconds: Long = this.minimumSeconds,
        excludeHidden: Boolean = this.excludeHidden,
        excludedNumbers: Set<String> = this.excludedNumbers,
    ): RouteRules =
        RouteRules(schedule, callerDetails, minimumSeconds, excludeHidden, excludedNumbers)

    override fun equals(other: Any?): Boolean =
        other is RouteRules &&
            schedule == other.schedule &&
            callerDetails == other.callerDetails &&
            minimumSeconds == other.minimumSeconds &&
            excludeHidden == other.excludeHidden &&
            excludedNumbers == other.excludedNumbers

    override fun hashCode(): Int =
        listOf(schedule, callerDetails, minimumSeconds, excludeHidden, excludedNumbers).hashCode()

    companion object {
        val DEFAULT = RouteRules()
        const val MAXIMUM_EXCLUSIONS = 50
        const val MAXIMUM_MINIMUM_SECONDS = 86_400L
        private const val MAXIMUM_NUMBER_LENGTH = 64
        private const val MAXIMUM_DIGITS = 32
        private const val WORK_START_HOUR = 9
        private const val WORK_END_HOUR = 17

        /** Exact dial strings after removing common formatting; no country/region inference. */
        fun dialNumber(value: String?): String? {
            if (value.isNullOrBlank() || value.length > MAXIMUM_NUMBER_LENGTH) return null
            val normalized = StringBuilder()
            for (character in value) {
                when {
                    character in '0'..'9' -> normalized.append(character)
                    character == '+' && normalized.isEmpty() -> normalized.append(character)
                    character in " ()-.\t\r\n" -> Unit
                    else -> return null
                }
            }
            val digits = normalized.count { it in '0'..'9' }
            return normalized.toString().takeIf { digits in 1..MAXIMUM_DIGITS }
        }
    }
}
