// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.accessibilityservice.AccessibilityService
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AdaptiveRecordReviewTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun recordDetailsAndEditorFollowAdaptiveNavigationAndSystemBack() {
        var destination by mutableIntStateOf(0)
        val expanded = compose.activity.resources.configuration.screenWidthDp >= 840
        compose.enableAccessibilityChecks()
        compose.setContent {
            CallTrackTheme {
                CallTrackScaffold(R.string.journal_title, null, scrollContent = false) {
                    AdaptiveRecordReview(
                        detailOpen = destination >= 1,
                        editorOpen = destination == 2,
                        onBack = { destination-- },
                        list = {
                            ActionButton("Open record", "adaptive_open", true, { destination = 1 })
                        },
                        detail = {
                            ActionButton("Edit note", "adaptive_edit", true, { destination = 2 })
                        },
                        editor = {
                            ActionButton("Save note", "adaptive_save", true, { destination = 1 })
                        },
                    )
                }
            }
        }
        compose.onNodeWithTag("adaptive_open").performClick()
        compose.onNodeWithTag("adaptive_edit").assertIsDisplayed()
        if (expanded) compose.onNodeWithTag("adaptive_open").assertIsDisplayed()
        compose.onNodeWithTag("adaptive_edit").performClick()
        compose.onNodeWithTag("adaptive_save").assertIsDisplayed()
        if (expanded) compose.onNodeWithTag("adaptive_open").assertIsDisplayed()
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        ui.capture("adaptive-record-editor")
        assertTrue(ui.automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
        compose.waitUntilExactlyOneExists(hasTestTag("adaptive_edit"), timeoutMillis = 10_000)
        compose.runOnIdle { assertEquals(1, destination) }
        assertTrue(ui.automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
        compose.waitUntilExactlyOneExists(hasTestTag("adaptive_open"), timeoutMillis = 10_000)
        compose.runOnIdle { assertEquals(0, destination) }
    }

    @Test
    fun keyboardNavigationOpensEditorAndRetainsUnsavedDraftUntilExplicitAction() {
        var destination by mutableIntStateOf(0)
        var draft by mutableStateOf("Unsaved note draft")
        lateinit var inputMode: InputModeManager
        compose.enableAccessibilityChecks()
        compose.setContent {
            inputMode = LocalInputModeManager.current
            CallTrackTheme {
                CallTrackScaffold(R.string.journal_title, null, scrollContent = false) {
                    AdaptiveRecordReview(
                        detailOpen = destination >= 1,
                        editorOpen = destination == 2,
                        onBack = { destination-- },
                        list = {
                            ActionButton("Open record", "adaptive_open", true, { destination = 1 })
                        },
                        detail = {
                            ActionButton("Edit note", "adaptive_edit", true, { destination = 2 })
                        },
                        editor = {
                            ActionButton(
                                "Save note",
                                "adaptive_save",
                                true,
                                {
                                    draft = "Saved"
                                    destination = 1
                                },
                            )
                        },
                    )
                }
            }
        }
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        val open = compose.onNodeWithTag("adaptive_open")
        open.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        open.performSemanticsAction(SemanticsActions.RequestFocus) { assertTrue(it()) }
        open.assertIsFocused().performKeyInput { pressKey(Key.Enter) }
        compose.onNodeWithTag("adaptive_edit").assertIsDisplayed().performClick()
        compose.onNodeWithTag("adaptive_save").assertIsDisplayed()
        compose.runOnIdle { assertEquals("Unsaved note draft", draft) }
    }
}
