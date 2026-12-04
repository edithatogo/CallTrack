// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import org.junit.Rule
import org.junit.Test

class CallbackWorkStatusUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun pendingReminderShowsUnavailableWhenItsUniqueWorkIsUnknown() {
        compose.enableAccessibilityChecks()
        val now = System.currentTimeMillis()
        val record =
            CallbackPolicy.record(
                CallbackPolicy.fresh(now)
                    .copy(label = "Synthetic callback", reminderEnabled = true),
                previous = null,
                now = now,
            )
        compose.setContent {
            CallTrackTheme {
                CallTrackScaffold(R.string.callback_title, null) {
                    CallbackRowPanel(record, enabled = false) { _, _ -> }
                }
            }
        }
        compose.onRoot().tryPerformAccessibilityChecks()
        compose
            .onNodeWithTag("callback_work_status")
            .assertTextEquals(
                InstrumentationRegistry.getInstrumentation()
                    .targetContext
                    .getString(
                        R.string.callback_work_unavailable,
                    ),
            )
        RenderedUi(InstrumentationRegistry.getInstrumentation())
            .capture("callback-work-status-unavailable")
    }
}
