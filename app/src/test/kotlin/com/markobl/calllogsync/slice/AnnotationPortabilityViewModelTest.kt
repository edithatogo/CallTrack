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
import org.json.JSONObject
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
class AnnotationPortabilityViewModelTest {
    @Test
    fun openingAndReviewNeverReadDocumentsOrSelectOrRestoreAutomatically() = runTest {
        val repository = Repository(listOf(first))
        val documents = Documents()
        withModel(repository, documents) { model ->
            assertEquals(0, repository.reads)
            assertEquals(0, documents.reads)
            load(model)
            assertTrue(model.uiState.value.selected.isEmpty())
            assertFalse(model.uiState.value.canProceed)
            model.prepareExport { error("No annotation was selected") }
            model.restoreSelected()
            runCurrent()
            assertEquals(0, documents.writes)
            assertEquals(0, repository.restores)
        }
    }

    @Test
    fun selectingEncryptedImportRejectsReadableJsonWithoutPreviewOrRestore() = runTest {
        val repository = Repository()
        val documents = Documents()
        withModel(repository, documents) { model ->
            model.chooseImport(AnnotationDocumentFormat.ENCRYPTED) {}
            model.readImport(DESTINATION)
            idle(model)
            assertEquals(AnnotationDocumentFormat.ENCRYPTED, documents.readFormat)
            assertEquals(R.string.portable_import_failed, model.uiState.value.status)
            assertNull(model.uiState.value.passphraseFor)
            assertNull(model.uiState.value.review)
            assertEquals(0, repository.reads)
            assertEquals(0, repository.restores)
            assertTrue(checkNotNull(documents.readBuffer).all { it == 0.toByte() })
        }
    }

    @Test
    fun failedUnlockClearsThePassphraseBeforePublishingCompletion() = runTest {
        val fixture =
            checkNotNull(javaClass.getResourceAsStream("/synthetic-jwe-v1.json"))
                .bufferedReader()
                .use { JSONObject(it.readText()) }
        val documents = Documents().apply { input = fixture.getString("compact_jwe").toByteArray() }
        val repository = Repository()
        val wrong = "Synthetic incorrect backup words".toCharArray()
        withModel(repository, documents) { model ->
            model.chooseImport(AnnotationDocumentFormat.ENCRYPTED) {}
            model.readImport(DESTINATION)
            idle(model)
            assertEquals(PortableReviewMode.RESTORE, model.uiState.value.passphraseFor)
            val clearedAtCompletion =
                async(UnconfinedTestDispatcher(testScheduler)) {
                    model.uiState.first { !it.busy && it.status == R.string.portable_unlock_failed }
                    wrong.all { it == '\u0000' }
                }
            model.submitPassphrase(wrong) { error("Could not open a write picker from restore") }
            assertTrue(clearedAtCompletion.await())
            assertNull(model.uiState.value.review)
            assertEquals(0, repository.restores)
        }
    }

    @Test
    fun cancelledEncryptionWipesThePassphraseBeforeAQueuedJobCanOpenThePicker() = runTest {
        val repository = Repository(listOf(first))
        val documents = Documents()
        val secret = "Synthetic test passphrase words".toCharArray()
        withModel(repository, documents) { model ->
            load(model)
            model.changeSelection(setOf(first.id), true)
            model.prepareExport()
            assertEquals(PortableReviewMode.EXPORT, model.uiState.value.passphraseFor)
            model.submitPassphrase(secret) {
                error("A cancelled job cannot open a document picker")
            }
            model.pause()
            runCurrent()
            assertTrue(secret.all { it == '\u0000' })
            assertNull(model.uiState.value.passphraseFor)
            assertFalse(model.uiState.value.choosingDocument)
            assertEquals(0, documents.writes)
            assertEquals(0, repository.restores)
        }
    }

    @Test
    fun explicitExportUsesTheReviewedRevisionAcrossTheSystemPickerPause() = runTest {
        val repository = Repository(listOf(first, second))
        val documents = Documents()
        withModel(repository, documents) { model ->
            load(model)
            model.changeSelection(setOf(first.id), true)
            repository.saved[first.id] = first.copy(note = "Edited after review", revision = 4)
            prepare(model)
            model.pause()
            assertNull(model.uiState.value.review)
            model.saveExport(DESTINATION)
            idle(model)
            val result = AnnotationBundleCodec.decode(documents.saved.single())
            assertEquals(first.note, result.records.single().note)
            assertEquals(first.revision, result.records.single().revision)
            assertEquals(R.string.portable_export_saved, model.uiState.value.status)
            assertTrue(checkNotNull(documents.received).all { it == 0.toByte() })
        }
    }

