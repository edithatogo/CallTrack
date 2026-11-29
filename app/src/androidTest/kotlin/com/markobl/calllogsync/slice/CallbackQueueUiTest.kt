// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CallbackQueueUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun callbackEditorLargeTextRtlKeepsOptInAndSaveExplicit() {
        check(Build.HARDWARE == "ranchu") { "Callback UI fixture requires an emulator" }
        assertDenied()
        compose.enableAccessibilityChecks()
        configureWindow()
        var state by
            mutableStateOf(
                CallbackUiState(draft = CallbackPolicy.fresh(System.currentTimeMillis())),
            )
        val actions = mutableListOf<CallbackAction>()
        compose.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f),
            ) {
                CallTrackTheme {
                    CallTrackScaffold(R.string.callback_title, null) {
                        CallbackQueueForm(state, { state = state.copy(draft = it) }) { action, _ ->
                            actions.add(action)
                        }
                    }
                }
            }
        }
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        val label = compose.onNodeWithTag("callback_label")
        label.performScrollTo().performTouchInput { click() }.assertIsFocused()
        ui.await(ui::keyboardVisible, "Callback editor must open the native keyboard after a tap")
        label.performTextInput("Synthetic callback")
        val option = compose.onNodeWithTag("callback_reminder")
        option.performScrollTo().assertIsOff().assertHeightIsAtLeast(48.dp)
        compose.runOnIdle {
            assertEquals("Synthetic callback", state.draft?.label)
            assertFalse(checkNotNull(state.draft).reminderEnabled)
            assertTrue(actions.isEmpty())
        }
        option.performClick().assertIsOn()
        val save = compose.onNodeWithTag("callback_save")
        save
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
        ui.capture("callback-editor-large-text-rtl")
        ui.tapId("callback_save")
        label.assertIsNotFocused()
        ui.await({ !ui.keyboardVisible() }, "Saving callback details must hide the keyboard")
        compose.runOnIdle {
            assertEquals(listOf(CallbackAction.SAVE), actions)
            assertTrue(checkNotNull(state.draft).reminderEnabled)
        }
    }

    private fun configureWindow() {
        compose.activityRule.scenario.onActivity { activity ->
            activity.enableEdgeToEdge()
            val info =
                activity.packageManager.getActivityInfo(
                    ComponentName(activity, CallbackQueueActivity::class.java),
                    PackageManager.ComponentInfoFlags.of(0),
                )
            activity.window.setSoftInputMode(info.softInputMode)
        }
    }

    private fun assertDenied() {
        for (permission in
            listOf(
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
            )) {
            assertEquals(
                PackageManager.PERMISSION_DENIED,
                compose.activity.checkSelfPermission(permission),
            )
        }
    }
}
