// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import com.markobl.calllogsync.settings.CallTrackSettings
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Collections
import javax.inject.Inject
import kotlinx.coroutines.flow.first

internal data class PortableSettingsRestoreResult(
    val imported: Int,
    val unchanged: Int,
    val conflicts: Int,
)

/** Settings persistence only: importing cannot access providers, reminders or calendar delivery. */
internal interface PortableSettingsRepository {
    /** Include unsupported source-specific slots so review can disclose every exclusion. */
    suspend fun snapshot(): List<JournalSavedPreset>

    /** One selected, atomic batch; current identical/conflicting slots always stay unchanged. */
    suspend fun restore(presets: List<JournalSavedPreset>): PortableSettingsRestoreResult
}

internal class AndroidPortableSettingsRepository(private val settings: AndroidSettingsStore) :
    PortableSettingsRepository {
    @Inject constructor(@ApplicationContext context: Context) : this(AndroidSettingsStore(context))

    override suspend fun snapshot(): List<JournalSavedPreset> =
        Collections.unmodifiableList(settings.data.first().presets())

    override suspend fun restore(presets: List<JournalSavedPreset>): PortableSettingsRestoreResult {
        val selected = PortableSettingsContract.freeze(presets)
        if (selected.isEmpty()) return PortableSettingsRestoreResult(0, 0, 0)
        var result: PortableSettingsRestoreResult? = null
        settings.updateData { current ->
            val existing = current.presets().associateBy { it.slot }
            val additions = ArrayList<JournalSavedPreset>()
            var unchanged = 0
            var conflicts = 0
            for (preset in selected) {
                val stored = existing[preset.slot]
                when {
                    stored == null -> additions.add(preset)
                    stored == preset -> unchanged++
                    else -> conflicts++
                }
            }
            result = PortableSettingsRestoreResult(additions.size, unchanged, conflicts)
            if (additions.isEmpty()) {
                current
            } else {
                // Append only new rows; preserve existing protobuf rows and all unknown fields.
                val encoded = CallTrackSettings.getDefaultInstance().withPresets(additions)
                current
                    .toBuilder()
                    .addAllSavedJournalFilters(encoded.savedJournalFiltersList)
                    .build()
            }
        }
        return checkNotNull(result)
    }
}

@Module
@InstallIn(ViewModelComponent::class)
internal abstract class PortableSettingsModule {
    @Binds
    abstract fun repository(
        implementation: AndroidPortableSettingsRepository,
    ): PortableSettingsRepository
}
