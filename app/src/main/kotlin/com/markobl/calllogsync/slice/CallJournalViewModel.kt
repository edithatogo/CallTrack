// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.MainThread
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.markobl.calllogsync.R
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
internal data class JournalRow(
    val label: String,
    val number: String,
    val date: String,
    val seconds: Long,
    val type: Int,
    val source: String,
    val annotationToken: String = "",
)

@Immutable
internal data class JournalResults(
    val rows: List<JournalRow>,
    val count: Int,
    val loaded: Int,
    val truncated: Boolean,
    val timezone: String,
    val captured: String,
    val page: Int,
    val pages: Int,
    val summary: JournalSummary,
    val sources: CalendarDestinationUiState,
)

internal class JournalDetailActions(val open: (String) -> Unit, val close: () -> Unit)

@Immutable
internal data class JournalDetail(
    val selected: JournalRow,
    val related: List<JournalRow>,
    val relatedCount: Int?,
    val loaded: Int,
    val truncated: Boolean,
)

@Immutable
internal data class JournalUiState(
    val access: Boolean = false,
    val busy: Boolean = false,
    val choosingDocument: Boolean = false,
    val filters: JournalFilter = JournalFilter(),
    val dateReference: String? = null,
    val dateReferenceDay: LocalDate? = null,
    val dirty: Boolean = false,
    val results: JournalResults? = null,
    val detail: JournalDetail? = null,
    val exportOptions: JournalExportOptions = JournalExportOptions(),
    @get:StringRes val status: Int = R.string.journal_ready,
) {
    val canExport: Boolean
        get() =
            access &&
                !busy &&
                !choosingDocument &&
                !dirty &&
                detail == null &&
                results?.count?.let { it > 0 } == true
}

