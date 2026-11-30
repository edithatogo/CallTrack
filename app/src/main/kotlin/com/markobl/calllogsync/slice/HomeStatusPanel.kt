// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.markobl.calllogsync.R
import java.text.DateFormat
import java.util.Date

@Composable
internal fun HomeStatusScreen(model: HomeStatusViewModel = hiltViewModel()) {
    val state by model.uiState.collectAsStateWithLifecycle()
    HomeStatusPanel(state)
}

@Composable
internal fun HomeStatusPanel(state: HomeStatusUiState) {
    StatusCard {
        SectionHeading(stringResource(R.string.home_status_heading))
        when (state) {
            HomeStatusUiState.Loading ->
                AutomaticStatusLine(
                    stringResource(R.string.home_status_loading),
                    "home_status_loading",
                )

            HomeStatusUiState.Unavailable ->
                AutomaticStatusLine(
                    stringResource(R.string.home_status_unavailable),
                    "home_status_unavailable",
                    announceChanges = true,
                )

            is HomeStatusUiState.Available -> HomeStatusDetails(state.status)
        }
    }
}

@Composable
private fun ColumnScope.HomeStatusDetails(status: HomeLoggingStatus) {
    val policyLabel =
        if (status.policyEnabled) R.string.home_status_enabled else R.string.home_status_disabled
    AutomaticStatusLine(stringResource(policyLabel), "home_status_policy", announceChanges = true)
    val attempt = status.lastAttempt
    AutomaticStatusLine(stringResource(workerMessage(attempt?.code?.name)), "home_status_attempt")
    if (attempt != null) {
        if (attempt.at > 0) {
            AutomaticStatusLine(
                stringResource(
                    R.string.home_status_attempt_at,
                    DateFormat.getDateTimeInstance().format(Date(attempt.at)),
                ),
                "home_status_attempt_at",
            )
        }
        AutomaticStatusLine(
            stringResource(R.string.home_status_review, attempt.review),
            "home_status_review_count",
        )
    }
    AutomaticStatusLine(stringResource(R.string.home_status_scope), "home_status_scope")
}
