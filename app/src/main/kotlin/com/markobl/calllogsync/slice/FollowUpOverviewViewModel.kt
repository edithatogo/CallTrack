// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.MainThread
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.util.Collections
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
internal data class FollowUpCallCounts(
    val missed: Int,
    val loaded: Int,
    val truncated: Boolean,
    val capturedAt: Long,
    val timezone: String,
)

@Immutable
internal class FollowUpPreviews(
    calls: List<FollowUpPreviewRow>?,
    notes: List<FollowUpPreviewRow>?,
    callbacks: List<FollowUpPreviewRow>?,
) {
    val calls: List<FollowUpPreviewRow>? = immutableRows(calls)
    val notes: List<FollowUpPreviewRow>? = immutableRows(notes)
    val callbacks: List<FollowUpPreviewRow>? = immutableRows(callbacks)

    fun withoutCalls() = FollowUpPreviews(null, notes, callbacks)

    private fun immutableRows(rows: List<FollowUpPreviewRow>?): List<FollowUpPreviewRow>? =
        rows?.let { Collections.unmodifiableList(ArrayList(it)) }
}

@Immutable
internal data class FollowUpOverviewState(
    val loaded: Boolean = false,
    val busy: Boolean = false,
    val calls: FollowUpCallCounts? = null,
    val notes: Int? = null,
    val callbacks: FollowUpCallbackCounts? = null,
    val previews: FollowUpPreviews? = null,
)

/** Counts by default; explicitly requested previews are transient and contain no record keys. */
@HiltViewModel
internal class FollowUpOverviewViewModel
@Inject
constructor(private val journal: JournalDataSource, private val room: AnnotationRoomDatabase) :
    ViewModel() {
    private val state = MutableStateFlow(FollowUpOverviewState())
    val uiState = state.asStateFlow()
    private var loading: Job? = null

    @MainThread
    fun load() = loadOverview(false)

    @MainThread
    fun loadPreviews() = loadOverview(true)

    private fun loadOverview(includePreviews: Boolean) {
        if (state.value.busy) return
        state.value = FollowUpOverviewState(busy = true)
        loading = viewModelScope.launch {
            val counts = room.followUpDao()
            val notes = readOrUnavailable { counts.followUpCount() }
            val callbacks = readOrUnavailable { counts.followUpCounts(System.currentTimeMillis()) }
            val callRead = readCalls(includePreviews)
            val previews =
                if (includePreviews) readPreviews(counts, callRead?.second) else null
            currentCoroutineContext().ensureActive()
            val access = journal.hasAccess()
            state.value =
                FollowUpOverviewState(
                    loaded = true,
                    calls = callRead?.first?.takeIf { access },
                    notes = notes,
                    callbacks = callbacks,
                    previews = if (access) previews else previews?.withoutCalls(),
                )
        }
    }

    private suspend fun readCalls(
        includePreviews: Boolean
    ): Pair<FollowUpCallCounts, List<FollowUpPreviewRow>?>? = readOrUnavailable {
        if (!journal.hasAccess()) return@readOrUnavailable null
        val snapshot = journal.read()
        val counts =
            FollowUpCallCounts(
                snapshot.calls.count { it.type == CallRecord.MISSED },
                snapshot.calls.size,
                snapshot.truncated,
                snapshot.capturedAt,
                snapshot.timezone,
            )
        counts to if (includePreviews) missedFollowUpRows(snapshot.calls) else null
    }

    private suspend fun readPreviews(
        dao: FollowUpDao,
        calls: List<FollowUpPreviewRow>?,
    ): FollowUpPreviews =
        FollowUpPreviews(
            calls,
            readOrUnavailable { dao.notePreviews(FOLLOW_UP_PREVIEW_LIMIT) },
            readOrUnavailable { dao.callbackPreviews(FOLLOW_UP_PREVIEW_LIMIT) },
        )

    @MainThread
    fun clear() {
        loading?.cancel()
        state.value = FollowUpOverviewState()
    }

    private suspend fun <T> readOrUnavailable(read: suspend () -> T): T? =
        try {
            read()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            null
        } catch (_: RuntimeException) {
            currentCoroutineContext().ensureActive()
            null
        }
}
