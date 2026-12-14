// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R

internal data class RoutingSections(val items: List<RouteSection> = emptyList())

internal data class RouteSection(
    val source: String,
    val label: String,
    val coverage: String,
    val rows: List<RouteRow>,
)

internal data class RouteRow(
    val token: String,
    val label: String,
    val choice: RouteChoice,
    val available: Boolean,
    val hold: String?,
    val receipt: String,
)

internal data class RouteEdit(val source: String, val destination: String, val choice: RouteChoice)

@Composable
internal fun RouteSections(
    sections: RoutingSections,
    enabled: Boolean,
    onEdit: (RouteEdit) -> Unit,
) {
    sections.items.forEachIndexed { index, section ->
        key(section.source) {
            var open by rememberSaveable { mutableStateOf(false) }
            StatusCard {
                SectionHeading(section.label)
                Text(section.coverage, style = MaterialTheme.typography.bodySmall)
                val selected = section.rows.filter { it.choice != RouteChoice.OFF }
                if (selected.isEmpty()) Text(stringResource(R.string.routes_none))
                if (!open) {
                    selected.forEach { row ->
                        Text(
                            listOfNotNull(
                                    row.label,
                                    stringResource(row.choice.label()),
                                    row.hold,
                                    row.receipt,
                                )
                                .joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                ActionButton(
                    stringResource(
                        if (open) R.string.routes_hide else R.string.routes_show,
                        section.label,
                    ),
                    "auto_source_$index",
                    enabled && section.rows.isNotEmpty(),
                    { open = !open },
                    ButtonStyle.Tonal,
                )
                if (open) {
                    section.rows.forEachIndexed { number, row ->
                        HorizontalDivider()
                        Text(row.label, style = MaterialTheme.typography.titleSmall)
                        row.hold?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        if (row.choice != RouteChoice.OFF) {
                            Text(row.receipt, style = MaterialTheme.typography.bodySmall)
                        }
                        RouteOptions(section.label, row, "route_${index}_$number", enabled) {
                            onEdit(RouteEdit(section.source, row.token, it))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteOptions(
    source: String,
    row: RouteRow,
    tag: String,
    enabled: Boolean,
    onSelect: (RouteChoice) -> Unit,
) {
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        RouteChoice.entries.forEach { choice ->
            val label = stringResource(choice.label())
            val description = stringResource(R.string.routes_option, source, row.label, label)
            val selected = row.choice == choice && row.hold == null
            val allowed = enabled && (row.available || choice == RouteChoice.OFF)
            Row(
                modifier =
                    Modifier.testTag("${tag}_${choice.name.lowercase()}")
                        .semantics {
                            testTagsAsResourceId = true
                            text = AnnotatedString(description)
                        }
                        .selectable(selected, allowed, Role.RadioButton) { onSelect(choice) }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RadioButton(selected, onClick = null, enabled = allowed)
                Text(label, Modifier.clearAndSetSemantics {})
            }
        }
    }
}

private fun RouteChoice.label() =
    when (this) {
        RouteChoice.OFF -> R.string.routes_off
        RouteChoice.AUTOMATIC -> R.string.mode_auto
        RouteChoice.REVIEW -> R.string.mode_review
    }
