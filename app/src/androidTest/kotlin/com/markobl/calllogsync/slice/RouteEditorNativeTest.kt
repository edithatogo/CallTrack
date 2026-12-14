// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteEditorNativeTest {
    @Test
    fun manualChoiceDoesNotSelectAnAutomaticRoute() {
        check(Build.HARDWARE == "ranchu")
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val storage = AndroidSettingsStore(context)
        val before = storage.read()
        val calendar = fixture.insertCalendar("Synthetic calendar")
        try {
            storage.update { it.toBuilder().clearAutomatic().setSelectedCalendar(calendar).build() }
            val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
            ActivityScenario.launch(AutomaticSettingsActivity::class.java).use {
                ui.await(
                    { ui.shown("auto_source_0", true)?.isEnabled == true },
                    "No independently expandable Phone section",
                )
                ui.tapId("auto_source_0")
                ui.await(
                    {
                        ui.shown("route_0_0_off", true)?.checked ==
                            AccessibilityNodeInfo.CHECKED_STATE_TRUE
                    },
                    "The first route must start off",
                )
                ui.revealStableTouchTarget("route_0_0_review")
                val review = checkNotNull(ui.find("route_0_0_review", true))
                assertTrue(review.text.toString().contains("Synthetic calendar"))
                assertTrue(review.isFocusable)
                ui.tapIdWithinViewport("route_0_0_review", "calltrack_screen")
                ui.await(
                    {
                        ui.shown("route_0_0_review", true)?.checked ==
                            AccessibilityNodeInfo.CHECKED_STATE_TRUE
                    },
                    "The review route did not remain selected",
                )
                assertFalse(storage.read().hasAutomatic())
                assertEquals(0, fixture.events(calendar))
            }
        } finally {
            storage.update { before }
            fixture.cleanupFixture()
        }
    }

    @Test
    fun aReusedCalendarIdCannotStealAnExistingRouteOnRefresh() {
        check(Build.HARDWARE == "ranchu")
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val storage = AndroidSettingsStore(context)
        val before = storage.read()
        val calendar = fixture.insertCalendar("Before replacement")
        try {
            val sink = AndroidCalendarSink(context)
            val binding = checkNotNull(sink.writableBinding(calendar))
            val store = AndroidActivationStore(storage)
            val previous =
                ActivationControl.Settings(
                    12,
                    false,
                    mapOf(calendar to setOf(CallRecord.PHONE)),
                    "UTC",
                    0,
                    true,
                    false,
                    false,
                    mapOf(calendar to binding),
                    reviewSources = mapOf(calendar to setOf(CallRecord.PHONE)),
                )
            store.put(previous)
            fixture.removeCalendar(calendar)
            assertEquals(calendar, fixture.insertCalendar("After replacement"))
            assertFalse(binding == sink.writableBinding(calendar))
            val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
            ActivityScenario.launch(AutomaticSettingsActivity::class.java).use { scenario ->
                ui.revealStableTouchTarget("auto_source_0")
                ui.tapIdWithinViewport("auto_source_0", "calltrack_screen")
                ui.await(
                    { ui.shown("route_0_0_automatic", true)?.isEnabled == false },
                    "Replacement accepted",
                )
                assertFalse(checkNotNull(ui.shown("route_0_0_review", true)).isEnabled)
                scenario.recreate()
                ui.await(
                    { ui.shown("auto_source_0", true)?.isEnabled == true },
                    "Lost saved source",
                )
                val held = checkNotNull(store.get())
                assertEquals(previous.calendarBindings, held.calendarBindings)
                assertEquals(previous.reviewSources, held.reviewSources)
                assertEquals(previous.destinations, held.heldSources)
                assertFalse(held.enabled)
                assertEquals(0, fixture.events(calendar))
            }
        } finally {
            storage.update { before }
            fixture.cleanupFixture()
        }
    }
}
