// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CallJournalAccessibilityTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val snapshot =
        JournalSnapshot(
            emptyList(),
            Instant.parse("2026-11-29T12:00:00Z").toEpochMilli(),
            "UTC",
            false,
        )
    private var state by
        mutableStateOf(
            JournalUiState(
                access = true,
                results = fixtureResults(),
                dateReference = "2026-11-29 (UTC)",
            ),
        )

    @Test
    fun journalWorkingHoursRequireApplyAndStayAccessibleAtLargeText() {
        check(Build.HARDWARE == "ranchu")
        compose.enableAccessibilityChecks()
        var editable by mutableStateOf(true)
        var hours by mutableStateOf<JournalWorkingHours?>(null)
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density, fontScale = 2f),
            ) {
                CallTrackTheme {
                    CallTrackScaffold(R.string.journal_title, null) {
                        JournalWorkingHoursControls(
                            hours?.let {
                                JournalWorkingHoursSummary(emptyList(), ZoneOffset.UTC, it)
                            },
                            enabled = editable,
                            onApply = { hours = it },
                        )
                    }
                }
            }
        }
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        assertRenderedControl(ui, "journal_working_hours")
        compose.onNodeWithTag("journal_working_hours").tryPerformAccessibilityChecks()
        ui.tapId("journal_working_hours")
        ui.await({ !ui.keyboardVisible() }, "Opening working hours must not open the keyboard")
        compose.onNodeWithTag("journal_hours_dialog").assertIsDisplayed()
        compose.onNodeWithTag("journal_hours_cancel").assertHeightIsAtLeast(48.dp)
        ui.tapId("journal_hours_cancel")
        compose.onNodeWithTag("journal_hours_outside").assertDoesNotExist()
        ui.tapId("journal_working_hours")
        ui.await({ !ui.keyboardVisible() }, "Reopening working hours must keep the keyboard hidden")
        compose.onNodeWithTag("journal_hours_apply").assertHeightIsAtLeast(48.dp).assertIsEnabled()
        ui.capture("journal-working-hours-dialog-large-text-rtl")
        compose.onNodeWithTag("journal_hours_dialog").assertIsDisplayed()
        compose.onNodeWithTag("journal_hours_dialog").tryPerformAccessibilityChecks()
        assertWorkingHoursFieldReachable("journal_hours_start_time")
        assertWorkingHoursFieldReachable("journal_hours_end_time")
        ui.tapId("journal_hours_apply")
        compose.onNodeWithTag("journal_hours_outside").assertIsDisplayed()
        assertRenderedControl(
            ui,
            "journal_hours_clear",
            "journal-working-hours-summary-large-text-rtl",
        )
        ui.tapId("journal_working_hours")
        compose.onNodeWithTag("journal_hours_dialog").assertIsDisplayed()
        compose.runOnIdle { editable = false }
        compose.onNodeWithTag("journal_hours_dialog").assertDoesNotExist()
        compose.runOnIdle { editable = true }
        compose.onNodeWithTag("journal_hours_dialog").assertDoesNotExist()
        compose.onNodeWithTag("journal_hours_outside").assertIsDisplayed()
        ui.tapId("journal_hours_clear")
        compose.onNodeWithTag("journal_hours_outside").assertDoesNotExist()
    }

    private fun assertWorkingHoursFieldReachable(tag: String) {
        compose
            .onNodeWithTag(tag)
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun journalLargeTextRtlAndKeyboardKeepReviewedActionsAccessible() {
        check(Build.HARDWARE == "ranchu") {
            "Journal accessibility qualification requires an emulator"
        }
        compose.enableAccessibilityChecks()
        var applications = 0
        var deliveryChecks = 0
        val exports = mutableListOf<JournalExportFormat>()
        showJournal(
            onApply = { applications++ },
            onExport = { exports.add(it) },
            onCheckDelivery = { deliveryChecks++ },
        )
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val ui = RenderedUi(instrumentation)
        ui.await({ !ui.keyboardVisible() }, "Journal must not open the keyboard without a tap")

        JournalDatePreset.entries.forEach { preset ->
            val tag = "journal_date_${preset.name.lowercase()}"
            assertRenderedControl(ui, tag)
            ui.tapId(tag)
            compose.runOnIdle {
                assertEquals(snapshot.dateFilter(preset, JournalFilter()), state.filters)
                assertEquals(0, applications)
                assertTrue(exports.isEmpty())
            }
        }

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

        assertRenderedControl(ui, "journal_search", "journal-large-text-rtl-keyboard")
        assertRenderedControl(ui, "journal_apply")
        ui.tapId("journal_apply")
        search.assertIsNotFocused()
        ui.await({ !ui.keyboardVisible() }, "Applying journal filters must hide the keyboard")
        compose.runOnIdle { assertEquals(1, applications) }

        assertIdentifierChoice(ui, "journal_export_names", R.string.journal_export_names)
        assertIdentifierChoice(ui, "journal_export_numbers", R.string.journal_export_numbers)
        JournalExportFormat.entries.forEach { format ->
            val tag = "journal_export_${format.extension}"
            assertRenderedControl(ui, tag)
            ui.tapId(tag)
        }
        compose.runOnIdle { assertEquals(JournalExportFormat.entries.toList(), exports) }
        assertDeliveryReviewKeyboard(ui) { deliveryChecks }
    }

    private fun assertDeliveryReviewKeyboard(ui: RenderedUi, deliveryChecks: () -> Int) {
        compose.runOnIdle {
            state =
                state.copy(
                    detail =
                        JournalDetail(
                            fixtureResults().rows.single().copy(annotationToken = "fixture-token"),
                            emptyList(),
                            0,
                            1,
                            false,
                        ),
                )
            assertEquals(0, deliveryChecks())
        }
        assertRenderedControl(ui, "journal_delivery_check")
        val check = compose.onNodeWithTag("journal_delivery_check")
        check.assertTextEquals(compose.activity.getString(R.string.journal_delivery_check))
        assertEquals(Role.Button, check.fetchSemanticsNode().config[SemanticsProperties.Role])
        ui.await(
            { compose.runOnUiThread { compose.activity.hasWindowFocus() } },
            "The delivery review must receive keyboard focus",
        )
        ui.pressKeyboardKey(KeyEvent.KEYCODE_TAB)
        check.performSemanticsAction(SemanticsActions.RequestFocus) { requestFocus ->
            assertTrue("The delivery check must accept keyboard focus", requestFocus())
        }
        assertTrue(
            "Android must be in keyboard mode",
            compose.runOnUiThread { !compose.activity.window.decorView.isInTouchMode },
        )
        check.assertIsFocused()
        ui.pressKeyboardKey(KeyEvent.KEYCODE_ENTER)
        compose.runOnIdle { assertEquals(1, deliveryChecks()) }
        compose.onNodeWithTag("journal_delivery_record_0").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("recovery_retention_action").assertDoesNotExist()
        ui.capture("journal-delivery-review-large-text-rtl-keyboard")
    }

    private fun showJournal(
        onApply: () -> Unit,
        onExport: (JournalExportFormat) -> Unit,
        onCheckDelivery: () -> Unit,
    ) {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density, fontScale = 2f),
            ) {
                CallTrackTheme {
                    CallTrackScaffold(R.string.journal_title, null) {
                        val detail = state.detail
                        if (detail != null) {
                            JournalDetailPanel(
                                detail,
                                onClose = { state = state.copy(detail = null) },
                                onAnnotate = { error("No note was requested") },
                                onCheckDelivery = {
                                    onCheckDelivery()
                                    state =
                                        state.copy(
                                            detail =
                                                detail.copy(
                                                    delivery =
                                                        JournalDeliveryUiState(
                                                            states =
                                                                listOf(
                                                                    DurableDelivery.State.CONFIRMED,
                                                                ),
                                                            status =
                                                                R.string.journal_delivery_matched,
                                                        ),
                                                ),
                                        )
                                },
                            )
                        } else {
                            CallJournalForm(
                                state,
                                onRead = { error("The synthetic snapshot is already loaded") },
                                onFilters = { state = state.copy(filters = it, dirty = true) },
                                onDatePreset = {
                                    state =
                                        state.copy(
                                            filters = snapshot.dateFilter(it, state.filters),
                                            dirty = true,
                                        )
                                },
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
    }

    private fun RenderedUi.pressKeyboardKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        val down =
            KeyEvent(
                now,
                now,
                KeyEvent.ACTION_DOWN,
                keyCode,
                0,
                0,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                0,
                InputDevice.SOURCE_KEYBOARD,
            )
        assertTrue("Android must accept keyboard down", automation.injectInputEvent(down, true))
        assertTrue(
            "Android must accept keyboard up",
            automation.injectInputEvent(KeyEvent.changeAction(down, KeyEvent.ACTION_UP), true),
        )
    }

    private fun assertIdentifierChoice(ui: RenderedUi, tag: String, @StringRes label: Int) {
        assertRenderedControl(ui, tag)
        val option = compose.onNodeWithTag(tag)
        option.assertIsOff()
        val semantics = option.fetchSemanticsNode().config
        assertEquals(Role.Checkbox, semantics[SemanticsProperties.Role])
        assertEquals(
            listOf(compose.activity.getString(label)),
            semantics[SemanticsProperties.ContentDescription],
        )
    }

    private fun assertRenderedControl(
        ui: RenderedUi,
        tag: String,
        evidenceName: String = "journal-large-text-rtl-${tag.replace('_', '-')}",
    ) {
        val control = compose.onNodeWithTag(tag)
        val density = compose.activity.resources.displayMetrics.density
        val full = control.getUnclippedBoundsInRoot()
        try {
            control.performScrollTo()
            compose.waitForIdle()
            awaitFullControl(ui, tag, full, density)
        } finally {
            ui.capture(evidenceName)
        }
        control
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
        val node = checkNotNull(ui.find(tag, true))
        val viewport = checkNotNull(ui.find("calltrack_screen", true))
        val bounds = Rect().apply(node::getBoundsInScreen)
        val visible = Rect().apply(viewport::getBoundsInScreen)
        assertTrue("Entire control must remain inside the viewport: $tag", visible.contains(bounds))
        assertEquals(
            "Native width must match the full layout: $tag",
            full.width.value * density,
            bounds.width().toFloat(),
            1f,
        )
        assertEquals(
            "Native height must match the full layout: $tag",
            full.height.value * density,
            bounds.height().toFloat(),
            1f,
        )
        val controls = intArrayOf(0)
        // Wrapped neighbours can be clipped; check each named subtree after scrolling it into view.
        PositiveUiTest.assertRenderedAccessibilityControls(node, controls, density)
        assertTrue("Expected an accessible native journal control: $tag", controls[0] > 0)
    }

    private fun awaitFullControl(ui: RenderedUi, tag: String, full: DpRect, density: Float) {
        var previous: Rect? = null
        var observed = false
        var repeatScrolls = 0
        ui.await(
            {
                val node = ui.find(tag, true)
                val viewport = ui.find("calltrack_screen", true)
                val bounds = node?.let { Rect().apply(it::getBoundsInScreen) }
                val visible = viewport?.let { Rect().apply(it::getBoundsInScreen) }
                val stable = observed && bounds == previous
                val fullyVisible =
                    bounds != null &&
                        visible?.contains(bounds) == true &&
                        bounds.width() >= full.width.value * density - 1 &&
                        bounds.height() >= full.height.value * density - 1
                previous = bounds
                observed = true
                if (stable && !fullyVisible && repeatScrolls < 2) {
                    repeatScrolls++
                    compose.onNodeWithTag(tag).performScrollTo()
                    compose.waitForIdle()
                    observed = false
                }
                stable && fullyVisible
            },
            "Journal control must settle fully inside the viewport: $tag",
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
