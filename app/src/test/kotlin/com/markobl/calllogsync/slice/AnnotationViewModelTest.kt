// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.markobl.calllogsync.R
import java.util.UUID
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
class AnnotationViewModelTest {
    @Test
    fun onlyExplicitSavePersistsAndCancelDiscardsDraft() = runTest {
        val store = Store()
        withModel(store) { model ->
            model.open()
            model.change("Discard", "tag", AnnotationOutcome.FOLLOW_UP)
            model.cancel()
            runCurrent()
            assertTrue(store.records.isEmpty())
            model.open()
            model.change("Keep", " Z \na", AnnotationOutcome.COMPLETED)
            model.save()
            runCurrent()
            val saved = store.records.values.single()
            assertEquals("Keep", saved.note)
            assertEquals(listOf("a", "Z"), saved.tags)
            assertEquals(AnnotationOutcome.COMPLETED, saved.outcome)
            assertNull(saved.reference)
            assertNull(model.uiState.value.editor)
        }
    }

    @Test
    fun cancelAfterPauseReloadsSavedAnnotationsWithoutWritingOrProviderAccess() = runTest {
        val store = Store()
        val saved = store.create(AnnotationDraft("Saved annotation"))
        val writes = store.writes
        listOf(saved.id, null).forEach { id ->
            withModel(store) { model ->
                model.search("Saved")
                runCurrent()
                assertEquals(listOf(saved), model.uiState.value.records)
                model.open(id)
                runCurrent()
                model.change("Discard this draft", "temporary", AnnotationOutcome.FOLLOW_UP)
                model.pause()
                model.refresh()
                runCurrent()
                assertTrue(model.uiState.value.records.isEmpty())
                assertEquals("Discard this draft", model.uiState.value.editor?.note)
                model.cancel()
                runCurrent()
                assertNull(model.uiState.value.editor)
                assertEquals(listOf(saved), model.uiState.value.records)
                assertEquals("", model.uiState.value.query)
                assertEquals(R.string.annotations_cancelled, model.uiState.value.status)
                assertFalse(model.uiState.value.busy)
                assertEquals(listOf(saved), store.records.values.toList())
                assertEquals(writes, store.writes)
            }
        }
    }

    @Test
    fun conflictingEditPreservesTheDraftAndCannotOverwrite() = runTest {
        val store = Store()
        val original = store.create(AnnotationDraft("Original"))
        withModel(store) { model ->
            model.open(original.id)
            runCurrent()
            model.change("My draft", "review", AnnotationOutcome.FOLLOW_UP)
            store.update(original.id, original.revision, AnnotationDraft("Other editor"))
            model.save()
            runCurrent()
            assertEquals("Other editor", store.get(original.id)?.note)
            assertEquals("My draft", model.uiState.value.editor?.note)
            assertEquals(R.string.annotations_conflict, model.uiState.value.status)
        }
    }

    @Test
    fun changedSourceNeedsAnExplicitUnlinkedChoiceBeforeSaving() = runTest {
        val store = Store()
        withModel(store, AnnotationCallVerifier { false }) { model ->
            model.open(call = call())
            model.change("Draft", "", AnnotationOutcome.NONE)
            model.save()
            runCurrent()
            assertTrue(store.records.isEmpty())
            assertTrue(requireNotNull(model.uiState.value.editor).needsUnlinkedReview)
            model.save()
            runCurrent()
            assertTrue(store.records.isEmpty())
            model.detachSource()
            model.save()
            runCurrent()
            assertNull(store.records.values.single().reference)
        }
    }

    @Test
    fun unavailableAccessIsDistinguishedFromAChangedSourceAndRetainsDraft() = runTest {
        val store = Store()
        val denied = AnnotationCallVerifier { throw SecurityException("Synthetic denial") }
        withModel(store, denied) { model ->
            model.open(call = call())
            model.change("Keep this draft", "", AnnotationOutcome.NONE)
            model.save()
            runCurrent()
            assertTrue(store.records.isEmpty())
            assertEquals(R.string.annotations_source_inaccessible, model.uiState.value.status)
            assertEquals("Keep this draft", model.uiState.value.editor?.note)
            assertTrue(requireNotNull(model.uiState.value.editor).needsUnlinkedReview)
        }
    }

    @Test
    fun pauseDuringVerificationCannotPersistAStaleHistoricalReference() = runTest {
        val verified = CompletableDeferred<Boolean>()
        val store = Store()
        withModel(
            store,
            AnnotationCallVerifier { withContext(NonCancellable) { verified.await() } },
        ) { model ->
            model.open(call = call())
            model.change("Draft", "", AnnotationOutcome.NONE)
            model.save()
            runCurrent()
            model.pause()
            verified.complete(true)
            runCurrent()
            assertTrue(store.records.isEmpty())
            assertEquals("Draft", model.uiState.value.editor?.note)
            assertTrue(requireNotNull(model.uiState.value.editor).needsUnlinkedReview)
            assertFalse(model.uiState.value.busy)
        }
    }

