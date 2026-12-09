// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import androidx.activity.BackEventCompat
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AdaptiveAnnotationInteractionTest {
    @get:Rule val compose = createAndroidComposeRule<CalendarSliceActivity>()

    @Test
    fun mouseAndKeyboardNavigateAnUnsavedNote() {
        check(Build.HARDWARE == "ranchu") { "Adaptive interaction requires an emulator" }
        compose.enableAccessibilityChecks()
        openAnnotations()
        compose.onNodeWithTag("annotations_new").performScrollTo().performMouseInput {
            click(center)
        }
        val note = compose.onNodeWithTag("annotation_note").performScrollTo()
        note.performMouseInput { click(center) }.assertIsFocused()
        note.performTextInput("Synthetic draft")
        note.performKeyInput { pressKey(Key.Tab) }
        note.assertIsFocused()
        assertDraft("Synthetic draft\t", "")
        val tags = compose.onNodeWithTag("annotation_tags").performScrollTo()
        tags.performMouseInput { click(center) }.assertIsFocused().performTextInput("fixture")
        tags.performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.Tab)
            keyUp(Key.ShiftLeft)
        }
        note.assertIsFocused()
        assertDraft("Synthetic draft\t", "fixture")
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        ui.dismissKeyboard()
        assertAppWindow(ui)
        compose.onNodeWithTag("annotation_cancel").performScrollTo().performMouseInput {
            click(center)
        }
        compose.waitUntilExactlyOneExists(hasTestTag("annotations_new"), timeoutMillis = 10_000)
    }

    @Test
    fun cancelledPredictiveBackPreservesDraftAndCompletedBackDiscardsIt() {
        check(Build.HARDWARE == "ranchu") { "Adaptive interaction requires an emulator" }
        compose.enableAccessibilityChecks()
        val room = AnnotationStorage.open(compose.activity)
        val repository = RoomAnnotationRepository(room)
        try {
            val before = runBlocking { repository.snapshot() }
            openAnnotations()
            compose.onNodeWithTag("annotations_new").performScrollTo().performClick()
            val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
            val note = compose.onNodeWithTag("annotation_note").performScrollTo()
            note.performMouseInput { click(center) }
            ui.await(ui::keyboardVisible, "Editing the note must open the keyboard")
            note.performTextReplacement("Synthetic unsaved draft")
            assertEquals(
                "Draft after editing",
                "Synthetic unsaved draft",
                editableText("annotation_note"),
            )
            ui.dismissKeyboard()
            assertFalse(
                "Back must target the editor after the keyboard closes",
                ui.keyboardVisible(),
            )
            assertEquals(
                "Draft after keyboard dismissal",
                "Synthetic unsaved draft",
                editableText("annotation_note"),
            )
            val back = compose.activity.onBackPressedDispatcher
            compose.runOnUiThread {
                assertTrue("Editor must register a Back handler", back.hasEnabledCallbacks())
                back.dispatchOnBackStarted(backEvent(0f))
                back.dispatchOnBackProgressed(backEvent(0.4f))
            }
            compose.waitForIdle()
            assertEquals(
                "Draft during Back",
                "Synthetic unsaved draft",
                editableText("annotation_note"),
            )
            compose.runOnUiThread { back.dispatchOnBackCancelled() }
            compose.waitForIdle()
            assertDraft("Synthetic unsaved draft", "")
            assertEquals(before, runBlocking { repository.snapshot() })
            assertAppWindow(ui)
            ui.capture("annotations-predictive-back-cancelled")
            assertAppWindow(ui)

            compose.runOnUiThread {
                back.dispatchOnBackStarted(backEvent(0f))
                back.dispatchOnBackProgressed(backEvent(0.8f))
                back.onBackPressed()
            }
            compose.waitUntilExactlyOneExists(hasTestTag("annotations_new"), timeoutMillis = 10_000)
            assertEquals(before, runBlocking { repository.snapshot() })
        } finally {
            room.close()
        }
    }

    private fun openAnnotations() {
        compose.onNodeWithTag("open_annotations").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(
            hasTestTag("annotations_new") and isEnabled(),
            timeoutMillis = 10_000,
        )
    }

    private fun assertDraft(note: String, tags: String) {
        assertEquals(note, editableText("annotation_note"))
        assertEquals(tags, editableText("annotation_tags"))
    }

    private fun editableText(tag: String): String =
        compose
            .onNodeWithTag(tag)
            .fetchSemanticsNode()
            .config[SemanticsProperties.EditableText]
            .text

    private fun assertAppWindow(ui: RenderedUi) {
        assertEquals(
            "The app must own the active window during the interaction",
            compose.activity.packageName,
            ui.automation.rootInActiveWindow?.packageName?.toString(),
        )
    }

    private fun backEvent(progress: Float) =
        BackEventCompat(0f, 400f, progress, BackEventCompat.EDGE_LEFT)
}
