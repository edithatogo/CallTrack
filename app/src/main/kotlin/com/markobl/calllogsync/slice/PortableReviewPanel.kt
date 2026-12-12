// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.sensitiveContent
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import java.time.Instant

@Composable
internal fun PortableReviewPanel(
    state: AnnotationPortabilityState,
    enabled: Boolean,
    onSelection: (Set<String>, Boolean) -> Unit,
) =
    AuthoredArchiveReviewPanel(state, enabled, onSelection, R.string.portable_annotation) {
        PortableAuthoredContent(it)
    }

@Composable
internal fun <T : PortableAuthoredRecord> AuthoredArchiveReviewPanel(
    state: PortableArchiveState<T>,
    enabled: Boolean,
    onSelection: (Set<String>, Boolean) -> Unit,
    @StringRes heading: Int,
    content: @Composable (T) -> Unit,
) {
    val review = state.review ?: return
    var page by remember(review) { mutableIntStateOf(0) }
    val pages = ((review.rows.size - 1).coerceAtLeast(0) / REVIEW_PAGE_SIZE) + 1
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(
                R.string.portable_preview_count,
                review.rows.size,
                review.available,
                review.limit,
            ),
        )
        Text(
            stringResource(R.string.portable_selected, state.selected.size),
            Modifier.testTag("portable_selected"),
        )
        PortableSelectionActions(state, enabled, onSelection)
        Text(stringResource(R.string.portable_page, page + 1, pages))
        val shown = review.rows.drop(page * REVIEW_PAGE_SIZE).take(REVIEW_PAGE_SIZE)
        shown.forEachIndexed { index, row ->
            val ordinal = page * REVIEW_PAGE_SIZE + index
            PortableRowPanel(
                row,
                ordinal,
                row.record.id in state.selected,
                enabled,
                heading,
                onSelect = { onSelection(setOf(row.record.id), it) },
                content = content,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(
                stringResource(R.string.portable_previous),
                "portable_previous",
                enabled && page > 0,
                { page-- },
                ButtonStyle.Outlined,
            )
            ActionButton(
                stringResource(R.string.portable_next),
                "portable_next",
                enabled && page + 1 < pages,
                { page++ },
                ButtonStyle.Outlined,
            )
        }
    }
}

@Composable
private fun <T : PortableAuthoredRecord> PortableSelectionActions(
    state: PortableArchiveState<T>,
    enabled: Boolean,
    onSelection: (Set<String>, Boolean) -> Unit,
) {
    val eligible =
        state.review?.rows.orEmpty().filter { it.selectable }.map { it.record.id }.toSet()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionButton(
            stringResource(R.string.portable_select_all),
            "portable_select_all",
            enabled && eligible.isNotEmpty(),
            { onSelection(eligible, true) },
        )
        ActionButton(
            stringResource(R.string.portable_select_none),
            "portable_select_none",
            enabled && state.selected.isNotEmpty(),
            { onSelection(eligible, false) },
            style = ButtonStyle.Outlined,
        )
    }
}

@Composable
private fun <T : PortableAuthoredRecord> PortableRowPanel(
    row: PortableArchiveRow<T>,
    ordinal: Int,
    selected: Boolean,
    enabled: Boolean,
    @StringRes heading: Int,
    onSelect: (Boolean) -> Unit,
    content: @Composable (T) -> Unit,
) {
    StatusCard {
        SectionHeading(stringResource(heading, ordinal + 1))
        val conflict = row.existing.takeIf { row.disposition == PortableDisposition.CONFLICT }
        listOfNotNull(row.record, conflict).forEachIndexed { index, record ->
            if (index > 0) SectionHeading(stringResource(R.string.portable_existing))
            content(record)
            if (index == 0) PortableDispositionLabel(row.disposition, ordinal)
        }
        CallTypeOption(
            "portable_select_$ordinal",
            stringResource(R.string.portable_select_record, ordinal + 1),
            selected,
            onSelect,
            enabled = enabled && row.selectable,
        )
    }
}

@Composable
private fun PortableDispositionLabel(disposition: PortableDisposition, ordinal: Int) {
    val status =
        when (disposition) {
            PortableDisposition.SAVED -> return
            PortableDisposition.NEW -> R.string.portable_new
            PortableDisposition.UNCHANGED -> R.string.portable_unchanged
            PortableDisposition.CONFLICT -> R.string.portable_conflict
        }
    Text(stringResource(status), Modifier.testTag("portable_disposition_$ordinal"))
}

@Composable
private fun PortableAuthoredContent(record: AnnotationRecord) {
    Column(Modifier.sensitiveContent(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(record.note.ifEmpty { stringResource(R.string.annotations_without_note) })
        Text(
            stringResource(
                R.string.portable_tags,
                record.tags.joinToString(", ").ifEmpty {
                    stringResource(R.string.portable_no_tags)
                },
            ),
        )
        val outcome =
            when (record.outcome) {
                AnnotationOutcome.NONE -> R.string.portable_outcome_none
                AnnotationOutcome.FOLLOW_UP -> R.string.portable_outcome_follow_up
                AnnotationOutcome.COMPLETED -> R.string.portable_outcome_completed
                AnnotationOutcome.NO_ACTION -> R.string.portable_outcome_no_action
            }
        Text(stringResource(outcome))
        Text(
            stringResource(
                R.string.portable_times,
                Instant.ofEpochMilli(record.createdAtMilliseconds).toString(),
                Instant.ofEpochMilli(record.updatedAtMilliseconds).toString(),
            ),
        )
    }
}

private const val REVIEW_PAGE_SIZE = 10
