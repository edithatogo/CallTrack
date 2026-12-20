// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.accessibilityservice.AccessibilityService
import android.icu.text.DateFormat
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.icu.util.TimeZone
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.LayoutDirection
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CallJournalPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun followUpOverviewLoadsOnlyOnRequestAndDoesNotInferMissingCounts() {
        var reads = 0
        val opened = mutableListOf<CallTrackRoute>()
        var state by mutableStateOf(FollowUpOverviewState())
        compose.enableAccessibilityChecks()
        compose.setContent {
            CallTrackTheme {
                CallTrackScaffold(R.string.follow_up_title, null) {
                    FollowUpOverviewForm(
                        state,
                        {
                            reads++
                            state =
                                FollowUpOverviewState(
                                    loaded = true,
                                    notes = 1,
                                    callbacks = FollowUpCallbackCounts(2, 1),
                                )
                        },
                        { opened.add(it) },
                    )
                }
            }
        }
        compose.runOnIdle {
            assertEquals(0, reads)
            assertTrue(opened.isEmpty())
        }
        compose.onNodeWithTag("follow_up_notes").assertDoesNotExist()
        compose.onNodeWithTag("follow_up_load").performScrollTo().performClick()
        compose.onNodeWithTag("follow_up_notes").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("follow_up_missed").assertDoesNotExist()
        compose.onNodeWithTag("follow_up_callbacks").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("follow_up_journal").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, reads)
            assertEquals(listOf(CallTrackRoute.Journal), opened)
        }
    }

    @Test
    fun followUpRowPreviewsRequireExplicitRequest() {
        var requests = 0
        var state by mutableStateOf(FollowUpOverviewState(loaded = true))
        compose.setContent {
            CallTrackTheme {
                CallTrackScaffold(R.string.follow_up_title, null) {
                    FollowUpOverviewForm(
                        state,
                        { state = FollowUpOverviewState(loaded = true) },
                        { error("No owner navigation was requested") },
                        {
                            requests++
                            state =
                                state.copy(
                                    previews =
                                        FollowUpPreviews(
                                            listOf(FollowUpPreviewRow(1000, "Fixture caller")),
                                            listOf(FollowUpPreviewRow(2000, "Fixture note")),
                                            emptyList(),
                                        ),
                                )
                        },
                    )
                }
            }
        }
        compose.runOnIdle { assertEquals(0, requests) }
        compose.onNodeWithTag("follow_up_preview_calls").assertDoesNotExist()
        compose.onNodeWithTag("follow_up_preview_load").performScrollTo().performClick()
        compose.onNodeWithTag("follow_up_preview_calls").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Fixture note").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, requests) }
        compose.onNodeWithTag("follow_up_load").performScrollTo().performClick()
        compose.onNodeWithTag("follow_up_preview_calls").assertDoesNotExist()
    }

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
                        onDatePreset = { error("No source snapshot exists") },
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
        JournalDatePreset.entries.forEach { preset ->
            compose.onNodeWithTag("journal_date_${preset.name.lowercase()}").assertIsNotEnabled()
        }
        compose.onNodeWithTag("journal_apply").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("journal_read").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, reads) }
    }

    @Test
    fun changedFiltersBlockExportsAndIdentityChoicesStayIndependent() {
        val snapshot =
            JournalSnapshot(
                emptyList(),
                Instant.parse("2026-11-29T12:00:00Z").toEpochMilli(),
                "UTC",
                false,
            )
        var state by
            mutableStateOf(
                JournalUiState(
                    access = true,
                    results = results(3),
                    dateReference = "2026-11-29 (UTC)",
                ),
            )
        val exported = mutableListOf<Pair<JournalExportFormat, JournalExportOptions>>()
        compose.setContent {
            CallTrackTheme {
                CallTrackScaffold(R.string.journal_title, null) {
                    CallJournalForm(
                        state,
                        onRead = { error("The reviewed fixture is already loaded") },
                        onFilters = { state = state.copy(filters = it, dirty = true) },
                        onDatePreset = {
                            state =
                                state.copy(
                                    filters = snapshot.dateFilter(it, state.filters),
                                    dirty = true,
                                )
                        },
                        onApply = { state = state.copy(dirty = false) },
                        onPage = { error("The fixture has one visible page") },
                        onExportOptions = { state = state.copy(exportOptions = it) },
                        onExport = { exported.add(it to state.exportOptions) },
                    )
                }
            }
        }

        assertUnappliedFiltersKeepIdentityChoices({ state }, exported)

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
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locale = context.resources.configuration.locales[0]
        val readable =
            MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT)
                .formatMeasures(
                    Measure(1, MeasureUnit.HOUR),
                    Measure(1, MeasureUnit.MINUTE),
                    Measure(1, MeasureUnit.SECOND),
                )
        val expectedRow =
            context.getString(
                R.string.journal_row_duration,
                context.getString(R.string.auto_incoming),
                readable,
            )
        compose.onNodeWithTag("journal_row_duration_0").assertTextEquals(expectedRow)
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

    @Test
    fun detailPanelShowsOnlyBoundedContextAndReturnsOnExplicitAction() {
        val detail = detailFixture()
        var opened by mutableStateOf<String?>(null)
        var annotated by mutableStateOf<String?>(null)
        var delivery by mutableStateOf(JournalDeliveryUiState())
        var deliveryChecks = 0
        val result = results(1).copy(rows = listOf(detail.selected))
        compose.setContent {
            CallTrackTheme {
                CallTrackScaffold(R.string.journal_title, null) {
                    if (opened == null) {
                        JournalRowsPanel(
                            result,
                            true,
                            onDetails = { opened = it },
                            onPage = { error("No second page") },
                        )
                    } else {
                        JournalDetailPanel(
                            detail.copy(delivery = delivery),
                            onClose = { opened = null },
                            onAnnotate = { annotated = it },
                            onCheckDelivery = {
                                deliveryChecks++
                                delivery =
                                    JournalDeliveryUiState(
                                        busy = true,
                                        status = R.string.journal_delivery_checking,
                                    )
                            },
                        )
                    }
                }
            }
        }

        compose.onNodeWithTag("journal_details_0").performScrollTo().performClick()
        compose.onNodeWithText("Related fixture").performScrollTo().assertExists()
        compose.runOnIdle { assertEquals(0, deliveryChecks) }
        assertDeliveryReviewStates { delivery = it }
        compose.runOnIdle { assertEquals(2, deliveryChecks) }
        compose.onNodeWithTag("journal_details_annotate").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals("fixture-token", opened)
            assertEquals("fixture-token", annotated)
        }
        compose.onNodeWithTag("journal_details_close").performScrollTo().performClick()
        compose.onNodeWithTag("journal_row_0").assertTextEquals("Selected fixture")
        compose.onNodeWithTag("journal_delivery_check").assertDoesNotExist()
        compose.runOnIdle { assertEquals(null, opened) }
    }

    private fun detailFixture(): JournalDetail {
        val selected =
            JournalRow(
                "Selected fixture",
                "00123",
                "Synthetic timestamp",
                20,
                1,
                CallRecord.PHONE,
                "fixture-token",
            )
        val related =
            JournalRow(
                "Related fixture",
                "00123",
                "Earlier synthetic timestamp",
                30,
                2,
                CallRecord.PHONE,
            )
        return JournalDetail(selected, listOf(related), 1, 2, false)
    }

    private fun assertDeliveryReviewStates(update: (JournalDeliveryUiState) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.onNodeWithTag("journal_delivery_record_0").assertDoesNotExist()
        compose
            .onNodeWithTag("journal_delivery_check")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        compose.onNodeWithTag("journal_delivery_check").assertIsNotEnabled()
        compose
            .onNodeWithTag("journal_delivery_status")
            .assertTextEquals(context.getString(R.string.journal_delivery_checking))
        compose.onNodeWithTag("journal_delivery_record_0").assertDoesNotExist()

        compose.runOnIdle {
            update(
                JournalDeliveryUiState(
                    states = listOf(DurableDelivery.State.CONFIRMED, DurableDelivery.State.REVIEW),
                    excluded = 1,
                    truncated = true,
                    status = R.string.journal_delivery_matched,
                ),
            )
        }
        assertMatchedDeliveryRecords()

        compose.onNodeWithTag("journal_delivery_check").performScrollTo().performClick()
        compose.onNodeWithTag("journal_delivery_record_0").assertDoesNotExist()
        compose.runOnIdle {
            update(
                JournalDeliveryUiState(excluded = 1, status = R.string.journal_delivery_unverified),
            )
        }
        compose
            .onNodeWithTag("journal_delivery_status")
            .assertTextEquals(context.getString(R.string.journal_delivery_unverified))
        compose.onNodeWithTag("journal_delivery_record_0").assertDoesNotExist()
        compose.onNodeWithTag("journal_delivery_check").assertIsEnabled()
    }

    private fun assertMatchedDeliveryRecords() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose
            .onNodeWithTag("journal_delivery_record_0")
            .performScrollTo()
            .assertTextEquals(
                context.getString(
                    R.string.journal_delivery_record,
                    1,
                    context.getString(R.string.journal_delivery_confirmed),
                ),
            )
        compose
            .onNodeWithTag("journal_delivery_record_1")
            .performScrollTo()
            .assertTextEquals(
                context.getString(
                    R.string.journal_delivery_record,
                    2,
                    context.getString(R.string.journal_delivery_needs_review),
                ),
            )
        compose.onNodeWithTag("journal_delivery_record_2").assertDoesNotExist()
        compose
            .onNodeWithTag("journal_delivery_excluded")
            .performScrollTo()
            .assertTextEquals(context.getString(R.string.journal_delivery_excluded, 1))
        compose
            .onNodeWithTag("journal_delivery_truncated")
            .performScrollTo()
            .assertTextEquals(
                context.getString(R.string.journal_delivery_truncated, JOURNAL_DELIVERY_LIMIT),
            )
        compose.onNodeWithTag("recovery_refresh_action").assertDoesNotExist()
        compose.onNodeWithTag("recovery_retention_action").assertDoesNotExist()
        compose.onNodeWithTag("slice_calendar_access").assertDoesNotExist()
    }

    @Test
    fun calendarPickerRequiresConfirmationAndLeavesOtherDateBoundaryUnchanged() =
        verifyCalendarPicker("en-US", "Use selected date", LayoutDirection.Ltr, 1f)

    @Test
    fun calendarPickerGermanRtlAtLargeTextKeepsBothBoundsAccessible() =
        verifyCalendarPicker("de-DE", "Ausgewähltes Datum übernehmen", LayoutDirection.Rtl, 2f)

    private fun verifyCalendarPicker(
        languageTag: String,
        confirmLabel: String,
        layoutDirection: LayoutDirection,
        fontScale: Float,
    ) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val deviceConfiguration = instrumentation.targetContext.resources.configuration
        assertEquals(languageTag, deviceConfiguration.locales[0].toLanguageTag())
        assertEquals(fontScale, deviceConfiguration.fontScale, 0f)
        val initial = JournalFilter(fromDate = "2026-11-04", toDate = "2026-11-10")
        var state by
            mutableStateOf(
                JournalUiState(
                    access = true,
                    filters = initial,
                    dateReferenceDay = LocalDate.of(2026, 11, 29),
                ),
            )
        compose.enableAccessibilityChecks()
        showCalendarPickerJournal(
            DeviceConfigurationOverride.LayoutDirection(layoutDirection),
            { state },
        ) {
            state = state.copy(filters = it, dirty = true)
        }

        val start = "journal_from_picker"
        val end = "journal_to_picker"
        val confirm = "journal_picker_confirm"
        val cancel = "journal_picker_cancel"
        val calendar =
            DateFormat.getInstanceForSkeleton("yMMMMEEEEd", Locale.forLanguageTag(languageTag))
        calendar.timeZone = TimeZone.getTimeZone("UTC")

        val ui = RenderedUi(instrumentation)
        compose.onNodeWithTag(start).performScrollTo().tapPickerControl()
        compose.onNodeWithTag(confirm).assertTextEquals(confirmLabel)
        assertPickerGridOrder(calendar, layoutDirection)
        ui.capture("journal-date-picker-${languageTag.lowercase()}")
        pickerDay(calendar, 5).tapPickerControl().assertIsSelected()
        compose.onNodeWithTag(cancel).tapPickerControl()
        compose.runOnIdle {
            assertEquals(initial, state.filters)
            assertFalse(state.dirty)
        }

        compose.onNodeWithTag(start).performScrollTo().tapPickerControl()
        pickerDay(calendar, 4).assertIsSelected()
        pickerDay(calendar, 5).tapPickerControl().assertIsSelected()
        compose.onNodeWithTag(confirm).tapPickerControl()
        val changedStart = initial.copy(fromDate = "2026-11-05")
        compose.runOnIdle {
            assertEquals(changedStart, state.filters)
            assertTrue(state.dirty)
        }

        compose.onNodeWithTag(end).performScrollTo().tapPickerControl()
        pickerDay(calendar, 10).assertIsSelected()
        pickerDay(calendar, 30).performScrollTo().tapPickerControl().assertIsSelected()
        assertTrue(ui.automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
        compose.waitUntilDoesNotExist(hasTestTag(confirm), timeoutMillis = 5_000)
        compose.runOnIdle { assertEquals(changedStart, state.filters) }

        compose.onNodeWithTag(end).performScrollTo().tapPickerControl()
        pickerDay(calendar, 10).assertIsSelected()
        pickerDay(calendar, 30).performScrollTo().tapPickerControl().assertIsSelected()
        compose.onNodeWithTag(confirm).tapPickerControl()
        compose.runOnIdle { assertEquals(changedStart.copy(toDate = "2026-11-30"), state.filters) }
    }

    private fun assertPickerGridOrder(calendar: DateFormat, direction: LayoutDirection) {
        val thursday = pickerDay(calendar, 5).assertIsDisplayed().getUnclippedBoundsInRoot().left
        val friday = pickerDay(calendar, 6).assertIsDisplayed().getUnclippedBoundsInRoot().left
        assertTrue(
            "The calendar grid must follow $direction",
            if (direction == LayoutDirection.Rtl) thursday > friday else thursday < friday,
        )
    }

    private fun pickerDay(calendar: DateFormat, day: Int): SemanticsNodeInteraction {
        val instant = LocalDate.of(2026, 11, day).atStartOfDay(ZoneOffset.UTC).toInstant()
        return compose.onNode(
            hasClickAction() and hasText(calendar.format(Date.from(instant)), substring = true),
        )
    }

    private fun showCalendarPickerJournal(
        configuration: DeviceConfigurationOverride,
        state: () -> JournalUiState,
        onFilters: (JournalFilter) -> Unit,
    ) {
        compose.setContent {
            DeviceConfigurationOverride(configuration) {
                CallTrackTheme {
                    CallTrackScaffold(R.string.journal_title, null) {
                        CallJournalForm(
                            state(),
                            onRead = { error("Picking a date must not reload history") },
                            onFilters = onFilters,
                            onDatePreset = { error("Picking a date must not apply a preset") },
                            onApply = { error("Picking a date must not apply the draft") },
                            onPage = { error("Picking a date must not page history") },
                            onExportOptions = { error("Picking a date must not change export") },
                            onExport = { error("Picking a date must not export") },
                        )
                    }
                }
            }
        }
    }

    private fun SemanticsNodeInteraction.tapPickerControl(): SemanticsNodeInteraction =
        assertIsDisplayed()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performTouchInput { click() }

    private fun assertUnappliedFiltersKeepIdentityChoices(
        readState: () -> JournalUiState,
        exported: List<Pair<JournalExportFormat, JournalExportOptions>>,
    ) {
        compose.onNodeWithTag("journal_export_names").performScrollTo().assertIsOff()
        compose.onNodeWithTag("journal_export_numbers").performScrollTo().assertIsOff()
        compose.onNodeWithTag("journal_export_names").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithTag("journal_export_numbers").performScrollTo().assertIsOff()
        val dates =
            mapOf(
                JournalDatePreset.TODAY to ("2026-11-29" to "2026-11-30"),
                JournalDatePreset.YESTERDAY to ("2026-11-28" to "2026-11-29"),
                JournalDatePreset.WEEK to ("2026-11-23" to "2026-11-30"),
                JournalDatePreset.MONTH to ("2026-11-01" to "2026-12-01"),
            )
        for ((preset, expected) in dates) {
            compose
                .onNodeWithTag("journal_date_${preset.name.lowercase()}")
                .performScrollTo()
                .assertIsEnabled()
                .performClick()
            compose.runOnIdle {
                val state = readState()
                assertEquals(expected, state.filters.fromDate to state.filters.toDate)
                assertFalse(state.canExport)
                assertEquals(JournalExportOptions(true, false), state.exportOptions)
                assertTrue(exported.isEmpty())
            }
        }
        compose.onNodeWithTag("journal_from").performScrollTo().performTextReplacement("2026-11-15")
        compose.runOnIdle { assertEquals("2026-11-15", readState().filters.fromDate) }
        compose.onNodeWithTag("journal_date_all").performScrollTo().performClick()
        compose.runOnIdle {
            val filters = readState().filters
            assertEquals("" to "", filters.fromDate to filters.toDate)
        }
        compose.onNodeWithTag("journal_search").performScrollTo().performTextReplacement("Fixture")
        for (format in JournalExportFormat.entries) {
            compose
                .onNodeWithTag("journal_export_${format.extension}")
                .performScrollTo()
                .assertIsNotEnabled()
        }
        compose.runOnIdle {
            assertEquals(emptyList<Pair<JournalExportFormat, JournalExportOptions>>(), exported)
            assertFalse(readState().exportOptions.includeNumbers)
        }
    }

    private fun results(count: Int, page: Int = 0): JournalResults {
        val calls =
            (1..count).map { index ->
                CallRecord(
                    "journal-panel-fixture",
                    index.toString(),
                    1_795_910_400_000L - index * 1_000,
                    if (index == 1) 3_661L else 3L,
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
