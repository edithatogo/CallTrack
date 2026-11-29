// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CallJournalAccessibilityTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(JournalUiState(access = true, results = fixtureResults()))

    @Test
    fun journalLargeTextRtlAndKeyboardKeepReviewedActionsAccessible() {
        check(Build.HARDWARE == "ranchu") {
            "Journal accessibility qualification requires an emulator"
        }
        compose.enableAccessibilityChecks()
        var applications = 0
        val exports = mutableListOf<JournalExportFormat>()
        showJournal(onApply = { applications++ }, onExport = { exports.add(it) })
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val ui = RenderedUi(instrumentation)
        ui.await({ !ui.keyboardVisible() }, "Journal must not open the keyboard without a tap")

        val search = compose.onNodeWithTag("journal_search")
        search.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        search.performTouchInput { click() }.assertIsFocused()
        ui.await(ui::keyboardVisible, "Tapping journal search must open the native keyboard")
        search.performTextInput("Fixture")
        compose.runOnIdle {
            assertEquals("Fixture", state.filters.text)
            assertTrue(state.dirty)
            assertEquals(0, applications)
            assertTrue(exports.isEmpty())
        }

        val apply = compose.onNodeWithTag("journal_apply")
        apply.performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
        ui.capture("journal-large-text-rtl-keyboard")
        apply.performClick()
        search.assertIsNotFocused()
        ui.await({ !ui.keyboardVisible() }, "Applying journal filters must hide the keyboard")
        compose.runOnIdle { assertEquals(1, applications) }

        assertIdentifierChoice("journal_export_names", R.string.journal_export_names)
        assertIdentifierChoice("journal_export_numbers", R.string.journal_export_numbers)
        val export = compose.onNodeWithTag("journal_export_csv")
        export.performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
        val root = checkNotNull(ui.automation.rootInActiveWindow)
        val controls = intArrayOf(0)
        PositiveUiTest.assertRenderedAccessibilityControls(
            root,
            controls,
            instrumentation.targetContext.resources.displayMetrics.density,
        )
        assertTrue("Expected accessible journal actions in the native tree", controls[0] > 0)
        ui.capture("journal-large-text-rtl-export")
        export.performClick()
        compose.runOnIdle { assertEquals(listOf(JournalExportFormat.CSV), exports) }
    }

    private fun showJournal(onApply: () -> Unit, onExport: (JournalExportFormat) -> Unit) {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density, fontScale = 2f),
            ) {
                CallTrackTheme {
                    CallTrackScaffold(R.string.journal_title, null) {
                        CallJournalForm(
                            state,
                            onRead = { error("The synthetic snapshot is already loaded") },
                            onFilters = { state = state.copy(filters = it, dirty = true) },
                            onApply = {
                                state = state.copy(dirty = false)
                                onApply()
                            },
                            onPage = { error("The synthetic snapshot has one page") },
                            onExportOptions = { state = state.copy(exportOptions = it) },
                            onExport = onExport,
                        )
                    }
                }
            }
        }
    }

    private fun assertIdentifierChoice(tag: String, @StringRes label: Int) {
        val option = compose.onNodeWithTag(tag)
        option.performScrollTo().assertIsDisplayed().assertIsOff().assertHeightIsAtLeast(48.dp)
        val semantics = option.fetchSemanticsNode().config
        assertEquals(Role.Checkbox, semantics[SemanticsProperties.Role])
        assertEquals(
            listOf(compose.activity.getString(label)),
            semantics[SemanticsProperties.ContentDescription],
        )
    }

    private fun fixtureResults(): JournalResults {
        val call =
            CallRecord(
                "journal-accessibility-fixture",
                "1",
                1_795_910_400_000,
                0,
                CallRecord.MISSED,
                "Fixture call",
                null,
                1,
                null,
                CallRecord.PHONE,
            )
        return JournalResults(
            rows =
                listOf(
                    JournalRow(
                        "Fixture call",
                        "",
                        "2026-11-29",
                        0,
                        CallRecord.MISSED,
                        CallRecord.PHONE,
                    ),
                ),
            count = 1,
            loaded = 1,
            truncated = false,
            timezone = "UTC",
            captured = "Synthetic snapshot",
            page = 0,
            pages = 1,
            summary = JournalSummary.of(listOf(call), "UTC"),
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
