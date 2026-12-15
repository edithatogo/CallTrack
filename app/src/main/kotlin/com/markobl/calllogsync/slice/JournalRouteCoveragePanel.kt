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
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R

@Composable
internal fun JournalRouteCoveragePanel(state: JournalDeliveryUiState) {
    val coverage = state.routeCoverage
    if (coverage == null) {
        if (
            state.status == R.string.journal_delivery_matched ||
                state.status == R.string.journal_delivery_none ||
                state.status == R.string.journal_delivery_unverified
        ) {
            Text(stringResource(R.string.journal_route_unavailable))
        }
        return
    }
    StatusCard {
        SectionHeading(stringResource(R.string.journal_route_heading))
        Text(stringResource(R.string.journal_route_scope))
        val rows = coverage.routes
        Text(
            stringResource(
                R.string.journal_route_counts,
                rows.size,
                rows.count { it.match == CurrentRouteMatch.RULE_MATCH },
                rows.count { it.match == CurrentRouteMatch.RULE_EXCLUDED },
                rows.count { it.match == CurrentRouteMatch.PAUSED },
            ),
            Modifier.testTag("journal_route_counts"),
        )
        val pending = rows.count { it.match == CurrentRouteMatch.REVIEW_REQUIRED }
        val held = rows.count { it.match == CurrentRouteMatch.HELD }
        if (pending + held > 0) Text(stringResource(R.string.journal_pending_counts, pending, held))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Text(
                    stringResource(
                        R.string.journal_route_row,
                        row.ordinal,
                        stringResource(row.match.label()),
                        stringResource(
                            row.localState?.journalLabel() ?: R.string.journal_route_no_evidence,
                        ),
                    ),
                )
            }
        }
        Text(stringResource(R.string.journal_route_outside, coverage.outsideCurrent))
        if (coverage.incompleteLocalEvidence) {
            Text(stringResource(R.string.journal_route_incomplete))
        }
    }
}

@StringRes
private fun CurrentRouteMatch.label(): Int =
    when (this) {
        CurrentRouteMatch.REVIEW_REQUIRED -> R.string.mode_review
        CurrentRouteMatch.HELD -> R.string.review_held
        CurrentRouteMatch.RULE_MATCH -> R.string.journal_route_match
        CurrentRouteMatch.RULE_EXCLUDED -> R.string.journal_route_excluded
        CurrentRouteMatch.PAUSED -> R.string.journal_route_paused
    }
