// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.markobl.calllogsync.settings.CallTrackSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

@Immutable
internal sealed interface HomeStatusUiState {
    data object Loading : HomeStatusUiState

    data object Unavailable : HomeStatusUiState

    data class Available(val status: HomeLoggingStatus, val readiness: HomeReadinessSnapshot) :
        HomeStatusUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
internal class HomeStatusViewModel @Inject constructor(@ApplicationContext context: Context) :
    ViewModel() {
    private val refreshRequests = MutableStateFlow<Int?>(null)
    private val settings = AndroidSettingsStore(context)

    val uiState: StateFlow<HomeStatusUiState> =
        refreshRequests
            .flatMapLatest { request ->
                if (request == null) {
                    flowOf<HomeStatusUiState>(HomeStatusUiState.Loading)
                } else {
                    settings.data
                        .mapLatest<CallTrackSettings, HomeStatusUiState> {
                            withContext(Dispatchers.IO) { presentHomeStatus(context, it) }
                        }
                        .onStart { emit(HomeStatusUiState.Loading) }
                        .catch { error ->
                            if (error is CancellationException) throw error
                            if (error !is IOException && error !is RuntimeException) throw error
                            emit(HomeStatusUiState.Unavailable)
                        }
                }
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0),
                HomeStatusUiState.Loading,
            )

    fun setResumed(resumed: Boolean) {
        refreshRequests.value = if (resumed) (refreshRequests.value ?: 0) + 1 else null
    }

    fun refresh() {
        refreshRequests.value?.let { refreshRequests.value = it + 1 }
    }
}

internal fun presentHomeStatus(
    context: Context,
    settings: CallTrackSettings,
): HomeStatusUiState {
    val policy = settings.automatic.takeIf { settings.hasAutomatic() }
    val decoded = policy?.let(AndroidActivationStore::decode)
    val execution = settings.execution
    val attempt =
        if (settings.hasExecution() && execution.generation == decoded?.generation) {
            execution.toStatus()
        } else {
            null
        }
    return HomeStatusUiState.Available(
        homeLoggingStatus(decoded?.generation, decoded?.enabled == true, attempt),
        readHomeReadiness(context, settings, decoded),
    )
}
