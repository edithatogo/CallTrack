// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.markobl.calllogsync.R
import java.io.IOException
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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

@OptIn(ExperimentalCoroutinesApi::class)
class CallJournalViewModelTest {
    @Test
    fun staleReadCannotRestoreResultsAfterPermissionRevocation() = runTest {
        val started = CompletableDeferred<Unit>()
        val result = CompletableDeferred<JournalSnapshot>()
        val data = Fixture {
            started.complete(Unit)
            // A provider read may finish after the caller has cancelled its request.
            withContext(NonCancellable) { result.await() }
        }
        withModel(data) { model ->
            model.refresh()
            started.await()
            data.access = false
            model.resume()
            result.complete(snapshot)
            runCurrent()
            assertFalse(model.uiState.value.access)
            assertFalse(model.uiState.value.busy)
            assertNull(model.uiState.value.results)
            assertEquals(R.string.journal_permission_needed, model.uiState.value.status)
            assertTrue(data.saved.isEmpty())
        }
    }

    @Test
    fun pauseDropsHistoryAndSearchAndResumeDoesNotReadAgain() = runTest {
        val data = Fixture()
        withModel(data) { model ->
            load(model)
            model.changeFilters(JournalFilter(text = "First"))
            model.applyFilters()
            assertEquals(1, model.uiState.value.results?.count)
            model.pause()
            assertNull(model.uiState.value.results)
            assertNull(model.uiState.value.dateReference)
            assertEquals("", model.uiState.value.filters.text)
            assertFalse(model.uiState.value.busy)
            model.resume()
            assertTrue(model.uiState.value.access)
            assertNull(model.uiState.value.results)
            assertEquals(1, data.reads)
        }
    }

    @Test
    fun dateShortcutsRequireApplyAndRecoverInvalidDatesWithoutLosingOtherChoices() = runTest {
        val data = Fixture()
        withModel(data) { model ->
            model.selectDatePreset(JournalDatePreset.TODAY)
            assertNull(model.uiState.value.dateReference)
            assertEquals(JournalFilter(), model.uiState.value.filters)
            load(model)
            val selected =
                JournalFilter(text = "First", source = CallRecord.PHONE, searchNumbers = false)
            model.changeFilters(selected)
            model.selectDatePreset(JournalDatePreset.TODAY)
            assertEquals("2023-11-14 (UTC)", model.uiState.value.dateReference)
            assertEquals(
                selected.copy(fromDate = "2023-11-14", toDate = "2023-11-15"),
                model.uiState.value.filters,
            )
            assertTrue(model.uiState.value.dirty)
            assertFalse(model.uiState.value.canExport)
            assertEquals(2, model.uiState.value.results?.count)
            model.applyFilters()
            assertEquals(1, model.uiState.value.results?.count)
            assertEquals(45L, model.uiState.value.results?.rows?.single()?.seconds)
            assertTrue(model.uiState.value.canExport)

            model.changeFilters(model.uiState.value.filters.copy(fromDate = "not a date"))
            model.applyFilters()
            assertNull(model.uiState.value.results)
            assertNotNull(model.uiState.value.dateReference)
            model.selectDatePreset(JournalDatePreset.YESTERDAY)
            model.applyFilters()
            assertEquals(0, model.uiState.value.results?.count)
            assertFalse(model.uiState.value.canExport)
            model.selectDatePreset(JournalDatePreset.ALL)
            model.applyFilters()
            assertEquals(selected, model.uiState.value.filters)
            assertEquals(1, model.uiState.value.results?.count)
            assertEquals(1, data.reads)

            data.access = false
            model.selectDatePreset(JournalDatePreset.MONTH)
            assertNull(model.uiState.value.dateReference)
            assertNull(model.uiState.value.results)
            assertFalse(model.uiState.value.access)
            assertEquals(0, data.attempts)
        }
    }

