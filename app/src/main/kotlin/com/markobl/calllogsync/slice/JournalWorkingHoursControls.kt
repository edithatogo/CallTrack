// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun JournalWorkingHoursControls(
    summary: JournalWorkingHoursSummary?,
    enabled: Boolean,
    onApply: (JournalWorkingHours?) -> Unit,
) {
    var editing by remember(enabled) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (summary != null) {
            Text(
                stringResource(
                    R.string.journal_hours_outside,
                    summary.outsideCount,
                    summary.selectedCount,
                ),
                Modifier.testTag("journal_hours_outside"),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(
                stringResource(R.string.journal_working_hours),
                "journal_working_hours",
                enabled,
                onClick = { editing = true },
                style = ButtonStyle.Outlined,
            )
            if (summary != null) {
                ActionButton(
                    stringResource(R.string.journal_hours_clear),
                    "journal_hours_clear",
                    enabled,
                    onClick = { onApply(null) },
                    style = ButtonStyle.Text,
                )
            }
        }
        if (editing && enabled) {
            JournalWorkingHoursDialog(summary?.hours, onCancel = { editing = false }) { hours ->
                editing = false
                onApply(hours)
            }
        }
    }
}

@Composable
private fun JournalWorkingHoursDialog(
    hours: JournalWorkingHours?,
    onCancel: () -> Unit,
    onApply: (JournalWorkingHours) -> Unit,
) {
    var days by remember {
        mutableStateOf(JournalWorkingDays(hours?.startDays ?: DEFAULT_WORKING_DAYS))
    }
    var times by remember {
        mutableStateOf(
            JournalWorkingHoursTimes(
                hours?.startInclusive?.format(JOURNAL_TIME_FORMATTER) ?: "09:00",
                hours?.endExclusive?.format(JOURNAL_TIME_FORMATTER) ?: "17:00",
            ),
        )
    }
    val start = times.start
    val end = times.end
    val sameTime = start != null && start == end
    val canApply = days.values.isNotEmpty() && start != null && end != null && !sameTime
    AlertDialog(
        modifier = Modifier.imePadding().testTag("journal_hours_dialog"),
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.journal_working_hours)) },
        text = {
            WorkingHoursDialogContent(
                days,
                times,
                sameTime,
                onDaysChange = { days = it },
                onTimesChange = { times = it },
            )
        },
        dismissButton = {
            ActionButton(
                stringResource(android.R.string.cancel),
                "journal_hours_cancel",
                true,
                onCancel,
                style = ButtonStyle.Text,
            )
        },
        confirmButton = {
            ActionButton(
                stringResource(R.string.journal_hours_apply),
                "journal_hours_apply",
                canApply,
                onClick = {
                    onApply(
                        JournalWorkingHours(
                            days.values,
                            requireNotNull(start),
                            requireNotNull(end),
                        ),
                    )
                },
                style = ButtonStyle.Text,
            )
        },
    )
}

@Composable
private fun WorkingHoursDialogContent(
    days: JournalWorkingDays,
    times: JournalWorkingHoursTimes,
    sameTime: Boolean,
    onDaysChange: (JournalWorkingDays) -> Unit,
    onTimesChange: (JournalWorkingHoursTimes) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.journal_hours_scope))
        WorkingDays(days, onDaysChange)
        OutlinedTextField(
            value = times.startText,
            onValueChange = {
                onTimesChange(times.copy(startText = it.take(JOURNAL_TIME_INPUT_LENGTH)))
            },
            modifier = Modifier.testTag("journal_hours_start_time"),
            singleLine = true,
            label = { Text(stringResource(R.string.journal_hours_start)) },
            placeholder = { Text("HH:MM") },
            isError = times.start == null && times.startText.isNotEmpty(),
            supportingText = {
                if (times.start == null && times.startText.isNotEmpty()) {
                    Text(stringResource(R.string.journal_hours_invalid_time))
                }
            },
            textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions =
                KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
        )
        OutlinedTextField(
            value = times.endText,
            onValueChange = {
                onTimesChange(times.copy(endText = it.take(JOURNAL_TIME_INPUT_LENGTH)))
            },
            modifier = Modifier.testTag("journal_hours_end_time"),
            singleLine = true,
            label = { Text(stringResource(R.string.journal_hours_end)) },
            placeholder = { Text("HH:MM") },
            isError = times.end == null && times.endText.isNotEmpty(),
            supportingText = {
                if (times.end == null && times.endText.isNotEmpty()) {
                    Text(stringResource(R.string.journal_hours_invalid_time))
                }
            },
            textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions =
                KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                    },
                ),
        )
        if (sameTime) {
            Text(stringResource(R.string.journal_hours_distinct_times))
        }
    }
}

@Composable
private fun WorkingDays(selected: JournalWorkingDays, onChange: (JournalWorkingDays) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val selectedDays = selected.values
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayOfWeek.entries.forEach { day ->
            val picked = day in selectedDays
            FilterChip(
                selected = picked,
                onClick = {
                    val changed = if (picked) selectedDays - day else selectedDays + day
                    onChange(JournalWorkingDays(changed))
                },
                label = { Text(day.getDisplayName(TextStyle.FULL, locale)) },
                modifier = Modifier.minimumInteractiveComponentSize(),
            )
        }
    }
}

@Immutable private data class JournalWorkingDays(val values: Set<DayOfWeek>)

@Immutable
private data class JournalWorkingHoursTimes(val startText: String, val endText: String) {
    val start: LocalTime? = parseJournalTime(startText)
    val end: LocalTime? = parseJournalTime(endText)
}

private val JOURNAL_TIME_PATTERN = Regex("(?:[01]\\d|2[0-3]):[0-5]\\d")
private const val JOURNAL_TIME_INPUT_LENGTH = 5
private val JOURNAL_TIME_FORMATTER =
    DateTimeFormatterBuilder()
        .appendPattern("HH:mm")
        .toFormatter(Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)

internal fun parseJournalTime(value: String): LocalTime? {
    if (!JOURNAL_TIME_PATTERN.matches(value)) return null
    return runCatching { LocalTime.parse(value, JOURNAL_TIME_FORMATTER) }.getOrNull()
}

private val DEFAULT_WORKING_DAYS = DayOfWeek.entries.take(5).toSet()
