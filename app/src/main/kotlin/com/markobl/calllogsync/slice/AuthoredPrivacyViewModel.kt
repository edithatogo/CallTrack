// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.MainThread
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
internal sealed interface AuthoredPrivacyState {
    data class Choose(val kind: AuthoredKind? = null, val range: RetentionRange? = null) :
        AuthoredPrivacyState

    data class Review(val scope: ErasureScope, val cutoff: Long?, val count: Int) :
        AuthoredPrivacyState

    data class Complete(val result: ErasureResult) : AuthoredPrivacyState

    data object Loading : AuthoredPrivacyState

    data object Deleting : AuthoredPrivacyState

    data object Failed : AuthoredPrivacyState
}

@HiltViewModel
internal class AuthoredPrivacyViewModel @Inject constructor(private val erasure: AuthoredErasure) :
    ViewModel() {
    private val state = MutableStateFlow<AuthoredPrivacyState>(AuthoredPrivacyState.Choose())
    val uiState = state.asStateFlow()
    private var previewJob: Job? = null
    private var reviewed: ErasurePreview? = null

    @MainThread
    fun chooseKind(kind: AuthoredKind) {
        val current = state.value as? AuthoredPrivacyState.Choose ?: return
        state.value = current.copy(kind = kind)
    }

    @MainThread
    fun chooseRange(range: RetentionRange) {
        val current = state.value as? AuthoredPrivacyState.Choose ?: return
        state.value = current.copy(range = range)
    }

    @MainThread
    fun preview() {
        val current = state.value as? AuthoredPrivacyState.Choose ?: return
        val scope = ErasureScope(current.kind ?: return, current.range ?: return)
        state.value = AuthoredPrivacyState.Loading
        previewJob = viewModelScope.launch {
            try {
                val preview = erasure.preview(scope, System.currentTimeMillis())
                currentCoroutineContext().ensureActive()
                reviewed = preview
                state.value =
                    AuthoredPrivacyState.Review(scope, preview.cutoff, preview.records.size)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                currentCoroutineContext().ensureActive()
                state.value = AuthoredPrivacyState.Failed
            }
        }
    }

    @MainThread
    fun confirm() {
        if (state.value !is AuthoredPrivacyState.Review) return
        val preview = reviewed?.takeIf { it.records.isNotEmpty() } ?: return
        reviewed = null
        state.value = AuthoredPrivacyState.Deleting
        viewModelScope.launch {
            try {
                state.value = AuthoredPrivacyState.Complete(erasure.erase(preview))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                currentCoroutineContext().ensureActive()
                state.value = AuthoredPrivacyState.Failed
            }
        }
    }

    @MainThread
    fun clearUnconfirmed() {
        if (
            state.value == AuthoredPrivacyState.Loading ||
                state.value is AuthoredPrivacyState.Review
        ) {
            reset()
        }
    }

    @MainThread
    fun reset() {
        if (state.value == AuthoredPrivacyState.Deleting) return
        previewJob?.cancel()
        reviewed = null
        state.value = AuthoredPrivacyState.Choose()
    }
}
