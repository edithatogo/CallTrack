// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.markobl.calllogsync.R
import kotlinx.coroutines.flow.collect

@Composable
internal fun PortableSettingsScreen(
    onClose: () -> Unit,
    model: PortableSettingsViewModel = hiltViewModel(),
) {
    val input =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            model.readImport(it?.toString())
        }
    val output =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(PortableSettingsCodec.MIME_TYPE),
        ) {
            model.saveExport(it?.toString())
        }
    LifecycleResumeEffect(model.uiState) {
        onPauseOrDispose { model.pause() }
    }
    DisposableEffect(model.uiState) {
        onDispose { model.cancel() }
    }
    val close = {
        model.cancel()
        onClose()
    }
    PredictiveBackHandler { progress ->
        progress.collect()
        close()
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    PortableSettingsForm(
        state,
        onLoad = model::loadForExport,
        onImport = {
            model.chooseImport { input.launch(arrayOf(PortableSettingsCodec.MIME_TYPE)) }
        },
        onSelection = model::changeSelection,
        onSave = { model.prepareExport { output.launch(it) } },
        onRestore = model::restoreSelected,
        onCancel = model::cancel,
    )
    ActionButton(
        stringResource(R.string.settings_portable_back),
        "settings_portable_back",
        !state.choosingDocument,
        close,
        style = ButtonStyle.Text,
    )
}

@Composable
internal fun PortableSettingsForm(
    state: PortableSettingsState,
    onLoad: () -> Unit,
    onImport: () -> Unit,
    onSelection: (Int, Boolean) -> Unit,
    onSave: () -> Unit,
    onRestore: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading(stringResource(R.string.settings_portable_title))
        Text(stringResource(R.string.settings_portable_scope))
        Text(stringResource(R.string.settings_portable_no_activation))
        Text(stringResource(R.string.settings_portable_privacy))
        Text(
            stringResource(state.status),
            Modifier.testTag("settings_portable_status").semantics {
                liveRegion = LiveRegionMode.Polite
            },
        )
        state.restored?.let {
            Text(
                stringResource(
                    R.string.settings_portable_result,
                    it.imported,
                    it.unchanged,
                    it.conflicts,
                ),
                Modifier.testTag("settings_portable_result"),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(
                stringResource(R.string.settings_portable_load),
                "settings_portable_load",
                state.enabled,
                onLoad,
            )
            ActionButton(
                stringResource(R.string.settings_portable_import),
                "settings_portable_import",
                state.enabled,
                onImport,
                style = ButtonStyle.Outlined,
            )
        }
        state.review?.let { review ->
            PortableSettingsReviewPanel(review, state, onSelection, onSave, onRestore)
        }
        ActionButton(
            stringResource(R.string.settings_portable_cancel),
            "settings_portable_cancel",
            !state.choosingDocument,
            onCancel,
            style = ButtonStyle.Outlined,
        )
    }
}

@Composable
private fun PortableSettingsReviewPanel(
    review: PortableSettingsReview,
    state: PortableSettingsState,
    onSelection: (Int, Boolean) -> Unit,
    onSave: () -> Unit,
    onRestore: () -> Unit,
) {
    Text(stringResource(R.string.settings_portable_count, review.rows.size))
    if (review.excluded > 0) {
        Text(stringResource(R.string.settings_portable_excluded, review.excluded))
    }
    Text(stringResource(R.string.settings_portable_selected, state.selected.size))
    review.rows.forEach { row -> PortableSettingsRowPanel(row, state, onSelection) }
    if (review.mode == PortableReviewMode.EXPORT) {
        ActionButton(
            stringResource(R.string.settings_portable_save),
            "settings_portable_save",
            state.canProceed,
            onSave,
        )
    } else {
        ActionButton(
            stringResource(R.string.settings_portable_restore),
            "settings_portable_restore",
            state.canProceed,
            onRestore,
        )
    }
}

@Composable
private fun PortableSettingsRowPanel(
    row: PortableSettingsRow,
    state: PortableSettingsState,
    onSelection: (Int, Boolean) -> Unit,
) {
    val slot = row.preset.slot
    StatusCard {
        SectionHeading(stringResource(R.string.journal_preset_slot, slot))
        PortableSettingsSummary(row.preset, "settings_portable_incoming_$slot")
        val disposition =
            when (row.disposition) {
                PortableDisposition.SAVED -> R.string.settings_portable_saved_slot
                PortableDisposition.NEW -> R.string.settings_portable_new
                PortableDisposition.UNCHANGED -> R.string.settings_portable_unchanged
                PortableDisposition.CONFLICT -> R.string.settings_portable_conflict
            }
        Text(stringResource(disposition), Modifier.testTag("settings_portable_disposition_$slot"))
        if (row.disposition == PortableDisposition.CONFLICT) {
            SectionHeading(stringResource(R.string.settings_portable_existing))
            row.existing?.let {
                PortableSettingsSummary(it, "settings_portable_existing_$slot")
            }
        }
        PortableSettingsSelection(
            slot = slot,
            selected = slot in state.selected,
            enabled = state.enabled && row.selectable,
            onSelect = { onSelection(slot, it) },
        )
    }
}

@Composable
private fun PortableSettingsSelection(
    slot: Int,
    selected: Boolean,
    enabled: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    val label = stringResource(R.string.settings_portable_select, slot)
    Row(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .toggleable(selected, enabled = enabled, role = Role.Checkbox, onValueChange = onSelect)
            .testTag("settings_portable_select_$slot")
            .semantics {
                testTagsAsResourceId = true
                contentDescription = label
            }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(checked = selected, onCheckedChange = null, enabled = enabled)
        // Keep the row's native toggle/disabled semantics and announce the label once.
        Text(label, Modifier.clearAndSetSemantics {})
    }
}

@Composable
private fun PortableSettingsSummary(preset: JournalSavedPreset, tag: String) {
    val date =
        if (preset.date == JournalDatePreset.ALL) {
            R.string.journal_preset_any_date
        } else {
            preset.date.label()
        }
    Column(Modifier.testTag(tag), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(date))
        Text(
            if (preset.source == null) {
                stringResource(R.string.journal_all_sources)
            } else {
                journalSourceLabel(preset.source)
            },
        )
        Text(
            stringResource(
                R.string.settings_portable_type,
                stringResource(R.string.auto_incoming),
                stringResource(
                    if (preset.incoming) R.string.settings_portable_yes
                    else R.string.settings_portable_no,
                ),
            ),
        )
        Text(
            stringResource(
                R.string.settings_portable_type,
                stringResource(R.string.auto_outgoing),
                stringResource(
                    if (preset.outgoing) R.string.settings_portable_yes
                    else R.string.settings_portable_no,
                ),
            ),
        )
        Text(
            stringResource(
                R.string.settings_portable_type,
                stringResource(R.string.auto_missed),
                stringResource(
                    if (preset.missed) R.string.settings_portable_yes
                    else R.string.settings_portable_no,
                ),
            ),
        )
        Text(
            stringResource(
                R.string.settings_portable_type,
                stringResource(R.string.journal_other),
                stringResource(
                    if (preset.other) R.string.settings_portable_yes
                    else R.string.settings_portable_no,
                ),
            ),
        )
    }
}
