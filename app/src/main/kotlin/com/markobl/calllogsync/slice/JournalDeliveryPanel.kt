// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R

internal fun JournalDeliveryReview.presentation(): JournalDeliveryUiState =
    JournalDeliveryUiState(
        states = if (problem == null) records.map { it.state } else emptyList(),
        excluded = excluded,
        truncated = truncated,
        routeCoverage = routeCoverage.takeIf { problem == null },
        status =
            when (problem) {
                JournalDeliveryProblem.UNKNOWN_SOURCE -> R.string.journal_delivery_unknown

                JournalDeliveryProblem.SOURCE_MISSING -> R.string.journal_delivery_missing

                JournalDeliveryProblem.SOURCE_CHANGED -> R.string.journal_delivery_changed

                null ->
                    when {
                        records.isNotEmpty() -> R.string.journal_delivery_matched
                        excluded > 0 -> R.string.journal_delivery_unverified
                        else -> R.string.journal_delivery_none
                    }
            },
    )

@Composable
internal fun JournalDeliveryPanel(state: JournalDeliveryUiState, onCheck: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading(stringResource(R.string.journal_delivery_heading))
        Text(stringResource(R.string.journal_delivery_scope))
        ActionButton(
            stringResource(R.string.journal_delivery_check),
            "journal_delivery_check",
            !state.busy,
            onCheck,
            style = ButtonStyle.Outlined,
        )
        Text(
            stringResource(state.status),
            Modifier.testTag("journal_delivery_status").semantics {
                liveRegion = LiveRegionMode.Polite
            },
        )
        if (state.states.isNotEmpty()) {
            val confirmed = state.states.count { it.evidence() == DeliveryEvidence.LOCAL_READBACK }
            Text(
                stringResource(
                    R.string.journal_local_delivery_coverage,
                    state.states.size,
                    confirmed,
                    state.states.size - confirmed,
                ),
                Modifier.testTag("journal_local_delivery_coverage"),
            )
        }
        JournalRouteCoveragePanel(state)
        state.states.forEachIndexed { index, delivery ->
            Text(
                stringResource(
                    R.string.journal_delivery_record,
                    index + 1,
                    stringResource(delivery.journalLabel()),
                ),
                Modifier.testTag("journal_delivery_record_$index"),
            )
        }
        if (state.excluded > 0) {
            Text(
                stringResource(R.string.journal_delivery_excluded, state.excluded),
                Modifier.testTag("journal_delivery_excluded"),
            )
        }
        if (state.truncated) {
            Text(
                stringResource(R.string.journal_delivery_truncated, JOURNAL_DELIVERY_LIMIT),
                Modifier.testTag("journal_delivery_truncated"),
            )
        }
    }
}

@StringRes
internal fun DurableDelivery.State.journalLabel(): Int =
    when (this) {
        DurableDelivery.State.READY -> R.string.journal_delivery_pending
        DurableDelivery.State.IN_FLIGHT -> R.string.journal_delivery_inflight
        DurableDelivery.State.ATTEMPTED -> R.string.journal_delivery_attempted
        DurableDelivery.State.CONFIRMED -> R.string.journal_delivery_confirmed
        DurableDelivery.State.REVIEW -> R.string.journal_delivery_needs_review
        DurableDelivery.State.SUPPRESSED -> R.string.journal_delivery_suppressed
        DurableDelivery.State.EXPIRED_READY -> R.string.journal_delivery_expired
        DurableDelivery.State.LEGACY -> R.string.journal_delivery_unverified
    }
