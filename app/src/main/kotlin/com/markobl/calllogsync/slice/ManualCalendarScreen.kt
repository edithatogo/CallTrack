package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R

/** Presentation for manual logging. */
@Composable
internal fun ManualCalendarScreen(
    intro: String,
    calendarState: CalendarDestinationUiState,
    logState: ManualLogUiState,
    chooseLabel: String,
    accessLabel: String,
    unavailableLabel: String?,
    automaticLabel: String,
    onRequestAccess: () -> Unit,
    onSelect: (String) -> Unit,
    onLogLatest: () -> Unit,
    onOpenAutomatic: () -> Unit,
    hasCalendarAccess: Boolean = false,
    policyEnabled: Boolean? = null,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier =
            Modifier.fillMaxWidth().semantics {
                testTagsAsResourceId = true
                testTag = "slice_screen"
            },
    ) {
        val selected = calendarState.options.any { it.token == calendarState.selectedToken }
        LoggingCard(policyEnabled, selected) {
            Text(
                intro,
                style = MaterialTheme.typography.bodyMedium,
                modifier =
                    Modifier.fillMaxWidth().semantics {
                        testTagsAsResourceId = true
                        testTag = "slice_intro"
                    },
            )
            Column(
                Modifier.fillMaxWidth().semantics {
                    testTagsAsResourceId = true
                    testTag = "slice_calendar_controls_panel"
                },
            ) {
                ManualCalendarControlsPanel(
                    state = calendarState,
                    chooseLabel = chooseLabel,
                    accessLabel = accessLabel,
                    unavailableLabel = unavailableLabel,
                    onRequestAccess = onRequestAccess,
                    onSelect = onSelect,
                    hasCalendarAccess = hasCalendarAccess,
                )
            }
            Column(
                Modifier.fillMaxWidth().semantics {
                    testTagsAsResourceId = true
                    testTag = "slice_manual_panel"
                },
            ) {
                ManualLogPanel(state = logState, onLogLatest = onLogLatest)
            }
        }
        DashboardLink(
            icon = R.drawable.dashboard_routes,
            label = automaticLabel,
            tag = "open_automatic",
            onClick = onOpenAutomatic,
        )
    }
}
