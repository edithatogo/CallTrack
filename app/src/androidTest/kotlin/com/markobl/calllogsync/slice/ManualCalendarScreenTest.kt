package com.markobl.calllogsync.slice

import android.view.accessibility.AccessibilityEvent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ManualCalendarScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun screenRendersWithoutEffectsAndDispatchesOnlyExplicitActions() {
        var accessRequests = 0
        var selectedToken: String? = null
        var logs = 0
        var automaticOpens = 0

        compose.setContent {
            ManualCalendarScreen(
                intro = "Manual logging explanation",
                calendarState =
                    CalendarDestinationUiState(
                        options =
                            listOf(
                                CalendarDestinationOption("opaque-one", "Personal"),
                                CalendarDestinationOption("opaque-two", "Work"),
                            ),
                        selectedToken = "opaque-one",
                        enabled = true,
                    ),
                logState = ManualLogUiState("Log latest call", "Ready", actionEnabled = true),
                chooseLabel = "Choose calendar",
                accessLabel = "Calendar access",
                unavailableLabel = "No calendars available",
                automaticLabel = "Automatic logging settings",
                onRequestAccess = { accessRequests++ },
                onSelect = { selectedToken = it },
                onLogLatest = { logs++ },
                onOpenAutomatic = { automaticOpens++ },
            )
        }

        compose.onNodeWithTag("slice_intro").assertTextEquals("Manual logging explanation")
        compose.onNodeWithTag("slice_calendar_controls_panel").assertIsDisplayed()
        compose.onNodeWithTag("slice_manual_panel").assertIsDisplayed()
        compose.onNodeWithTag("slice_status").assertTextEquals("Ready")
        compose.onNodeWithTag("slice_calendar_picker").assertIsDisplayed()
        compose.onNodeWithTag("open_automatic").assertIsDisplayed()
        assertEquals(0, accessRequests)
        assertEquals(null, selectedToken)
        assertEquals(0, logs)
        assertEquals(0, automaticOpens)

        compose.onNodeWithTag("slice_calendar_access").performClick()
        compose.onNodeWithTag("slice_calendar_picker").performClick()
        compose.onNodeWithTag("slice_calendar_option_1").performClick()
        compose.onNodeWithTag("slice_log_latest").performClick()
        compose.onNodeWithTag("open_automatic").performClick()

        assertEquals(1, accessRequests)
        assertEquals("opaque-two", selectedToken)
        assertEquals(1, logs)
        assertEquals(1, automaticOpens)
    }

    @Test
    fun largeTextAndRtlKeepManualActionReachable() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val viewportTag = "manual_test_viewport"
        var actions = 0
        setLargeTextManualContent(viewportTag) { actions++ }
        val actionTag = "slice_log_latest"
        compose.onNodeWithTag(actionTag).performScrollTo().assertIsDisplayed().assertIsEnabled()
        val ui = RenderedUi(instrumentation)
        ui.await({ ui.find(actionTag, true) != null }, "Manual action must be in the foreground")
        val root = checkNotNull(ui.automation.rootInActiveWindow)
        assertEquals(instrumentation.targetContext.packageName, root.packageName.toString())
        val controls = intArrayOf(0)
        PositiveUiTest.assertRenderedAccessibilityControls(
            root,
            controls,
            instrumentation.targetContext.resources.displayMetrics.density,
        )
        assertTrue("Expected accessible controls in the launcher's foreground", controls[0] > 0)
        val rejected =
            assertThrows(AssertionError::class.java) {
                ui.tapIdWithinViewport(actionTag, "missing_test_viewport")
            }
        assertTrue(rejected.message.orEmpty().contains("Viewport missing"))
        compose.runOnIdle { assertEquals(0, actions) }
        verifySingleManualTouch(ui, actionTag, viewportTag) { actions }
    }

    private fun setLargeTextManualContent(viewportTag: String, onLogLatest: () -> Unit) {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalDensity provides Density(density, fontScale = 2f),
                LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).semantics {
                        testTagsAsResourceId = true
                        testTag = viewportTag
                    },
                ) {
                    ManualCalendarScreen(
                        intro = "Manual logging explanation",
                        calendarState =
                            CalendarDestinationUiState(
                                options = listOf(CalendarDestinationOption("work", "Work fixture")),
                                selectedToken = "work",
                                enabled = true,
                            ),
                        logState = ManualLogUiState("Log latest call", "Ready", true),
                        chooseLabel = "Choose a calendar",
                        accessLabel = "Calendar access",
                        unavailableLabel = "No calendars",
                        automaticLabel = "Automatic logging settings",
                        onRequestAccess = { error("Access requires its own explicit action") },
                        onSelect = { error("Selection requires its own explicit action") },
                        onLogLatest = onLogLatest,
                        onOpenAutomatic = { error("Navigation requires its own explicit action") },
                    )
                }
            }
        }
    }

    private fun verifySingleManualTouch(
        ui: RenderedUi,
        actionTag: String,
        viewportTag: String,
        actions: () -> Int,
    ) {
        val events = ManualTouchEvents()
        var before = "not-observed"
        var listening = false
        preservingFailure(
            cleanup = { if (listening) ui.automation.setOnAccessibilityEventListener(null) },
        ) {
            try {
                ui.revealStableTouchTarget(actionTag, viewportTag)
                before = ui.touchTargetSummary(actionTag, viewportTag)
                val node = compose.onNodeWithTag(actionTag).fetchSemanticsNode()
                assertEquals(
                    "Manual action must be fully visible before the touch",
                    Rect(node.positionInRoot, node.size.toSize()),
                    node.boundsInRoot,
                )
                listening = true
                ui.automation.setOnAccessibilityEventListener(events::record)
                ui.tapIdWithinViewport(actionTag, viewportTag)
                compose.runOnIdle { assertEquals("Only the explicit tap delivers", 1, actions()) }
                ui.capture("manual-large-text-rtl")
            } catch (failure: AssertionError) {
                throw enrichFailure(failure, before, events) {
                    ui.touchTargetSummary(actionTag, viewportTag)
                }
            }
        }
    }

    private fun enrichFailure(
        failure: AssertionError,
        before: String,
        events: ManualTouchEvents,
        summary: () -> String,
    ): AssertionError {
        var diagnosticFailure: Throwable? = null
        val after =
            try {
                summary()
            } catch (error: Throwable) {
                diagnosticFailure = error
                "unavailable"
            }
        return AssertionError(
                "${failure.message}; before=[$before]; after=[$after]; $events",
                failure,
            )
            .also {
                diagnosticFailure?.let(it::addSuppressed)
            }
    }

    private fun <T> preservingFailure(cleanup: () -> Unit, action: () -> T): T {
        val result = runCatching(action)
        val cleanupFailure = runCatching(cleanup).exceptionOrNull()
        if (cleanupFailure != null) {
            val primary = result.exceptionOrNull()
            if (primary == null) throw cleanupFailure
            if (primary !== cleanupFailure) primary.addSuppressed(cleanupFailure)
        }
        return result.getOrThrow()
    }

    @Test
    fun diagnosticsAndCleanupPreserveAnEarlierFailure() {
        val original = AssertionError("original")
        val diagnostic = AssertionError("diagnostic")
        val cleanup = IllegalStateException("cleanup")
        val enriched =
            assertThrows(AssertionError::class.java) {
                preservingFailure(
                    action = {
                        throw enrichFailure(original, "fixture", ManualTouchEvents()) {
                            throw diagnostic
                        }
                    },
                    cleanup = { throw cleanup },
                )
            }
        assertSame(original, enriched.cause)
        assertEquals(2, enriched.suppressed.size)
        assertSame(diagnostic, enriched.suppressed[0])
        assertSame(cleanup, enriched.suppressed[1])
        val cleanupOnly = IllegalStateException("cleanup-only")
        val standalone =
            assertThrows(IllegalStateException::class.java) {
                preservingFailure(action = {}, cleanup = { throw cleanupOnly })
            }
        assertSame(cleanupOnly, standalone)
    }

    @Test
    fun cleanupAlsoPreservesOtherFailuresAndSuccessfulValues() {
        val nonAssertion = IllegalArgumentException("action")
        val cleanup = IllegalStateException("cleanup")
        val retained =
            assertThrows(IllegalArgumentException::class.java) {
                preservingFailure(action = { throw nonAssertion }, cleanup = { throw cleanup })
            }
        assertSame(nonAssertion, retained)
        assertSame(cleanup, retained.suppressed.single())
        var cleanupCount = 0
        assertEquals("value", preservingFailure(cleanup = { cleanupCount++ }) { "value" })
        assertEquals(1, cleanupCount)
    }

    private class ManualTouchEvents {
        private val clicked = AtomicInteger()
        private val scrolled = AtomicInteger()
        private val windows = AtomicInteger()
        private val touchStarts = AtomicInteger()
        private val touchEnds = AtomicInteger()

        fun record(event: AccessibilityEvent) {
            when (event.eventType) {
                AccessibilityEvent.TYPE_VIEW_CLICKED -> clicked.incrementAndGet()

                AccessibilityEvent.TYPE_VIEW_SCROLLED -> scrolled.incrementAndGet()

                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                AccessibilityEvent.TYPE_WINDOWS_CHANGED -> windows.incrementAndGet()

                AccessibilityEvent.TYPE_TOUCH_INTERACTION_START -> touchStarts.incrementAndGet()

                AccessibilityEvent.TYPE_TOUCH_INTERACTION_END -> touchEnds.incrementAndGet()
            }
        }

        override fun toString(): String =
            "events(clicked=${clicked.get()}, scrolled=${scrolled.get()}, " +
                "windows=${windows.get()}, touch-start=${touchStarts.get()}, " +
                "touch-end=${touchEnds.get()})"
    }
}
