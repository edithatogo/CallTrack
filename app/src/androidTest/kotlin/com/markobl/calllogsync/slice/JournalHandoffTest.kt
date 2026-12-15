// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.app.HandoffActivityDataRequestInfo
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.dp
import androidx.core.util.Consumer
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Native Android 17 verification of the non-sensitive Journal Handoff contract. */
class JournalHandoffTest {
    @get:Rule val compose = createAndroidComposeRule<JournalShortcutActivity>()

    @Test
    fun handoffDefaultsOffEmitsEmptyPayloadWhenEnabledAndStripsInjectedIntents() {
        check(Build.HARDWARE == "ranchu" && Build.VERSION.SDK_INT == 37) {
            "Handoff qualification requires the dedicated Android 17 emulator"
        }
        compose.enableAccessibilityChecks()
        val activity = compose.activity
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            activity.checkSelfPermission(Manifest.permission.READ_CALL_LOG),
        )
        assertFalse(activity.handoffEnabled)
        assertNull(activity.onHandoffActivityDataRequested(HandoffActivityDataRequestInfo(true)))

        compose.runOnUiThread { activity.configureHandoff(true) }
        try {
            assertHandoffPayloadAndSanitizedIntent(activity)
            compose.waitUntilExactlyOneExists(hasTestTag("journal_read"), timeoutMillis = 10_000)
            compose
                .onNodeWithTag("journal_read")
                .performScrollTo()
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
            assertFalse(SettingsTestFixture.snapshot(activity).hasAutomatic())
            assertTrue(
                WorkManager.getInstance(activity)
                    .getWorkInfosByTag(AutomaticScheduling.TAG)
                    .get(10, TimeUnit.SECONDS)
                    .isEmpty(),
            )
        } finally {
            compose.runOnUiThread { activity.configureHandoff(false) }
        }
    }

    private fun assertHandoffPayloadAndSanitizedIntent(activity: JournalShortcutActivity) {
        compose.runOnIdle {
            assertTrue(activity.handoffEnabled)
            val data =
                checkNotNull(
                    activity.onHandoffActivityDataRequested(HandoffActivityDataRequestInfo(true)),
                )
            assertEquals(
                ComponentName(activity.packageName, JournalShortcutActivity::class.java.name),
                data.componentName,
            )
            assertTrue(data.extras.isEmpty)
            assertNull(data.fallbackUri)
        }
        val injected =
            Intent(activity, JournalShortcutActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse("content://synthetic.invalid/call/42"))
                .putExtra("number", "5550199")
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        compose.runOnUiThread {
            val launch = activity.intent
            val entries = mutableListOf<Intent>()
            val listener = Consumer<Intent> { entries.add(it) }
            activity.addOnNewIntentListener(listener)
            try {
                InstrumentationRegistry.getInstrumentation()
                    .callActivityOnNewIntent(activity, injected)
            } finally {
                activity.removeOnNewIntentListener(listener)
            }
            assertSame(launch, activity.intent)
            val entry = entries.single()
            assertEquals(
                ComponentName(activity, JournalShortcutActivity::class.java),
                entry.component,
            )
            assertEquals(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                entry.flags,
            )
            assertNull(entry.extras)
            assertNull(entry.data)
            assertNull(entry.action)
        }
    }
}