/** Call facts and search text are memory-only; a document result never restores a lost export. */
@HiltViewModel
internal class CallJournalViewModel @Inject constructor(private val data: JournalDataSource) :
    ViewModel() {
    private val state = MutableStateFlow(JournalUiState())
    val uiState = state.asStateFlow()
    private var snapshot: JournalSnapshot? = null
    private var matched = emptyList<CallRecord>()
    private var applied = JournalFilter()
    private var summary: JournalSummary? = null
    private var page = 0
    private var loading: Job? = null
    private var exporting: Job? = null
    private var pending: ByteArray? = null
    private var writing = false
    private var exportGeneration = 0L

    val details = JournalDetailActions(::openDetails, ::closeDetails)

    fun annotationCall(token: String): CallRecord? = visibleCall(token)

    @MainThread
    private fun openDetails(token: String) {
        val selected = visibleCall(token) ?: return
        val loaded = snapshot ?: return
        val related = relatedJournalCalls(selected, loaded.calls)
        val formatter = DATE_TIME.withZone(ZoneId.of(loaded.timezone))
        state.value =
            state.value.copy(
                detail =
                    JournalDetail(
                        journalRow(selected, formatter),
                        related.orEmpty().take(CallJournal.PAGE_SIZE).map {
                            journalRow(it, formatter).copy(annotationToken = "")
                        },
                        related?.size,
                        loaded.calls.size,
                        loaded.truncated,
                    ),
            )
    }

    @MainThread
    private fun closeDetails() {
        if (!data.hasAccess()) {
            revoke()
            return
        }
        state.value = state.value.copy(detail = null)
    }

    private fun visibleCall(token: String): CallRecord? {
        if (!data.hasAccess()) {
            revoke()
            return null
        }
        val current = state.value
        if (current.busy || current.dirty || current.choosingDocument) return null
        return matched.drop(page * CallJournal.PAGE_SIZE).take(CallJournal.PAGE_SIZE).singleOrNull {
            HistoricalCallReference.fingerprint(it) == token
        }
    }

    @MainThread
    fun resume() {
        if (data.hasAccess()) {
            state.value = state.value.copy(access = true)
        } else {
            revoke()
        }
    }

    @MainThread
    fun pause() {
        loading?.cancel()
        if (!writing && pending == null) exporting?.cancel()
        clearHistory()
        state.value = state.value.copy(busy = writing)
    }

    @MainThread
    fun refresh() {
        if (!data.hasAccess()) {
            revoke()
            return
        }
        if (state.value.busy || state.value.choosingDocument) return
        clearHistory(clearSearch = false)
        state.value =
            state.value.copy(access = true, busy = true, status = R.string.journal_loading)
        loading = viewModelScope.launch {
            try {
                val loaded = data.read()
                ensureActive()
                if (!data.hasAccess()) throw SecurityException("Call access changed")
                snapshot = loaded
                state.value =
                    state.value.copy(
                        dateReference = "${loaded.localDate} (${loaded.timezone})",
                        dateReferenceDay = loaded.localDate,
                    )
                applySnapshotFilters()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                ensureActive()
                revoke()
            } catch (_: RuntimeException) {
                ensureActive()
                state.value = state.value.copy(busy = false, status = R.string.journal_load_failed)
            } catch (_: IOException) {
                ensureActive()
                state.value = state.value.copy(busy = false, status = R.string.journal_load_failed)
            }
        }
    }

    @MainThread
    fun changeFilters(filters: JournalFilter) {
        if (state.value.busy || state.value.choosingDocument) return
        if (filters.text.length > CallJournal.MAX_QUERY_LENGTH) return
        state.value = state.value.copy(filters = filters, dirty = filters != applied, detail = null)
    }

    @MainThread
    fun selectDatePreset(preset: JournalDatePreset) {
        if (state.value.busy || state.value.choosingDocument) return
        if (!data.hasAccess()) {
            revoke()
            return
        }
        val loaded = snapshot ?: return
        changeFilters(loaded.dateFilter(preset, state.value.filters))
    }

    @MainThread
    fun applyFilters() {
        if (state.value.busy || state.value.choosingDocument) return
        applySnapshotFilters()
    }

    private fun applySnapshotFilters() {
        val loaded = snapshot ?: return
        if (!data.hasAccess()) {
            revoke()
            return
        }
        try {
            matched = loaded.matching(state.value.filters)
            applied = state.value.filters
            summary = JournalSummary.of(matched, loaded.timezone)
            page = 0
            present()
        } catch (_: RuntimeException) {
            matched = emptyList()
            summary = null
            state.value =
                state.value.copy(
                    busy = false,
                    dirty = true,
                    results = null,
                    detail = null,
                    status = R.string.journal_filter_invalid,
                )
        }
    }

    @MainThread
    fun changePage(newer: Boolean) {
        if (state.value.busy || state.value.choosingDocument) return
        page = (page + if (newer) -1 else 1).coerceIn(0, lastPage())
        present()
    }

    @MainThread
    fun changeExportOptions(options: JournalExportOptions) {
        if (state.value.busy || state.value.choosingDocument) return
        state.value = state.value.copy(exportOptions = options)
    }

    @MainThread
    fun prepareExport(format: JournalExportFormat, openDocument: (String) -> Unit) {
        if (!data.hasAccess()) {
            revoke()
            return
        }
        if (!state.value.canExport) return
        val loaded = snapshot ?: return
        val calls = matched.toList()
        val options = state.value.exportOptions
        val metadata =
            JournalExportMetadata(
                loaded.capturedAt,
                System.currentTimeMillis(),
                loaded.truncated,
                loaded.timezone,
            )
        state.value = state.value.copy(busy = true, status = R.string.journal_export_preparing)
        exporting = viewModelScope.launch {
            try {
                val bytes =
                    withContext(Dispatchers.Default) {
                        CallJournalExport.encode(format, calls, options, metadata)
                    }
                if (!data.hasAccess()) {
                    bytes.fill(0)
                    throw SecurityException("Call access changed")
                }
                pending = bytes
                state.value =
                    state.value.copy(
                        busy = false,
                        choosingDocument = true,
                        status = R.string.journal_export_choose,
                    )
                openDocument("calltrack-journal.${format.extension}")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                ensureActive()
                revoke()
            } catch (_: RuntimeException) {
                ensureActive()
                discardPending()
                state.value =
                    state.value.copy(
                        busy = false,
                        choosingDocument = false,
                        status = R.string.journal_export_failed,
                    )
            }
        }
    }

    @MainThread
    fun saveExport(destination: String?) {
        val bytes = pending
        pending = null
        state.value = state.value.copy(choosingDocument = false)
        when {
            destination == null -> {
                bytes?.fill(0)
                state.value = state.value.copy(status = R.string.journal_export_cancelled)
            }

            bytes == null -> {
                state.value = state.value.copy(status = R.string.journal_export_expired)
            }

            !data.hasAccess() -> {
                bytes.fill(0)
                revoke()
            }

            else -> writeExport(destination, bytes)
        }
    }

    private fun writeExport(destination: String, bytes: ByteArray) {
        val generation = ++exportGeneration
        writing = true
        state.value = state.value.copy(busy = true, status = R.string.journal_export_saving)
        exporting = viewModelScope.launch {
            try {
                data.save(destination, bytes)
                ensureActive()
                state.value = state.value.copy(status = R.string.journal_export_saved)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                ensureActive()
                revoke()
            } catch (_: IOException) {
                ensureActive()
                state.value = state.value.copy(status = R.string.journal_export_partial)
            } catch (_: RuntimeException) {
                ensureActive()
                state.value = state.value.copy(status = R.string.journal_export_partial)
            } finally {
                bytes.fill(0)
                if (generation == exportGeneration) {
                    writing = false
                    state.value = state.value.copy(busy = false)
                }
            }
        }
    }

    private fun present() {
        if (!data.hasAccess()) {
            revoke()
            return
        }
        val loaded = snapshot ?: return
        val totals = summary ?: return
        val formatter = DATE_TIME.withZone(ZoneId.of(loaded.timezone))
        val rows =
            matched.drop(page * CallJournal.PAGE_SIZE).take(CallJournal.PAGE_SIZE).map {
                journalRow(it, formatter)
            }
        val sources =
            listOf(CalendarDestinationOption(ALL_SOURCES, "All sources")) +
                (loaded.calls.map(CallJournal::source) + listOfNotNull(applied.source))
                    .distinct()
                    .sorted()
                    .map {
                        CalendarDestinationOption(it, it)
                    }
        state.value =
            state.value.copy(
                access = true,
                busy = false,
                dirty = state.value.filters != applied,
                detail = null,
                results =
                    JournalResults(
                        rows,
                        matched.size,
                        loaded.calls.size,
                        loaded.truncated,
                        loaded.timezone,
                        formatter.format(Instant.ofEpochMilli(loaded.capturedAt)),
                        page,
                        lastPage() + 1,
                        totals,
                        CalendarDestinationUiState(sources, applied.source ?: ALL_SOURCES),
                    ),
                status = R.string.journal_loaded,
            )
    }

    private fun journalRow(call: CallRecord, formatter: DateTimeFormatter): JournalRow {
        val label = CallEvent.displayName(call).orEmpty()
        return JournalRow(
            label,
            if (call.identityAllowed && call.number != label) call.number.orEmpty() else "",
            formatter.format(Instant.ofEpochMilli(call.start)),
            call.seconds,
            call.type,
            CallJournal.source(call),
            HistoricalCallReference.fingerprint(call),
        )
    }

    private fun lastPage(): Int = ((matched.size - 1).coerceAtLeast(0)) / CallJournal.PAGE_SIZE

    private fun clearHistory(clearSearch: Boolean = true) {
        snapshot = null
        matched = emptyList()
        summary = null
        page = 0
        val filters = if (clearSearch) state.value.filters.copy(text = "") else state.value.filters
        state.value =
            state.value.copy(
                results = null,
                detail = null,
                dateReference = null,
                dateReferenceDay = null,
                filters = filters,
                dirty = false,
            )
        applied = filters
    }

    private fun revoke() {
        val partial = writing || state.value.status == R.string.journal_export_permission_partial
        exportGeneration++
        writing = false
        loading?.cancel()
        exporting?.cancel()
        discardPending()
        clearHistory()
        state.value =
            state.value.copy(
                access = false,
                busy = false,
                choosingDocument = false,
                status =
                    if (partial) {
                        R.string.journal_export_permission_partial
                    } else {
                        R.string.journal_permission_needed
                    },
            )
    }

    private fun discardPending() {
        pending?.fill(0)
        pending = null
    }

    override fun onCleared() {
        discardPending()
    }

    companion object {
        const val ALL_SOURCES = "all"
        private val DATE_TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
    }
}
