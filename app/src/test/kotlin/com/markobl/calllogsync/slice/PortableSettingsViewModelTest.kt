// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.markobl.calllogsync.R
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class PortableSettingsViewModelTest {
    @Test
    fun openingAndReviewDoNotChooseDocumentsSelectOrRestore() = runTest {
        val repository = Repository(listOf(first))
        val documents = Documents()
        withModel(repository, documents) { model ->
            assertEquals(0, repository.reads)
            assertEquals(0, documents.reads)
            load(model)
            assertTrue(model.uiState.value.selected.isEmpty())
            assertFalse(model.uiState.value.canProceed)
            model.prepareExport { error("No saved filter was selected") }
            model.restoreSelected()
            runCurrent()
            assertEquals(0, documents.writes)
            assertEquals(0, repository.restores)
        }
    }

    @Test
    fun sourceSpecificFiltersExportTheirReviewedScope() = runTest {
        val specific = second.copy(source = CallRecord.PHONE)
        val repository = Repository(listOf(first, specific, third))
        val documents = Documents()
        withModel(repository, documents) { model ->
            load(model)
            val review = checkNotNull(model.uiState.value.review)
            assertEquals(listOf(first, specific, third), review.rows.map { it.preset })
            model.changeSelection(specific.slot, true)
            model.changeSelection(first.slot, true)
            prepare(model)
            model.saveExport(DESTINATION)
            idle(model)
            assertEquals(
                listOf(first, specific),
                PortableSettingsCodec.decode(documents.saved.single()).presets,
            )
            assertEquals(specific, repository.saved[specific.slot])
        }
    }

    @Test
    fun restoreRequiresAReviewedAvailableSourceAndRechecksItAtConfirmation() = runTest {
        val incoming = first.copy(source = "org.example.old")
        val target = CalendarDestinationOption("org.example.new", "Test app")
        var available =
            listOf(target, CalendarDestinationOption("org.example.second", "Second app"))
        val repository = Repository(emptyList())
        val catalog = PortableSourceCatalog { available }
        withModel(repository, Documents(listOf(incoming)), catalog) { model ->
            preview(model)
            model.changeSelection(incoming.slot, true)
            model.mapSource(incoming.slot, CallRecord.PHONE)
            assertFalse(model.uiState.value.canProceed)
            model.mapSource(incoming.slot, target.token)
            model.changeSelection(incoming.slot, true)
            assertTrue(model.uiState.value.canProceed)
            model.mapSource(incoming.slot, available.last().token)
            assertFalse(model.uiState.value.canProceed)
            model.mapSource(incoming.slot, target.token)
            model.changeSelection(incoming.slot, true)
            available = emptyList()
            model.restoreSelected()
            idle(model)
            assertEquals(0, repository.restores)
            assertEquals(R.string.settings_portable_target_missing, model.uiState.value.status)
            available = listOf(target)
            model.restoreSelected()
            idle(model)
            assertEquals(incoming.copy(source = target.token), repository.saved[incoming.slot])
        }
    }

    @Test
    fun exportFreezesReviewedChoicesAcrossTheSystemPickerPause() = runTest {
        val repository = Repository(listOf(first, second))
        val documents = Documents()
        withModel(repository, documents) { model ->
            load(model)
            model.changeSelection(first.slot, true)
            repository.saved[first.slot] = first.copy(date = JournalDatePreset.MONTH)
            prepare(model)
            model.pause()
            assertNull(model.uiState.value.review)
            assertTrue(model.uiState.value.selected.isEmpty())
            model.saveExport(DESTINATION)
            idle(model)
            assertEquals(
                listOf(first),
                PortableSettingsCodec.decode(documents.saved.single()).presets,
            )
            assertEquals(R.string.settings_portable_export_saved, model.uiState.value.status)
            assertTrue(checkNotNull(documents.received).all { it == 0.toByte() })
            assertEquals(0, repository.restores)
        }
    }

    @Test
    fun importShowsEveryConflictAndOnlyExplicitlySelectedNewSlotsCanRestore() = runTest {
        val existingThird = third.copy(date = JournalDatePreset.ALL, source = CallRecord.PHONE)
        val repository = Repository(listOf(second, existingThird))
        val documents = Documents(listOf(first, second, third))
        withModel(repository, documents) { model ->
            preview(model)
            val rows = checkNotNull(model.uiState.value.review).rows
            assertEquals(
                listOf(
                    PortableDisposition.NEW,
                    PortableDisposition.UNCHANGED,
                    PortableDisposition.CONFLICT,
                ),
                rows.map { it.disposition },
            )
            assertEquals(existingThird, rows.last().existing)
            assertTrue(model.uiState.value.selected.isEmpty())
            assertEquals(0, repository.restores)
            model.restoreSelected()
            runCurrent()
            assertEquals(0, repository.restores)
            for (slot in JournalSavedPreset.SLOTS) model.changeSelection(slot, true)
            assertEquals(setOf(first.slot), model.uiState.value.selected)
            model.restoreSelected()
            idle(model)
            assertEquals(first, repository.saved[first.slot])
            assertEquals(second, repository.saved[second.slot])
            assertEquals(existingThird, repository.saved[third.slot])
            assertEquals(PortableSettingsRestoreResult(1, 0, 0), model.uiState.value.restored)
            assertNull(model.uiState.value.review)
            assertTrue(checkNotNull(documents.readBuffer).all { it == 0.toByte() })
            assertEquals(0, documents.writes)
        }
    }

    @Test
    fun aSlotFilledAfterPreviewIsKeptAndReportedAsAConflict() = runTest {
        val repository = Repository()
        withModel(repository, Documents()) { model ->
            preview(model)
            model.changeSelection(first.slot, true)
            val concurrent = first.copy(date = JournalDatePreset.MONTH)
            repository.saved[first.slot] = concurrent
            model.restoreSelected()
            idle(model)
            assertEquals(concurrent, repository.saved[first.slot])
            assertEquals(PortableSettingsRestoreResult(0, 0, 1), model.uiState.value.restored)
        }
    }

    @Test
    fun cancelledAndExpiredPickerCallbacksCannotReadWriteOrRestore() = runTest {
        val repository = Repository(listOf(first))
        val documents = Documents()
        withModel(repository, documents) { model ->
            model.readImport(DESTINATION)
            model.saveExport(DESTINATION)
            assertEquals(R.string.settings_portable_expired, model.uiState.value.status)
            model.chooseImport {}
            model.pause()
            model.readImport(null)
            assertEquals(R.string.settings_portable_cancelled, model.uiState.value.status)
            load(model)
            model.changeSelection(first.slot, true)
            prepare(model)
            model.saveExport(null)
            assertEquals(R.string.settings_portable_cancelled, model.uiState.value.status)
            model.readImport(DESTINATION)
            model.saveExport(DESTINATION)
            runCurrent()
            assertEquals(0, documents.reads)
            assertEquals(0, documents.writes)
            assertEquals(0, repository.restores)
        }
    }

    @Test
    fun malformedInputIsClearedBeforeFailureBecomesIdleWithoutReadingSettings() = runTest {
        val repository = Repository()
        val documents = Documents().apply { input = byteArrayOf('{'.code.toByte()) }
        withModel(repository, documents) { model ->
            val clearedAtCompletion =
                async(UnconfinedTestDispatcher(testScheduler)) {
                    model.uiState.first {
                        !it.busy && it.status == R.string.settings_portable_import_failed
                    }
                    checkNotNull(documents.readBuffer).all { it == 0.toByte() }
                }
            model.chooseImport {}
            model.readImport(DESTINATION)
            assertTrue(clearedAtCompletion.await())
            assertNull(model.uiState.value.review)
            assertTrue(model.uiState.value.selected.isEmpty())
            assertEquals(0, repository.reads)
            assertEquals(0, repository.restores)
        }
    }

    @Test
    fun cancelledOldReadMustFinishBeforeANewExplicitRequestCanStart() = runTest {
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val documents =
            Documents().apply {
                readAction = {
                    started.complete(Unit)
                    withContext(NonCancellable) { finish.await() }
                    throw IOException("Synthetic late document failure")
                }
            }
        val repository = Repository()
        withModel(repository, documents) { model ->
            try {
                model.chooseImport {}
                model.readImport(DESTINATION)
                started.await()
                model.pause()
                assertTrue(model.uiState.value.busy)
                assertEquals(R.string.settings_portable_cancelling, model.uiState.value.status)
                model.chooseImport { error("The cancelled read is still active") }
                model.loadForExport()
                runCurrent()
                assertEquals(1, documents.reads)
                assertEquals(0, repository.reads)
                assertNull(model.uiState.value.review)
                finish.complete(Unit)
                idle(model)
                assertEquals(R.string.settings_portable_cancelled, model.uiState.value.status)
                assertEquals(1, documents.reads)
                assertNull(model.uiState.value.review)
                documents.readAction = {}
                documents.input = PortableSettingsCodec.encode(listOf(second), 300)
                preview(model)
                assertEquals(second, model.uiState.value.review?.rows?.single()?.preset)
                assertEquals(R.string.settings_portable_review_restore, model.uiState.value.status)
            } finally {
                finish.complete(Unit)
                runCurrent()
            }
        }
    }

    @Test
    fun cancelledProviderWriteMustCloseBeforeAnotherExportCanStart() = runTest {
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val documents =
            Documents().apply {
                writeAction = {
                    withContext(NonCancellable) {
                        started.complete(Unit)
                        finish.await()
                    }
                }
            }
        val repository = Repository(listOf(first))
        withModel(repository, documents) { model ->
            try {
                load(model)
                model.changeSelection(first.slot, true)
                prepare(model)
                model.saveExport(DESTINATION)
                started.await()
                val cancelledBuffer = checkNotNull(documents.received)
                model.cancel()
                assertTrue(model.uiState.value.busy)
                assertFalse(model.uiState.value.enabled)
                assertEquals(R.string.settings_portable_cancelling, model.uiState.value.status)
                assertNull(model.uiState.value.review)
                assertTrue(model.uiState.value.selected.isEmpty())
                model.pause()
                assertTrue(model.uiState.value.busy)
                model.loadForExport()
                model.chooseImport { error("The cancelled write has not closed") }
                model.prepareExport { error("Another destination must not open during cleanup") }
                runCurrent()
                assertEquals(1, repository.reads)
                assertEquals(1, documents.writes)
                assertEquals(0, documents.reads)
                finish.complete(Unit)
                idle(model)
                assertEquals(R.string.settings_portable_export_partial, model.uiState.value.status)
                assertTrue(cancelledBuffer.all { it == 0.toByte() })
                documents.writeAction = {}
                val changed = first.copy(date = JournalDatePreset.MONTH)
                repository.saved[first.slot] = changed
                load(model)
                model.changeSelection(first.slot, true)
                prepare(model)
                model.saveExport(DESTINATION)
                idle(model)
                assertEquals(2, documents.writes)
                assertEquals(
                    listOf(changed),
                    PortableSettingsCodec.decode(documents.saved.last()).presets,
                )
                assertEquals(R.string.settings_portable_export_saved, model.uiState.value.status)
            } finally {
                finish.complete(Unit)
                runCurrent()
            }
        }
    }

    @Test
    fun failedExportWarnsAboutPartialDocumentsAndClearsBytesBeforeIdle() = runTest {
        val documents = Documents().apply { failWrite = true }
        withModel(Repository(listOf(first)), documents) { model ->
            load(model)
            model.changeSelection(first.slot, true)
            prepare(model)
            val clearedAtCompletion =
                async(UnconfinedTestDispatcher(testScheduler)) {
                    model.uiState.first {
                        !it.busy && it.status == R.string.settings_portable_export_partial
                    }
                    checkNotNull(documents.received).all { it == 0.toByte() }
                }
            model.saveExport(DESTINATION)
            assertTrue(clearedAtCompletion.await())
            assertTrue(documents.saved.isEmpty())
            assertNull(model.uiState.value.review)
            assertFalse(model.uiState.value.choosingDocument)
        }
    }

    @Test
    fun failedRestoreRequiresAnExplicitRetryAndPauseDiscardsTheReview() = runTest {
        val repository = Repository().apply { failRestore = true }
        withModel(repository, Documents()) { model ->
            preview(model)
            model.changeSelection(first.slot, true)
            model.restoreSelected()
            idle(model)
            assertEquals(R.string.settings_portable_restore_failed, model.uiState.value.status)
            assertNotNull(model.uiState.value.review)
            assertTrue(repository.saved.isEmpty())
            assertEquals(1, repository.restores)
            repository.failRestore = false
            runCurrent()
            assertEquals(1, repository.restores)
            model.pause()
            model.restoreSelected()
            runCurrent()
            assertNull(model.uiState.value.review)
            assertTrue(model.uiState.value.selected.isEmpty())
            assertEquals(1, repository.restores)
        }
    }

    @Test
    fun anExplicitRetryCanRestoreAfterThePreviousAtomicFailure() = runTest {
        val repository = Repository().apply { failRestore = true }
        withModel(repository, Documents()) { model ->
            preview(model)
            model.changeSelection(first.slot, true)
            model.restoreSelected()
            idle(model)
            assertTrue(repository.saved.isEmpty())
            repository.failRestore = false
            runCurrent()
            assertEquals(1, repository.restores)
            model.restoreSelected()
            idle(model)
            assertEquals(2, repository.restores)
            assertEquals(first, repository.saved[first.slot])
            assertEquals(PortableSettingsRestoreResult(1, 0, 0), model.uiState.value.restored)
            assertNull(model.uiState.value.review)
            assertTrue(model.uiState.value.selected.isEmpty())
        }
    }

    @Test
    fun openingAnotherDocumentDoesNotCarryThePreviousSelectionForward() = runTest {
        val repository = Repository()
        val documents = Documents()
        withModel(repository, documents) { model ->
            preview(model)
            model.changeSelection(first.slot, true)
            assertTrue(model.uiState.value.canProceed)
            documents.input = PortableSettingsCodec.encode(listOf(second), 400)
            preview(model)
            assertEquals(second, model.uiState.value.review?.rows?.single()?.preset)
            assertTrue(model.uiState.value.selected.isEmpty())
            assertFalse(model.uiState.value.canProceed)
            model.restoreSelected()
            runCurrent()
            assertEquals(0, repository.restores)
        }
    }

    @Test
    fun queuedExportCancelledBeforeExecutionCannotOpenThePicker() = runTest {
        val documents = Documents()
        withModel(Repository(listOf(first)), documents) { model ->
            load(model)
            model.changeSelection(first.slot, true)
            model.prepareExport { error("Cancelled export cannot open a picker") }
            model.pause()
            runCurrent()
            assertNull(model.uiState.value.review)
            assertFalse(model.uiState.value.choosingDocument)
            assertEquals(0, documents.writes)
        }
    }

    @Test
    fun cancellingAQueuedWriteLeavesTheDocumentUntouchedAndAllowsAFreshExport() = runTest {
        val documents = Documents()
        withModel(Repository(listOf(first)), documents) { model ->
            load(model)
            model.changeSelection(first.slot, true)
            prepare(model)
            model.saveExport(DESTINATION)
            model.cancel()
            runCurrent()
            assertEquals(0, documents.writes)
            assertTrue(documents.saved.isEmpty())
            assertTrue(model.uiState.value.enabled)
            assertEquals(R.string.settings_portable_export_partial, model.uiState.value.status)

            load(model)
            model.changeSelection(first.slot, true)
            prepare(model)
            model.saveExport(DESTINATION)
            idle(model)
            assertEquals(1, documents.writes)
            assertEquals(
                listOf(first),
                PortableSettingsCodec.decode(documents.saved.single()).presets,
            )
            assertTrue(checkNotNull(documents.received).all { it == 0.toByte() })
        }
    }

    private suspend fun load(model: PortableSettingsViewModel) {
        model.loadForExport()
        idle(model)
        assertNotNull(model.uiState.value.review)
    }

    private suspend fun preview(model: PortableSettingsViewModel) {
        model.chooseImport {}
        model.readImport(DESTINATION)
        idle(model)
        assertNotNull(model.uiState.value.review)
    }

    private suspend fun idle(model: PortableSettingsViewModel) {
        model.uiState.first { !it.busy }
    }

    private suspend fun prepare(model: PortableSettingsViewModel) {
        val opened = CompletableDeferred<String>()
        model.prepareExport { opened.complete(it) }
        assertEquals(PortableSettingsCodec.FILE_NAME, opened.await())
        idle(model)
    }

    private suspend fun TestScope.withModel(
        repository: Repository,
        documents: Documents,
        catalog: PortableSourceCatalog = PortableSourceCatalog { emptyList() },
        verify: suspend (PortableSettingsViewModel) -> Unit,
    ) {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        val factory = viewModelFactory {
            initializer { PortableSettingsViewModel(repository, documents, catalog) }
        }
        try {
            verify(ViewModelProvider.create(store, factory)[PortableSettingsViewModel::class])
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private class Documents(presets: List<JournalSavedPreset> = listOf(first)) :
        PortableSettingsDocuments {
        var input = PortableSettingsCodec.encode(presets, 300)
        var reads = 0
        var writes = 0
        var failWrite = false
        var readAction: suspend () -> Unit = {}
        var writeAction: suspend () -> Unit = {}
        var readBuffer: ByteArray? = null
        var received: ByteArray? = null
        val saved = mutableListOf<ByteArray>()

        override suspend fun read(source: String): ByteArray {
            reads++
            readAction()
            return input.copyOf().also { readBuffer = it }
        }

        override suspend fun write(destination: String, bytes: ByteArray) {
            writes++
            received = bytes
            writeAction()
            if (failWrite) throw IOException("Synthetic document write failure")
            saved.add(bytes.copyOf())
        }
    }

    private class Repository(presets: List<JournalSavedPreset> = emptyList()) :
        PortableSettingsRepository {
        val saved = presets.associateBy { it.slot }.toMutableMap()
        var reads = 0
        var restores = 0
        var failRestore = false

        override suspend fun snapshot(): List<JournalSavedPreset> {
            reads++
            return saved.values.sortedBy { it.slot }
        }

        override suspend fun restore(
            presets: List<JournalSavedPreset>,
        ): PortableSettingsRestoreResult {
            restores++
            if (failRestore) throw IOException("Synthetic atomic settings failure")
            var imported = 0
            var unchanged = 0
            var conflicts = 0
            for (preset in presets) {
                when (saved[preset.slot]) {
                    null -> {
                        saved[preset.slot] = preset
                        imported++
                    }

                    preset -> unchanged++

                    else -> conflicts++
                }
            }
            return PortableSettingsRestoreResult(imported, unchanged, conflicts)
        }
    }

    private companion object {
        const val DESTINATION = "content://fixture.documents/saved-filters.json"
        val first = JournalSavedPreset(1, JournalDatePreset.TODAY, null, true, false, true, false)
        val second = JournalSavedPreset(2, JournalDatePreset.WEEK, null, false, true, false, true)
        val third = JournalSavedPreset(3, JournalDatePreset.MONTH, null, true, true, true, true)
    }
}
