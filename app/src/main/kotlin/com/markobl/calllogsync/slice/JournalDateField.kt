// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import java.time.LocalDate

@Composable
internal fun JournalDateField(
    value: String,
    @StringRes label: Int,
    @StringRes pickerLabel: Int,
    tag: String,
    enabled: Boolean,
    reference: LocalDate?,
    onChange: (String) -> Unit,
) {
    var open by remember(reference, enabled) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().testTag(tag),
            enabled = enabled,
            singleLine = true,
            label = { Text(stringResource(label)) },
            placeholder = { Text("YYYY-MM-DD") },
        )
        ActionButton(
            stringResource(pickerLabel),
            "${tag}_picker",
            enabled && reference != null,
            { open = true },
            style = ButtonStyle.Outlined,
        )
        if (open && enabled && reference != null) {
            JournalDateDialog(value, reference, onChange) { open = false }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JournalDateDialog(
    value: String,
    reference: LocalDate,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = journalPickerInitialMillis(value, reference),
            yearRange = journalPickerYears,
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            ActionButton(
                stringResource(R.string.journal_picker_choose),
                "journal_picker_confirm",
                state.selectedDateMillis != null,
                {
                    state.selectedDateMillis?.let { onSelect(journalPickerDate(it)) }
                    onDismiss()
                },
                style = ButtonStyle.Outlined,
            )
        },
        dismissButton = {
            ActionButton(
                stringResource(android.R.string.cancel),
                "journal_picker_cancel",
                true,
                onDismiss,
                style = ButtonStyle.Outlined,
            )
        },
    ) {
        DatePicker(state)
    }
}
