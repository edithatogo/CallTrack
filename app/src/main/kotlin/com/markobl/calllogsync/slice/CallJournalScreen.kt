// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest.permission.READ_CALL_LOG
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.sensitiveContent
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.markobl.calllogsync.R

@Composable
internal fun CallJournalScreen(
    onOpenAnnotations: (() -> Unit)? = null,
    model: CallJournalViewModel = hiltViewModel(),
    annotations: AnnotationViewModel = hiltViewModel(),
) {
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            model.resume()
        }
    val export = rememberJournalExporter(model::saveExport, model::prepareExport)
    LifecycleResumeEffect(model.uiState) {
        model.resume()
        onPauseOrDispose {
            model.pause()
            annotations.pause()
        }
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    val authored by annotations.uiState.collectAsStateWithLifecycle()
    val annotate: (String) -> Unit = { token ->
        model.annotationCall(token)?.let { annotations.open(call = it) }
    }
    val detail = state.detail
    val editing = authored.editor != null
    AdaptiveRecordReview(
        detailOpen = detail != null,
        editorOpen = editing,
        onBack = { if (editing) annotations.cancel() else model.details.close() },
        list = {
            JournalAnnotationHeader(onOpenAnnotations?.takeUnless { editing }, authored.status)
            CallJournalForm(
                if (editing) state.copy(busy = true) else state,
                onRead = {
                    if (state.access) model.refresh() else permission.launch(READ_CALL_LOG)
                },
                onFilters = model::changeFilters,
                onDatePreset = model::selectDatePreset,
                onApply = model::applyFilters,
                onPage = model::changePage,
                onExportOptions = model::changeExportOptions,
                onExport = export,
                onAnnotate = annotate,
                onDetails = model.details.open,
                onSavedFilters = model.editSavedFilters,
                onWorkingHours = model.setWorkingHours,
            )
        },
        detail = {
            JournalDetailPane(detail, model.details.close, annotate, model.reviewDelivery)
        },
        editor = {
            AnnotationEditorPanel(
                authored,
                annotations::change,
                annotations::save,
                annotations::cancel,
                annotations::delete,
                annotations::detachSource,
            )
        },
    )
}

@Composable
private fun JournalDetailPane(
    detail: JournalDetail?,
    onClose: () -> Unit,
    onAnnotate: (String) -> Unit,
    onReview: (String) -> Unit,
) {
    if (detail != null) {
        JournalDetailPanel(detail, onClose, onAnnotate) {
            onReview(detail.selected.annotationToken)
        }
    }
}

@Composable
private fun JournalAnnotationHeader(onOpenAnnotations: (() -> Unit)?, status: Int) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onOpenAnnotations != null) {
            NavigationItem(
                stringResource(R.string.annotations_title),
                "open_annotations",
                onOpenAnnotations,
            )
        }
        if (status == R.string.annotations_saved || status == R.string.annotations_cancelled) {
            Text(stringResource(status))
        }
    }
}

@Composable
private fun rememberJournalExporter(
    onResult: (String?) -> Unit,
    onPrepare: (JournalExportFormat, (String) -> Unit) -> Unit,
): (JournalExportFormat) -> Unit {
    val csv =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
            onResult(it?.toString())
        }
    val json =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) {
            onResult(it?.toString())
        }
    val ics =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/calendar")) {
            onResult(it?.toString())
        }
    return { format ->
        onPrepare(format) { name ->
            when (format) {
                JournalExportFormat.CSV -> csv.launch(name)
                JournalExportFormat.JSON -> json.launch(name)
                JournalExportFormat.ICS -> ics.launch(name)
            }
        }
    }
}

@Composable
internal fun CallJournalForm(
    state: JournalUiState,
    onRead: () -> Unit,
    onFilters: (JournalFilter) -> Unit,
    onDatePreset: (JournalDatePreset) -> Unit,
    onApply: () -> Unit,
    onPage: (Boolean) -> Unit,
    onExportOptions: (JournalExportOptions) -> Unit,
    onExport: (JournalExportFormat) -> Unit,
    onAnnotate: ((String) -> Unit)? = null,
    onDetails: ((String) -> Unit)? = null,
    onSavedFilters: ((JournalSavedFilterAction) -> Unit)? = null,
    onWorkingHours: ((JournalWorkingHours?) -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.journal_intro, CallJournal.MAX_CALLS))
        Text(stringResource(state.status), Modifier.testTag("journal_status"))
        val enabled = !state.busy && !state.choosingDocument
        ActionButton(
            stringResource(if (state.access) R.string.journal_read else R.string.journal_access),
            "journal_read",
            enabled && !state.savedFilterNeedsApply,
            onRead,
        )
        JournalFiltersPanel(state, enabled, onFilters, onDatePreset)
        val results = state.results
        if (results != null) {
            val source = state.filters.source ?: CallJournalViewModel.ALL_SOURCES
            val observed = results.sources.options
            val choices =
                if (observed.any { it.token == source }) {
                    observed
                } else {
                    observed + CalendarDestinationOption(source, source)
                }
            CalendarDestinationPicker(
                state =
                    results.sources.copy(
                        selectedToken = source,
                        enabled = enabled,
                        options =
                            choices.map {
                                it.copy(label = journalSourceLabel(it.token))
                            },
                    ),
                chooseLabel = stringResource(R.string.auto_source_heading),
                tagPrefix = "journal_source",
                onSelect = {
                    onFilters(
                        state.filters.copy(
                            source = it.takeUnless { it == CallJournalViewModel.ALL_SOURCES },
                        ),
                    )
                },
            )
        }
        JournalFilterActions(state, enabled, onApply, onSavedFilters)
        if (state.dirty) Text(stringResource(R.string.journal_dirty))
        if (results != null) {
            JournalSummaryPanel(results, enabled && !state.dirty, onWorkingHours)
            JournalExportPanel(state, onExportOptions, onExport)
            JournalRowsPanel(
                results,
                enabled && !state.dirty,
                onAnnotate,
                onDetails,
                onPage,
            )
        }
    }
}

