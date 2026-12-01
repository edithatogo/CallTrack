// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CallJournalSavedFiltersTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun savedSlotsAreAccessibleAndRecallRequiresApply() {
        check(Build.HARDWARE == "ranchu") { "Saved filter fixture requires an emulator" }
        compose.enableAccessibilityChecks()
        val store = ViewModelStore()
        val data = JournalFixture()
        SettingsTestFixture(compose.activity).use { settings ->
            val factory = viewModelFactory {
                initializer {
                    CallJournalViewModel(
                        data,
                        settings.presets(),
                        JournalDeliveryDataSource { error("No delivery review was requested") },
                    )
                }
            }
            val model = ViewModelProvider.create(store, factory)[CallJournalViewModel::class]
            try {
                render(model)
                click("journal_read")
                compose.waitUntilExactlyOneExists(
                    hasTestTag("journal_row_1"),
                    timeoutMillis = 10_000,
                )
                saveAndReplace(model, settings)
                recallThenApply(model)
                openSlots()
                click("journal_preset_clear_1")
                waitForUpdate()
                assertTrue(settings.disk().presets().isEmpty())
                assertEquals(1, data.reads)
            } finally {
                compose.runOnIdle { store.clear() }
            }
        }
    }

    private fun saveAndReplace(model: CallJournalViewModel, settings: SettingsTestFixture) {
        click("journal_date_week")
        openSlots()
        click("journal_saved_filters_close", scroll = false)
        assertTrue(settings.disk().presets().isEmpty())

        openSlots()
        click("journal_preset_save_1")
        waitForUpdate()
        assertEquals(JournalDatePreset.WEEK, settings.disk().presets().single().date)
        assertEquals(2, model.uiState.value.results?.count)
        click("journal_date_today")
        openSlots()
        click("journal_preset_save_1")
        waitForUpdate()
        assertEquals(JournalDatePreset.TODAY, settings.disk().presets().single().date)
    }

    private fun recallThenApply(model: CallJournalViewModel) {
        click("journal_date_all")
        click("journal_apply")
        assertTrue(model.uiState.value.canExport)
        openSlots()
        val recall = "journal_preset_recall_1"
        compose.onNodeWithTag(recall).performScrollTo()
        val width = compose.activity.resources.configuration.screenWidthDp
        RenderedUi(InstrumentationRegistry.getInstrumentation())
            .capture("journal-saved-filters-${width}dp-rtl-large")
        click(recall)
        assertTrue(model.uiState.value.dirty)
        assertEquals(2, model.uiState.value.results?.count)
        compose.onNodeWithTag("journal_read").assertIsNotEnabled()
        compose.onNodeWithTag("journal_export_csv").performScrollTo().assertIsNotEnabled()
        click("journal_apply")
        assertEquals(1, model.uiState.value.results?.count)
        assertFalse(model.uiState.value.dirty)
    }

    private fun openSlots() {
        click("journal_saved_filters")
        compose.waitUntilExactlyOneExists(
            hasTestTag("journal_preset_save_1"),
            timeoutMillis = 10_000,
        )
    }

    private fun waitForUpdate() {
        compose.waitUntilExactlyOneExists(
            hasTestTag("journal_saved_filter_feedback"),
            timeoutMillis = 10_000,
        )
        compose.onNodeWithTag("journal_saved_filters_close").assertDoesNotExist()
    }

    private fun click(tag: String, scroll: Boolean = true) {
        val node = compose.onNodeWithTag(tag)
        if (scroll) node.performScrollTo()
        node.assertIsDisplayed().assertIsEnabled()
        node.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        assertEquals(Role.Button, node.fetchSemanticsNode().config[SemanticsProperties.Role])
        node.performClick()
    }

    private fun render(model: CallJournalViewModel) {
        compose.runOnIdle { model.resume() }
        compose.setContent {
            val density = LocalDensity.current.density
            val state by model.uiState.collectAsStateWithLifecycle()
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density, fontScale = 2f),
            ) {
                CallTrackTheme {
                    CallTrackScaffold(R.string.journal_title, null) {
                        CallJournalForm(
                            state,
                            onRead = model::refresh,
                            onFilters = model::changeFilters,
                            onDatePreset = model::selectDatePreset,
                            onApply = model::applyFilters,
                            onPage = model::changePage,
                            onExportOptions = model::changeExportOptions,
                            onExport = { error("Saved filters must not launch an export") },
                            onSavedFilters = model.editSavedFilters,
                        )
                    }
                }
            }
        }
    }

    private class JournalFixture : JournalDataSource {
        var reads = 0

        override fun hasAccess(): Boolean = true

        override suspend fun read(): JournalSnapshot {
            reads++
            return JournalSnapshot(
                listOf(call("2", "2026-11-30T11:00:00Z"), call("1", "2026-11-29T11:00:00Z")),
                Instant.parse("2026-11-30T12:00:00Z").toEpochMilli(),
                "UTC",
                false,
            )
        }

        override suspend fun save(destination: String, bytes: ByteArray) {
            error("Saved filters must not export call data")
        }

        private fun call(id: String, at: String) =
            CallRecord(
                "synthetic-journal",
                id,
                Instant.parse(at).toEpochMilli(),
                42,
                CallRecord.INCOMING,
                null,
                null,
                null,
                null,
                CallRecord.PHONE,
            )
    }
}
