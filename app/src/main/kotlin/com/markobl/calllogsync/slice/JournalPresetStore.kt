// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import com.markobl.calllogsync.settings.CallTrackSettings
import com.markobl.calllogsync.settings.SavedJournalFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Explicit slot replacement only; all other typed settings are preserved atomically. */
internal class JournalPresetStore(private val settings: AndroidSettingsStore) {
    suspend fun read(): List<JournalSavedPreset> =
        withContext(Dispatchers.IO) { settings.read().presets() }

    suspend fun save(preset: JournalSavedPreset) {
        withContext(Dispatchers.IO) {
            settings.update { current ->
                val revised = current.presets().filterNot { it.slot == preset.slot } + preset
                current.withPresets(revised)
            }
        }
    }

    suspend fun clear(slot: Int) {
        require(slot in JournalSavedPreset.SLOTS) { "Invalid preset slot" }
        withContext(Dispatchers.IO) {
            settings.update { current ->
                current.withPresets(current.presets().filterNot { it.slot == slot })
            }
        }
    }
}

internal fun CallTrackSettings.presets(): List<JournalSavedPreset> {
    val limit = JournalSavedPreset.SLOTS.count()
    require(savedJournalFiltersCount <= limit) { "Too many saved journal filters" }
    val presets =
        savedJournalFiltersList.map { saved ->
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