    @Test
    fun pausedReadCannotRestoreListOrSearch() = runTest {
        val result = CompletableDeferred<AnnotationPage>()
        val store = Store()
        val record = store.create(AnnotationDraft("Private"))
        store.readPage = { withContext(NonCancellable) { result.await() } }
        withModel(store) { model ->
            model.search("Private")
            runCurrent()
            model.pause()
            result.complete(AnnotationPage(listOf(record), null))
            runCurrent()
            assertTrue(model.uiState.value.records.isEmpty())
            assertEquals("", model.uiState.value.query)
            assertFalse(model.uiState.value.busy)
        }
    }

    @Test
    fun aNewSearchSupersedesAProviderThatIgnoresCancellation() = runTest {
        val old = CompletableDeferred<AnnotationPage>()
        val store = Store()
        val first = store.create(AnnotationDraft("First"))
        val second = store.create(AnnotationDraft("Second"))
        store.readPage = { query ->
            if (query == "First") {
                withContext(NonCancellable) { old.await() }
            } else {
                AnnotationPage(listOf(second), null)
            }
        }
        withModel(store) { model ->
            model.search("First")
            runCurrent()
            model.search("Second")
            runCurrent()
            old.complete(AnnotationPage(listOf(first), null))
            runCurrent()
            assertEquals("Second", model.uiState.value.query)
            assertEquals(listOf(second), model.uiState.value.records)
            assertFalse(model.uiState.value.busy)
        }
    }

    @Test
    fun deletionRequiresConfirmationAndTheReviewedRevision() = runTest {
        val store = Store()
        val original = store.create(AnnotationDraft("Original"))
        withModel(store) { model ->
            model.open(original.id)
            runCurrent()
            model.delete(true)
            runCurrent()
            assertNotNull(store.get(original.id))
            model.delete()
            store.update(original.id, original.revision, AnnotationDraft("Changed"))
            model.delete(true)
            runCurrent()
            assertEquals("Changed", store.get(original.id)?.note)
            assertEquals(R.string.annotations_conflict, model.uiState.value.status)
            assertFalse(requireNotNull(model.uiState.value.editor).confirmingDelete)
        }
    }

    @Test
    fun historicalEditsRemainAvailableWithoutConsultingTheProvider() = runTest {
        val store = Store()
        val original =
            store.create(AnnotationDraft("Original"), HistoricalCallReference.capture(call(), 1))
        withModel(
            store,
            AnnotationCallVerifier { error("Saved annotation needs no provider access") },
        ) { model ->
            model.open(original.id)
            runCurrent()
            model.pause()
            model.change("Edited offline", "", AnnotationOutcome.NO_ACTION)
            model.save()
            runCurrent()
            assertEquals(original.reference, store.get(original.id)?.reference)
            assertEquals("Edited offline", store.get(original.id)?.note)
        }
    }

    private suspend fun TestScope.withModel(
        store: Store,
        verifier: AnnotationCallVerifier = AnnotationCallVerifier { error("No source selection") },
        block: suspend TestScope.(AnnotationViewModel) -> Unit,
    ) {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModels = ViewModelStore()
        try {
            val factory = viewModelFactory { initializer { AnnotationViewModel(store, verifier) } }
            block(ViewModelProvider.create(viewModels, factory)[AnnotationViewModel::class])
        } finally {
            viewModels.clear()
            Dispatchers.resetMain()
        }
    }

    private fun call() = CallRecord("synthetic", "1", 1, 60, 1, null, null, 1, null)

    private class Store : AnnotationRepository {
        val records = linkedMapOf<String, AnnotationRecord>()
        var readPage: (suspend (String) -> AnnotationPage)? = null
        var writes = 0

        override suspend fun snapshot(): List<AnnotationRecord> = records.values.toList()

        override suspend fun page(query: String, before: AnnotationCursor?): AnnotationPage =
            readPage?.invoke(query)
                ?: AnnotationPage(
                    records.values.filter { AnnotationContract.matches(it, query) },
                    null,
                )

        override suspend fun get(id: String): AnnotationRecord? = records[id]

        override suspend fun create(
            draft: AnnotationDraft,
            reference: HistoricalCallReference?,
        ): AnnotationRecord =
            AnnotationRecord(
                    UUID.randomUUID().toString(),
                    0,
                    1,
                    1,
                    draft.note,
                    draft.tags,
                    draft.outcome,
                    reference,
                )
                .also {
                    records[it.id] = it
                    writes++
                }

        override suspend fun update(
            id: String,
            expectedRevision: Long,
            draft: AnnotationDraft,
        ): AnnotationRecord? {
            val old = records[id] ?: return null
            if (old.revision != expectedRevision) return null
            return old.copy(
                    revision = old.revision + 1,
                    note = draft.note,
                    tags = draft.tags,
                    outcome = draft.outcome,
                )
                .also {
                    records[id] = it
                    writes++
                }
        }

        override suspend fun delete(id: String, expectedRevision: Long): Boolean {
            if (records[id]?.revision != expectedRevision) return false
            writes++
            return records.remove(id) != null
        }

        override suspend fun restore(records: List<AnnotationRecord>): AnnotationRestoreResult =
            error("Editor does not restore files")
    }
}
