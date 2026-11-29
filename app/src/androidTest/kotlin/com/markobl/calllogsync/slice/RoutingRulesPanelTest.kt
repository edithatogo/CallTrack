// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RoutingRulesPanelTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var state by
        mutableStateOf(
            AutomaticRoutingRulesUiState(
                destinations =
                    CalendarDestinationUiState(
                        listOf(CalendarDestinationOption("fixture", "Synthetic calendar")),
                        "fixture",
                        true,
                    ),
                previewEnabled = true,
            ),
        )
    private var previews = 0

    @Test
    fun largeTextRtlRulesRemainExplicitAndInvalidDraftBlocksPreview() {
        showPanel()
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        compose.onNodeWithTag("rules_preview").assertDoesNotExist()
        compose
            .onNodeWithTag("rules_edit")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose
            .onNodeWithTag("rules_details_picker")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithTag("rules_details_option_2").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(CallerDetails.NONE, state.draft.callerDetails)
            assertFalse(state.draft.excludeHidden)
            assertEquals(0, previews)
        }
        replaceMinimum(ui, "wrong", valid = false)
        compose.onNodeWithTag("rules_preview").performScrollTo()
        ui.capture("rules-large-text-rtl-invalid-preview")
        compose.onNodeWithTag("rules_preview").assertIsDisplayed().assertIsNotEnabled()
        replaceMinimum(ui, "30", valid = true)
        compose.onNodeWithTag("rules_preview").performScrollTo()
        ui.capture("rules-large-text-rtl-preview")
        compose
            .onNodeWithTag("rules_preview")
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
        ui.revealId("rules_preview")
        ui.tapId("rules_preview")
        compose.runOnIdle {
            assertEquals(1, previews)
            assertTrue(state.valid)
        }
    }

    private fun replaceMinimum(ui: RenderedUi, value: String, valid: Boolean) {
        val field = compose.onNodeWithTag("rules_minimum")
        field.performScrollTo().assertIsDisplayed()
        try {
            ui.tapId("rules_minimum")
            field.assertIsFocused()
            ui.await(ui::keyboardVisible, "The focused rules field must open the native keyboard")
            field.performScrollTo().assertIsDisplayed().assertIsFocused()
            awaitMinimumBounds(ui)
            field.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            ui.capture("rules-large-text-rtl-${if (valid) "valid" else "invalid"}-focused")
            val nativeField = checkNotNull(ui.find("rules_minimum", true))
            val text =
                Bundle().apply {
                    putCharSequence(
                        AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                        value,
                    )
                }
            assertTrue(nativeField.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, text))
            // Native actions do not advance this fixture's Compose test clock.
            ui.await(
                {
                    compose.waitForIdle()
                    ui.find("rules_minimum", true)?.text?.toString() == value
                },
                "Edited text did not persist: rules_minimum",
            )
            assertEquals(
                value,
                field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text,
            )
            field.assertIsFocused()
            ui.dismissKeyboard()
            compose.runOnIdle {
                assertEquals(value, state.draft.minimumSeconds)
                assertEquals(CallerDetails.NONE, state.draft.callerDetails)
                assertEquals(valid, state.valid)
                assertEquals(valid, state.previewEnabled)
                assertEquals(0, previews)
            }
        } finally {
            compose.waitForIdle()
            ui.capture("rules-large-text-rtl-${if (valid) "valid" else "invalid"}-input")
        }
    }

    private fun awaitMinimumBounds(ui: RenderedUi) {
        val field = compose.onNodeWithTag("rules_minimum")
        val full = field.getUnclippedBoundsInRoot()
        val density = compose.activity.resources.displayMetrics.density
        var previous: Rect? = null
        var observed = false
        var repeatScrolls = 0
        ui.await(
            {
                val bounds =
                    ui.find("rules_minimum", true)?.let { Rect().apply(it::getBoundsInScreen) }
                val viewport =
                    ui.find("calltrack_screen", true)?.let { Rect().apply(it::getBoundsInScreen) }
                val stable = observed && bounds == previous
                val fullyVisible =
                    bounds != null &&
                        viewport?.contains(bounds) == true &&
                        bounds.width() >= full.width.value * density - 1 &&
                        bounds.height() >= full.height.value * density - 1
                previous = bounds
                observed = true
                if (stable && !fullyVisible && repeatScrolls < 2) {
                    repeatScrolls++
                    field.performScrollTo()
                    compose.waitForIdle()
                    observed = false
                }
                stable && fullyVisible
            },
            "The focused rules field must settle fully inside the keyboard viewport",
        )
    }

    private fun showPanel() {
        // Match the launcher window so IME padding is not combined with platform panning.
        compose.runOnUiThread {
            val launcher =
                compose.activity.packageManager.getActivityInfo(
                    ComponentName(compose.activity, CalendarSliceActivity::class.java),
                    PackageManager.ComponentInfoFlags.of(0L),
                )
            compose.activity.enableEdgeToEdge()
            compose.activity.window.setSoftInputMode(launcher.softInputMode)
        }
        compose.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f),
                LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
                CallTrackTheme {
                    CallTrackScaffold(R.string.auto_title, null) {
                        AutomaticRoutingRulesPanel(
                            state,
                            onSelectDestination = { assertEquals("fixture", it) },
                            onChange = {
                                val valid = runCatching { it.parse() }.isSuccess
                                state =
                                    state.copy(draft = it, valid = valid, previewEnabled = valid)
                            },
                            onPreview = { previews++ },
                        )
                    }
                }
            }
        }
    }
}
