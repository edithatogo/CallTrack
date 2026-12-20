// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.sensitiveContent
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.markobl.calllogsync.R
import java.time.Instant

@Composable
internal fun FollowUpOverviewScreen(
    onOpenSection: (CallTrackRoute) -> Unit,
    model: FollowUpOverviewViewModel = hiltViewModel(),
) {
    LifecycleResumeEffect(model.uiState) { onPauseOrDispose { model.clear() } }
    val state by model.uiState.collectAsStateWithLifecycle()
    FollowUpOverviewForm(state, model::load, onOpenSection, model::loadPreviews)
}

@Composable
internal fun FollowUpOverviewForm(
    state: FollowUpOverviewState,
    onLoad: () -> Unit,
    onOpenSection: (CallTrackRoute) -> Unit,
    onLoadPreviews: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.follow_up_scope))
        ActionButton(stringResource(R.string.follow_up_load), "follow_up_load", !state.busy, onLoad)
        if (state.busy) Text(stringResource(R.string.follow_up_loading))
        FollowUpCalls(state.loaded, state.calls) { onOpenSection(CallTrackRoute.Journal) }
        FollowUpNotes(state.loaded, state.notes) { onOpenSection(CallTrackRoute.Annotations) }
        FollowUpCallbacks(state.loaded, state.callbacks) {
            onOpenSection(CallTrackRoute.Callbacks())
        }
        Text(stringResource(R.string.follow_up_delivery_scope))
        if (onLoadPreviews != null) {
            ActionButton(
                stringResource(R.string.follow_up_preview_load),
                "follow_up_preview_load",
                !state.busy,
                onLoadPreviews,
            )
        }
        state.previews?.let { FollowUpPreviewsPanel(it) }
    }
}

@Composable
private fun FollowUpCalls(loaded: Boolean, calls: FollowUpCallCounts?, onOpen: () -> Unit) {
    StatusCard {
        SectionHeading(stringResource(R.string.journal_open))
        if (loaded) {
            if (calls == null) {
                Text(stringResource(R.string.follow_up_unavailable))
            } else {
                Text(
                    pluralStringResource(
                        R.plurals.follow_up_missed,
                        calls.loaded,
                        calls.missed,
                        calls.loaded,
                    ),
                    Modifier.testTag("follow_up_missed").sensitiveContent(),
                )
                Text(
                    stringResource(
                        R.string.follow_up_capture,
                        Instant.ofEpochMilli(calls.capturedAt).toString(),
                        calls.timezone,
                    ),
                )
                if (calls.truncated) {
                    Text(stringResource(R.string.journal_truncated, CallJournal.MAX_CALLS))
                }
            }
        }
        NavigationItem(stringResource(R.string.journal_open), "follow_up_journal", onOpen)
    }
}

@Composable
private fun FollowUpNotes(loaded: Boolean, notes: Int?, onOpen: () -> Unit) {
    StatusCard {
        SectionHeading(stringResource(R.string.annotations_title))
        if (loaded) {
            Text(
                notes?.let { stringResource(R.string.follow_up_notes, it) }
                    ?: stringResource(R.string.follow_up_unavailable),
                Modifier.testTag("follow_up_notes").sensitiveContent(),
            )
        }
        NavigationItem(stringResource(R.string.annotations_title), "follow_up_annotations", onOpen)
    }
}

@Composable
private fun FollowUpCallbacks(
    loaded: Boolean,
    callbacks: FollowUpCallbackCounts?,
    onOpen: () -> Unit,
) {
    StatusCard {
        SectionHeading(stringResource(R.string.callback_title))
        if (loaded) {
            Text(
                callbacks?.let { stringResource(R.string.follow_up_callbacks, it.pending, it.due) }
                    ?: stringResource(R.string.follow_up_unavailable),
                Modifier.testTag("follow_up_callbacks").sensitiveContent(),
            )
        }
        NavigationItem(stringResource(R.string.callback_title), "follow_up_callbacks_open", onOpen)
    }
}
