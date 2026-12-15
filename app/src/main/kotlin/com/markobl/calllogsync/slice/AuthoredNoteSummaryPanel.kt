// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.sensitiveContent
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R

@Composable
internal fun AuthoredNoteSummaryPanel(
    state: NoteSummaryUiState,
    actions: NoteSummaryActions,
    modifier: Modifier = Modifier,
) {
    StatusCard {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeading(stringResource(R.string.note_summary_heading))
            Text(stringResource(R.string.note_summary_scope))
            CallTypeOption(
                tag = "note_summary_enable",
                label = stringResource(R.string.note_summary_enable),
                checked = state.enabled,
                onCheckedChange = actions.onToggleEnabled,
                enabled = !state.busy,
            )
            NoteSummaryStatusText(state)
            NoteSummaryControls(state, actions)
            state.preview?.let { preview ->
                NoteSummaryPreviewSection(preview, !state.busy, actions.onDismissPreview)
            }
        }
    }
}

@Composable
private fun NoteSummaryStatusText(state: NoteSummaryUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(availabilityLabel(state.availability)),
            Modifier.testTag("note_summary_status").semantics {
                liveRegion = LiveRegionMode.Polite
            },
        )
        state.failure?.let { reason ->
            Text(
                stringResource(failureLabel(reason)),
                Modifier.testTag("note_summary_failure").semantics {
                    liveRegion = LiveRegionMode.Polite
                },
            )
        }
    }
}

@Composable
private fun NoteSummaryControls(state: NoteSummaryUiState, actions: NoteSummaryActions) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionButton(
            stringResource(R.string.note_summary_check),
            "note_summary_check",
            state.canCheck,
            actions.onCheckAvailability,
            ButtonStyle.Outlined,
        )
        ActionButton(
            stringResource(R.string.note_summary_download),
            "note_summary_download",
            state.canDownload,
            actions.onDownloadModel,
            ButtonStyle.Tonal,
        )
        ActionButton(
            stringResource(R.string.note_summary_run),
            "note_summary_run",
            state.canSummarize,
            actions.onSummarize,
        )
    }
}

@Composable
private fun NoteSummaryPreviewSection(
    preview: NoteSummaryPreview,
    enabled: Boolean,
    onDismiss: () -> Unit,
) {
    Column(Modifier.sensitiveContent(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.note_summary_preview_notice))
        Text(preview.summary, Modifier.testTag("note_summary_preview"))
        ActionButton(
            stringResource(R.string.note_summary_dismiss),
            "note_summary_dismiss",
            enabled,
            onDismiss,
            ButtonStyle.Text,
        )
    }
}

@StringRes
private fun availabilityLabel(availability: SummarizerAvailability): Int =
    when (availability) {
        SummarizerAvailability.UNCHECKED -> R.string.note_summary_status_unchecked
        SummarizerAvailability.UNAVAILABLE -> R.string.note_summary_status_unavailable
        SummarizerAvailability.DOWNLOADABLE -> R.string.note_summary_status_downloadable
        SummarizerAvailability.DOWNLOADING -> R.string.note_summary_status_downloading
        SummarizerAvailability.AVAILABLE -> R.string.note_summary_status_available
    }

@StringRes
private fun failureLabel(reason: NoteSummaryFailure): Int =
    when (reason) {
        NoteSummaryFailure.DISABLED -> R.string.note_summary_error_disabled
        NoteSummaryFailure.UNAVAILABLE -> R.string.note_summary_status_unavailable
        NoteSummaryFailure.DOWNLOAD_REQUIRED -> R.string.note_summary_error_download_required
        NoteSummaryFailure.INVALID_INPUT -> R.string.note_summary_error_invalid_input
        NoteSummaryFailure.UNSUPPORTED_LANGUAGE -> R.string.note_summary_error_language
        NoteSummaryFailure.QUOTA_EXCEEDED -> R.string.note_summary_error_quota
        NoteSummaryFailure.FAILED -> R.string.note_summary_error_failed
    }
