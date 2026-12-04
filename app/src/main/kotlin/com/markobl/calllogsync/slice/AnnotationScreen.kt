// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.sensitiveContent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.markobl.calllogsync.R

@Composable
internal fun AnnotationScreen(
    onOpenPortability: (() -> Unit)? = null,
    onOpenCallbacks: ((String?) -> Unit)? = null,
    model: AnnotationViewModel = hiltViewModel(),
) {
    LifecycleResumeEffect(model.uiState) {
        model.refresh()
        onPauseOrDispose { model.pause() }
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    val editing = state.editor != null
    AdaptiveRecordReview(
        detailOpen = false,
        editorOpen = editing,
        onBack = model::cancel,
        list = {
            Text(stringResource(R.string.annotations_intro))
            AnnotationListPanel(
                if (editing) state.copy(busy = true) else state,
                { model.open(it) },
                model::search,
                { model.refresh() },
                { model.refresh(true) },
            )
            if (!editing && onOpenPortability != null) {
                NavigationItem(
                    stringResource(R.string.annotations_portability),
                    "open_annotation_portability",
                    onOpenPortability,
                )
            }
            if (!editing) AnnotationCallbackLink(null, state.busy, onOpenCallbacks)
        },
        detail = {},
        editor = {
            AnnotationEditorPanel(
                state,
                model::change,
                model::save,
                model::cancel,
                model::delete,
                model::detachSource,
            )
            AnnotationCallbackLink(state.editor?.id, state.busy, onOpenCallbacks)
        },
    )
}

@Composable
private fun AnnotationCallbackLink(id: String?, busy: Boolean, onOpen: ((String?) -> Unit)?) {
    if (onOpen != null && !busy) {
        NavigationItem(
            stringResource(R.string.annotations_callbacks),
            "open_annotation_callbacks",
        ) {
            onOpen(id)
        }
    }
}

@Composable
internal fun AnnotationListPanel(
    state: AnnotationUiState,
    onOpen: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onRefresh: () -> Unit,
    onMore: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(state.status), Modifier.testTag("annotations_status"))
        ActionButton(
            stringResource(R.string.annotations_new),
            "annotations_new",
            !state.busy,
            { onOpen(null) },
        )
        OutlinedTextField(
            value = state.query,
            onValueChange = onSearch,
            modifier = Modifier.fillMaxWidth().testTag("annotations_search").sensitiveContent(),
            singleLine = true,
            label = { Text(stringResource(R.string.annotations_search)) },
        )
        if (state.records.isEmpty() && !state.busy) Text(stringResource(R.string.annotations_empty))
        state.records.forEachIndexed { index, record ->
            StatusCard {
                Text(
                    record.note.ifBlank { stringResource(R.string.annotations_without_note) },
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("annotation_note_$index").sensitiveContent(),
                )
                if (record.tags.isNotEmpty()) {
                    Text(record.tags.joinToString(", "), Modifier.sensitiveContent())
                }
                Text(annotationOutcomeLabel(record.outcome))
                if (record.reference != null) {
                    Text(stringResource(R.string.annotations_historical_short))
                }
                ActionButton(
                    stringResource(R.string.annotations_edit),
                    "annotation_edit_$index",
                    !state.busy,
                    { onOpen(record.id) },
                    style = ButtonStyle.Outlined,
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(
                stringResource(R.string.annotations_refresh),
                "annotations_refresh",
                !state.busy,
                onRefresh,
                style = ButtonStyle.Outlined,
            )
            ActionButton(
                stringResource(R.string.annotations_more),
                "annotations_more",
                !state.busy && state.next != null,
                onMore,
                style = ButtonStyle.Outlined,
            )
        }
    }
}