@Composable
private fun JournalFilterActions(
    state: JournalUiState,
    enabled: Boolean,
    onApply: () -> Unit,
    onSavedFilters: ((JournalSavedFilterAction) -> Unit)?,
) {
    val focus = LocalFocusManager.current
    ActionButton(
        stringResource(R.string.journal_apply),
        "journal_apply",
        enabled && state.access,
        onClick = {
            focus.clearFocus()
            onApply()
        },
        style = ButtonStyle.Outlined,
    )
    if (onSavedFilters == null) return
    ActionButton(
        stringResource(R.string.journal_saved_filters),
        "journal_saved_filters",
        state.canUseSavedFilters,
        onClick = {
            focus.clearFocus()
            onSavedFilters(JournalSavedFilterAction.Open)
        },
        style = ButtonStyle.Outlined,
    )
    state.savedFilters?.let { JournalSavedFiltersDialog(it, onSavedFilters) }
    state.savedFilterFeedback?.let {
        Text(
            stringResource(it),
            Modifier.testTag("journal_saved_filter_feedback").semantics {
                liveRegion = LiveRegionMode.Polite
            },
        )
    }
}

@Composable
private fun JournalFiltersPanel(
    state: JournalUiState,
    enabled: Boolean,
    onChange: (JournalFilter) -> Unit,
    onDatePreset: (JournalDatePreset) -> Unit,
) {
    val filters = state.filters
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = filters.text,
            onValueChange = { onChange(filters.copy(text = it)) },
            modifier = Modifier.fillMaxWidth().testTag("journal_search").sensitiveContent(),
            enabled = enabled,
            singleLine = true,
            label = { Text(stringResource(R.string.journal_search)) },
        )
        JournalSearchFields(filters, enabled, onChange)
        JournalDateShortcuts(state.dateReference, enabled, onDatePreset)
        JournalDateField(
            filters.fromDate,
            R.string.journal_from,
            R.string.journal_picker_start,
            "journal_from",
            enabled,
            state.dateReferenceDay,
            { onChange(filters.copy(fromDate = it)) },
        )
        JournalDateField(
            filters.toDate,
            R.string.journal_to,
            R.string.journal_picker_end,
            "journal_to",
            enabled,
            state.dateReferenceDay,
            { onChange(filters.copy(toDate = it)) },
        )
        AutomaticCallTypesPanel(
            state = AutomaticCallTypesUiState(filters.incoming, filters.outgoing, filters.missed),
            incomingLabel = stringResource(R.string.auto_incoming),
            outgoingLabel = stringResource(R.string.auto_outgoing),
            missedLabel = stringResource(R.string.auto_missed),
            enabled = enabled,
            onStateChange = {
                onChange(
                    filters.copy(
                        incoming = it.incoming,
                        outgoing = it.outgoing,
                        missed = it.missed,
                    ),
                )
            },
        )
        CallTypeOption(
            "journal_other",
            stringResource(R.string.journal_other),
            filters.other,
            { onChange(filters.copy(other = it)) },
            enabled = enabled,
        )
    }
}

@Composable
private fun JournalDateShortcuts(
    reference: String?,
    enabled: Boolean,
    onSelect: (JournalDatePreset) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            if (reference == null) {
                stringResource(R.string.journal_date_shortcuts_load)
            } else {
                stringResource(R.string.journal_date_shortcuts_reference, reference)
            },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JournalDatePreset.entries.forEach { preset ->
                ActionButton(
                    stringResource(preset.label()),
                    "journal_date_${preset.name.lowercase()}",
                    enabled && reference != null,
                    { onSelect(preset) },
                    style = ButtonStyle.Outlined,
                )
            }
        }
    }
}

@StringRes
internal fun JournalDatePreset.label(): Int =
    when (this) {
        JournalDatePreset.TODAY -> R.string.journal_date_today
        JournalDatePreset.YESTERDAY -> R.string.journal_date_yesterday
        JournalDatePreset.WEEK -> R.string.journal_date_week
        JournalDatePreset.MONTH -> R.string.journal_date_month
        JournalDatePreset.ALL -> R.string.journal_date_all
    }

@Composable
private fun JournalSearchFields(
    filters: JournalFilter,
    enabled: Boolean,
    onChange: (JournalFilter) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.SpaceBetween) {
        CallTypeOption(
            "journal_search_names",
            stringResource(R.string.journal_search_names),
            filters.searchNames,
            { onChange(filters.copy(searchNames = it)) },
            enabled = enabled,
        )
        CallTypeOption(
            "journal_search_numbers",
            stringResource(R.string.journal_search_numbers),
            filters.searchNumbers,
            { onChange(filters.copy(searchNumbers = it)) },
            enabled = enabled,
        )
    }
}

@Composable
@ReadOnlyComposable
internal fun journalSourceLabel(source: String): String =
    when (source) {
        CallRecord.PHONE -> stringResource(R.string.auto_source_phone)
        CallJournal.UNKNOWN_SOURCE -> stringResource(R.string.journal_unattributed)
        CallJournalViewModel.ALL_SOURCES -> stringResource(R.string.journal_all_sources)
        else -> source
    }
