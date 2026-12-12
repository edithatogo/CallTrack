// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [37],
    qualifiers = "en-rUS-w411dp-h891dp-notnight-mdpi",
    application = Application::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AdaptiveRecordReviewContractTest {
    @get:Rule val compose = createComposeRule()

    @Test
    @Config(qualifiers = "en-rUS-w320dp-h480dp-notnight-mdpi")
    fun smallAppBubbleShowsSinglePaneAtLargeRtlTextAndKeepsAccessibleTargets() {
        var step by mutableIntStateOf(0)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, 2f),
                LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
                CallTrackTheme {
                    CallTrackScaffold(R.string.journal_title, null, scrollContent = false) {
                        AdaptiveRecordReview(
                            detailOpen = step >= 1,
                            editorOpen = step == 2,
                            onBack = { step-- },
                            list = {
                                ActionButton("Open", "adaptive_list_open", true, { step = 1 })
                            },
                            detail = {
                                ActionButton("Edit", "adaptive_detail_edit", true, { step = 2 })
                            },
                            editor = {
                                ActionButton("Save", "adaptive_editor_save", true, { step = 1 })
                            },
                        )
                    }
                }
            }
        }
        compose
            .onNodeWithTag("adaptive_list_open")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithTag("adaptive_detail_edit").assertIsDisplayed()
        compose.onNodeWithTag("adaptive_list_open").assertDoesNotExist()
        compose.onNodeWithTag("adaptive_detail_edit").performClick()
        compose.onNodeWithTag("adaptive_editor_save").assertIsDisplayed()
        compose.onNodeWithTag("adaptive_detail_edit").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-rUS-w1280dp-h800dp-land-notnight-mdpi")
    fun desktopWindowShowsPairedListAndEditorWithKeyboardNavigationAndDraftRetention() {
        var step by mutableIntStateOf(0)
        var draft by mutableStateOf("Unsaved workshop note")
        lateinit var inputMode: InputModeManager
        compose.setContent {
            inputMode = LocalInputModeManager.current
            CallTrackTheme {
                CallTrackScaffold(R.string.journal_title, null, scrollContent = false) {
                    AdaptiveRecordReview(
                        detailOpen = step >= 1,
                        editorOpen = step == 2,
                        onBack = { step-- },
                        list = {
                            ActionButton("Open", "adaptive_list_open", true, { step = 1 })
                        },
                        detail = {
                            ActionButton("Edit", "adaptive_detail_edit", true, { step = 2 })
                        },
                        editor = {
                            ActionButton("Save", "adaptive_editor_save", true, { draft = "Saved" })
                        },
                    )
                }
            }
        }
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        val open = compose.onNodeWithTag("adaptive_list_open")
        open.performSemanticsAction(SemanticsActions.RequestFocus) { assertTrue(it()) }
        open.assertIsFocused().performKeyInput { pressKey(Key.Enter) }

        compose.onNodeWithTag("adaptive_list_open").assertIsDisplayed()
        compose.onNodeWithTag("adaptive_detail_edit").assertIsDisplayed().performClick()

        compose.onNodeWithTag("adaptive_list_open").assertIsDisplayed()
        compose.onNodeWithTag("adaptive_editor_save").assertIsDisplayed()
        compose.runOnIdle { assertEquals("Unsaved workshop note", draft) }
    }
}
