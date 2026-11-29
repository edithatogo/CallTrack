// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.semantics
import com.markobl.calllogsync.R

@Composable
internal fun ColumnScope.AutomaticRoutingRulesPanel(
    state: AutomaticRoutingRulesUiState,
    onSelectDestination: (String) -> Unit,
    onChange: (RouteRuleDraft) -> Unit,
    onPreview: () -> Unit,
) {
    if (state.destinations.options.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    ActionButton(
        label = stringResource(if (expanded) R.string.rules_hide else R.string.rules_edit),
        tag = "rules_edit",
        enabled = state.destinations.enabled,
        onClick = { expanded = !expanded },
        style = ButtonStyle.Outlined,
    )
    if (!expanded) return
    SectionHeading(stringResource(R.string.rules_heading))
    Text(stringResource(R.string.rules_scope))
    CalendarDestinationPicker(
        state = state.destinations,
        chooseLabel = stringResource(R.string.rules_choose_destination),
        tagPrefix = "rules_destination",
        onSelect = onSelectDestination,
    )
    RuleProfileSelectors(state, onChange)
    RuleExclusionFields(state, onChange)
    if (!state.valid) Text(stringResource(R.string.rules_invalid), Modifier.testTag("rules_error"))
    ActionButton(
        label = stringResource(R.string.rules_preview),
        tag = "rules_preview",
        enabled = state.previewEnabled,
        onClick = onPreview,
    )
    if (state.preview.isNotBlank()) {
        Text(state.preview, Modifier.testTag("rules_preview_summary"))
    }
}

@Composable
private fun ColumnScope.RuleProfileSelectors(
    state: AutomaticRoutingRulesUiState,
    onChange: (RouteRuleDraft) -> Unit,
) {
    val enabled = state.destinations.enabled
    SectionHeading(stringResource(R.string.rules_schedule))
    CalendarDestinationPicker(
        state =
            CalendarDestinationUiState(
                RouteSchedule.entries.map {
                    CalendarDestinationOption(it.name, stringResource(scheduleLabel(it)))
                },
                state.draft.schedule.name,
                enabled,
            ),
        chooseLabel = stringResource(R.string.rules_schedule),
        tagPrefix = "rules_schedule",
        onSelect = { onChange(state.draft.copy(schedule = RouteSchedule.valueOf(it))) },
    )
    SectionHeading(stringResource(R.string.rules_details))
    CalendarDestinationPicker(
        state =
            CalendarDestinationUiState(
                CallerDetails.entries.map {
                    CalendarDestinationOption(it.name, stringResource(callerDetailsLabel(it)))
                },
                state.draft.callerDetails.name,
                enabled,
            ),
        chooseLabel = stringResource(R.string.rules_details),
        tagPrefix = "rules_details",
        onSelect = { onChange(state.draft.copy(callerDetails = CallerDetails.valueOf(it))) },
    )
    Text(stringResource(R.string.rules_details_scope))
}

@Composable
private fun ColumnScope.RuleExclusionFields(
    state: AutomaticRoutingRulesUiState,
    onChange: (RouteRuleDraft) -> Unit,
) {
    val enabled = state.destinations.enabled
    RuleTextField(
        state.draft.minimumSeconds,
        stringResource(R.string.rules_minimum),
        "rules_minimum",
        enabled,
        singleLine = true,
    ) {
        onChange(state.draft.copy(minimumSeconds = it.take(MAXIMUM_DURATION_TEXT)))
    }
    CallTypeOption(
        "rules_exclude_hidden",
        stringResource(R.string.rules_exclude_hidden),
        state.draft.excludeHidden,
        enabled = enabled,
        onCheckedChange = { onChange(state.draft.copy(excludeHidden = it)) },
        modifier = Modifier.fillMaxWidth(),
    )
    RuleTextField(
        state.draft.excludedNumbers,
        stringResource(R.string.rules_excluded_numbers),
        "rules_excluded_numbers",
        enabled,
        singleLine = false,
    ) {
        onChange(state.draft.copy(excludedNumbers = it.take(RouteRuleDraft.MAXIMUM_EXCLUSION_TEXT)))
    }
    Text(stringResource(R.string.rules_exclusion_scope))
}

@Composable
private fun RuleTextField(
    value: String,
    label: String,
    tag: String,
    enabled: Boolean,
    singleLine: Boolean,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().testTag(tag).semantics { hintText = label },
        enabled = enabled,
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 5,
        label = { Text(label, Modifier.semantics { hideFromAccessibility() }) },
    )
}

internal fun scheduleLabel(value: RouteSchedule): Int =
    when (value) {
        RouteSchedule.ALL -> R.string.rules_all_times
        RouteSchedule.WEEKDAYS -> R.string.rules_weekdays
        RouteSchedule.WEEKENDS -> R.string.rules_weekends
        RouteSchedule.WORK_HOURS -> R.string.rules_work_hours
    }

internal fun callerDetailsLabel(value: CallerDetails): Int =
    when (value) {
        CallerDetails.FULL -> R.string.rules_full_details
        CallerDetails.NAME_ONLY -> R.string.rules_name_only
        CallerDetails.NONE -> R.string.rules_no_details
    }

private const val MAXIMUM_DURATION_TEXT = 8
