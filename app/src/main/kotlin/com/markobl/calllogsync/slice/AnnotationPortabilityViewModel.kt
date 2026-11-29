// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.MainThread
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.markobl.calllogsync.R
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException

@HiltViewModel
internal class AnnotationPortabilityViewModel
@Inject
constructor(
    private val repository: AnnotationRepository,
    private val documents: AnnotationDocuments,
) : ViewModel() {
    private val state = MutableStateFlow(AnnotationPortabilityState())
    val uiState = state.asStateFlow()
    private var operation: Job? = null
    private var generation = 0L
    private var picker: PortableReviewMode? = null
    private var pendingExport: ByteArray? = null
    private var writing = false

    @MainThread
    fun loadForExport() {
        if (blocked()) return
        state.value = AnnotationPortabilityState()
        runWork(R.string.portable_load_failed) {
            val saved = repository.snapshot()
            currentCoroutineContext().ensureActive()
            val rows =
                saved.take(AnnotationBundleCodec.MAX_RECORDS).map {
                    PortableAnnotationRow(
                        it.copy(tags = it.tags.toList(), reference = null),
                        PortableDisposition.SAVED,
                    )
                }
            state.value =
                state.value.copy(
                    review = PortableReview(PortableReviewMode.EXPORT, rows, saved.size),
                    status = R.string.portable_review_export,
                )
        }
    }

    @MainThread
    fun chooseImport(openDocument: () -> Unit) {
        if (blocked()) return
        picker = PortableReviewMode.RESTORE
        state.value =
            AnnotationPortabilityState(
                choosingDocument = true,
                status = R.string.portable_choose_import,
            )
        try {
            openDocument()
        } catch (_: RuntimeException) {
            fail(R.string.portable_import_failed)
        }
    }

    @MainThread
    fun readImport(source: String?) {
        if (picker != PortableReviewMode.RESTORE) {
            state.value = state.value.copy(status = R.string.portable_expired)
            return
        }
        picker = null
        state.value = state.value.copy(choosingDocument = false)
        if (source == null) {
            cancel()
            return
        }
        runWork(R.string.portable_import_failed) {
            val bytes = documents.read(source)
            val bundle =
                try {
                    withContext(Dispatchers.Default) { AnnotationBundleCodec.decode(bytes) }
                } finally {
                    bytes.fill(0)
                }
            val existing = repository.snapshot().associateBy { it.id }
            currentCoroutineContext().ensureActive()
            val rows =
                bundle.records.map { incoming ->
                    val saved = existing[incoming.id]
                    val disposition =
                        when {
                            saved == null -> PortableDisposition.NEW

                            AnnotationAuthoredContent.same(incoming, saved) ->
                                PortableDisposition.UNCHANGED

                            else -> PortableDisposition.CONFLICT
                        }
                    PortableAnnotationRow(incoming, disposition, saved)
                }
            state.value =
                state.value.copy(
                    review = PortableReview(PortableReviewMode.RESTORE, rows, rows.size),
                    status = R.string.portable_review_restore,
                )
        }
    }

    @MainThread
    fun changeSelection(ids: Set<String>, selected: Boolean) {
        if (blocked()) return
        val review = state.value.review ?: return
        val eligible =
            review.rows.filter { it.selectable && it.record.id in ids }.map { it.record.id }.toSet()
        state.value =
            state.value.copy(
                selected =
                    if (selected) {
                        state.value.selected + eligible
                    } else {
                        state.value.selected - eligible
                    },
            )
    }

    @MainThread
    fun prepareExport(openDocument: (String) -> Unit) {
        val records = selectedRecords(PortableReviewMode.EXPORT) ?: return
        runWork(R.string.portable_export_failed) {
            var bytes: ByteArray? = null
            try {
                bytes =
                    withContext(Dispatchers.Default) {
                        AnnotationBundleCodec.encode(records, System.currentTimeMillis())
                    }
                currentCoroutineContext().ensureActive()
                pendingExport = bytes
                bytes = null
                picker = PortableReviewMode.EXPORT
                state.value =
                    AnnotationPortabilityState(
                        choosingDocument = true,
                        status = R.string.portable_choose_export,
                    )
                openDocument(AnnotationBundleCodec.FILE_NAME)
            } finally {
                bytes?.fill(0)
            }
        }
    }

    @MainThread
    fun saveExport(destination: String?) {
        if (picker != PortableReviewMode.EXPORT || pendingExport == null) {
            state.value = state.value.copy(status = R.string.portable_expired)
            return
        }
        picker = null
        val bytes = checkNotNull(pendingExport)
        pendingExport = null
        state.value = state.value.copy(choosingDocument = false)
        if (destination == null) {
            bytes.fill(0)
            cancel()
            return
        }
        writing = true
        runWork(R.string.portable_export_partial) {
            try {
                documents.write(destination, bytes)
                currentCoroutineContext().ensureActive()
                state.value = state.value.copy(status = R.string.portable_export_saved)
            } finally {
                bytes.fill(0)
            }
        }
    }

    @MainThread
    fun restoreSelected() {
        val records = selectedRecords(PortableReviewMode.RESTORE) ?: return
        runWork(R.string.portable_restore_failed) {
            val result = repository.restore(records)
            currentCoroutineContext().ensureActive()
            state.value =
                AnnotationPortabilityState(restored = result, status = R.string.portable_restored)
        }
    }

    @MainThread
    fun cancel() {
        val partial = writing
        generation++
        operation?.cancel()
        discardPending()
        writing = false
        state.value =
            AnnotationPortabilityState(
                status =
                    if (partial) R.string.portable_export_partial else R.string.portable_cancelled,
            )
    }

    @MainThread
    fun pause() {
        if (picker != null) {
            state.value = state.value.copy(review = null, selected = emptySet())
        } else {
            cancel()
        }
    }

    private fun blocked(): Boolean = state.value.busy || state.value.choosingDocument

    private fun selectedRecords(mode: PortableReviewMode): List<AnnotationRecord>? {
        if (!state.value.canProceed) return null
        val review = state.value.review ?: return null
        if (review.mode != mode) return null
        return review.rows
            .filter { it.selectable && it.record.id in state.value.selected }
            .map { it.record }
    }

    private fun runWork(@StringRes failure: Int, work: suspend () -> Unit) {
        val ticket = ++generation
        state.value =
            state.value.copy(busy = true, restored = null, status = R.string.portable_working)
        operation = viewModelScope.launch {
            try {
                work()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                currentCoroutineContext().ensureActive()
                fail(failure)
            } catch (_: RuntimeException) {
                currentCoroutineContext().ensureActive()
                fail(failure)
            } catch (_: JSONException) {
                currentCoroutineContext().ensureActive()
                fail(failure)
            } finally {
                if (generation == ticket) {
                    writing = false
                    state.value = state.value.copy(busy = false)
                }
            }
        }
    }

    private fun fail(@StringRes message: Int) {
        discardPending()
        state.value = state.value.copy(busy = false, choosingDocument = false, status = message)
    }

    private fun discardPending() {
        picker = null
        pendingExport?.fill(0)
        pendingExport = null
    }

    override fun onCleared() {
        discardPending()
    }
}
