// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class NoteSummaryPreview(
    val annotationId: String,
    val sourceRevision: Long,
    val summary: String,
) {
    override fun toString(): String =
        "NoteSummaryPreview(revision=$sourceRevision, length=${summary.length})"
}

internal class NoteSummaryActions(
    val onToggleEnabled: (Boolean) -> Unit,
    val onCheckAvailability: () -> Unit,
    val onDownloadModel: () -> Unit,
    val onSummarize: () -> Unit,
    val onDismissPreview: () -> Unit,
)

internal data class NoteSummaryUiState(
    val enabled: Boolean = false,
    val availability: SummarizerAvailability = SummarizerAvailability.UNCHECKED,
    val selectedAnnotationId: String? = null,
    val selectedRevision: Long? = null,
    val busy: Boolean = false,
    val preview: NoteSummaryPreview? = null,
    val failure: NoteSummaryFailure? = null,
) {
    val canCheck: Boolean
        get() = enabled && !busy

    val canDownload: Boolean
        get() = enabled && !busy && availability == SummarizerAvailability.DOWNLOADABLE

    val canSummarize: Boolean
        get() =
            enabled &&
                !busy &&
                availability == SummarizerAvailability.AVAILABLE &&
                selectedAnnotationId != null
}

/**
 * Disabled-by-default transient controller for local summarization of one selected authored note.
 * Never persists, mutates annotations, triggers hidden downloads, or survives background loss.
 */
internal class AuthoredNoteSummaryController(
    private val summarizer: AuthoredNoteSummarizer,
    private val scope: CoroutineScope,
    private val localeProvider: () -> Locale = Locale::getDefault,
) {
    private val state = MutableStateFlow(NoteSummaryUiState())
    val uiState: StateFlow<NoteSummaryUiState> = state.asStateFlow()

    private var selected: AnnotationRecord? = null
    private var activeJob: Job? = null
    private var generation = 0L

    fun setEnabled(enabled: Boolean) {
        if (state.value.enabled == enabled) return
        cancelWork()
        state.value =
            NoteSummaryUiState(
                enabled = enabled,
                selectedAnnotationId = selected?.id,
                selectedRevision = selected?.revision,
            )
    }

    fun select(record: AnnotationRecord?) {
        cancelWork()
        selected = record
        state.value =
            state.value.copy(
                selectedAnnotationId = record?.id,
                selectedRevision = record?.revision,
                busy = false,
                preview = null,
                failure = null,
            )
    }

    fun checkAvailability() {
        if (!state.value.canCheck) {
            if (!state.value.enabled) {
                state.value = state.value.copy(failure = NoteSummaryFailure.DISABLED)
            }
            return
        }
        launchJob { ticket ->
            val availability = summarizer.checkAvailability()
            currentCoroutineContext().ensureActive()
            if (ticket == generation) {
                state.value = state.value.copy(busy = false, availability = availability)
            }
        }
    }

    fun downloadModel() {
        val current = state.value
        if (!current.enabled) {
            state.value = current.copy(failure = NoteSummaryFailure.DISABLED)
            return
        }
        if (!current.canDownload) return
        state.value = current.copy(availability = SummarizerAvailability.DOWNLOADING)
        launchJob { ticket ->
            val availability = summarizer.downloadModel()
            currentCoroutineContext().ensureActive()
            if (ticket == generation) {
                state.value = state.value.copy(busy = false, availability = availability)
            }
        }
    }

    fun summarize() {
        val current = state.value
        val record = selected
        val earlyFailure = summarizeGuardFailure(current, record)
        if (earlyFailure != null) {
            state.value = current.copy(preview = null, failure = earlyFailure)
            return
        }
        val locale = localeProvider()
        if (AuthoredNoteSummaryPolicy.normalizeLanguage(locale) == null) {
            state.value =
                current.copy(preview = null, failure = NoteSummaryFailure.UNSUPPORTED_LANGUAGE)
            return
        }
        val input = AuthoredNoteSummaryPolicy.validate(checkNotNull(record), locale)
        if (input == null) {
            state.value = current.copy(preview = null, failure = NoteSummaryFailure.INVALID_INPUT)
            return
        }
        launchJob { ticket ->
            val outcome = summarizer.summarize(input.note, input.languageTag)
            currentCoroutineContext().ensureActive()
            if (ticket == generation) publishOutcome(input, outcome)
        }
    }

    fun clearPreview() {
        state.value = state.value.copy(preview = null, failure = null)
    }

    fun pause() {
        cancelWork()
        state.value = state.value.copy(busy = false, preview = null, failure = null)
    }

    private fun summarizeGuardFailure(
        current: NoteSummaryUiState,
        record: AnnotationRecord?,
    ): NoteSummaryFailure? =
        when {
            !current.enabled -> NoteSummaryFailure.DISABLED

            current.busy -> null

            current.availability == SummarizerAvailability.DOWNLOADABLE ||
                current.availability == SummarizerAvailability.DOWNLOADING ->
                NoteSummaryFailure.DOWNLOAD_REQUIRED

            current.availability != SummarizerAvailability.AVAILABLE ->
                NoteSummaryFailure.UNAVAILABLE

            record == null -> NoteSummaryFailure.INVALID_INPUT

            else -> null
        }

    private fun publishOutcome(input: ValidatedNoteSummaryInput, outcome: SummarizerOutcome) {
        when (outcome) {
            is SummarizerOutcome.Success -> {
                val sanitized = AuthoredNoteSummaryPolicy.sanitizeOutput(outcome.text)
                state.value =
                    if (sanitized != null) {
                        state.value.copy(
                            busy = false,
                            preview =
                                NoteSummaryPreview(
                                    input.annotationId,
                                    input.sourceRevision,
                                    sanitized,
                                ),
                            failure = null,
                        )
                    } else {
                        state.value.copy(
                            busy = false,
                            preview = null,
                            failure = NoteSummaryFailure.FAILED,
                        )
                    }
            }

            is SummarizerOutcome.Failure -> {
                state.value =
                    state.value.copy(busy = false, preview = null, failure = outcome.reason)
            }
        }
    }

    private fun launchJob(work: suspend (Long) -> Unit) {
        if (state.value.busy) return
        val ticket = ++generation
        state.value = state.value.copy(busy = true, preview = null, failure = null)
        activeJob = scope.launch {
            try {
                work(ticket)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                currentCoroutineContext().ensureActive()
                if (ticket == generation) {
                    state.value =
                        state.value.copy(
                            busy = false,
                            preview = null,
                            failure = NoteSummaryFailure.FAILED,
                        )
                }
            }
        }
    }

    private fun cancelWork() {
        generation++
        activeJob?.cancel()
        activeJob = null
    }
}
