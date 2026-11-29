// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AnnotationNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<CalendarSliceActivity>()

    @Test
    fun savedAnnotationsCreateEditCancelAndDeleteWithoutProviderPermission() {
        check(Build.HARDWARE == "ranchu") { "Annotation navigation requires an emulator" }
        val context = compose.activity
        assertNoAccess()
        val settings = SettingsTestFixture.snapshot(context)
        val counts = deliveryCounts()
        val token = "Annotation fixture ${UUID.randomUUID()}"
        val room = AnnotationStorage.open(context)
        val repository = RoomAnnotationRepository(room)
        try {
            openAndSave(token)
            compose.activityRule.scenario.recreate()
            compose.waitUntilExactlyOneExists(
                hasTestTag("annotations_search"),
                timeoutMillis = 10_000,
            )
            search(token)
            compose.onNodeWithTag("annotation_note_0").assertTextEquals(token)
            cancelEdit(token)
            editAndDelete(token)
            assertNoAccess()
            assertEquals(settings, SettingsTestFixture.snapshot(compose.activity))
            assertEquals(counts, deliveryCounts())
            runBlocking { assertTrue(repository.page(token, null).records.isEmpty()) }
            RenderedUi(InstrumentationRegistry.getInstrumentation())
                .capture("annotations-no-provider-access")
        } finally {
            runBlocking {
                repository.page(token, null).records.forEach {
                    repository.delete(it.id, it.revision)
                }
            }
            room.close()
        }
    }

    private fun openAndSave(token: String) {
        compose.onNodeWithTag("open_annotations").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(
            hasTestTag("annotations_new") and isEnabled(),
            timeoutMillis = 10_000,
        )
        compose.waitForIdle()
        compose.onNodeWithTag("annotations_new").performScrollTo().performClick()
        compose.onNodeWithTag("annotation_note").performScrollTo().performTextReplacement(token)
        compose
            .onNodeWithTag("annotation_tags")
            .performScrollTo()
            .performTextReplacement("review\nfixture")
        compose.onNodeWithTag("annotation_outcome_picker").performScrollTo().performClick()
        compose.onNodeWithTag("annotation_outcome_option_1").performScrollTo().performClick()
        compose.onNodeWithTag("annotation_save").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("annotations_search"), timeoutMillis = 10_000)
    }

    private fun cancelEdit(token: String) {
        compose.onNodeWithTag("annotation_edit_0").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("annotation_note"), timeoutMillis = 10_000)
        compose
            .onNodeWithTag("annotation_note")
            .performScrollTo()
            .performTextReplacement("Discard this draft")
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        try {
            ui.capture("annotations-before-cancel")
            ui.dismissKeyboard()
            ui.revealId("annotation_cancel")
            compose.onNodeWithTag("annotation_cancel").assertIsDisplayed().assertIsEnabled()
            ui.tapId("annotation_cancel")
            compose.waitUntilExactlyOneExists(
                hasTestTag("annotations_search"),
                timeoutMillis = 10_000,
            )
        } finally {
            ui.capture("annotations-after-cancel")
        }
        search(token)
        compose.onNodeWithTag("annotation_note_0").assertTextEquals(token)
    }

    private fun editAndDelete(token: String) {
        compose.onNodeWithTag("annotation_edit_0").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("annotation_note"), timeoutMillis = 10_000)
        compose
            .onNodeWithTag("annotation_note")
            .performScrollTo()
            .performTextReplacement("$token edited")
        compose.onNodeWithTag("annotation_save").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("annotations_search"), timeoutMillis = 10_000)
        search(token)
        compose.onNodeWithTag("annotation_note_0").assertTextEquals("$token edited")
        compose.onNodeWithTag("annotation_edit_0").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("annotation_delete"), timeoutMillis = 10_000)
        compose.onNodeWithTag("annotation_delete").performScrollTo().performClick()
        compose
            .onNodeWithTag("annotation_confirm_delete")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("annotations_search"), timeoutMillis = 10_000)
    }

    private fun search(token: String) {
        compose.onNodeWithTag("annotations_search").performScrollTo().performTextReplacement(token)
        compose.waitUntilExactlyOneExists(
            hasTestTag("annotation_edit_0") and isEnabled(),
            timeoutMillis = 10_000,
        )
        compose.waitForIdle()
    }

    private fun assertNoAccess() {
        listOf(
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
            )
            .forEach {
                assertEquals(
                    PackageManager.PERMISSION_DENIED,
                    compose.activity.checkSelfPermission(it),
                )
            }
    }

    private fun deliveryCounts(): List<Long> =
        SqliteLedger(compose.activity).use {
            val counts = it.counts()
            listOf(counts.pending, counts.verified, counts.review, counts.suppressed)
        }
}
