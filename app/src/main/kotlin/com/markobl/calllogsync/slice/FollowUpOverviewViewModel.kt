// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.MainThread
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
internal data class FollowUpCallbackCounts(val pending: Int, val due: Int)

@Immutable
internal data class FollowUpCallCounts(
    val missed: Int,
    val loaded: Int,
    val truncated: Boolean,
    val capturedAt: Long,
    val timezone: String,
)

@Immutable
internal data class FollowUpOverviewState(
    val loaded: Boolean = false,
    val busy: Boolean = false,
    val calls: FollowUpCallCounts? = null,
    val notes: Int? = null,
    val callbacks: FollowUpCallbackCounts? = null,
)

/** Read-only counts; unavailable lanes are not zero and no source rows are retained. */
@HiltViewModel
internal class FollowUpOverviewViewModel
@Inject
constructor(private val journal: JournalDataSource, private val room: AnnotationRoomDatabase) :
    ViewModel() {
    private val state = MutableStateFlow(FollowUpOverviewState())
    val uiState = state.asStateFlow()
    private var loading: Job? = null

    @MainThread
    fun load() {
        if (state.value.busy) return
        state.value = FollowUpOverviewState(busy = true)
        loading = viewModelScope.launch {
            val notes = readOrUnavailable { room.annotationDao().followUpCount() }
            val callbacks =
                readOrUnavailable { room.callbackDao().followUpCounts(System.currentTimeMillis()) }
            val calls =
                readOrUnavailable {
                    if (!journal.hasAccess()) return@readOrUnavailable null
                    val snapshot = journal.read()
                    FollowUpCallCounts(
                        snapshot.calls.count { it.type == CallRecord.MISSED },
                        snapshot.calls.size,
                        snapshot.truncated,
                        snapshot.capturedAt,
                        snapshot.timezone,
                    )
                }
            currentCoroutineContext().ensureActive()
            state.value =
                FollowUpOverviewState(
                    loaded = true,
                    calls = calls?.takeIf { journal.hasAccess() },
                    notes = notes,
                    callbacks = callbacks,
                )
        }
    }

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
