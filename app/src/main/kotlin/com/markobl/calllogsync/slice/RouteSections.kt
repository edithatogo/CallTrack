// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.LayoutDirection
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
                SourceHeader(section, index, enabled, open) { open = !open }
                Text(
                    section.coverage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (section.rows.none { it.choice != RouteChoice.OFF }) {
                    Text(
                        stringResource(R.string.routes_none),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                section.rows.forEachIndexed { number, row ->
                    if (open || row.choice != RouteChoice.OFF) {
                        val tag = "route_${index}_$number"
                        HorizontalDivider()
                        CalendarRoute(row, tag, open)
                        if (open) {
                            RouteOptions(section.label, row, tag, enabled) {
                                onEdit(RouteEdit(section.source, row.token, it))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceHeader(
    section: RouteSection,
    index: Int,
    enabled: Boolean,
    open: Boolean,
    toggle: () -> Unit,
) {
    val action =
        stringResource(if (open) R.string.routes_hide else R.string.routes_show, section.label)
    val disclosure =
        stringResource(
            if (open) R.string.calendar_picker_expanded else R.string.calendar_picker_collapsed,
        )
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val turn by animateFloatAsState(if (open) 90f * direction else 0f, label = "source disclosure")
    val active = enabled && section.rows.isNotEmpty()
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("auto_source_$index")
            .semantics {
                testTagsAsResourceId = true
                heading()
                text = AnnotatedString(action)
                stateDescription = disclosure
            }
            .clickable(enabled = active, role = Role.Button, onClick = toggle),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painterResource(R.drawable.dashboard_routes),
            contentDescription = null,
            modifier =
                Modifier.size(38.dp)
                    .background(
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.shapes.medium,
                    )
                    .padding(8.dp),
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Text(
            section.label,
            modifier = Modifier.weight(1f).clearAndSetSemantics {},
            style = MaterialTheme.typography.titleMedium,
        )
        if (active) {
            Icon(
                painterResource(R.drawable.material_chevron_right),
                contentDescription = null,
                modifier = Modifier.rotate(turn),
            )
        }
    }
}

@Composable
private fun CalendarRoute(row: RouteRow, tag: String, open: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                row.label,
                modifier = Modifier.align(Alignment.CenterVertically).padding(end = 8.dp),
                style = MaterialTheme.typography.titleSmall,
            )
            if (!open || row.hold != null) RouteMode(row, tag)
        }
        row.hold?.let {
            Text(it, color = colors.error, style = MaterialTheme.typography.bodyMedium)
        }
        if (row.choice != RouteChoice.OFF) {
            Text(
                row.receipt,
                modifier = Modifier.testTag("${tag}_receipt"),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun RouteMode(row: RouteRow, tag: String) {
    val colors = MaterialTheme.colorScheme
    val mode = stringResource(row.choice.label())
    val (container, ink) =
        when {
            row.hold != null -> colors.errorContainer to colors.onErrorContainer

            row.choice == RouteChoice.AUTOMATIC ->
                colors.primaryContainer to colors.onPrimaryContainer

            else -> colors.tertiaryContainer to colors.onTertiaryContainer
        }
    val label = if (row.hold == null) mode else stringResource(R.string.dashboard_held, mode)
    Text(
        label,
        modifier =
            Modifier.testTag("${tag}_mode")
                .background(container, MaterialTheme.shapes.medium)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        color = ink,
        style = MaterialTheme.typography.labelMedium,
    )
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
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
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
                        .clip(MaterialTheme.shapes.large)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        )
                        .selectable(selected, allowed, Role.RadioButton) { onSelect(choice) }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RadioButton(selected, onClick = null, enabled = allowed)
                Text(
                    label,
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelLarge,
                )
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
