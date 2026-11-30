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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
internal sealed interface HomeStatusUiState {
    data object Loading : HomeStatusUiState

    data object Unavailable : HomeStatusUiState

    data class Available(val status: HomeLoggingStatus) : HomeStatusUiState
}

@HiltViewModel
internal class HomeStatusViewModel
@Inject
constructor(@param:ApplicationContext context: Context) : ViewModel() {
    val uiState: StateFlow<HomeStatusUiState> =
        AndroidSettingsStore(context)
            .data
            .map<CallTrackSettings, HomeStatusUiState> { settings ->
                val policy =
                    settings.automatic.takeIf { settings.hasAutomatic() }?.let {
                        AndroidActivationStore.decode(it)
                    }
                val attempt =
                    settings.execution
                        .takeIf { settings.hasExecution() && it.generation == policy?.generation }
                        ?.toStatus()
                HomeStatusUiState.Available(
                    homeLoggingStatus(policy?.generation, policy?.enabled == true, attempt),
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                if (error !is IOException && error !is RuntimeException) throw error
                emit(HomeStatusUiState.Unavailable)
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
                HomeStatusUiState.Loading,
            )
}