    @Test
    fun refreshedSnapshotPreservesTheSelectedSourceWhenItHasNoRemainingCalls() = runTest {
        val sourceA = "org.calltrack.fixture.a"
        val sourceB = "org.calltrack.fixture.b"
        fun snapshotFor(source: String) =
            JournalSnapshot(
                listOf(CallRecord("fixture-namespace", "1", 0, 45, 1, null, null, 1, null, source)),
                0,
                "UTC",
                false,
            )
        var current = snapshotFor(sourceA)
        withModel(Fixture { current }) { model ->
            load(model)
            model.changeFilters(JournalFilter(source = sourceA))
            model.applyFilters()
            assertEquals(1, model.uiState.value.results?.count)
            current = snapshotFor(sourceB)
            model.refresh()
            runCurrent()
            val refreshed = requireNotNull(model.uiState.value.results)
            assertEquals(0, refreshed.count)
            assertTrue(refreshed.rows.isEmpty())
            assertEquals(sourceA, model.uiState.value.filters.source)
            assertEquals(sourceA, refreshed.sources.selectedToken)
            assertEquals(
                listOf(CallJournalViewModel.ALL_SOURCES, sourceA, sourceB),
                refreshed.sources.options.map { it.token },
            )
            assertFalse(model.uiState.value.canExport)
            model.changeFilters(model.uiState.value.filters.copy(source = null))
            model.applyFilters()
            val allSources = requireNotNull(model.uiState.value.results)
            assertEquals(1, allSources.count)
            assertEquals(sourceB, allSources.rows.single().source)
            assertEquals(CallJournalViewModel.ALL_SOURCES, allSources.sources.selectedToken)
        }
    }

    @Test
    fun grantingAccessOnlyUpdatesPermissionState() = runTest {
        val data = Fixture().apply { access = false }
        withModel(data) { model ->
            model.resume()
            assertFalse(model.uiState.value.access)
            data.access = true
            model.resume()
            var opened = false
            model.prepareExport(JournalExportFormat.CSV) { opened = true }
            runCurrent()
            assertTrue(model.uiState.value.access)
            assertNull(model.uiState.value.results)
            assertEquals(0, data.reads)
            assertFalse(opened)
            assertTrue(data.saved.isEmpty())
        }
    }

    @Test
    fun defaultExportExcludesIdentityFieldsAndClearsTheConsumedBuffer() = runTest {
        val data = Fixture()
        withModel(data) { model ->
            load(model)
            assertEquals("calltrack-journal.csv", prepare(model))
            model.saveExport(DESTINATION)
            runCurrent()
            assertEquals(1, data.saved.size)
            val saved = data.saved.single()
            assertEquals(DESTINATION, saved.first)
            val document = String(saved.second, StandardCharsets.UTF_8)
            assertFalse(document.contains("Fixture First"))
            assertFalse(document.contains("Fixture Second"))
            assertFalse(document.contains("00123456789"))
            assertFalse(document.contains("cached_name"))
            assertFalse(document.contains("\"number\""))
            assertEquals(R.string.journal_export_saved, model.uiState.value.status)
            assertFalse(model.uiState.value.busy)
            assertTrue(data.received.single().all { it == 0.toByte() })
        }
    }

    @Test
    fun documentPickerUsesTheFrozenFilteredExportAfterPause() = runTest {
        val data = Fixture()
        withModel(data) { model ->
            load(model)
            model.changeFilters(JournalFilter(text = "First"))
            model.applyFilters()
            model.changeExportOptions(JournalExportOptions(true, true))
            prepare(model)
            model.pause()
            assertNull(model.uiState.value.results)
            assertEquals("", model.uiState.value.filters.text)
            assertTrue(model.uiState.value.choosingDocument)
            // While the picker owns a frozen export, later controls cannot change its fields.
            val frozenFilters = model.uiState.value.filters
            model.changeExportOptions(JournalExportOptions())
            model.changeFilters(JournalFilter(text = "Second"))
            model.selectDatePreset(JournalDatePreset.MONTH)
            assertEquals(frozenFilters, model.uiState.value.filters)
            model.saveExport(DESTINATION)
            runCurrent()
            val document = String(data.saved.single().second, StandardCharsets.UTF_8)
            assertTrue(document.contains("Fixture First"))
            assertTrue(document.contains("00123456789"))
            assertFalse(document.contains("Fixture Second"))
            assertEquals(R.string.journal_export_saved, model.uiState.value.status)
            assertFalse(model.uiState.value.choosingDocument)
        }
    }

