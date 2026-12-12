// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.MainThread
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.markobl.calllogsync.R
import java.io.IOException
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

internal interface PortableArchive<T : PortableAuthoredRecord> {
    val maxRecords: Int
    val encryptedFormat: AnnotationDocumentFormat
    val readable: Boolean

    suspend fun snapshot(): List<T>

    fun same(incoming: T, existing: T): Boolean

    fun encode(records: List<T>, exportedAt: Long): ByteArray

    fun decode(bytes: ByteArray): List<T>

    suspend fun restore(records: List<T>): PortableRestoreResult
}

/** One document, selection and cancellation lifecycle for both authored archive types. */
internal abstract class AuthoredPortabilityViewModel<T : PortableAuthoredRecord>(
    private val archive: PortableArchive<T>,
    private val documents: AnnotationDocuments,
) : ViewModel() {
    private val defaultFormat =
        if (archive.readable) AnnotationDocumentFormat.JSON else archive.encryptedFormat
    private val state = MutableStateFlow(PortableArchiveState<T>())
    val uiState = state.asStateFlow()
    private var operation: Job? = null
    private var generation = 0L
    private var picker: PortableDocumentRequest? = null
    private var pendingExport: ByteArray? = null
    private var pendingBackup: EncryptedAnnotationBackup? = null
    private var writing = false
    private var awaitingCleanup = false
    private var cancelledStatus: Int? = null

    @MainThread
    fun loadForExport() {
        if (blocked()) return
        state.value = PortableArchiveState()
        runWork(R.string.portable_load_failed) {
            val saved = archive.snapshot()
            currentCoroutineContext().ensureActive()
            val rows =
                saved.take(archive.maxRecords).map {
                    PortableArchiveRow(it, PortableDisposition.SAVED)
                }
            state.value =
                state.value.copy(
                    review =
                        PortableArchiveReview(
                            PortableReviewMode.EXPORT,
                            rows,
                            saved.size,
                            archive.maxRecords,
                        ),
                    status = R.string.portable_review_export,
                )
        }
    }

    @MainThread
    fun chooseImport(
        format: AnnotationDocumentFormat = defaultFormat,
        openDocument: () -> Unit,
    ) {
        if (blocked() || (format != defaultFormat && format != archive.encryptedFormat)) return
        picker = PortableDocumentRequest(PortableReviewMode.RESTORE, format)
        state.value =
            PortableArchiveState(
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
        val request = picker
        if (request?.mode != PortableReviewMode.RESTORE) {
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
            openImport(source, request.format)
        }
    }

    private suspend fun openImport(source: String, format: AnnotationDocumentFormat) {
        val bytes = documents.read(source, format)
        try {
            val kind = format.encryption
            if (kind == null) {
                reviewImport(withContext(Dispatchers.Default) { archive.decode(bytes) })
            } else {
                val backup =
                    withContext(Dispatchers.Default) {
                        EncryptedAnnotationBackup.parse(bytes, kind)
                    }
                currentCoroutineContext().ensureActive()
                pendingBackup = backup
                state.value =
                    state.value.copy(
                        passphraseFor = PortableReviewMode.RESTORE,
                        status = R.string.portable_unlock,
                    )
            }
        } finally {
            bytes.fill(0)
        }
    }

    private suspend fun reviewImport(records: List<T>) {
        val existing = archive.snapshot().associateBy { it.id }
        currentCoroutineContext().ensureActive()
        val rows = records.map { incoming ->
            val saved = existing[incoming.id]
            val disposition =
                when {
                    saved == null -> PortableDisposition.NEW
                    archive.same(incoming, saved) -> PortableDisposition.UNCHANGED
                    else -> PortableDisposition.CONFLICT
                }
            PortableArchiveRow(incoming, disposition, saved)
        }
        state.value =
            state.value.copy(
                review =
                    PortableArchiveReview(
                        PortableReviewMode.RESTORE,
                        rows,
                        rows.size,
                        archive.maxRecords,
                    ),
                status = R.string.portable_review_restore,
            )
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
    fun prepareExport(openReadableDocument: ((String) -> Unit)? = null) {
        val records = selectedRecords(PortableReviewMode.EXPORT) ?: return
        if (openReadableDocument == null) {
            state.value = state.value.copy(passphraseFor = PortableReviewMode.EXPORT)
        } else if (archive.readable) {
            createExport(records, passphrase = null, openReadableDocument)
        }
    }

    @MainThread
    fun submitPassphrase(passphrase: CharArray, openEncryptedDocument: (String) -> Unit) {
        val current = state.value
        val mode = current.passphraseFor
        if (current.busy || current.choosingDocument || mode == null) {
            passphrase.fill('\u0000')
            return
        }
        state.value = current.copy(passphraseFor = null)
        if (mode == PortableReviewMode.EXPORT) {
            val records = selectedRecords(PortableReviewMode.EXPORT)
            if (records != null) {
                createExport(records, passphrase, openEncryptedDocument)
            } else {
                passphrase.fill('\u0000')
            }
        } else {
            unlockBackup(passphrase)
        }
    }

    private fun unlockBackup(passphrase: CharArray) {
        val backup = pendingBackup
        pendingBackup = null
        if (backup == null) {
            passphrase.fill('\u0000')
            return
        }
        runWork(
            R.string.portable_unlock_failed,
            awaitCleanup = true,
            cleanup = { passphrase.fill('\u0000') },
        ) {
            val bundle =
                withContext(Dispatchers.Default) {
                    val plaintext = backup.decrypt(passphrase)
                    try {
                        archive.decode(plaintext)
                    } finally {
                        plaintext.fill(0)
                    }
                }
            reviewImport(bundle)
        }
    }

    private fun createExport(
        records: List<T>,
        passphrase: CharArray?,
        openDocument: (String) -> Unit,
    ) {
        val format =
            if (passphrase == null) {
                AnnotationDocumentFormat.JSON
            } else {
                archive.encryptedFormat
            }
        runWork(
            R.string.portable_export_failed,
            awaitCleanup = passphrase != null,
            cleanup = { passphrase?.fill('\u0000') },
        ) {
            var bytes: ByteArray? = null
            try {
                bytes =
                    withContext(Dispatchers.Default) {
                        encodeExport(records, passphrase)
                    }
                currentCoroutineContext().ensureActive()
                pendingExport = bytes
                bytes = null
                picker = PortableDocumentRequest(PortableReviewMode.EXPORT, format)
                state.value =
                    PortableArchiveState(
                        busy = true,
                        choosingDocument = true,
                        status =
                            if (format.encryption != null) {
                                R.string.portable_choose_encrypted_export
                            } else {
                                R.string.portable_choose_export
                            },
                    )
                openDocument(format.fileName)
            } finally {
                bytes?.fill(0)
            }
        }
    }

    private fun encodeExport(records: List<T>, passphrase: CharArray?): ByteArray {
        val plaintext = archive.encode(records, System.currentTimeMillis())
        if (passphrase == null) return plaintext
        return try {
            EncryptedAnnotationBackup.encrypt(
                plaintext,
                passphrase,
                checkNotNull(archive.encryptedFormat.encryption),
            )
        } finally {
            plaintext.fill(0)
        }
    }

    @MainThread
    fun saveExport(
        destination: String?,
        format: AnnotationDocumentFormat = defaultFormat,
    ) {
        if (
            picker != PortableDocumentRequest(PortableReviewMode.EXPORT, format) ||
                pendingExport == null
        ) {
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
        runWork(
            R.string.portable_export_partial,
            awaitCleanup = true,
            cleanup = { bytes.fill(0) },
        ) {
            documents.write(destination, bytes, format)
            currentCoroutineContext().ensureActive()
            state.value = state.value.copy(status = R.string.portable_export_saved)
        }
    }

    @MainThread
    fun restoreSelected() {
        val records = selectedRecords(PortableReviewMode.RESTORE) ?: return
        runWork(R.string.portable_restore_failed) {
            val result = archive.restore(records)
            currentCoroutineContext().ensureActive()
            state.value =
                PortableArchiveState(
                    busy = true,
                    restored = result,
                    status = R.string.portable_restored,
                )
        }
    }

    @MainThread
    fun cancel() {
        val finishedStatus =
            if (writing) R.string.portable_export_partial else R.string.portable_cancelled
        val active = operation?.takeUnless { it.isCompleted }
        discardPending()
        if (active == null || (!writing && !awaitingCleanup)) {
            generation++
            writing = false
            awaitingCleanup = false
            cancelledStatus = null
            active?.cancel()
            state.value = PortableArchiveState(status = finishedStatus)
        } else {
            // Keep new operations blocked until blocking writes close and secrets are zeroed.
            cancelledStatus = cancelledStatus ?: finishedStatus
            state.value = PortableArchiveState(busy = true, status = R.string.portable_working)
            active.cancel()
        }
    }

    @MainThread
    fun pause() {
        if (picker != null) {
            state.value = state.value.copy(review = null, selected = emptySet())
        } else {
            cancel()
        }
    }

    private fun blocked(): Boolean = !state.value.enabled

    private fun selectedRecords(mode: PortableReviewMode): List<T>? {
        if (!state.value.canProceed) return null
        val review = state.value.review ?: return null
        if (review.mode != mode) return null
        return review.rows
            .filter { it.selectable && it.record.id in state.value.selected }
            .map { it.record }
    }

    private fun runWork(
        @StringRes failure: Int,
        awaitCleanup: Boolean = false,
        cleanup: () -> Unit = {},
        work: suspend () -> Unit,
    ) {
        val ticket = ++generation
        awaitingCleanup = awaitCleanup
        cancelledStatus = null
        state.value =
            state.value.copy(busy = true, restored = null, status = R.string.portable_working)
        val job = viewModelScope.launch {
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
            }
        }
        operation = job
        // Completion is observable only after transient buffers are cleared, including when
        // cancellation happens before the coroutine body starts.
        job.invokeOnCompletion {
            cleanup()
            if (generation == ticket) {
                writing = false
                awaitingCleanup = false
                val status = cancelledStatus
                cancelledStatus = null
                state.value =
                    if (status != null) {
                        PortableArchiveState(status = status)
                    } else {
                        state.value.copy(busy = false)
                    }
            }
        }
    }

    private fun fail(@StringRes message: Int) {
        discardPending()
        state.value = state.value.copy(choosingDocument = false, status = message)
    }

    private fun discardPending() {
        picker = null
        pendingBackup = null
        pendingExport?.fill(0)
        pendingExport = null
    }

    override fun onCleared() {
        discardPending()
    }
}

private data class PortableDocumentRequest(
    val mode: PortableReviewMode,
    val format: AnnotationDocumentFormat,
)