    @Test
    fun importPreviewShowsConflictsAndOnlyExplicitlySelectedNewContentCanRestore() = runTest {
        val incoming = listOf(first, second, third)
        val existingThird = third.copy(note = "Keep this existing note")
        val repository = Repository(listOf(second, existingThird))
        val documents = Documents(incoming)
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
            model.changeSelection(incoming.map { it.id }.toSet(), true)
            assertEquals(setOf(first.id), model.uiState.value.selected)
            model.restoreSelected()
            idle(model)
            assertEquals(first, repository.saved[first.id])
            assertEquals(existingThird, repository.saved[third.id])
            assertEquals(1, model.uiState.value.restored?.imported)
            assertNull(model.uiState.value.review)
            assertTrue(checkNotNull(documents.readBuffer).all { it == 0.toByte() })
        }
    }

    @Test
    fun aNewConflictAfterPreviewKeepsTheExistingRevision() = runTest {
        val repository = Repository()
        val documents = Documents()
        withModel(repository, documents) { model ->
            preview(model)
            model.changeSelection(setOf(first.id), true)
            val concurrent = first.copy(note = "Concurrent authored content", revision = 4)
            repository.saved[first.id] = concurrent
            model.restoreSelected()
            idle(model)
            assertEquals(concurrent, repository.saved[first.id])
            assertEquals(AnnotationRestoreResult(0, 0, 1), model.uiState.value.restored)
        }
    }

    @Test
    fun cancelledOrExpiredDocumentCallbacksCannotReadWriteOrRestore() = runTest {
        val repository = Repository(listOf(first))
        val documents = Documents()
        withModel(repository, documents) { model ->
            model.readImport(DESTINATION)
            model.saveExport(DESTINATION)
            assertEquals(R.string.portable_expired, model.uiState.value.status)
            model.chooseImport {}
            model.pause()
            model.readImport(null)
            assertEquals(R.string.portable_cancelled, model.uiState.value.status)
            load(model)
            model.changeSelection(setOf(first.id), true)
            prepare(model)
            model.saveExport(null)
            assertEquals(R.string.portable_cancelled, model.uiState.value.status)
            assertEquals(0, documents.reads)
            assertEquals(0, documents.writes)
            assertEquals(0, repository.restores)
        }
    }

    @Test
    fun malformedFilesClearInputBytesAndCannotProduceARestorePreview() = runTest {
        val repository = Repository()
        val documents = Documents().apply { input = byteArrayOf('{'.code.toByte()) }
        withModel(repository, documents) { model ->
            preview(model, expectReview = false)
            assertNull(model.uiState.value.review)
            assertEquals(R.string.portable_import_failed, model.uiState.value.status)
            assertEquals(0, repository.restores)
            assertEquals(0, repository.reads)
            assertTrue(checkNotNull(documents.readBuffer).all { it == 0.toByte() })
        }
    }

    @Test
    fun cancelledOldReadCannotRestoreSensitiveContentOverANewPreview() = runTest {
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val documents =
            Documents().apply {
                readAction = {
                    started.complete(Unit)
                    withContext(NonCancellable) { finish.await() }
                    throw IOException("Synthetic late provider failure")
                }
            }
        val repository = Repository()
        withModel(repository, documents) { model ->
            try {
                model.chooseImport {}
                model.readImport(DESTINATION)
                started.await()
                model.pause()
                documents.readAction = {}
                documents.input = AnnotationBundleCodec.encode(listOf(second), 300)
                preview(model)
                finish.complete(Unit)
                runCurrent()
                assertEquals(second.id, model.uiState.value.review?.rows?.single()?.record?.id)
                assertEquals(R.string.portable_review_restore, model.uiState.value.status)
            } finally {
                finish.complete(Unit)
                runCurrent()
            }
        }
    }

    @Test
    fun failedWritesWarnAboutPartialDocumentsAndEraseTheFrozenBuffer() = runTest {
        val repository = Repository(listOf(first))
        val documents = Documents().apply { failWrite = true }
        withModel(repository, documents) { model ->
            load(model)
            model.changeSelection(setOf(first.id), true)
            prepare(model)
            model.saveExport(DESTINATION)
            idle(model)
            assertEquals(R.string.portable_export_partial, model.uiState.value.status)
            assertTrue(documents.saved.isEmpty())
            assertTrue(checkNotNull(documents.received).all { it == 0.toByte() })
        }
    }

    @Test
    fun restoreFailureKeepsReviewForAnExplicitRetryAndNeverReplaysItAutomatically() = runTest {
        val repository = Repository().apply { failRestore = true }
        val documents = Documents()
        withModel(repository, documents) { model ->
            preview(model)
            model.changeSelection(setOf(first.id), true)
            model.restoreSelected()
            idle(model)
            assertEquals(R.string.portable_restore_failed, model.uiState.value.status)
            assertNotNull(model.uiState.value.review)
            assertTrue(repository.saved.isEmpty())
            assertEquals(1, repository.restores)
            model.pause()
            runCurrent()
            assertNull(model.uiState.value.review)
            assertEquals(1, repository.restores)
        }
    }

    @Test
    fun cancellingAnActiveWriteKeepsBusyUntilTheWriterClosesAndClearsBytes() = runTest {
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val repository = Repository(listOf(first))
        val documents =
            Documents().apply {
                writeAction = {
                    started.complete(Unit)
                    withContext(NonCancellable) { finish.await() }
                }
            }
        withModel(repository, documents) { model ->
            try {
                load(model)
                model.changeSelection(setOf(first.id), true)
                prepare(model)
                model.saveExport(DESTINATION)
                started.await()
                val received = checkNotNull(documents.received)
                model.cancel()
                assertTrue(model.uiState.value.busy)
                assertFalse(model.uiState.value.enabled)
                val readsBefore = repository.reads
                model.loadForExport()
                runCurrent()
                assertEquals(readsBefore, repository.reads)
                val clearedAtIdle =
                    async(UnconfinedTestDispatcher(testScheduler)) {
                        model.uiState.first { !it.busy }
                        received.all { it == 0.toByte() }
                    }
                finish.complete(Unit)
                assertTrue(clearedAtIdle.await())
                assertEquals(R.string.portable_export_partial, model.uiState.value.status)
            } finally {
                finish.complete(Unit)
                runCurrent()
            }
        }
    }

    @Test
    fun cancellingAnActiveUnlockKeepsBusyAndClearsThePassphraseBeforeIdle() = runTest {
        val fixture =
            checkNotNull(javaClass.getResourceAsStream("/synthetic-jwe-v1.json"))
                .bufferedReader()
                .use { JSONObject(it.readText()) }
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val documents = Documents().apply { input = fixture.getString("compact_jwe").toByteArray() }
        val repository =
            Repository().apply {
                snapshotAction = {
                    started.complete(Unit)
                    withContext(NonCancellable) { finish.await() }
                }
            }
        val secret = fixture.getString("password").toCharArray()
        withModel(repository, documents) { model ->
            try {
                model.chooseImport(AnnotationDocumentFormat.ENCRYPTED) {}
                model.readImport(DESTINATION)
                idle(model)
                model.submitPassphrase(secret) { error("Restore cannot open a write picker") }
                started.await()
                model.cancel()
                assertTrue(model.uiState.value.busy)
                val clearedAtIdle =
                    async(UnconfinedTestDispatcher(testScheduler)) {
                        model.uiState.first { !it.busy }
                        secret.all { it == '\u0000' }
                    }
                finish.complete(Unit)
                assertTrue(clearedAtIdle.await())
                assertNull(model.uiState.value.review)
                assertEquals(R.string.portable_cancelled, model.uiState.value.status)
            } finally {
                finish.complete(Unit)
                runCurrent()
            }
        }
    }

    private suspend fun load(model: AnnotationPortabilityViewModel) {
        model.loadForExport()
        idle(model)
        assertNotNull(model.uiState.value.review)
    }

    private suspend fun preview(
        model: AnnotationPortabilityViewModel,
        expectReview: Boolean = true,
    ) {
        model.chooseImport {}
        model.readImport(DESTINATION)
        idle(model)
        if (expectReview) assertNotNull(model.uiState.value.review)
    }

    private suspend fun idle(model: AnnotationPortabilityViewModel) {
        model.uiState.first { !it.busy }
    }

    private suspend fun prepare(model: AnnotationPortabilityViewModel) {
        val opened = CompletableDeferred<String>()
        model.prepareExport { opened.complete(it) }
        assertEquals(AnnotationBundleCodec.FILE_NAME, opened.await())
    }

    private suspend fun TestScope.withModel(
        repository: Repository,
        documents: Documents,
        verify: suspend (AnnotationPortabilityViewModel) -> Unit,
    ) {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        val factory = viewModelFactory {
            initializer { AnnotationPortabilityViewModel(repository, documents) }
        }
        try {
            verify(ViewModelProvider.create(store, factory)[AnnotationPortabilityViewModel::class])
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private class Documents(records: List<AnnotationRecord> = listOf(first)) : AnnotationDocuments {
        var input = AnnotationBundleCodec.encode(records, 300)
        var reads = 0
        var writes = 0
        var failWrite = false
        var readAction: suspend () -> Unit = {}
        var writeAction: suspend () -> Unit = {}
        var readFormat: AnnotationDocumentFormat? = null
        var readBuffer: ByteArray? = null
        var received: ByteArray? = null
        val saved = mutableListOf<ByteArray>()

        override suspend fun read(source: String, format: AnnotationDocumentFormat): ByteArray {
            reads++
            readFormat = format
            readAction()
            return input.copyOf().also { readBuffer = it }
        }

        override suspend fun write(
            destination: String,
            bytes: ByteArray,
            format: AnnotationDocumentFormat,
        ) {
            writes++
            received = bytes
            writeAction()
            if (failWrite) throw IOException("Synthetic write failure")
            saved.add(bytes.copyOf())
        }
    }

    private class Repository(records: List<AnnotationRecord> = emptyList()) : AnnotationRepository {
        val saved = records.associateBy { it.id }.toMutableMap()
        var reads = 0
        var restores = 0
        var failRestore = false
        var snapshotAction: suspend () -> Unit = {}

        override suspend fun snapshot(): List<AnnotationRecord> {
            reads++
            snapshotAction()
            return saved.values.toList()
        }

        override suspend fun get(id: String): AnnotationRecord? = saved[id]

        override suspend fun page(query: String, before: AnnotationCursor?): AnnotationPage =
            error("Portability reviews a frozen snapshot")

        override suspend fun create(
            draft: AnnotationDraft,
            reference: HistoricalCallReference?,
        ): AnnotationRecord = error("Portability never creates a new authored identity")

        override suspend fun update(
            id: String,
            expectedRevision: Long,
            draft: AnnotationDraft,
        ): AnnotationRecord? = error("Portability never edits existing content")

        override suspend fun delete(id: String, expectedRevision: Long): Boolean =
            error("Portability never deletes saved annotations")

        override suspend fun restore(records: List<AnnotationRecord>): AnnotationRestoreResult {
            restores++
            if (failRestore) throw IOException("Synthetic transaction failure")
            var imported = 0
            var unchanged = 0
            var conflicts = 0
            for (record in records) {
                val existing = saved[record.id]
                when {
                    existing == null -> {
                        saved[record.id] = record.copy(reference = null)
                        imported++
                    }

                    AnnotationAuthoredContent.same(existing, record) -> unchanged++

                    else -> conflicts++
                }
            }
            return AnnotationRestoreResult(imported, unchanged, conflicts)
        }
    }

    private companion object {
        const val DESTINATION = "content://fixture.documents/annotations.json"
        val first =
            AnnotationRecord(
                "00000000-0000-4000-8000-000000000001",
                3,
                100,
                200,
                "First fixture note",
                listOf("Work"),
                AnnotationOutcome.FOLLOW_UP,
            )
        val second =
            first.copy(id = "00000000-0000-4000-8000-000000000002", note = "Second fixture note")
        val third =
            first.copy(id = "00000000-0000-4000-8000-000000000003", note = "Third fixture note")
    }
}
