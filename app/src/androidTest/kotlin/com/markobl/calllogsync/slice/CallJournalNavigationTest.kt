// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class CallJournalNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<CalendarSliceActivity>()

    @Test
    fun journalNavigationNeedsNoCalendarPermissionAndStartsNoWork() {
        check(Build.HARDWARE == "ranchu") {
            "Journal navigation qualification requires an emulator"
        }
        val context = compose.activity
        val permissions =
            listOf(
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
                Manifest.permission.READ_PHONE_STATE,
            )
        permissions.forEach {
            assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(it))
        }
        val before = deliveryCounts()
        val imports = SqliteImportStore(context).use { it.sessions(-1, 10).size }
        assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
        compose.waitUntilExactlyOneExists(hasTestTag("home_status_policy"), timeoutMillis = 10_000)
        compose
            .onNodeWithTag("home_status_policy")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals(context.getString(R.string.home_status_disabled))
        compose
            .onNodeWithTag("home_status_attempt")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals(context.getString(R.string.auto_not_run))
        compose.onNodeWithTag("home_status_review_count").assertDoesNotExist()
        assertReadinessAndRecovery(context)

        compose.onNodeWithTag("open_journal").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("journal_read"), timeoutMillis = 10_000)
        compose
            .onNodeWithTag("journal_read")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
        compose
            .onNodeWithTag("journal_status")
            .assertTextEquals(context.getString(R.string.journal_permission_needed))
        compose.onNodeWithTag("slice_calendar_picker").assertDoesNotExist()
        compose.onNodeWithTag("journal_export_csv").assertDoesNotExist()
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        ui.capture("journal-no-call-or-calendar-access")

        compose.activityRule.scenario.recreate()
        compose.waitUntilExactlyOneExists(hasTestTag("journal_read"), timeoutMillis = 10_000)
        compose
            .onNodeWithTag("journal_status")
            .assertTextEquals(compose.activity.getString(R.string.journal_permission_needed))
        compose.onNodeWithTag("navigate_up").performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("open_journal"), timeoutMillis = 10_000)
        compose.onNodeWithTag("open_journal").performScrollTo().assertIsDisplayed()

        permissions.forEach {
            assertEquals(PackageManager.PERMISSION_DENIED, compose.activity.checkSelfPermission(it))
        }
        assertFalse(SettingsTestFixture.snapshot(compose.activity).hasAutomatic())
        assertEquals(before, deliveryCounts())
        assertEquals(imports, SqliteImportStore(compose.activity).use { it.sessions(-1, 10).size })
    }

    private fun assertReadinessAndRecovery(context: Context) {
        val missing = context.getString(R.string.home_readiness_missing)
        compose
            .onNodeWithTag("home_readiness_permissions")
            .performScrollTo()
            .assertTextEquals(
                context.getString(R.string.home_readiness_permissions, missing, missing, missing),
            )
        compose
            .onNodeWithTag("home_readiness_destinations")
            .performScrollTo()
            .assertTextEquals(context.getString(R.string.home_readiness_auto_none))
        compose.onNodeWithTag("home_readiness_attention").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithTag("home_open_recovery")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        compose.waitUntilExactlyOneExists(
            hasTestTag("recovery_refresh_action"),
            timeoutMillis = 10_000,
        )
        compose.onNodeWithTag("navigate_up").performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("home_open_recovery"), timeoutMillis = 10_000)
    }

    private fun deliveryCounts(): List<Long> =
        SqliteLedger(compose.activity).use {
            val counts = it.counts()
            listOf(counts.pending, counts.verified, counts.review, counts.suppressed)
        }
}
