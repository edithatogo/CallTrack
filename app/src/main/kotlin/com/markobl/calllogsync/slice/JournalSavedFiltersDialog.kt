// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.icu.text.ListFormatter
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R

internal sealed interface JournalSavedFilterAction {
    data object Open : JournalSavedFilterAction

    data object Close : JournalSavedFilterAction

    data class Recall(val slot: Int) : JournalSavedFilterAction

    data class Save(val slot: Int) : JournalSavedFilterAction

    data class Clear(val slot: Int) : JournalSavedFilterAction
}

@Immutable
internal data class JournalSavedFiltersUiState(
    val draft: JournalSavedPreset?,
    val slots: List<JournalSavedPreset>? = null,
    val writing: Boolean = false,
    @get:StringRes val status: Int? = R.string.journal_presets_loading,
)

@Composable
internal fun JournalSavedFiltersDialog(
    state: JournalSavedFiltersUiState,
    onAction: (JournalSavedFilterAction) -> Unit,
) {
    val close = { onAction(JournalSavedFilterAction.Close) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.journal_saved_filters)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.journal_preset_explanation))
                state.status?.let {
                    Text(
                        stringResource(it),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                state.slots?.let { slots ->
                    val draft = state.draft
                    Text(
                        if (draft == null) {
                            stringResource(R.string.journal_preset_unavailable)
                        } else {
                            stringResource(R.string.journal_preset_current, presetSummary(draft))
                        },
                    )
                    JournalSavedPreset.SLOTS.forEach { slot ->
                        HorizontalDivider()
                        JournalSavedFilterSlot(
                            slot,
                            slots.find { it.slot == slot },
                            canSave = draft != null,
                            enabled = !state.writing,
                            onAction,
                        )
                    }
                }
            }
        },
        confirmButton = {
            ActionButton(
                stringResource(R.string.journal_preset_close),
                "journal_saved_filters_close",
                !state.writing,
                close,
                style = ButtonStyle.Text,
            )
        },
    )
}

@Composable
private fun JournalSavedFilterSlot(
    slot: Int,
    preset: JournalSavedPreset?,
    canSave: Boolean,
    enabled: Boolean,
    onAction: (JournalSavedFilterAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeading(stringResource(R.string.journal_preset_slot, slot))
        Text(
            if (preset == null) {
                stringResource(R.string.journal_preset_empty)
            } else {
                presetSummary(preset)
            },
            Modifier.testTag("journal_preset_slot_${slot}_summary"),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (preset != null) {
                ActionButton(
                    stringResource(R.string.journal_preset_use, slot),
                    "journal_preset_recall_$slot",
                    enabled,
                    { onAction(JournalSavedFilterAction.Recall(slot)) },
                    style = ButtonStyle.Tonal,
                )
            }
            ActionButton(
                stringResource(
                    if (preset == null) {
                        R.string.journal_preset_save
                    } else {
                        R.string.journal_preset_replace
                    },
                    slot,
                ),
                "journal_preset_save_$slot",
                enabled && canSave,
                { onAction(JournalSavedFilterAction.Save(slot)) },
                style = ButtonStyle.Text,
            )
            if (preset != null) {
                ActionButton(
                    stringResource(R.string.journal_preset_clear, slot),
                    "journal_preset_clear_$slot",
                    enabled,
                    { onAction(JournalSavedFilterAction.Clear(slot)) },
                    style = ButtonStyle.Text,
                )
            }
        }
    }
}

@Composable
private fun presetSummary(preset: JournalSavedPreset): String {
    val date =
        stringResource(
            if (preset.date == JournalDatePreset.ALL) {
                R.string.journal_preset_any_date
            } else {
                preset.date.label()
            },
        )
    val source = journalSourceLabel(preset.source ?: CallJournalViewModel.ALL_SOURCES)
    val types =
        listOfNotNull(
            if (preset.incoming) stringResource(R.string.auto_incoming) else null,
            if (preset.outgoing) stringResource(R.string.auto_outgoing) else null,
            if (preset.missed) stringResource(R.string.auto_missed) else null,
            if (preset.other) stringResource(R.string.journal_other) else null,
        )
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { ListFormatter.getInstance(locale) }
    val directions =
        when (types.size) {
            0 -> stringResource(R.string.journal_preset_no_types)
            4 -> stringResource(R.string.journal_preset_all_types)
            else -> formatter.format(types)
        }
    return stringResource(R.string.journal_preset_summary, date, source, directions)
}
