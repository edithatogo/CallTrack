// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class CallbackNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<CalendarSliceActivity>()

    @Test
    fun callbackQueueOpensAndRecreatesWithoutCallCalendarOrNotificationAccess() {
        check(Build.HARDWARE == "ranchu") { "Callback navigation fixture requires an emulator" }
        val permissions =
            listOf(
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        permissions.forEach {
            assertEquals(PackageManager.PERMISSION_DENIED, compose.activity.checkSelfPermission(it))
        }
        assertFalse(SettingsTestFixture.snapshot(compose.activity).hasAutomatic())
        compose.onNodeWithTag("open_callbacks").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("callback_add"), timeoutMillis = 10_000)
        compose
            .onNodeWithTag("callback_add")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
        compose.onNodeWithTag("callback_permission").assertExists()
        RenderedUi(InstrumentationRegistry.getInstrumentation())
            .capture("callback-queue-without-permissions")
        compose.activityRule.scenario.recreate()
        compose.waitUntilExactlyOneExists(hasTestTag("callback_add"), timeoutMillis = 10_000)
        compose.onNodeWithTag("navigate_up").performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("open_callbacks"), timeoutMillis = 10_000)
        permissions.forEach {
            assertEquals(PackageManager.PERMISSION_DENIED, compose.activity.checkSelfPermission(it))
        }
        assertFalse(SettingsTestFixture.snapshot(compose.activity).hasAutomatic())
    }
}
