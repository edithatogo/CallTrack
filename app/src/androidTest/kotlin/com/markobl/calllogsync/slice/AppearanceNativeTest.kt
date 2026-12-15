// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilExactlyOneExists
import com.markobl.calllogsync.settings.PendingReview
import com.markobl.calllogsync.settings.RouteReceipt
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AppearanceNativeTest {
    @get:Rule val compose = createAndroidComposeRule<CalendarSliceActivity>()

    @Test
    fun preferenceSurvivesRecreationWithoutChangingOtherSettings() {
        check(Build.HARDWARE == "ranchu")
        val context = compose.activity.applicationContext
        val before = SettingsTestFixture.snapshot(context)
        val initial = before.useAndroidColours
        val toggle = compose.onNodeWithTag("appearance_android")
        try {
            awaitChoice(initial)
            toggle.performScrollTo().assertIsDisplayed().performClick()
            awaitChoice(!initial)
            compose.activityRule.scenario.recreate()
            awaitChoice(!initial)
            assertEquals(
                before.toBuilder().setUseAndroidColours(!initial).build(),
                SettingsTestFixture.snapshot(context),
            )
            toggle.performScrollTo().performClick()
            awaitChoice(initial)
            assertEquals(before, SettingsTestFixture.snapshot(context))
        } finally {
            if (SettingsTestFixture.snapshot(context).useAndroidColours != initial) {
                runBlocking { AndroidSettingsStore(context).setAndroidColours(initial) }
            }
        }
    }

    private fun awaitChoice(checked: Boolean) {
        val value = if (checked) isOn() else isOff()
        compose.waitUntilExactlyOneExists(
            hasTestTag("appearance_android") and value and isEnabled(),
            timeoutMillis = 10_000,
        )
        val toggle = compose.onNodeWithTag("appearance_android")
        if (checked) toggle.assertIsOn() else toggle.assertIsOff()
    }

    @Test
    fun appearanceWriteIsAtomicAndPreservesRoutesAndReceipts() {
        val context = compose.activity.applicationContext
        SettingsTestFixture(context).use { fixture ->
            val store = fixture.store
            val settings = ActivationControl.Settings(7, false, 91, "UTC", 0, true, true, true)
            val before = store.update {
                it.toBuilder()
                    .setSelectedCalendar(91)
                    .setSourceNamespace("fixture")
                    .setAutomatic(AndroidActivationStore.encode(settings))
                    .setWidgetStatus(true)
                    .setReviewAlerts(true)
                    .addReviews(PendingReview.newBuilder().setGeneration(7).setHeld(true))
                    .addRouteReceipts(
                        RouteReceipt.newBuilder()
                            .setGeneration(7)
                            .setCalendar(91)
                            .setSource("fixture"),
                    )
                    .build()
            }
            runBlocking { store.setAndroidColours(true) }
            val changed = before.toBuilder().setUseAndroidColours(true).build()
            assertEquals(changed, fixture.disk())
            fixture.failure(SettingsTestFixture.Failure.AFTER_SERIALIZATION)
            val error = runCatching {
                runBlocking { store.setAndroidColours(false) }
            }
                .exceptionOrNull()
            assertTrue(error is IOException)
            assertEquals(changed, fixture.disk())
            fixture.failure(null)
            runBlocking { store.setAndroidColours(false) }
            assertEquals(before, fixture.disk())
        }
    }
}
