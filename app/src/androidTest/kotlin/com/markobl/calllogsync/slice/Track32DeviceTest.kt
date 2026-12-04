// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsPickerSessionContract
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class Track32DeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CalendarSliceActivity>()

    @Test
    fun contactPickerAndScreenSensitivityFollowTheCallbackEditor() {
        check(Build.HARDWARE == "ranchu")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        check(
            compose.activity.checkSelfPermission(Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_DENIED,
        )
        compose.enableAccessibilityChecks()
        compose.onNodeWithTag("open_callbacks").performScrollTo().performClick()
        compose.onNodeWithTag("callback_add").performScrollTo().performClick()
        val picker = compose.onNodeWithTag("callback_contact_pick").performScrollTo()
        picker.assertHeightIsAtLeast(48.dp)
        compose.runOnIdle { assertTrue(sensitive(compose.activity.window.decorView)) }
        picker.performClick()
        val ui = RenderedUi(instrumentation)
        ui.await(
            { ui.automation.rootInActiveWindow?.packageName == "com.android.contactspicker" },
            "Android contact picker did not open",
        )
        assertTrue(
            ui.automation.performGlobalAction(
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK,
            ),
        )
        compose.waitUntilExactlyOneExists(hasTestTag("callback_number"), timeoutMillis = 10_000)
        compose.onNodeWithTag("callback_cancel").performScrollTo().performClick()
        compose.runOnIdle { assertFalse(sensitive(compose.activity.window.decorView)) }
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            compose.activity.checkSelfPermission(Manifest.permission.READ_CONTACTS),
        )
        assertFalse(SettingsTestFixture.snapshot(compose.activity).hasAutomatic())
    }

    @Test
    fun systemSettingsAndContactIntentsRequestOnlyTheirScopedFields() {
        val packageName = compose.activity.packageName
        val app = callbackNotificationSettingsIntent(packageName, false)
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, app.action)
        assertEquals(packageName, app.getStringExtra(Settings.EXTRA_APP_PACKAGE))
        assertFalse(app.hasExtra(Settings.EXTRA_CHANNEL_ID))
        val channel = callbackNotificationSettingsIntent(packageName, true)
        assertEquals(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, channel.action)
        assertEquals(
            AndroidCallbackNotifications.CHANNEL,
            channel.getStringExtra(Settings.EXTRA_CHANNEL_ID),
        )
        val pick = callbackContactPickerIntent()
        assertEquals(ContactsPickerSessionContract.ACTION_PICK_CONTACTS, pick.action)
        assertEquals(
            listOf(Phone.CONTENT_ITEM_TYPE),
            pick.getStringArrayListExtra(
                ContactsPickerSessionContract.EXTRA_PICK_CONTACTS_REQUESTED_DATA_FIELDS,
            ),
        )
        assertFalse(pick.getBooleanExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, false))
    }

    private fun sensitive(view: View): Boolean =
        view.contentSensitivity == View.CONTENT_SENSITIVITY_SENSITIVE ||
            (view is ViewGroup && (0 until view.childCount).any { sensitive(view.getChildAt(it)) })
}
