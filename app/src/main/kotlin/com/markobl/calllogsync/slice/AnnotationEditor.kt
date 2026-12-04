// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.sensitiveContent
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import java.time.Instant

@Composable
internal fun AnnotationEditorPanel(
    state: AnnotationUiState,
    onChange: (String, String, AnnotationOutcome) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onDelete: (Boolean) -> Unit,
    onDetach: () -> Unit,
) {
    val editor = state.editor ?: return
    val enabled = !state.busy
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading(stringResource(R.string.annotations_editor))
        Text(stringResource(state.status), Modifier.testTag("annotations_status"))
        AnnotationReferencePanel(editor)
        AnnotationTextFields(editor, enabled, onChange)
        CalendarDestinationPicker(
            CalendarDestinationUiState(
                AnnotationOutcome.entries.map {
                    CalendarDestinationOption(it.name, annotationOutcomeLabel(it))
                },
                editor.outcome.name,
                enabled = enabled,
            ),
            stringResource(R.string.annotations_outcome),
            "annotation_outcome",
            onSelect = { onChange(editor.note, editor.tags, AnnotationOutcome.valueOf(it)) },
        )
        Text(
            stringResource(
                R.string.annotations_limits,
                AnnotationContract.MAX_NOTE_LENGTH,
                AnnotationContract.MAX_TAGS,
                AnnotationContract.MAX_TAG_LENGTH,
            ),
        )
        if (editor.needsUnlinkedReview) {
            ActionButton(
                stringResource(R.string.annotations_detach),
                "annotation_detach",
                enabled,
                onDetach,
                style = ButtonStyle.Outlined,
            )
        }
        val focus = LocalFocusManager.current
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(
                stringResource(R.string.annotations_save),
                "annotation_save",
                enabled && !editor.needsUnlinkedReview,
                {
                    focus.clearFocus()
                    onSave()
                },
            )
            ActionButton(
                stringResource(R.string.annotations_cancel),
                "annotation_cancel",
                enabled,
                onCancel,
                style = ButtonStyle.Outlined,
            )
        }
        if (editor.id != null) AnnotationDeletePanel(editor.confirmingDelete, enabled, onDelete)
    }
}

@Composable
private fun AnnotationTextFields(
    editor: AnnotationEditorState,
    enabled: Boolean,
    onChange: (String, String, AnnotationOutcome) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = editor.note,
            onValueChange = {
                if (it.length <= AnnotationContract.MAX_NOTE_LENGTH) {
                    onChange(it, editor.tags, editor.outcome)
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("annotation_note").sensitiveContent(),
            enabled = enabled,
            minLines = 4,
            maxLines = 8,
            label = { Text(stringResource(R.string.annotations_note)) },
        )
        OutlinedTextField(
            value = editor.tags,
            onValueChange = {
                if (it.length <= MAX_TAG_INPUT) onChange(editor.note, it, editor.outcome)
            },
            modifier = Modifier.fillMaxWidth().testTag("annotation_tags").sensitiveContent(),
            enabled = enabled,
            minLines = 2,
            maxLines = 4,
            label = { Text(stringResource(R.string.annotations_tags)) },
        )
    }
}

@Composable
private fun AnnotationReferencePanel(editor: AnnotationEditorState) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val reference = editor.reference
        if (reference == null) {
            Text(stringResource(R.string.annotations_unlinked))
        } else {
            Text(stringResource(R.string.annotations_historical))
            Text(
                stringResource(
                    R.string.annotations_call_snapshot,
                    Instant.ofEpochMilli(reference.startedAtMilliseconds).toString(),
                    reference.durationSeconds,
                ),
            )
        }
    }
}

@Composable
private fun AnnotationDeletePanel(
    confirming: Boolean,
    enabled: Boolean,
    onDelete: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (confirming) {
            Text(stringResource(R.string.annotations_delete_explanation))
            ActionButton(
                stringResource(R.string.annotations_confirm_delete),
                "annotation_confirm_delete",
                enabled,
                { onDelete(true) },
                style = ButtonStyle.Outlined,
            )
        } else {
            ActionButton(
                stringResource(R.string.annotations_delete),
                "annotation_delete",
                enabled,
                { onDelete(false) },
                style = ButtonStyle.Outlined,
            )
        }
    }
}

@Composable
@ReadOnlyComposable
internal fun annotationOutcomeLabel(outcome: AnnotationOutcome): String =
    stringResource(
        when (outcome) {
            AnnotationOutcome.NONE -> R.string.annotations_outcome_none
            AnnotationOutcome.FOLLOW_UP -> R.string.annotations_outcome_follow_up
            AnnotationOutcome.COMPLETED -> R.string.annotations_outcome_completed
            AnnotationOutcome.NO_ACTION -> R.string.annotations_outcome_no_action
        },
    )

private const val MAX_TAG_INPUT =
    AnnotationContract.MAX_TAGS * (AnnotationContract.MAX_TAG_LENGTH + 1) * 2
