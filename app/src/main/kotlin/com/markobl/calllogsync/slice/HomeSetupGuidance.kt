// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R

/** Presentation only: each new snapshot replaces the guidance, including after recovery. */
@Composable
internal fun HomeSetupGuidance(state: HomeStatusUiState) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeading(
            stringResource(R.string.home_setup_heading),
            modifier = Modifier.testTag("home_setup_heading"),
        )
        val step =
            when (state) {
                HomeStatusUiState.Loading -> stringResource(R.string.home_setup_loading)

                HomeStatusUiState.Unavailable ->
                    stringResource(
                        R.string.home_setup_unavailable,
                        stringResource(R.string.home_readiness_refresh),
                    )

                is HomeStatusUiState.Available -> manualSetupMessage(state.readiness)
            }
        AutomaticStatusLine(step, "home_setup_step")
        if (state is HomeStatusUiState.Available) {
            HomeSetupRecoveryGuidance(state.readiness.attention)
        }
        Text(stringResource(R.string.home_readiness_setup))
    }
}

@Composable
private fun manualSetupMessage(snapshot: HomeReadinessSnapshot): String =
    when (
        homeSetupStep(
            calendarAccess = snapshot.access.calendar,
            manualSelected = snapshot.manualSelected,
            manualWritable = snapshot.manualWritable,
            callLogAccess = snapshot.access.callLog,
        )
    ) {
        HomeSetupStep.AllowCalendarAccess ->
            stringResource(
                R.string.home_setup_calendar_access,
                stringResource(R.string.slice_calendar_access),
            )

        HomeSetupStep.ChooseCalendar ->
            stringResource(
                R.string.home_setup_choose_calendar,
                stringResource(R.string.slice_choose),
            )

        HomeSetupStep.CheckCalendar ->
            stringResource(
                R.string.home_setup_check_calendar,
                stringResource(R.string.slice_calendar_refresh),
                stringResource(R.string.home_readiness_refresh),
            )

        HomeSetupStep.ReplaceCalendar ->
            stringResource(
                R.string.home_setup_replace_calendar,
                stringResource(R.string.slice_calendar_refresh),
                stringResource(R.string.slice_choose),
            )

        HomeSetupStep.AllowCallLogAccess ->
            stringResource(
                R.string.home_setup_call_log_access,
                stringResource(R.string.slice_log_latest),
            )

        HomeSetupStep.ReadyToLog ->
            stringResource(R.string.home_setup_ready, stringResource(R.string.slice_log_latest))
    }

@Composable
private fun HomeSetupRecoveryGuidance(attention: HomeAttention?) {
    val message =
        when {
            attention == null ->
                stringResource(
                    R.string.home_setup_review_unknown,
                    stringResource(R.string.home_readiness_refresh),
                )

            attention.pending > 0 || attention.review > 0 ->
                stringResource(R.string.home_setup_review, stringResource(R.string.recovery_open))

            else -> null
        }
    if (message != null) AutomaticStatusLine(message, "home_setup_recovery")
}
