// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import java.text.DateFormat
import java.util.Date

@Composable
internal fun HomeReadinessDetails(snapshot: HomeReadinessSnapshot) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeading(stringResource(R.string.home_readiness_heading))
        AutomaticStatusLine(
            stringResource(
                R.string.home_readiness_permissions,
                accessLabel(snapshot.access.callLog),
                accessLabel(snapshot.access.calendar),
                accessLabel(snapshot.access.phoneState),
            ),
            "home_readiness_permissions",
        )
        HomeDestinationDetails(snapshot)
        val attention = snapshot.attention
        val attentionLabel =
            if (attention == null) {
                stringResource(R.string.home_readiness_attention_unknown)
            } else {
                stringResource(
                    R.string.home_readiness_attention,
                    attention.pending,
                    attention.review,
                )
            }
        AutomaticStatusLine(attentionLabel, "home_readiness_attention")
        AutomaticStatusLine(
            stringResource(
                R.string.home_readiness_checked,
                DateFormat.getDateTimeInstance().format(Date(snapshot.checkedAt)),
            ),
            "home_readiness_checked",
        )
    }
}

@Composable
private fun accessLabel(granted: Boolean): String {
    val label = if (granted) R.string.home_readiness_granted else R.string.home_readiness_missing
    return stringResource(label)
}

@Composable
private fun HomeDestinationDetails(snapshot: HomeReadinessSnapshot) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val manual =
            when {
                !snapshot.manualSelected -> R.string.home_readiness_manual_none
                snapshot.manualWritable == null -> R.string.home_readiness_manual_unknown
                snapshot.manualWritable -> R.string.home_readiness_manual_ready
                else -> R.string.home_readiness_manual_missing
            }
        AutomaticStatusLine(stringResource(manual), "home_readiness_manual")
        val destinations = snapshot.destinations
        val automatic =
            when {
                snapshot.automaticConfigured == 0 -> stringResource(R.string.home_readiness_auto_none)

                destinations == null ->
                    stringResource(
                        R.string.home_readiness_auto_unknown,
                        snapshot.automaticConfigured,
                    )

                else ->
                    stringResource(
                        R.string.home_readiness_auto_counts,
                        destinations.configured,
                        destinations.ready,
                        destinations.missingOrChanged,
                        destinations.unverified,
                    )
            }
        AutomaticStatusLine(automatic, "home_readiness_destinations")
    }
}

@Composable
internal fun HomeReadinessActions(
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecovery: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.home_readiness_setup))
        ActionButton(
            stringResource(R.string.home_readiness_refresh),
            "home_refresh_readiness",
            true,
            onRefresh,
            style = ButtonStyle.Outlined,
        )
        NavigationItem(stringResource(R.string.auto_open), "home_open_settings", onOpenSettings)
        NavigationItem(stringResource(R.string.recovery_open), "home_open_recovery", onOpenRecovery)
    }
}