    @Test
    fun revokingPermissionBeforeThePickerReturnsBlocksTheSave() = runTest {
        val data = Fixture()
        withModel(data) { model ->
            load(model)
            prepare(model)
            data.access = false
            model.saveExport(DESTINATION)
            runCurrent()
            assertEquals(0, data.attempts)
            assertTrue(data.saved.isEmpty())
            assertNull(model.uiState.value.results)
            assertFalse(model.uiState.value.access)
            assertFalse(model.uiState.value.choosingDocument)
            assertEquals(R.string.journal_permission_needed, model.uiState.value.status)
        }
    }

    @Test
    fun cancelledPickerNeverWritesAndAnOldResultCannotRetry() = runTest {
        val data = Fixture()
        withModel(data) { model ->
            load(model)
            prepare(model)
            model.saveExport(null)
            runCurrent()
            assertEquals(R.string.journal_export_cancelled, model.uiState.value.status)
            assertFalse(model.uiState.value.choosingDocument)
            model.saveExport(DESTINATION)
            runCurrent()
            assertEquals(R.string.journal_export_expired, model.uiState.value.status)
            assertEquals(0, data.attempts)
        }
    }

    @Test
    fun aNewViewModelCannotRestoreAnExportFromADocumentResult() = runTest {
        val data = Fixture()
        withModel(data) { model ->
            load(model)
            prepare(model)
        }
        // A replacement screen/process receives no persisted raw calls or encoded document.
        withModel(data) { replacement ->
            replacement.resume()
            replacement.saveExport(DESTINATION)
            runCurrent()
            assertEquals(R.string.journal_export_expired, replacement.uiState.value.status)
            assertEquals(0, data.attempts)
            assertNull(replacement.uiState.value.results)
        }
    }

    @Test
    fun failedSaveNeverReportsSuccessAndDiscardsTheConsumedBytes() = runTest {
        val data = Fixture().apply { failSave = true }
        withModel(data) { model ->
            load(model)
            prepare(model)
            model.saveExport(DESTINATION)
            runCurrent()
            assertEquals(1, data.attempts)
            assertTrue(data.saved.isEmpty())
            assertEquals(R.string.journal_export_partial, model.uiState.value.status)
            assertFalse(model.uiState.value.busy)
            assertTrue(data.received.single().all { it == 0.toByte() })
        }
    }

    @Test
    fun failedReadLeavesNoExportableRows() = runTest {
        val data = Fixture { throw IOException("Synthetic provider failure") }
        withModel(data) { model ->
            model.refresh()
            runCurrent()
            assertFalse(model.uiState.value.busy)
            assertNull(model.uiState.value.results)
            assertFalse(model.uiState.value.canExport)
            assertEquals(R.string.journal_load_failed, model.uiState.value.status)
        }
    }

    @Test
    fun changingPageAfterRevocationClearsTheCachedHistory() = runTest {
        val calls =
            (0..CallJournal.PAGE_SIZE).map {
                CallRecord(
                    "fixture-namespace",
                    it.toString(),
                    1_700_000_000_000 - it * 1_000L,
                    0,
                    1,
                    "Fixture call",
                    null,
                    1,
                    null,
                )
            }
        val data = Fixture { JournalSnapshot(calls, snapshot.capturedAt, "UTC", false) }
        withModel(data) { model ->
            load(model)
            assertEquals(2, model.uiState.value.results?.pages)
            data.access = false
            model.changePage(newer = false)
            assertNull(model.uiState.value.results)
            assertFalse(model.uiState.value.access)
            assertFalse(model.uiState.value.canExport)
            assertEquals(R.string.journal_permission_needed, model.uiState.value.status)
        }
    }

