// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AnnotationAccessibilityTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var state by mutableStateOf(AnnotationUiState(editor = AnnotationEditorState()))

    @Test
    fun annotationLargeTextRtlAndKeyboardPreserveExplicitEditingActions() {
        check(Build.HARDWARE == "ranchu") { "Annotation accessibility requires an emulator" }
        compose.enableAccessibilityChecks()
        var saves = 0
        var cancellations = 0
        showEditor({ saves++ }, { cancellations++ })
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        ui.await(
            { !ui.keyboardVisible() },
            "Annotation editor must not open the keyboard automatically",
        )
        val note = compose.onNodeWithTag("annotation_note")
        note.performScrollTo().assertIsDisplayed().performTouchInput { click() }.assertIsFocused()
        ui.await(ui::keyboardVisible, "Tapping the note must open the native keyboard")
        note.performTextInput("Synthetic annotation")
        compose.runOnIdle {
            assertEquals("Synthetic annotation", state.editor?.note)
            assertEquals(0, saves)
        }
        assertAction("annotation_save")
        ui.capture("annotation-large-text-rtl-keyboard")
        ui.tapId("annotation_save")
        ui.await({ !ui.keyboardVisible() }, "Saving must dismiss the keyboard")
        assertAction("annotation_cancel")
        ui.tapId("annotation_cancel")
        compose.runOnIdle {
            assertEquals(1, saves)
            assertEquals(1, cancellations)
        }
        ui.capture("annotation-large-text-rtl-actions")
    }

    private fun showEditor(onSave: () -> Unit, onCancel: () -> Unit) {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalDensity provides Density(density, 2f),
                LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
                CallTrackTheme {
                    CallTrackScaffold(R.string.annotations_title, null) {
                        AnnotationEditorPanel(
                            state,
                            onChange = { note, tags, outcome ->
                                state =
                                    state.copy(
                                        editor =
                                            state.editor?.copy(
                                                note = note,
                                                tags = tags,
                                                outcome = outcome,
                                            ),
                                    )
                            },
                            onSave = onSave,
                            onCancel = onCancel,
                            onDelete = { error("Unsaved notes cannot be deleted") },
                            onDetach = { error("The synthetic note has no call reference") },
                        )
                    }
                }
            }
        }
    }

    private fun assertAction(tag: String) {
        compose
            .onNodeWithTag(tag)
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
    }
}
