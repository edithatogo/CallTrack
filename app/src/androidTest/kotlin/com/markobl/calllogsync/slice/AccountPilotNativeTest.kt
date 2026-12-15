// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountPilotNativeTest {
    private fun sim(id: String, sub: Int) =
        CallSourceIdentity("0", "tel.co/tel.co.Sim", id, CallRecord.PHONE, sub)

    private val a = sim("a", 4)
    private val app = CallSourceIdentity("0", "chat.one/chat.one.Calls", "a", "chat.one", null)

    @Test
    fun holdRoundTripPreservesModesAndRejectsUnknownOrDowngradedVersions() {
        val settings =
            ActivationControl.Settings(
                7,
                true,
                mapOf(10L to setOf(a.token, app.group)),
                "UTC",
                0,
                true,
                false,
                true,
                mapOf(10L to "b".repeat(64)),
                reviewSources = mapOf(10L to setOf(a.token)),
                heldSources = mapOf(10L to setOf(a.token)),
            )
        val written = AndroidActivationStore.encode(settings)
        val route = written.destinationsList.single()
        assertEquals(2, route.version)
        assertTrue(settings.same(AndroidActivationStore.decode(written)))
        for (version in listOf(0, 1, 3)) {
            val invalid =
                written
                    .toBuilder()
                    .setDestinations(0, route.toBuilder().setVersion(version))
                    .build()
            assertTrue(
                runCatching { AndroidActivationStore.decode(invalid) }.exceptionOrNull()
                    is IllegalArgumentException,
            )
        }
    }

    @Test
    fun aPreviewedAccountThatDisappearsCannotPublishOrReplaceSettings() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val saved = AndroidSettingsStore(context).read()
        val call =
            CallRecord("fixture", "1", 10L, 15L, 1, null, null, 1, a.opaqueId, a.group, a.component)
        val snapshot = JournalSnapshot(listOf(call), 1234, "UTC", false)
        val selected = mapOf(5L to setOf(a.token))
        val directory = AccountDirectory("0", listOf(a))
        val preview =
            RoutingPreview.evaluate(snapshot, selected, emptyMap(), true, true, true, directory)
        assertEquals(listOf(RoutingPreview.Destination(5, 1, 1)), preview.destinations)
        val swapped = AccountDirectory("0", listOf(a.copy(subscription = 6)))
        val changed =
            RoutingPreview.evaluate(snapshot, selected, emptyMap(), true, true, true, swapped)
        assertEquals(listOf(RoutingPreview.Destination(5, 0, 0)), changed.destinations)
        assertFalse(a.token in AccountDirectory.read(context).available)
        val error = runCatching {
            AutomaticScheduling.activate(
                context,
                selected,
                "UTC",
                true,
                true,
                true,
                mapOf(5L to "a".repeat(64)),
            )
        }
            .exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertEquals("Account changed", error?.message)
        assertEquals(saved, AndroidSettingsStore(context).read())
    }

    @Test
    fun reviewSurvivesPauseAndProtoRoundTrip() {
        val settings =
            ActivationControl.Settings(
                3,
                true,
                mapOf(42L to setOf(a.token, app.group)),
                "UTC",
                0,
                true,
                true,
                true,
                mapOf(42L to "a".repeat(64)),
                reviewSources = mapOf(42L to setOf(a.token)),
            )
        val decoded =
            AndroidActivationStore.decode(AndroidActivationStore.encode(settings.paused()))
        assertTrue(decoded.same(settings.paused()))
        assertFalse(decoded.enabled)
        assertFalse(decoded.same(settings))
        assertEquals(settings.reviewSources, decoded.reviewSources)
        val legacy =
            AndroidActivationStore.encode(
                ActivationControl.Settings(1, true, 12, "UTC", 0, true, true, true),
            )
        assertTrue(AndroidActivationStore.decode(legacy).reviewSources.isEmpty())
    }
}
