// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

/** A named slot contains filter choices only, never a search query or call record. */
internal data class JournalSavedPreset(
    val slot: Int,
    val date: JournalDatePreset,
    val source: String?,
    val incoming: Boolean,
    val outgoing: Boolean,
    val missed: Boolean,
    val other: Boolean,
) {
    init {
        require(slot in SLOTS) { "Invalid preset slot" }
        require(source == null || validPresetSource(source)) { "Invalid preset source" }
    }

    fun applyTo(snapshot: JournalSnapshot, draft: JournalFilter): JournalFilter =
        snapshot.dateFilter(
            date,
            draft.copy(
                source = source,
                incoming = incoming,
                outgoing = outgoing,
                missed = missed,
                other = other,
            ),
        )

    companion object {
        val SLOTS = 1..3
        private const val MAX_SOURCE_LENGTH = 255

        private fun validPresetSource(source: String): Boolean {
            val known = source == CallRecord.PHONE || source == CallJournal.UNKNOWN_SOURCE
            return source.length <= MAX_SOURCE_LENGTH && (known || CallRecord.isAppSource(source))
        }

        fun capture(
            slot: Int,
            snapshot: JournalSnapshot,
            filter: JournalFilter,
        ): JournalSavedPreset? {
            val matching = JournalDatePreset.entries.firstOrNull {
                val dates = snapshot.dateFilter(it, filter)
                dates.fromDate == filter.fromDate && dates.toDate == filter.toDate
            }
            val relative = matching ?: return null
            return JournalSavedPreset(
                slot,
                relative,
                filter.source,
                filter.incoming,
                filter.outgoing,
                filter.missed,
                filter.other,
            )
        }
    }
}
