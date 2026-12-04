// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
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
    val colors = DatePickerDefaults.colors()
    // Leave room for both 48 dp month buttons at large text sizes.
    val formatter = remember { DatePickerDefaults.dateFormatter(yearSelectionSkeleton = "yMMM") }
    // Allow the Material calendar to fit its scaled header, grid and actions in the available
    // window.
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = DatePickerDefaults.shape,
            color = colors.containerColor,
            tonalElevation = DatePickerDefaults.TonalElevation,
        ) {
            Column {
                DatePicker(
                    state,
                    modifier =
                        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    dateFormatter = formatter,
                    colors = colors,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ActionButton(
                        stringResource(android.R.string.cancel),
                        "journal_picker_cancel",
                        true,
                        onDismiss,
                        style = ButtonStyle.Outlined,
                    )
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
                }
            }
        }
    }
}
