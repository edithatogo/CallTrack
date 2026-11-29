// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.text.AnnotatedString
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import dagger.hilt.android.EntryPointAccessors
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CallbackAnnotationNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<CalendarSliceActivity>()

    @Test
    fun callbackFromSavedAnnotationKeepsOnlyAuthoredIdentityAndSurvivesNoteDeletion() {
        check(Build.HARDWARE == "ranchu") { "Callback annotation fixture requires an emulator" }
        assertNoAccess()
        val context = compose.activity
        val settings = SettingsTestFixture.snapshot(context)
        val room = AnnotationStorage.open(context)
        val notes = RoomAnnotationRepository(room)
        val callbacks = EntryPointAccessors.fromApplication(context, CallbackEntryPoint::class.java)
        val token = "Callback fixture ${UUID.randomUUID()}"
        val note = runBlocking { notes.create(AnnotationDraft("Private note $token")) }
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        try {
            openFromNote(note)
            createCallback(token)
            val saved = awaitSavedCallback(token, callbacks, ui)
            assertEquals(note.id, saved.annotationId)
            assertNull(saved.number)
            assertFalse(saved.reminderEnabled)
            assertEquals(CallbackReminderState.OFF, saved.reminderState)
            assertTrue(runBlocking { notes.delete(note.id, note.revision) })
            compose.activityRule.scenario.recreate()
            compose.waitUntilExactlyOneExists(
                hasTestTag("callback_row_${saved.id}"),
                timeoutMillis = 10_000,
            )
            assertEquals(saved, runBlocking { callbacks.store().get(saved.id) })
            assertNoAccess()
            assertEquals(settings, SettingsTestFixture.snapshot(compose.activity))
            ui.capture("callback-from-authored-note")
        } finally {
            runBlocking {
                callbacks
                    .store()
                    .observe()
                    .first()
                    .filter { it.label == token }
                    .forEach {
                        assertEquals(CallbackChange.SAVED, callbacks.coordinator().delete(it))
                    }
                notes.get(note.id)?.let { assertTrue(notes.delete(it.id, it.revision)) }
            }
            room.close()
        }
    }

    private fun awaitSavedCallback(
        token: String,
        callbacks: CallbackEntryPoint,
        ui: RenderedUi,
    ): CallbackRecord {
        try {
            // The durable RETRY marker appears before asynchronous cancellation finishes.
            compose.waitUntilExactlyOneExists(
                hasTestTag("callback_add") and isEnabled(),
                timeoutMillis = 10_000,
            )
            compose
                .onNodeWithTag("callback_status")
                .assertTextEquals(compose.activity.getString(R.string.callback_saved))
            return runBlocking {
                callbacks.store().observe().first().single { it.label == token }
            }
        } finally {
            ui.capture("callback-after-authored-save")
        }
    }

    private fun openFromNote(note: AnnotationRecord) {
        compose.onNodeWithTag("open_annotations").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("annotations_search"), timeoutMillis = 10_000)
        compose
            .onNodeWithTag("annotations_search")
            .performScrollTo()
            .performTextReplacement(note.note)
        compose.waitUntilExactlyOneExists(
            hasTestTag("annotation_edit_0") and isEnabled(),
            timeoutMillis = 10_000,
        )
        compose.onNodeWithTag("annotation_edit_0").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("annotation_note"), timeoutMillis = 10_000)
        compose.onNodeWithTag("open_annotation_callbacks").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("callback_add"), timeoutMillis = 10_000)
    }

    private fun createCallback(token: String) {
        compose.onNodeWithTag("callback_add").performScrollTo().performClick()
        for (field in listOf("callback_label", "callback_number")) {
            compose
                .onNodeWithTag(field)
                .assert(
                    SemanticsMatcher.expectValue(
                        SemanticsProperties.EditableText,
                        AnnotatedString(""),
                    ),
                )
        }
        compose.onNodeWithTag("callback_label").performScrollTo().performTextReplacement(token)
        compose.onNodeWithTag("callback_reminder").performScrollTo().assertIsOff()
        compose.onNodeWithTag("callback_save").performScrollTo().performClick()
    }

    private fun assertNoAccess() {
        for (permission in
            listOf(
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
                Manifest.permission.POST_NOTIFICATIONS,
            )) {
            assertEquals(
                PackageManager.PERMISSION_DENIED,
                compose.activity.checkSelfPermission(permission),
            )
        }
    }
}
