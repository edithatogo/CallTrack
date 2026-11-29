// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.markobl.calllogsync.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class CallJournalPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun journalRequestsOnlyExplicitCallAccessAndHasNoCalendarControls() {
        var reads = 0
        compose.setContent {
            CallTrackTheme {
                CallTrackScaffold(R.string.journal_title, null) {
                    CallJournalForm(
                        JournalUiState(),
                        onRead = { reads++ },
                        onFilters = { error("No filter was changed") },
                        onApply = { error("No source snapshot exists") },
                        onPage = { error("No source snapshot exists") },
                        onExportOptions = { error("No export was reviewed") },
                        onExport = { error("No export was reviewed") },
                    )
                }
            }
        }

        compose.runOnIdle { assertEquals(0, reads) }
        compose.onNodeWithTag("slice_calendar_access").assertDoesNotExist()
        compose.onNodeWithTag("slice_calendar_picker").assertDoesNotExist()
        compose.onNodeWithTag("journal_export_csv").assertDoesNotExist()
        compose.onNodeWithTag("journal_apply").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("journal_read").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, reads) }
    }

    @Test
    fun changedFiltersBlockExportsAndIdentityChoicesStayIndependent() {
        var state by mutableStateOf(JournalUiState(access = true, results = results(3)))
        val exported = mutableListOf<Pair<JournalExportFormat, JournalExportOptions>>()
        compose.setContent {
            CallTrackTheme {
                CallTrackScaffold(R.string.journal_title, null) {
                    CallJournalForm(
                        state,
                        onRead = { error("The reviewed fixture is already loaded") },
                        onFilters = { state = state.copy(filters = it, dirty = true) },
                        onApply = { state = state.copy(dirty = false) },
                        onPage = { error("The fixture has one visible page") },
                        onExportOptions = { state = state.copy(exportOptions = it) },
                        onExport = { exported.add(it to state.exportOptions) },
                    )
                }
            }
        }

        compose.onNodeWithTag("journal_export_names").performScrollTo().assertIsOff()
        compose.onNodeWithTag("journal_export_numbers").performScrollTo().assertIsOff()
        compose.onNodeWithTag("journal_export_names").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithTag("journal_export_numbers").performScrollTo().assertIsOff()
        compose.onNodeWithTag("journal_search").performScrollTo().performTextReplacement("Fixture")
        for (format in JournalExportFormat.entries) {
            compose
                .onNodeWithTag("journal_export_${format.extension}")
                .performScrollTo()
                .assertIsNotEnabled()
        }
        compose.runOnIdle {
            assertEquals(emptyList<Pair<JournalExportFormat, JournalExportOptions>>(), exported)
            assertFalse(state.exportOptions.includeNumbers)
        }

        compose.onNodeWithTag("journal_apply").performScrollTo().performClick()
        for (format in JournalExportFormat.entries) {
            compose
                .onNodeWithTag("journal_export_${format.extension}")
                .performScrollTo()
                .assertIsEnabled()
        }
        compose.onNodeWithTag("journal_export_csv").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(
                listOf(JournalExportFormat.CSV to JournalExportOptions(true, false)),
                exported,
            )
        }
    }

    @Test
    fun visiblePageKeepsAllMatchingCountAndMovesOnlyOnExplicitNavigation() {
        var current by mutableStateOf(results(51))
        val directions = mutableListOf<Boolean>()
        compose.setContent {
            CallTrackTheme {
                CallTrackScaffold(R.string.journal_title, null) {
                    JournalRowsPanel(current, true) { newer ->
                        directions.add(newer)
                        current = results(51, if (newer) 0 else 1)
                    }
                }
            }
        }

        compose.onNodeWithTag("journal_row_0").assertTextEquals("Fixture call 1")
        compose.onNodeWithTag("journal_row_49").assertTextEquals("Fixture call 50")
        compose.onNodeWithTag("journal_row_50").assertDoesNotExist()
        compose.onNodeWithText("Fixture call 51").assertDoesNotExist()
        compose.onNodeWithTag("journal_newer").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(51, current.count)
            assertEquals(50, current.rows.size)
            assertEquals(emptyList<Boolean>(), directions)
        }

        compose.onNodeWithTag("journal_older").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithTag("journal_row_0").assertTextEquals("Fixture call 51")
        compose.onNodeWithTag("journal_row_1").assertDoesNotExist()
        compose.onNodeWithTag("journal_older").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("journal_newer").performScrollTo().assertIsEnabled()
        compose.runOnIdle {
            assertEquals(51, current.count)
            assertEquals(1, current.rows.size)
            assertEquals(listOf(false), directions)
        }
    }

    private fun results(count: Int, page: Int = 0): JournalResults {
        val calls =
            (1..count).map { index ->
                CallRecord(
                    "journal-panel-fixture",
                    index.toString(),
                    1_795_910_400_000L - index * 1_000,
                    3,
                    CallRecord.INCOMING,
                    "Fixture call $index",
                    null,
                    1,
                    null,
                    CallRecord.PHONE,
                )
            }
        return JournalResults(
            rows =
                calls.drop(page * CallJournal.PAGE_SIZE).take(CallJournal.PAGE_SIZE).map {
                    JournalRow(
                        it.name.orEmpty(),
                        "",
                        "Synthetic timestamp",
                        it.seconds,
                        it.type,
                        CallRecord.PHONE,
                    )
                },
            count = calls.size,
            loaded = calls.size,
            truncated = false,
            timezone = "UTC",
            captured = "Synthetic snapshot",
            page = page,
            pages = ((calls.size - 1).coerceAtLeast(0) / CallJournal.PAGE_SIZE) + 1,
            summary = JournalSummary.of(calls, "UTC"),
            sources =
                CalendarDestinationUiState(
                    listOf(
                        CalendarDestinationOption(CallJournalViewModel.ALL_SOURCES, "All sources"),
                    ),
                    CallJournalViewModel.ALL_SOURCES,
                ),
        )
    }
}
