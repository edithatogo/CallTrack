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

/** Saved preferences and installed-source review. */
@HiltViewModel
internal class PortableSettingsViewModel
@Inject
constructor(
    private val repository: PortableSettingsRepository,
    private val documents: PortableSettingsDocuments,
    private val sourceCatalog: PortableSourceCatalog,
) : ViewModel() {
    private val state = MutableStateFlow(PortableSettingsState())
    val uiState = state.asStateFlow()
    private var operation: Job? = null
    private var generation = 0L
    private var picker: PortableReviewMode? = null
    private var pendingExport: ByteArray? = null
    private var writing = false

    @MainThread
    fun loadForExport() {
        if (!state.value.enabled) return
        state.value = PortableSettingsState()
        runWork(R.string.settings_portable_load_failed) {
            val saved = repository.snapshot()
            currentCoroutineContext().ensureActive()
            state.value =
                state.value.copy(
                    review =
                        PortableSettingsReview(
                            PortableReviewMode.EXPORT,
                            saved.map { PortableSettingsRow(it, PortableDisposition.SAVED) },
                        ),
                    status = R.string.settings_portable_review_export,
                )
        }
    }

    @MainThread
    fun chooseImport(openDocument: () -> Unit) {
        if (!state.value.enabled) return
        picker = PortableReviewMode.RESTORE
        state.value =
            PortableSettingsState(
                choosingDocument = true,
                status = R.string.settings_portable_choose_import,
            )
        try {
            openDocument()
        } catch (_: RuntimeException) {
            fail(R.string.settings_portable_import_failed)
        }
    }

    @MainThread
    fun readImport(source: String?) {
        if (picker != PortableReviewMode.RESTORE) {
            state.value = state.value.copy(status = R.string.settings_portable_expired)
            return
        }
        picker = null
        state.value = state.value.copy(choosingDocument = false)
        if (source == null) {
            cancel()
            return
        }
        runWork(R.string.settings_portable_import_failed) {
            val bytes = documents.read(source)
            try {
                val bundle =
                    withContext(Dispatchers.Default) { PortableSettingsCodec.decode(bytes) }
                val saved = repository.snapshot().associateBy { it.slot }
                val apps = installedAppTargets(bundle.presets)
                currentCoroutineContext().ensureActive()
                val rows =
                    bundle.presets.map { incoming ->
                        val existing = saved[incoming.slot]
                        val disposition =
                            when {
                                existing == null -> PortableDisposition.NEW
                                existing == incoming -> PortableDisposition.UNCHANGED
                                else -> PortableDisposition.CONFLICT
                            }
                        PortableSettingsRow(incoming, disposition, existing)
                    }
                state.value =
                    state.value.copy(
                        review = PortableSettingsReview(PortableReviewMode.RESTORE, rows, apps),
                        status = R.string.settings_portable_review_restore,
                    )
            } finally {
                bytes.fill(0)
            }
        }
    }

    @MainThread
    fun mapSource(slot: Int, target: String) {
        val current = state.value
        if (!current.enabled) return
        val review = current.review ?: return
        if (review.mode != PortableReviewMode.RESTORE) return
        val row = review.rows.firstOrNull { it.preset.slot == slot } ?: return
        val incoming = row.preset.source ?: return
        if (
            row.disposition != PortableDisposition.NEW ||
                review.optionsFor(incoming).none { it.token == target } ||
                row.mappedSource == target
        ) {
            return
        }
        val rows = review.rows.map { if (it == row) it.copy(mappedSource = target) else it }
        state.value =
            current.copy(
                review = PortableSettingsReview(review.mode, rows, review.appSources),
                selected = current.selected - slot,
            )
    }

    @MainThread
    fun changeSelection(slot: Int, selected: Boolean) {
        if (!state.value.enabled) return
        val row = state.value.review?.rows?.find { it.preset.slot == slot } ?: return
        if (!row.selectable) return
        state.value =
            state.value.copy(
                selected =
                    if (selected) state.value.selected + slot else state.value.selected - slot,
            )
    }

    @MainThread
    fun prepareExport(openDocument: (String) -> Unit) {
        val presets = selectedPresets(PortableReviewMode.EXPORT) ?: return
        runWork(R.string.settings_portable_export_failed) {
            var bytes: ByteArray? = null
            try {
                bytes =
                    withContext(Dispatchers.Default) {
                        PortableSettingsCodec.encode(presets, System.currentTimeMillis())
                    }
                currentCoroutineContext().ensureActive()
                pendingExport = bytes
                bytes = null
                picker = PortableReviewMode.EXPORT
                state.value =
                    PortableSettingsState(
                        busy = true,
                        choosingDocument = true,
                        status = R.string.settings_portable_choose_export,
                    )
                openDocument(PortableSettingsCodec.FILE_NAME)
            } finally {
                bytes?.fill(0)
            }
        }
    }

    @MainThread
    fun saveExport(destination: String?) {
        if (picker != PortableReviewMode.EXPORT || pendingExport == null) {
            state.value = state.value.copy(status = R.string.settings_portable_expired)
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
        runWork(R.string.settings_portable_export_partial, cleanup = { bytes.fill(0) }) {
            documents.write(destination, bytes)
            currentCoroutineContext().ensureActive()
            state.value = state.value.copy(status = R.string.settings_portable_export_saved)
        }
    }

    @MainThread
    fun restoreSelected() {
        val presets = selectedPresets(PortableReviewMode.RESTORE) ?: return
        runWork(R.string.settings_portable_restore_failed) {
            val installed = installedAppTargets(presets).mapTo(HashSet()) { it.token }
            if (
                presets.any { preset ->
                    val source = preset.source
                    source != null && CallRecord.isAppSource(source) && source !in installed
                }
            ) {
                fail(R.string.settings_portable_target_missing)
                return@runWork
            }
            val result = repository.restore(presets)
            currentCoroutineContext().ensureActive()
            state.value =
                PortableSettingsState(
                    busy = true,
                    restored = result,
                    status = R.string.settings_portable_restored,
                )
        }
    }

    @MainThread
    fun cancel() {
        val finishedStatus =
            if (writing) {
                R.string.settings_portable_export_partial
            } else {
                R.string.settings_portable_cancelled
            }
        val active = operation?.takeUnless { it.isCompleted }
        val ticket = ++generation
        discardPending()
        state.value =
            PortableSettingsState(
                busy = active != null,
                status =
                    if (active != null) {
                        R.string.settings_portable_cancelling
                    } else {
                        finishedStatus
                    },
            )
        if (active == null) {
            writing = false
        } else {
            // Cancellation cannot interrupt a blocking provider write. Keep new requests blocked
            // until that writer closes, so it cannot overwrite a later successful export.
            active.invokeOnCompletion {
                if (generation == ticket) {
                    writing = false
                    state.value = PortableSettingsState(status = finishedStatus)
                }
            }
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

    private fun selectedPresets(mode: PortableReviewMode): List<JournalSavedPreset>? {
        if (!state.value.canProceed) return null
        val review = state.value.review ?: return null
        if (review.mode != mode) return null
        return review.rows
            .filter { it.selectable && it.preset.slot in state.value.selected }
            .map { row ->
                if (mode == PortableReviewMode.RESTORE && row.preset.source != null) {
                    row.preset.copy(source = checkNotNull(row.mappedSource))
                } else {
                    row.preset
                }
            }
    }

    private suspend fun installedAppTargets(
        presets: List<JournalSavedPreset>,
    ): List<CalendarDestinationOption> {
        val requested =
            presets.mapNotNull { it.source }.filter { CallRecord.isAppSource(it) }.toSet()
        return if (requested.isEmpty()) emptyList() else sourceCatalog.apps(requested)
    }

    private fun runWork(
        @StringRes failure: Int,
        cleanup: () -> Unit = {},
        work: suspend () -> Unit,
    ) {
        val ticket = ++generation
        state.value =
            state.value.copy(
                busy = true,
                restored = null,
                status = R.string.settings_portable_working,
            )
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
        // This also runs when a queued write is cancelled before its coroutine body starts.
        job.invokeOnCompletion {
            cleanup()
            if (generation == ticket) {
                writing = false
                state.value = state.value.copy(busy = false)
            }
        }
    }

    private fun fail(@StringRes status: Int) {
        discardPending()
        state.value = state.value.copy(choosingDocument = false, status = status)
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
