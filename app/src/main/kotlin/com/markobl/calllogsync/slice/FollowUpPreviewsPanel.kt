// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.sensitiveContent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import java.time.Instant

@Composable
internal fun FollowUpPreviewsPanel(previews: FollowUpPreviews) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading(stringResource(R.string.follow_up_preview_title))
        Text(stringResource(R.string.follow_up_preview_scope, FOLLOW_UP_PREVIEW_LIMIT))
        PreviewLane(previews, PreviewKind.CALLS)
        PreviewLane(previews, PreviewKind.NOTES)
        PreviewLane(previews, PreviewKind.CALLBACKS)
    }
}

private enum class PreviewKind(@StringRes val title: Int, val tag: String) {
    CALLS(R.string.journal_open, "follow_up_preview_calls"),
    NOTES(R.string.annotations_title, "follow_up_preview_notes"),
    CALLBACKS(R.string.callback_title, "follow_up_preview_callbacks"),
}

@Composable
private fun PreviewLane(previews: FollowUpPreviews, kind: PreviewKind) {
    val rows =
        when (kind) {
            PreviewKind.CALLS -> previews.calls
            PreviewKind.NOTES -> previews.notes
            PreviewKind.CALLBACKS -> previews.callbacks
        }
    StatusCard {
        SectionHeading(stringResource(kind.title))
        Column(Modifier.testTag(kind.tag), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                rows == null -> Text(stringResource(R.string.follow_up_unavailable))
                rows.isEmpty() -> Text(stringResource(R.string.follow_up_preview_empty))
                else -> rows.forEach { row -> PreviewText(row) }
            }
        }
    }
}

@Composable
private fun PreviewText(row: FollowUpPreviewRow) {
    Column(Modifier.sensitiveContent()) {
        Text(
            row.label?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.follow_up_preview_no_label),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Text(Instant.ofEpochMilli(row.whenMillis).toString())
    }
}
