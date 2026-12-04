// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import com.markobl.calllogsync.R
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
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
    fun workingHoursChangeOnlyTheSummaryOfAppliedCalls() = runTest {
        val data = JournalTestFixture()
        withJournalModel(data) { model ->
            loadJournal(model)
            val initial = requireNotNull(model.uiState.value.results)
            val hours =
                JournalWorkingHours(
                    setOf(DayOfWeek.TUESDAY),
                    LocalTime.of(21, 50),
                    LocalTime.of(22, 10),
                )

            model.setWorkingHours(hours)
            val configured = requireNotNull(model.uiState.value.results)
            assertEquals(initial.rows, configured.rows)
            assertEquals(initial.summary.seconds, configured.summary.seconds)
            assertEquals("UTC", configured.summary.workingHours?.timezone)
            assertEquals(1, configured.summary.workingHours?.outsideCount)
            assertEquals(2, configured.summary.workingHours?.selectedCount)
            assertTrue(model.uiState.value.canExport)

            model.changeFilters(JournalFilter(text = "First"))
            model.setWorkingHours(null)
            assertEquals(hours, model.uiState.value.workingHours)
            model.applyFilters()
            val filtered = model.uiState.value.results?.summary?.workingHours
            assertEquals(1, filtered?.outsideCount)
            assertEquals(1, filtered?.selectedCount)
            model.setWorkingHours(null)
            assertNull(model.uiState.value.results?.summary?.workingHours)
            assertEquals(1, data.reads)
            assertEquals(0, data.attempts)
        }
    }

    @Test
    fun staleReadCannotRestoreResultsAfterPermissionRevocation() = runTest {
        val started = CompletableDeferred<Unit>()
        val result = CompletableDeferred<JournalSnapshot>()
        val data = JournalTestFixture {
            started.complete(Unit)
            // A provider read may finish after the caller has cancelled its request.
            withContext(NonCancellable) { result.await() }
        }
        withJournalModel(data) { model ->
            model.refresh()
            started.await()
            data.access = false
            model.resume()
            result.complete(journalTestSnapshot)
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
        val data = JournalTestFixture()
        withJournalModel(data) { model ->
            loadJournal(model)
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
        val data = JournalTestFixture()
        withJournalModel(data) { model ->
            model.selectDatePreset(JournalDatePreset.TODAY)
            assertNull(model.uiState.value.dateReference)
            assertEquals(JournalFilter(), model.uiState.value.filters)
            loadJournal(model)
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
        withJournalModel(JournalTestFixture { current }) { model ->
            loadJournal(model)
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
        val data = JournalTestFixture().apply { access = false }
        withJournalModel(data) { model ->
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
        val data = JournalTestFixture()
        withJournalModel(data) { model ->
            loadJournal(model)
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
        val data = JournalTestFixture()
        withJournalModel(data) { model ->
            loadJournal(model)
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
        val data = JournalTestFixture()
        withJournalModel(data) { model ->
            loadJournal(model)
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
        val data = JournalTestFixture()
        withJournalModel(data) { model ->
            loadJournal(model)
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
        val data = JournalTestFixture()
        withJournalModel(data) { model ->
            loadJournal(model)
            prepare(model)
        }
        // A replacement screen/process receives no persisted raw calls or encoded document.
        withJournalModel(data) { replacement ->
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
        val data = JournalTestFixture().apply { failSave = true }
        withJournalModel(data) { model ->
            loadJournal(model)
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
        val data = JournalTestFixture { throw IOException("Synthetic provider failure") }
        withJournalModel(data) { model ->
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
        val data = JournalTestFixture {
            JournalSnapshot(calls, journalTestSnapshot.capturedAt, "UTC", false)
        }
        withJournalModel(data) { model ->
            loadJournal(model)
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
        val data = JournalTestFixture()
        withJournalModel(data) { model ->
            loadJournal(model)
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
        val data = JournalTestFixture {
            reads++
            if (reads == 1) {
                oldReadStarted.complete(Unit)
                withContext(NonCancellable) {
                    failOldRead.await()
                    throw IOException("Synthetic late provider failure")
                }
            } else {
                journalTestSnapshot
            }
        }
        withJournalModel(data) { model ->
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
        val data = JournalTestFixture()
        data.saveAction = { throw SecurityException("Synthetic access loss during save") }
        withJournalModel(data) { model ->
            loadJournal(model)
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
        val data = JournalTestFixture {
            reads++
            if (reads == 1) {
                journalTestSnapshot
            } else {
                readStarted.complete(Unit)
                finishNewRead.await()
            }
        }
        data.saveAction = {
            writeStarted.complete(Unit)
            withContext(NonCancellable) { finishOldWrite.await() }
        }
        withJournalModel(data) { model ->
            try {
                loadJournal(model)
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
                finishNewRead.complete(journalTestSnapshot)
                runCurrent()
                assertFalse(model.uiState.value.busy)
                assertEquals(R.string.journal_loaded, model.uiState.value.status)
                assertNotNull(model.uiState.value.results)
            } finally {
                finishOldWrite.complete(Unit)
                finishNewRead.complete(journalTestSnapshot)
                runCurrent()
            }
        }
    }

    @Test
    fun callDetailIsMemoryOnlyAndCannotAuthorizeAnExport() = runTest {
        val data = JournalTestFixture()
        withJournalModel(data) { model ->
            loadJournal(model)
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
        val data = JournalTestFixture()
        withJournalModel(data) { model ->
            loadJournal(model)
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

    private companion object {
        const val DESTINATION = "content://fixture.documents/export.csv"
    }
}
