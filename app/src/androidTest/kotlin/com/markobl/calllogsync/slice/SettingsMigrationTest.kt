// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsMigrationTest {
    @Test
    fun movesRoutesNamespaceAndWorkerStatusTogether() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "settings-migration-" + UUID.randomUUID()
        val binding = "a".repeat(64)
        val old = seedLegacyPreferences(context, name, binding)
        SettingsTestFixture(context, name).use { fixture ->
            val settings = checkNotNull(fixture.activation().get())
            assertMigratedRoutes(settings, binding)
            assertEquals("migration/source", fixture.namespace())
            assertEquals(7L, fixture.disk().selectedCalendar)
            assertEquals(2, checkNotNull(fixture.status().read(3)).delivered)
            assertEquals(1L, checkNotNull(fixture.status().read(3)).failures)
            assertTrue(old.all.isEmpty())
            assertPresetPersistence(fixture)
        }
    }

    @Test
    fun interruptedInitialMigrationPreservesLegacyPreferencesAndRecoversOnRetry() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val binding = "b".repeat(64)
        for (mode in SettingsTestFixture.Failure.entries) {
            val name = "settings-migration-interrupted-" + UUID.randomUUID()
            val old = seedLegacyPreferences(context, name, binding)
            val file =
                java.io.File.createTempFile("calltrack-settings-retry-", ".pb", context.cacheDir)
            try {
                val broken = SettingsTestFixture(context, name, file, mode, deleteOnClose = false)
                broken.use { assertTrue(runCatching { it.activation().get() }.isFailure) }
                assertFalse(old.all.isEmpty())
                assertEquals("migration/source", old.getString("sourceNamespace", null))
                val recovered = SettingsTestFixture(context, name, file, deleteOnClose = false)
                recovered.use { fixture ->
                    val settings = checkNotNull(fixture.activation().get())
                    assertMigratedRoutes(settings, binding)
                    assertEquals("migration/source", fixture.namespace())
                    assertEquals(7L, fixture.disk().selectedCalendar)
                    assertEquals(2, checkNotNull(fixture.status().read(3)).delivered)
                    assertTrue(old.all.isEmpty())
                }
            } finally {
                file.delete()
                context.deleteSharedPreferences(name)
            }
        }
    }

    private fun seedLegacyPreferences(
        context: Context,
        name: String,
        binding: String,
    ): android.content.SharedPreferences {
        val old = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        val routes =
            JSONArray()
                .put(
                    JSONObject()
                        .put("calendar", 7)
                        .put("sources", JSONArray(listOf("phone")))
                        .put("binding", binding),
                )
                .put(
                    JSONObject()
                        .put("calendar", 9)
                        .put("sources", JSONArray(listOf("org.example.calls")))
                        .put("binding", binding),
                )
        val automatic =
            JSONObject()
                .put("version", 2)
                .put("generation", 3)
                .put("enabled", false)
                .put("destinations", routes)
                .put("timezone", "UTC")
                .put("start", 4000)
                .put("incoming", true)
                .put("outgoing", false)
                .put("missed", true)
        assertTrue(
            old.edit()
                .putLong("calendar", 7)
                .putString("sourceNamespace", "migration/source")
                .putString("automaticActivation", automatic.toString())
                .putLong("automaticStatusGeneration", 3)
                .putLong("automaticStatusAt", 6000)
                .putString("automaticStatusToken", "fixture")
                .putString("automaticStatusCode", "COMPLETE")
                .putInt("automaticStatusDelivered", 2)
                .putLong("automaticStatusFailures", 1)
                .commit(),
        )
        return old
    }

    private fun assertMigratedRoutes(settings: ActivationControl.Settings, binding: String) {
        assertEquals(3L, settings.generation)
        assertFalse(settings.enabled)
        assertEquals(4000L, settings.start)
        assertEquals(
            mapOf(7L to setOf("phone"), 9L to setOf("org.example.calls")),
            settings.destinations,
        )
        assertEquals(mapOf(7L to binding, 9L to binding), settings.calendarBindings)
    }

    private fun assertPresetPersistence(fixture: SettingsTestFixture) {
        runBlocking {
            val before = fixture.disk()
            val store = fixture.presets()
            assertTrue(store.read().isEmpty())
            val preset =
                JournalSavedPreset(
                    slot = 1,
                    date = JournalDatePreset.WEEK,
                    source = CallRecord.PHONE,
                    incoming = true,
                    outgoing = false,
                    missed = true,
                    other = false,
                )
            store.update(1, expected = null, replacement = preset)
            assertEquals(listOf(preset), store.read())
            assertEquals(1, fixture.disk().savedJournalFiltersCount)
            assertEquals(before, fixture.disk().toBuilder().clearSavedJournalFilters().build())
            val otherSlot = preset.copy(slot = 3)
            store.update(3, expected = null, replacement = otherSlot)
            val replacement = preset.copy(date = JournalDatePreset.MONTH, source = null)
            store.update(1, expected = preset, replacement = replacement)
            assertEquals(listOf(replacement, otherSlot), store.read())
            assertTrue(
                runCatching { store.update(1, expected = preset, replacement = null) }.isFailure,
            )
            assertEquals(listOf(replacement, otherSlot), store.read())
            fixture.failure(SettingsTestFixture.Failure.BEFORE_WRITE)
            assertTrue(
                runCatching { store.update(1, expected = replacement, replacement = null) }
                    .isFailure,
            )
            fixture.failure(null)
            assertEquals(listOf(replacement, otherSlot), store.read())
            store.update(1, expected = replacement, replacement = null)
            assertEquals(listOf(otherSlot), store.read())
            store.update(3, expected = otherSlot, replacement = null)
            assertTrue(store.read().isEmpty())
            assertEquals(before, fixture.disk())
        }
    }
}
