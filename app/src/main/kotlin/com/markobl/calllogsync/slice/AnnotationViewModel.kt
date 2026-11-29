// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.markobl.calllogsync.R
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
internal data class AnnotationEditorState(
    val id: String? = null,
    val revision: Long = 0,
    val note: String = "",
    val tags: String = "",
    val outcome: AnnotationOutcome = AnnotationOutcome.NONE,
    val reference: HistoricalCallReference? = null,
    val needsUnlinkedReview: Boolean = false,
    val confirmingDelete: Boolean = false,
)

@Immutable
internal data class AnnotationUiState(
    val records: List<AnnotationRecord> = emptyList(),
    val query: String = "",
    val next: AnnotationCursor? = null,
    val editor: AnnotationEditorState? = null,
    val busy: Boolean = false,
    @get:StringRes val status: Int = R.string.annotations_ready,
)

/** Unsaved text is memory-only; saved content is independent of provider access and retention. */
@HiltViewModel
internal class AnnotationViewModel
@Inject
constructor(
    private val repository: AnnotationRepository,
    private val verifier: AnnotationCallVerifier,
) : ViewModel() {
    private val state = MutableStateFlow(AnnotationUiState())
    val uiState = state.asStateFlow()
    private var reading: Job? = null
    private var selectedCall: CallRecord? = null
    private var sourceGeneration = 0L
    private var writing = false

    fun refresh(nextPage: Boolean = false) {
        if (state.value.busy || state.value.editor != null) return
        val before = if (nextPage) state.value.next ?: return else null
        load(before)
    }

    fun search(query: String) {
        if (state.value.editor != null || query.length > AnnotationContract.MAX_NOTE_LENGTH) return
        state.value = state.value.copy(query = query)
        load(null)
    }

    fun open(id: String? = null, call: CallRecord? = null) {
        if (state.value.busy) return
        require(id == null || call == null) { "Choose an authored item or a source selection" }
        sourceGeneration++
        selectedCall = call
        if (id == null) {
            state.value =
                state.value.copy(
                    editor =
                        AnnotationEditorState(
                            reference =
                                call?.let {
                                    HistoricalCallReference.capture(it, System.currentTimeMillis())
                                },
                        ),
                    status = R.string.annotations_editing,
                )
        } else {
            readEditor(id)
        }
    }

    fun change(note: String, tags: String, outcome: AnnotationOutcome) {
        if (state.value.busy) return
        val editor = state.value.editor ?: return
        state.value =
            state.value.copy(
                editor =
                    editor.copy(
                        note = note,
                        tags = tags,
                        outcome = outcome,
                        confirmingDelete = false,
                    ),
            )
    }

    fun cancel() {
        if (state.value.busy) return
        selectedCall = null
        sourceGeneration++
        state.value = state.value.copy(editor = null, status = R.string.annotations_cancelled)
        load(null, R.string.annotations_cancelled)
    }

    fun save() {
        if (state.value.busy) return
        val editor = state.value.editor ?: return
        if (editor.needsUnlinkedReview) return
        val draft = validatedDraft(editor) ?: return
        val call = selectedCall
        val generation = sourceGeneration
        writing = true
        state.value = state.value.copy(busy = true)
        viewModelScope.launch {
            try {
                val saved = saveEditor(editor, draft, call, generation)
                ensureActive()
                if (saved != null) {
                    selectedCall = null
                    state.value =
                        state.value.copy(
                            busy = false,
                            editor = null,
                            status = R.string.annotations_saved,
                        )
                    load(null, R.string.annotations_saved)
                } else if (state.value.editor?.needsUnlinkedReview != true) {
                    state.value =
                        state.value.copy(busy = false, status = R.string.annotations_conflict)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                if (call != null) {
                    sourceUnavailable(R.string.annotations_source_inaccessible)
                } else {
                    state.value =
                        state.value.copy(busy = false, status = R.string.annotations_save_failed)
                }
            } catch (_: RuntimeException) {
                state.value =
                    state.value.copy(busy = false, status = R.string.annotations_save_failed)
            } finally {
                writing = false
            }
        }
    }

    fun delete(confirmed: Boolean = false) {
        if (state.value.busy) return
        val editor = state.value.editor ?: return
        val id = editor.id ?: return
        if (!confirmed) {
            state.value = state.value.copy(editor = editor.copy(confirmingDelete = true))
            return
        }
        if (!editor.confirmingDelete) return
        writing = true
        state.value = state.value.copy(busy = true)
        viewModelScope.launch {
            try {
                val deleted = repository.delete(id, editor.revision)
                ensureActive()
                state.value =
                    state.value.copy(
                        busy = false,
                        editor = if (deleted) null else editor.copy(confirmingDelete = false),
                        status =
                            if (deleted) {
                                R.string.annotations_deleted
                            } else {
                                R.string.annotations_conflict
                            },
                    )
                if (deleted) load(null, R.string.annotations_deleted)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                state.value =
                    state.value.copy(busy = false, status = R.string.annotations_save_failed)
            } finally {
                writing = false
            }
        }
    }

    fun detachSource() {
        if (state.value.busy) return
        val editor = state.value.editor ?: return
        if (editor.id != null) return
        selectedCall = null
        sourceGeneration++
        state.value =
            state.value.copy(
                editor = editor.copy(reference = null, needsUnlinkedReview = false),
                status = R.string.annotations_unlinked,
            )
    }

    fun pause() {
        reading?.cancel()
        sourceGeneration++
        if (selectedCall != null) {
            selectedCall = null
            sourceUnavailable()
        }
        state.value =
            state.value.copy(records = emptyList(), next = null, query = "", busy = writing)
    }

    private fun load(
        before: AnnotationCursor?,
        @StringRes status: Int = R.string.annotations_loaded,
    ) {
        reading?.cancel()
        val query = state.value.query
        state.value = state.value.copy(busy = true, status = R.string.annotations_loading)
        reading = viewModelScope.launch {
            try {
                val page = repository.page(query, before)
                ensureActive()
                state.value =
                    state.value.copy(
                        records = page.records,
                        next = page.next,
                        busy = false,
                        status = status,
                    )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                ensureActive()
                state.value =
                    state.value.copy(busy = false, status = R.string.annotations_load_failed)
            }
        }
    }

    private fun readEditor(id: String) {
        state.value = state.value.copy(busy = true)
        reading = viewModelScope.launch {
            try {
                val record = repository.get(id)
                ensureActive()
                state.value =
                    state.value.copy(
                        busy = false,
                        editor =
                            record?.let {
                                AnnotationEditorState(
                                    it.id,
                                    it.revision,
                                    it.note,
                                    it.tags.joinToString("\n"),
                                    it.outcome,
                                    it.reference,
                                )
                            },
                        status =
                            if (record == null) {
                                R.string.annotations_missing
                            } else {
                                R.string.annotations_editing
                            },
                    )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                ensureActive()
                state.value =
                    state.value.copy(busy = false, status = R.string.annotations_load_failed)
            }
        }
    }

    private fun validatedDraft(editor: AnnotationEditorState): AnnotationDraft? =
        try {
            AnnotationContract.normalize(
                AnnotationDraft(
                    editor.note,
                    editor.tags.lines().filter { it.isNotBlank() },
                    editor.outcome,
                ),
            )
        } catch (_: IllegalArgumentException) {
            state.value = state.value.copy(status = R.string.annotations_invalid)
            null
        }

    private suspend fun saveEditor(
        editor: AnnotationEditorState,
        draft: AnnotationDraft,
        call: CallRecord?,
        generation: Long,
    ): AnnotationRecord? {
        if (editor.id != null) return repository.update(editor.id, editor.revision, draft)
        if (call != null) {
            val matches = verifier.unchanged(call)
            currentCoroutineContext().ensureActive()
            if (!matches || generation != sourceGeneration) {
                sourceUnavailable()
                return null
            }
        }
        return repository.create(draft, editor.reference)
    }

    private fun sourceUnavailable(@StringRes status: Int = R.string.annotations_source_changed) {
        selectedCall = null
        state.value =
            state.value.copy(
                busy = false,
                editor = state.value.editor?.copy(reference = null, needsUnlinkedReview = true),
                status = status,
            )
    }
}
