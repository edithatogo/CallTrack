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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.sensitiveContent
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun CallbackEditor(
    draft: CallbackDraft,
    enabled: Boolean,
    onDraft: (CallbackDraft) -> Unit,
    onPickContact: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading(stringResource(R.string.callback_editor))
        if (draft.annotationId != null) Text(stringResource(R.string.callback_annotation_link))
        OutlinedTextField(
            value = draft.label,
            onValueChange = { onDraft(draft.copy(label = it)) },
            modifier = Modifier.fillMaxWidth().testTag("callback_label").sensitiveContent(),
            enabled = enabled,
            singleLine = true,
            label = { Text(stringResource(R.string.callback_label)) },
        )
        OutlinedTextField(
            value = draft.number,
            onValueChange = { onDraft(draft.copy(number = it)) },
            modifier = Modifier.fillMaxWidth().testTag("callback_number").sensitiveContent(),
            enabled = enabled,
            singleLine = true,
            label = { Text(stringResource(R.string.callback_number)) },
        )
        if (onPickContact != null) {
            ActionButton(
                stringResource(R.string.callback_contact_pick),
                "callback_contact_pick",
                enabled,
                onPickContact,
                style = ButtonStyle.Outlined,
            )
        }
        OutlinedTextField(
            value = draft.date,
            onValueChange = { onDraft(draft.copy(date = it)) },
            modifier = Modifier.fillMaxWidth().testTag("callback_date"),
            enabled = enabled,
            singleLine = true,
            label = { Text(stringResource(R.string.callback_date)) },
            placeholder = { Text("YYYY-MM-DD") },
        )
        OutlinedTextField(
            value = draft.time,
            onValueChange = { onDraft(draft.copy(time = it)) },
            modifier = Modifier.fillMaxWidth().testTag("callback_time"),
            enabled = enabled,
            singleLine = true,
            label = { Text(stringResource(R.string.callback_time)) },
            placeholder = { Text("HH:MM") },
        )
        Text(stringResource(R.string.callback_timezone, draft.timezone))
        CallTypeOption(
            "callback_reminder",
            stringResource(R.string.callback_reminder),
            draft.reminderEnabled,
            { onDraft(draft.copy(reminderEnabled = it)) },
            enabled = enabled,
        )
        Text(stringResource(R.string.callback_draft_privacy))
    }
}

@Composable
internal fun CallbackRowPanel(
    row: CallbackRecord,
    enabled: Boolean,
    onAction: (CallbackAction, CallbackRecord?) -> Unit,
) {
    StatusCard {
        Text(row.label, Modifier.testTag("callback_row_${row.id}").sensitiveContent())
        Text(CallbackPresentation.due(row))
        Text(callbackReminderLabel(row.reminderState))
        CallbackWorkStatusPanel(row)
        if (row.number != null) Text(row.number, Modifier.sensitiveContent())
        if (row.annotationId != null) Text(stringResource(R.string.callback_annotation_link))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (row.pending) {
                CallbackRowAction(
                    row,
                    CallbackAction.EDIT,
                    stringResource(R.string.callback_edit),
                    enabled,
                    onAction,
                )
                CallbackRowAction(
                    row,
                    CallbackAction.COMPLETE,
                    stringResource(R.string.callback_complete),
                    enabled,
                    onAction,
                )
                CallbackRowAction(
                    row,
                    CallbackAction.SNOOZE,
                    stringResource(R.string.callback_snooze),
                    enabled,
                    onAction,
                )
            }
            if (row.number != null) {
                CallbackRowAction(
                    row,
                    CallbackAction.DIAL,
                    stringResource(R.string.callback_dial),
                    enabled,
                    onAction,
                )
            }
            CallbackRowAction(
                row,
                CallbackAction.DELETE,
                stringResource(R.string.callback_delete),
                enabled,
                onAction,
            )
        }
    }
}

@Composable
private fun CallbackRowAction(
    row: CallbackRecord,
    action: CallbackAction,
    label: String,
    enabled: Boolean,
    onAction: (CallbackAction, CallbackRecord?) -> Unit,
) {
    ActionButton(
        label,
        "callback_${action.name.lowercase(Locale.ROOT)}_${row.id}",
        enabled,
        { onAction(action, row) },
        style = ButtonStyle.Outlined,
    )
}

@Composable
@ReadOnlyComposable
private fun callbackReminderLabel(state: CallbackReminderState): String =
    stringResource(
        when (state) {
            CallbackReminderState.OFF -> R.string.callback_reminder_off
            CallbackReminderState.WAITING -> R.string.callback_reminder_waiting
            CallbackReminderState.BLOCKED -> R.string.callback_reminder_blocked
            CallbackReminderState.POSTED -> R.string.callback_reminder_posted
            CallbackReminderState.RETRY -> R.string.callback_reminder_retry
        },
    )

internal object CallbackPresentation {
    private val dateTime = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm XXX VV")

    fun due(row: CallbackRecord): String = time(row.dueAtMilliseconds, row.timezone)

    fun time(value: Long, timezone: String): String =
        dateTime.withZone(ZoneId.of(timezone)).format(Instant.ofEpochMilli(value))
}