    @Test
    fun applyingFiltersCannotUnlockAnExportDuringPreparationOrThePicker() = runTest {
        val data = Fixture()
        withModel(data) { model ->
            load(model)
            val opened = CompletableDeferred<String>()
            var secondPickerOpened = false
            model.prepareExport(JournalExportFormat.CSV) { opened.complete(it) }
            val preparingFilters = model.uiState.value.filters
            model.selectDatePreset(JournalDatePreset.YESTERDAY)
            assertEquals(preparingFilters, model.uiState.value.filters)
            model.applyFilters()
            assertTrue(model.uiState.value.busy)
            assertFalse(model.uiState.value.canExport)
            model.prepareExport(JournalExportFormat.CSV) { secondPickerOpened = true }
            opened.await()
            val choosing = model.uiState.value
            assertTrue(choosing.choosingDocument)
            model.applyFilters()
            assertEquals(choosing, model.uiState.value)
            assertFalse(model.uiState.value.canExport)
            model.prepareExport(JournalExportFormat.CSV) { secondPickerOpened = true }
            runCurrent()
            assertFalse(secondPickerOpened)
            assertEquals(0, data.attempts)
            model.saveExport(null)
        }
    }

    @Test
    fun aCancelledOldReadFailureCannotOverwriteNewResults() = runTest {
        val oldReadStarted = CompletableDeferred<Unit>()
        val failOldRead = CompletableDeferred<Unit>()
        var reads = 0
        val data = Fixture {
            reads++
            if (reads == 1) {
                oldReadStarted.complete(Unit)
                withContext(NonCancellable) {
                    failOldRead.await()
                    throw IOException("Synthetic late provider failure")
                }
            } else {
                snapshot
            }
        }
        withModel(data) { model ->
            try {
                model.refresh()
                oldReadStarted.await()
                model.pause()
                model.resume()
                model.refresh()
                runCurrent()
                assertEquals(2, data.reads)
                assertEquals(R.string.journal_loaded, model.uiState.value.status)
                val fresh = model.uiState.value
                failOldRead.complete(Unit)
                runCurrent()
                assertEquals(fresh, model.uiState.value)
                assertNotNull(model.uiState.value.results)
            } finally {
                failOldRead.complete(Unit)
                runCurrent()
            }
        }
    }

    @Test
    fun saveTimeSecurityFailureClearsHistoryAndWarnsAboutAPartialFile() = runTest {
        val data = Fixture()
        data.saveAction = { throw SecurityException("Synthetic access loss during save") }
        withModel(data) { model ->
            load(model)
            prepare(model)
            model.saveExport(DESTINATION)
            runCurrent()
            assertEquals(1, data.attempts)
            assertTrue(data.saved.isEmpty())
            assertNull(model.uiState.value.results)
            assertFalse(model.uiState.value.access)
            assertFalse(model.uiState.value.busy)
            assertEquals(R.string.journal_export_permission_partial, model.uiState.value.status)
            assertTrue(data.received.single().all { it == 0.toByte() })
        }
    }

