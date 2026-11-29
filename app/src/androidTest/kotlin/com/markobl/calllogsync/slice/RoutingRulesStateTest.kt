// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutingRulesStateTest {
    @Test
    fun dataStorePreservesRulesAndRejectsUnknownVersionsWithoutChangingLegacyDefaults() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        SettingsTestFixture(context, "rules-settings-${UUID.randomUUID()}").use { fixture ->
            val control = ActivationControl(fixture.activation())
            val legacy = control.activate(7, "UTC", 1000, true, false, true)
            assertTrue(checkNotNull(fixture.activation().get()).routingRules.isEmpty())
            assertFalse(AndroidActivationStore.encode(legacy).getDestinations(0).hasPolicy())
            val rules =
                mapOf(
                    7L to
                        RouteRules(
                            RouteSchedule.WORK_HOURS,
                            CallerDetails.NONE,
                            15,
                            true,
                            setOf("+61 (400) 123-456"),
                        ),
                )
            val current =
                control.activate(
                    mapOf(7L to setOf(CallRecord.PHONE)),
                    "Australia/Brisbane",
                    2000,
                    true,
                    false,
                    true,
                    routingRules = rules,
                )
            assertTrue(current.same(fixture.activation().get()))
            assertEquals(
                setOf("+61400123456"),
                fixture.activation().get()!!.routingRules.getValue(7).excludedNumbers,
            )
            assertFalse(control.allowed(legacy))
            rejectUnknownRules(current)
            assertTrue(current.same(fixture.activation().get()))
            control.pause()
            assertEquals(rules, fixture.activation().get()!!.routingRules)
            assertFalse(fixture.disk().automatic.enabled)
        }
    }

    private fun rejectUnknownRules(current: ActivationControl.Settings) {
        val encoded = AndroidActivationStore.encode(current)
        val route = encoded.getDestinations(0)
        val unknown =
            encoded
                .toBuilder()
                .setDestinations(
                    0,
                    route.toBuilder().setPolicy(route.policy.toBuilder().setVersion(2)),
                )
                .build()
        assertThrows(IllegalArgumentException::class.java) {
            AndroidActivationStore.decode(unknown)
        }
        val ambiguous =
            encoded
                .toBuilder()
                .setDestinations(
                    0,
                    route.toBuilder().setPolicy(route.policy.toBuilder().setSchedule("unknown")),
                )
                .build()
        assertThrows(IllegalArgumentException::class.java) {
            AndroidActivationStore.decode(ambiguous)
        }
    }

    @Test
    fun changedRulesRequireAReadOnlyPreviewAndPauseOrRevocationDiscardsIt() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val data = PreviewSource()
        val editor = AutomaticRulesEditor(context, data, scope, Dispatchers.IO, { data.access }) {}
        try {
            withContext(Dispatchers.Main.immediate) {
                editor.setResumed(true)
                editor.update(
                    mapOf(7L to setOf(CallRecord.PHONE)),
                    mapOf(7L to CalendarDestinationOption("fixture", "Synthetic calendar")),
                    AutomaticCallTypesUiState(),
                    true,
                )
                editor.change(RouteRuleDraft(callerDetails = CallerDetails.NONE))
                assertNull(editor.review())
                editor.preview()
                assertTrue(editor.busy)
            }
            data.result.complete(snapshot())
            waitFor { !editor.busy }
            withContext(Dispatchers.Main.immediate) {
                val reviewed = checkNotNull(editor.review())
                assertEquals(CallerDetails.NONE, reviewed.rules.getValue(7).callerDetails)
                assertFalse(reviewed.message.contains("Synthetic person"))
                assertFalse(reviewed.message.contains("12345"))
                assertFalse(reviewed.message.contains("rules-private-namespace"))
                editor.change(RouteRuleDraft(callerDetails = CallerDetails.NAME_ONLY))
                assertNull(editor.review())
                assertEquals("", editor.uiState.preview)
                editor.preview()
            }
            waitFor { !editor.busy }
            withContext(Dispatchers.Main.immediate) {
                assertNotNull(editor.review())
                editor.setResumed(false)
                assertNull(editor.review())
                assertEquals("", editor.uiState.preview)
                editor.setResumed(true)
                assertNull(editor.review())
                editor.preview()
            }
            waitFor { !editor.busy }
            withContext(Dispatchers.Main.immediate) {
                data.access = false
                editor.update(
                    mapOf(7L to setOf(CallRecord.PHONE)),
                    mapOf(7L to CalendarDestinationOption("fixture", "Synthetic calendar")),
                    AutomaticCallTypesUiState(),
                    false,
                )
                assertNull(editor.review())
                assertEquals("", editor.uiState.preview)
            }
            assertEquals(0, data.writes)
        } finally {
            scope.cancel()
        }
    }

    private suspend fun waitFor(condition: () -> Boolean) =
        withTimeout(10_000) {
            while (!withContext(Dispatchers.Main.immediate) { condition() }) delay(20)
        }

    private fun snapshot() =
        JournalSnapshot(
            listOf(
                CallRecord(
                    "rules-private-namespace",
                    "1",
                    1000,
                    30,
                    "Incoming",
                    "Synthetic person",
                    "12345",
                    true,
                ),
            ),
            2000,
            "UTC",
            false,
        )

    private class PreviewSource : JournalDataSource {
        var access = true
        var writes = 0
        val result = CompletableDeferred<JournalSnapshot>()

        override fun hasAccess() = access

        override suspend fun read() = result.await()

        override suspend fun save(destination: String, bytes: ByteArray) {
            writes++
            error("Preview cannot write")
        }
    }
}
