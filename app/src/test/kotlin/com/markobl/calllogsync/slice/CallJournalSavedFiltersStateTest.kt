// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.markobl.calllogsync.R
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CallJournalSavedFiltersStateTest {
    @Test
    fun recalledFilterUsesTheNewSnapshotAndKeepsSearchAndExportChoices() = runTest {
        val source = "org.calltrack.fixture.absent"
        val preferences = PresetFixture()
        var loaded = journalTestSnapshot
        val data = JournalTestFixture { loaded }
        withJournalModel(data, preferences) { model ->
            loadJournal(model)
            model.changeFilters(
                JournalFilter(text = "Private draft", source = source, missed = false),
            )
            model.selectDatePreset(JournalDatePreset.TODAY)
            model.editSavedFilters(JournalSavedFilterAction.Open)
            runCurrent()
            model.editSavedFilters(JournalSavedFilterAction.Save(2))
            runCurrent()
            assertEquals(
                listOf(
                    JournalSavedPreset(2, JournalDatePreset.TODAY, source, true, true, false, true),
                ),
                preferences.slots,
            )

            model.pause()
            val later = Instant.parse("2023-11-20T12:00:00Z").toEpochMilli()
            loaded = JournalSnapshot(journalTestSnapshot.calls, later, "UTC", false)
            val draft = JournalFilter(text = "First", searchNumbers = false)
            model.changeFilters(draft)
            loadJournal(model)
            val exports = JournalExportOptions(includeNumbers = true)
            model.changeExportOptions(exports)
            model.editSavedFilters(JournalSavedFilterAction.Open)
            runCurrent()
            val formerResults = model.uiState.value.results
            model.editSavedFilters(JournalSavedFilterAction.Recall(2))
            assertEquals(
                draft.copy(
                    source = source,
                    missed = false,
                    fromDate = "2023-11-20",
                    toDate = "2023-11-21",
                ),
                model.uiState.value.filters,
            )
            assertEquals(formerResults, model.uiState.value.results)
            assertEquals(exports, model.uiState.value.exportOptions)
            assertEquals(
                R.string.journal_preset_source_missing,
                model.uiState.value.savedFilterFeedback,
            )
            assertTrue(model.uiState.value.dirty)
            model.prepareExport(JournalExportFormat.CSV) { error("Recall did not approve export") }
            model.refresh()
            model.applyFilters()
            assertEquals(0, model.uiState.value.results?.count)
            assertEquals(source, model.uiState.value.results?.sources?.selectedToken)
            assertEquals(2, data.reads)
            assertEquals(0, data.attempts)
        }
    }

    @Test
    fun pausingDiscardsARecalledFilterThatHasNotBeenApplied() = runTest {
        val stored =
            JournalSavedPreset(1, JournalDatePreset.YESTERDAY, null, false, true, false, false)
        val source = JournalTestFixture()
        withJournalModel(source, PresetFixture(listOf(stored))) { model ->
            loadJournal(model)
            val applied = model.uiState.value.filters
            model.editSavedFilters(JournalSavedFilterAction.Open)
            runCurrent()
            model.editSavedFilters(JournalSavedFilterAction.Recall(1))
            assertTrue(model.uiState.value.savedFilterNeedsApply)
            model.pause()
            assertEquals(applied, model.uiState.value.filters)
            assertFalse(model.uiState.value.savedFilterNeedsApply)
            loadJournal(model)
            assertEquals(2, model.uiState.value.results?.count)
        }
    }

    @Test
    fun cancellingOrFailingASlotChangeKeepsTheReviewedSlots() = runTest {
        val stored = JournalSavedPreset(1, JournalDatePreset.WEEK, null, true, true, true, true)
        val initial = listOf(stored)
        val preferences = PresetFixture(initial)
        withJournalModel(JournalTestFixture(), preferences) { model ->
            loadJournal(model)
            model.changeFilters(JournalFilter(fromDate = "2023-10-03", toDate = "2023-10-07"))
            model.editSavedFilters(JournalSavedFilterAction.Open)
            runCurrent()
            assertNull(model.uiState.value.savedFilters?.draft)
            model.editSavedFilters(JournalSavedFilterAction.Save(1))
            runCurrent()
            assertEquals(initial, preferences.slots)
            model.pause()
            assertNull(model.uiState.value.savedFilters)
            model.editSavedFilters(JournalSavedFilterAction.Clear(1))
            assertEquals(initial, preferences.slots)

            model.changeFilters(JournalFilter())
            loadJournal(model)
            model.editSavedFilters(JournalSavedFilterAction.Open)
            runCurrent()
            preferences.failWrite = true
            model.editSavedFilters(JournalSavedFilterAction.Clear(1))
            runCurrent()
            assertEquals(
                R.string.journal_presets_write_failed,
                model.uiState.value.savedFilters?.status,
            )
            assertEquals(listOf(stored), model.uiState.value.savedFilters?.slots)
            assertEquals(initial, preferences.slots)
            model.editSavedFilters(JournalSavedFilterAction.Close)
            assertNull(model.uiState.value.savedFilters)

            preferences.failWrite = false
            model.editSavedFilters(JournalSavedFilterAction.Open)
            runCurrent()
            model.editSavedFilters(JournalSavedFilterAction.Clear(1))
            runCurrent()
            assertEquals(R.string.journal_preset_cleared, model.uiState.value.savedFilterFeedback)
            assertTrue(preferences.slots.isEmpty())
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.loadJournal(model: CallJournalViewModel) {
    model.resume()
    model.refresh()
    runCurrent()
    assertNotNull(model.uiState.value.results)
    assertTrue(model.uiState.value.canExport)
}

@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun TestScope.withJournalModel(
    data: JournalDataSource,
    preferences: JournalPresetStore = PresetFixture(),
    deliveries: JournalDeliveryDataSource = JournalDeliveryDataSource {
        error("Delivery review requires an explicit test action")
    },
    verify: suspend (CallJournalViewModel) -> Unit,
) {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    val store = ViewModelStore()
    val factory = viewModelFactory {
        initializer { CallJournalViewModel(data, preferences, deliveries) }
    }
    try {
        verify(ViewModelProvider.create(store, factory)[CallJournalViewModel::class])
    } finally {
        store.clear()
        runCurrent()
        Dispatchers.resetMain()
    }
}

private class PresetFixture(initial: List<JournalSavedPreset> = emptyList()) : JournalPresetStore {
    var slots = initial
        private set

    var failWrite = false

    override suspend fun read(): List<JournalSavedPreset> = slots

    override suspend fun update(
        slot: Int,
        expected: JournalSavedPreset?,
        replacement: JournalSavedPreset?,
    ) {
        if (failWrite) throw IOException("Synthetic settings write failure")
        assertEquals(expected, slots.find { it.slot == slot })
        slots = slots.filterNot { it.slot == slot } + listOfNotNull(replacement)
    }
}

internal class JournalTestFixture(
    private val load: suspend () -> JournalSnapshot = { journalTestSnapshot },
) : JournalDataSource {
    var access = true
    var failSave = false
    var saveAction: suspend () -> Unit = {}
    var reads = 0
    var attempts = 0
    val saved = mutableListOf<Pair<String, ByteArray>>()
    val received = mutableListOf<ByteArray>()

    override fun hasAccess(): Boolean = access

    override suspend fun read(): JournalSnapshot {
        reads++
        return load()
    }

    override suspend fun save(destination: String, bytes: ByteArray) {
        attempts++
        received.add(bytes)
        if (failSave) throw IOException("Synthetic destination failure")
        saveAction()
        saved.add(destination to bytes.copyOf())
    }
}

internal val journalTestSnapshot =
    JournalSnapshot(
        listOf(
            CallRecord(
                "fixture-namespace",
                "2",
                1_700_000_000_000,
                45,
                1,
                "Fixture First",
                "00123456789",
                1,
                null,
            ),
            CallRecord(
                "fixture-namespace",
                "1",
                1_699_999_000_000,
                90,
                2,
                "Fixture Second",
                "00987654321",
                1,
                null,
            ),
        ),
        1_700_000_001_000,
        "UTC",
        false,
    )