    @Test
    fun cancelledOldWriteCannotClearTheBusyStateOfANewerRead() = runTest {
        val writeStarted = CompletableDeferred<Unit>()
        val finishOldWrite = CompletableDeferred<Unit>()
        val readStarted = CompletableDeferred<Unit>()
        val finishNewRead = CompletableDeferred<JournalSnapshot>()
        var reads = 0
        val data = Fixture {
            reads++
            if (reads == 1) {
                snapshot
            } else {
                readStarted.complete(Unit)
                finishNewRead.await()
            }
        }
        data.saveAction = {
            writeStarted.complete(Unit)
            withContext(NonCancellable) { finishOldWrite.await() }
        }
        withModel(data) { model ->
            try {
                load(model)
                prepare(model)
                model.saveExport(DESTINATION)
                writeStarted.await()
                data.access = false
                model.resume()
                assertEquals(
                    R.string.journal_export_permission_partial,
                    model.uiState.value.status,
                )
                data.access = true
                model.resume()
                model.refresh()
                runCurrent()
                assertTrue(readStarted.isCompleted)
                assertTrue(model.uiState.value.busy)
                assertEquals(R.string.journal_loading, model.uiState.value.status)
                finishOldWrite.complete(Unit)
                runCurrent()
                assertTrue(model.uiState.value.busy)
                assertEquals(R.string.journal_loading, model.uiState.value.status)
                assertNull(model.uiState.value.results)
                assertTrue(data.received.single().all { it == 0.toByte() })
                finishNewRead.complete(snapshot)
                runCurrent()
                assertFalse(model.uiState.value.busy)
                assertEquals(R.string.journal_loaded, model.uiState.value.status)
                assertNotNull(model.uiState.value.results)
            } finally {
                finishOldWrite.complete(Unit)
                finishNewRead.complete(snapshot)
                runCurrent()
            }
        }
    }

    @Test
    fun callDetailIsMemoryOnlyAndCannotAuthorizeAnExport() = runTest {
        val data = Fixture()
        withModel(data) { model ->
            load(model)
            val token = model.uiState.value.results!!.rows.first().annotationToken
            model.details.open("not-a-visible-token")
            assertNull(model.uiState.value.detail)
            model.details.open(token)
            val detail = requireNotNull(model.uiState.value.detail)
            assertEquals("Fixture First", detail.selected.label)
            assertEquals(0, detail.relatedCount)
            assertFalse(model.uiState.value.canExport)
            assertNotNull(model.annotationCall(token))
            model.details.close()
            assertNull(model.uiState.value.detail)
            assertTrue(model.uiState.value.canExport)
            model.details.open(token)
            model.pause()
            assertNull(model.uiState.value.detail)
            assertNull(model.uiState.value.results)
            assertNull(model.annotationCall(token))
            assertEquals(0, data.attempts)
        }
    }

    @Test
    fun callDetailRejectsDirtyFiltersAndClearsWhenAccessIsRevoked() = runTest {
        val data = Fixture()
        withModel(data) { model ->
            load(model)
            val token = model.uiState.value.results!!.rows.first().annotationToken
            model.changeFilters(JournalFilter(text = "First"))
            model.details.open(token)
            assertNull(model.uiState.value.detail)
            model.applyFilters()
            model.details.open(token)
            assertNotNull(model.uiState.value.detail)
            data.access = false
            model.resume()
            assertNull(model.uiState.value.detail)
            assertNull(model.uiState.value.results)
            assertFalse(model.uiState.value.canExport)
        }
    }

    private suspend fun prepare(model: CallJournalViewModel): String {
        val opened = CompletableDeferred<String>()
        model.prepareExport(JournalExportFormat.CSV) { opened.complete(it) }
        return opened.await()
    }

    private fun TestScope.load(model: CallJournalViewModel) {
        model.resume()
        model.refresh()
        runCurrent()
        assertNotNull(model.uiState.value.results)
        assertTrue(model.uiState.value.canExport)
    }

    private suspend fun TestScope.withModel(
        data: JournalDataSource,
        verify: suspend (CallJournalViewModel) -> Unit,
    ) {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        val factory = viewModelFactory { initializer { CallJournalViewModel(data) } }
        try {
            verify(ViewModelProvider.create(store, factory)[CallJournalViewModel::class])
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private class Fixture(
        private val load: suspend () -> JournalSnapshot = { snapshot },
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

    private companion object {
        const val DESTINATION = "content://fixture.documents/export.csv"
        val snapshot =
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
    }
}
