// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.markobl.calllogsync.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ColumnScope.RouteModes(
    options: CalendarDestinationUiState,
    summary: String,
    onToggleReview: (String) -> Unit,
) {
    if (options.options.isNotEmpty()) {
        SectionHeading(stringResource(R.string.mode_title))
        Text(stringResource(R.string.mode_explanation))
        CalendarDestinationPicker(
            state = options,
            chooseLabel = stringResource(R.string.mode_choose),
            tagPrefix = "review_calendar",
            onSelect = onToggleReview,
        )
    }
    SectionHeading(stringResource(R.string.mapping))
    if (summary.isNotEmpty()) Text(summary)
    Text(stringResource(R.string.history_limit))
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label)
    }
}

@Composable
internal fun PilotSetup(
    activity: ComponentActivity,
    refresh: (Boolean) -> Unit,
    permissionsChanged: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val store = remember(activity) { AndroidSettingsStore(activity) }
    var unavailable by remember(store) { mutableStateOf(false) }
    val preferences =
        remember(store) {
            store.data.catch { error ->
                if (error !is java.io.IOException && error !is RuntimeException) throw error
                unavailable = true
            }
        }
    val settings by preferences.collectAsStateWithLifecycle(initialValue = null)
    val notifications =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            scope.launch { store.updateData { it.toBuilder().setReviewAlerts(granted).build() } }
        }
    Column {
        AccountAccessButton(activity, permissionsChanged)
        LocalCalendarButton(activity, refresh)
        if (unavailable) Text(stringResource(R.string.auto_action_failed))
        if (settings == null || unavailable) return@Column
        SettingSwitch(
            stringResource(R.string.widget_option),
            settings?.widgetStatus == true,
        ) { value ->
            scope.launch {
                store.updateData { it.toBuilder().setWidgetStatus(value).build() }
                CallTrackJournalWidget().updateAll(activity)
            }
        }
        SettingSwitch(
            stringResource(R.string.alerts_option),
            settings?.reviewAlerts == true &&
                activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED,
        ) { value ->
            if (value) {
                notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                scope.launch {
                    store.updateData { it.toBuilder().setReviewAlerts(false).build() }
                    ReviewAlerts.cancel(activity)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.LocalCalendarButton(
    activity: ComponentActivity,
    refresh: (Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    if (
        activity.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED &&
            activity.checkSelfPermission(Manifest.permission.READ_CALENDAR) ==
                PackageManager.PERMISSION_GRANTED
    ) {
        ActionButton(
            stringResource(R.string.local_create),
            "create_local",
            true,
            { confirm = true },
            ButtonStyle.Tonal,
        )
    }
    if (confirm) {
        ConfirmationDialog(
            title = stringResource(R.string.local_create),
            message = stringResource(R.string.local_disclosure),
            actionLabel = stringResource(R.string.local_create),
            onDismiss = { confirm = false },
            onConfirm = {
                confirm = false
                scope.launch {
                    failed =
                        withContext(Dispatchers.IO) {
                            try {
                                createLocalCalendar(activity)
                                false
                            } catch (_: RuntimeException) {
                                true
                            }
                        }
                    refresh(false)
                }
            },
        )
    }
    if (failed) Text(stringResource(R.string.review_failed))
}

@Composable
private fun AccountAccessButton(activity: ComponentActivity, permissionsChanged: () -> Unit) {
    val accounts =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            permissionsChanged()
        }
    if (
        activity.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) !=
            PackageManager.PERMISSION_GRANTED
    ) {
        ActionButton(
            stringResource(R.string.read_accounts),
            "account_access",
            true,
            { accounts.launch(Manifest.permission.READ_PHONE_STATE) },
            ButtonStyle.Tonal,
        )
    }
}
