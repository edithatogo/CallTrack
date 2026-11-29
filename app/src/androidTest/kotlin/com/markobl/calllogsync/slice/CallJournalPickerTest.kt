// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.CallLog.Calls
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CallJournalPickerTest {
    @get:Rule val compose = createAndroidComposeRule<CalendarSliceActivity>()

    @Test
    fun systemDocumentPickerCancellationClearsJournalWithoutSaving() {
        check(Build.HARDWARE == "ranchu") { "Journal picker fixture requires an emulator" }
        val account = ParityProviderTest().account()
        val context = compose.activity
        assertPermissions(context)
        assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
        val before = deliveryState(context)
        val grants = persistedGrants(context)
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        var callId = -1L
        try {
            callId = seedCall(context, account)
            openExportPicker(ui)
            cancelPicker(ui, context.packageName)
            assertCancelled(context)
            ui.capture("journal-system-picker-cancelled")
            assertEquals(grants, persistedGrants(context))
            assertEquals(before, deliveryState(context))
            assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
            assertPermissions(context)
        } finally {
            try {
                if (pickerVisible(ui)) cancelPicker(ui, context.packageName)
            } finally {
                if (callId >= 0) removeCall(context, account, callId)
            }
        }
    }

    private fun openExportPicker(ui: RenderedUi) {
        compose.onNodeWithTag("open_journal").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("journal_read"), timeoutMillis = 10_000)
        compose.onNodeWithTag("journal_read").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("journal_export_csv"), timeoutMillis = 10_000)
        compose.onNodeWithTag("journal_row_0").assertExists()
        compose
            .onNodeWithTag("journal_export_csv")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
        ui.capture("journal-before-system-picker")
        compose.onNodeWithTag("journal_export_csv").performClick()
        ui.await({ pickerVisible(ui) }, "The native document picker did not open")
    }

    private fun cancelPicker(ui: RenderedUi, targetPackage: String) {
        ui.dismissKeyboard()
        ui.await(
            { pickerVisible(ui) || activePackage(ui) == targetPackage },
            "The native picker did not settle after keyboard dismissal",
        )
        if (pickerVisible(ui)) {
            assertTrue(
                ui.automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK),
            )
        }
        ui.await(
            { activePackage(ui) == targetPackage },
            "Cancelling the document picker did not return to CallTrack",
        )
    }

    private fun assertCancelled(context: Context) {
        val message = context.getString(R.string.journal_export_cancelled)
        compose.waitUntilExactlyOneExists(
            hasTestTag("journal_status") and hasText(message),
            timeoutMillis = 10_000,
        )
        compose
            .onNodeWithTag("journal_status")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals(message)
        compose.onNodeWithTag("journal_export_csv").assertDoesNotExist()
        compose.onNodeWithTag("journal_row_0").assertDoesNotExist()
        compose.onNodeWithTag("journal_source_picker").assertDoesNotExist()
        compose.onNodeWithTag("journal_read").assertIsEnabled()
    }

    private fun activePackage(ui: RenderedUi): String =
        ui.automation.rootInActiveWindow?.packageName?.toString().orEmpty()

    private fun pickerVisible(ui: RenderedUi): Boolean =
        activePackage(ui).let { it.contains("documentsui") || it.contains("systempicker") }

    private fun assertPermissions(context: Context) {
        assertEquals(
            PackageManager.PERMISSION_GRANTED,
            context.checkSelfPermission(Manifest.permission.READ_CALL_LOG),
        )
        for (permission in
            listOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)) {
            assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(permission))
        }
    }

    private fun seedCall(context: Context, account: String): Long {
        var id = -1L
        FixtureCallLog.asShell {
            val values =
                ContentValues().apply {
                    put(Calls.PHONE_ACCOUNT_ID, account)
                    put(Calls.TYPE, Calls.OUTGOING_TYPE)
                    put(Calls.DATE, System.currentTimeMillis())
                    put(Calls.DURATION, 45L)
                    put(Calls.CACHED_NAME, "Journal picker fixture")
                    put(Calls.NUMBER, "5550100")
                    put(Calls.NUMBER_PRESENTATION, Calls.PRESENTATION_ALLOWED)
                }
            id = ContentUris.parseId(checkNotNull(FixtureCallLog.insert(context, values)))
        }
        return id
    }

    private fun removeCall(context: Context, account: String, id: Long) {
        val where = "${Calls._ID}=? AND ${Calls.PHONE_ACCOUNT_ID}=?"
        val args = arrayOf(id.toString(), account)
        FixtureCallLog.asShell {
            FixtureCallLog.delete(context, where, args)
            FixtureCallLog.query(context, arrayOf(Calls._ID), where, args, null).use {
                assertEquals(
                    "Owned picker fixture call survived cleanup",
                    0,
                    checkNotNull(it).count,
                )
            }
        }
    }

    private fun persistedGrants(context: Context): Set<Triple<Uri, Boolean, Boolean>> =
        context.contentResolver.persistedUriPermissions
            .map { Triple(it.uri, it.isReadPermission, it.isWritePermission) }
            .toSet()

    private fun deliveryState(context: Context): List<Long> {
        val counts =
            SqliteLedger(context).use {
                val result = it.counts()
                listOf(result.pending, result.verified, result.review, result.suppressed)
            }
        val imports = SqliteImportStore(context).use { it.sessions(-1, 10).size.toLong() }
        return counts + imports
    }
}
