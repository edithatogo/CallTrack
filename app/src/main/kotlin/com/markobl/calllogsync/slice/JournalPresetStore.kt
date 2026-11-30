// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import com.markobl.calllogsync.settings.CallTrackSettings
import com.markobl.calllogsync.settings.SavedJournalFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.first

internal interface JournalPresetStore {
    suspend fun read(): List<JournalSavedPreset>

    suspend fun update(slot: Int, expected: JournalSavedPreset?, replacement: JournalSavedPreset?)
}

internal class AndroidJournalPresetStore(private val settings: AndroidSettingsStore) :
    JournalPresetStore {
    @Inject constructor(@ApplicationContext context: Context) : this(AndroidSettingsStore(context))

    override suspend fun read(): List<JournalSavedPreset> = settings.data.first().presets()

    /** Keep other settings and slots; refuse a change if the reviewed slot was edited elsewhere. */
    override suspend fun update(
        slot: Int,
        expected: JournalSavedPreset?,
        replacement: JournalSavedPreset?,
    ) {
        require(slot in JournalSavedPreset.SLOTS) { "Invalid preset slot" }
        require(replacement == null || replacement.slot == slot) { "Mismatched preset slot" }
        settings.updateData { current ->
            val slots = current.presets()
            check(slots.find { it.slot == slot } == expected) { "Saved filter changed" }
            current.withPresets(slots.filterNot { it.slot == slot } + listOfNotNull(replacement))
        }
    }
}

internal fun CallTrackSettings.presets(): List<JournalSavedPreset> {
    val limit = JournalSavedPreset.SLOTS.count()
    require(savedJournalFiltersCount <= limit) { "Too many saved journal filters" }
    val presets = savedJournalFiltersList.map { saved ->
        JournalSavedPreset(
            saved.slot,
            JournalDatePreset.valueOf(saved.datePreset),
            if (saved.hasSource()) saved.source else null,
            saved.incoming,
            saved.outgoing,
            saved.missed,
            saved.other,
        )
    }
    require(presets.map { it.slot }.toSet().size == presets.size) { "Duplicate preset slot" }
    return presets.sortedBy { it.slot }
}

internal fun CallTrackSettings.withPresets(presets: List<JournalSavedPreset>): CallTrackSettings =
    toBuilder()
        .clearSavedJournalFilters()
        .addAllSavedJournalFilters(presets.sortedBy { it.slot }.map(::encodePreset))
        .build()

private fun encodePreset(preset: JournalSavedPreset): SavedJournalFilter =
    SavedJournalFilter.newBuilder()
        .setSlot(preset.slot)
        .setDatePreset(preset.date.name)
        .apply { preset.source?.let { setSource(it) } }
        .setIncoming(preset.incoming)
        .setOutgoing(preset.outgoing)
        .setMissed(preset.missed)
        .setOther(preset.other)
        .build()
