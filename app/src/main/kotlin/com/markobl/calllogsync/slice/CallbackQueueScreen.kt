// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.sensitiveContent
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.markobl.calllogsync.R

@Composable
internal fun CallbackQueueScreen(
    annotationId: String? = null,
    model: CallbackQueueViewModel = hiltViewModel(),
    reconcileOnResume: Boolean = true,
) {
    val resume = if (reconcileOnResume) model::resume else model::refreshNotificationAccess
    LifecycleResumeEffect(model.uiState) {
        resume()
        onPauseOrDispose { model.pause() }
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    val action =
        rememberCallbackActions(
            annotationId,
            model::act,
            model::takeDialNumber,
            model::reportStatus,
            resume,
        )
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            model.contactResult(it.data?.data?.takeIf { _ -> it.resultCode == Activity.RESULT_OK })
        }
    CallbackQueueForm(
        state,
        model::draft,
        onPickContact = { model.beginContactPick { picker.launch(callbackContactPickerIntent()) } },
        onChooseNumber = model::chooseContactNumber,
        onAction = action,
    )
}

@Composable
private fun rememberCallbackActions(
    annotationId: String?,
    onAction: (CallbackAction, CallbackRecord?, String?) -> Unit,
    takeDialNumber: () -> String?,
    reportStatus: (Int) -> Unit,
    onPermissionResult: () -> Unit,
): (CallbackAction, CallbackRecord?) -> Unit {
    val context = LocalContext.current
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            permissionRequested = true
            onPermissionResult()
        }
    return { action, row ->
        when (action) {
            CallbackAction.PERMISSION -> {
                if (
                    permissionRequested ||
                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                            PackageManager.PERMISSION_GRANTED
                ) {
                    openCallbackSettings(context, reportStatus)
                } else {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            CallbackAction.NOTIFICATION_SETTINGS -> openCallbackSettings(context, reportStatus)

            CallbackAction.CONFIRM_DIAL ->
                takeDialNumber()?.let { number ->
                    openCallbackActivity(
                        context,
                        callbackDialIntent(number),
                        R.string.callback_dial_failed,
                        reportStatus,
                    )
                }

            else -> onAction(action, row, annotationId)
        }
    }
}

internal fun callbackDialIntent(number: String): Intent =
    Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", CallbackPolicy.dialable(number), null))

internal fun callbackNotificationSettingsIntent(
    packageName: String,
    channelExists: Boolean,
): Intent {
    val action =
        if (channelExists) {
            Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
        } else {
            Settings.ACTION_APP_NOTIFICATION_SETTINGS
        }
    return Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE, packageName).apply {
        if (channelExists) putExtra(Settings.EXTRA_CHANNEL_ID, AndroidCallbackNotifications.CHANNEL)
    }
}

private fun openCallbackSettings(context: Context, reportStatus: (Int) -> Unit) {
    val manager = context.getSystemService(NotificationManager::class.java)
    val channelExists =
        manager?.getNotificationChannel(AndroidCallbackNotifications.CHANNEL) != null
    val appAllowed = manager?.areNotificationsEnabled() == true
    openCallbackActivity(
        context,
        callbackNotificationSettingsIntent(context.packageName, channelExists && appAllowed),
        R.string.callback_settings_failed,
        reportStatus,
    )
}

private fun openCallbackActivity(
    context: Context,
    intent: Intent,
    @StringRes failure: Int,
    reportStatus: (Int) -> Unit,
) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        reportStatus(failure)
    } catch (_: SecurityException) {
        reportStatus(failure)
    }
}

@Composable
internal fun CallbackQueueForm(
    state: CallbackUiState,
    onDraft: (CallbackDraft) -> Unit,
    onPickContact: (() -> Unit)? = null,
    onChooseNumber: (String?) -> Unit = {},
    onAction: (CallbackAction, CallbackRecord?) -> Unit,
) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.callback_intro))
        Text(stringResource(state.status), Modifier.testTag("callback_status"))
        CallbackAccessPanel(state, onAction)
        val draft = state.draft
        if (draft != null) {
            val editable = !state.busy && !state.pickingContact
            CallbackEditor(draft, editable, onDraft, onPickContact)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(
                    stringResource(R.string.callback_save),
                    "callback_save",
                    editable,
                    {
                        focus.clearFocus()
                        keyboard?.hide()
                        onAction(CallbackAction.SAVE, null)
                    },
                )
                ActionButton(
                    stringResource(android.R.string.cancel),
                    "callback_cancel",
                    editable,
                    {
                        focus.clearFocus()
                        keyboard?.hide()
                        onAction(CallbackAction.CANCEL, null)
                    },
                    style = ButtonStyle.Outlined,
                )
            }
        } else {
            ActionButton(
                stringResource(R.string.callback_add),
                "callback_add",
                !state.busy,
                { onAction(CallbackAction.NEW, null) },
            )
            CallTypeOption(
                "callback_completed",
                stringResource(R.string.callback_show_completed),
                state.completed,
                { onAction(CallbackAction.SHOW_COMPLETED, null) },
                enabled = !state.busy,
            )
            Text(stringResource(R.string.callback_count, state.count, CallbackPolicy.MAX_RECORDS))
            if (state.rows.isEmpty()) Text(stringResource(R.string.callback_empty))
            state.rows.forEach { CallbackRowPanel(it, !state.busy, onAction) }
            CallbackPages(state, onAction)
        }
    }
    state.dialog?.let { selected ->
        CallbackConfirmation(state.dial, selected, onAction)
    }
    state.contactChoices?.let { CallbackNumberChoice(it, onChooseNumber) }
}

@Composable
private fun CallbackNumberChoice(choices: CallbackPhoneChoices, onChoose: (String?) -> Unit) {
    AlertDialog(
        onDismissRequest = { onChoose(null) },
        title = { Text(stringResource(R.string.callback_contact_choose)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).sensitiveContent()) {
                choices.numbers.forEachIndexed { index, number ->
                    ActionButton(
                        number,
                        "callback_contact_number_$index",
                        true,
                        { onChoose(number) },
                    )
                }
            }
        },
        confirmButton = {
            ActionButton(
                stringResource(android.R.string.cancel),
                "callback_contact_cancel",
                true,
                { onChoose(null) },
            )
        },
    )
}

@Composable
private fun CallbackPages(
    state: CallbackUiState,
    onAction: (CallbackAction, CallbackRecord?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.journal_page, state.page + 1, state.pages))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(
                stringResource(R.string.journal_newer),
                "callback_newer",
                !state.busy && state.page > 0,
                { onAction(CallbackAction.NEWER, null) },
                style = ButtonStyle.Outlined,
            )
            ActionButton(
                stringResource(R.string.journal_older),
                "callback_older",
                !state.busy && state.page + 1 < state.pages,
                { onAction(CallbackAction.OLDER, null) },
                style = ButtonStyle.Outlined,
            )
        }
    }
}

@Composable
private fun CallbackAccessPanel(
    state: CallbackUiState,
    onAction: (CallbackAction, CallbackRecord?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val status =
            when (state.notificationAccess) {
                CallbackNotificationAccess.AVAILABLE -> R.string.callback_notifications_available

                CallbackNotificationAccess.PERMISSION_REQUIRED ->
                    R.string.callback_notifications_blocked

                CallbackNotificationAccess.APP_BLOCKED ->
                    R.string.callback_notifications_app_blocked

                CallbackNotificationAccess.CHANNEL_BLOCKED ->
                    R.string.callback_notifications_channel_blocked
            }
        Text(stringResource(status), Modifier.testTag("callback_notification_access"))
        if (state.notificationAccess == CallbackNotificationAccess.PERMISSION_REQUIRED) {
            ActionButton(
                stringResource(R.string.callback_permission),
                "callback_permission",
                !state.busy,
                { onAction(CallbackAction.PERMISSION, null) },
            )
        }
        ActionButton(
            stringResource(R.string.callback_settings),
            "callback_notification_settings",
            !state.busy,
            { onAction(CallbackAction.NOTIFICATION_SETTINGS, null) },
            style = ButtonStyle.Outlined,
        )
    }
}

@Composable
private fun CallbackConfirmation(
    dial: Boolean,
    row: CallbackRecord,
    onAction: (CallbackAction, CallbackRecord?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onAction(CallbackAction.DISMISS, null) },
        title = {
            Text(stringResource(if (dial) R.string.callback_dial else R.string.callback_delete))
        },
        text = {
            Text(
                stringResource(
                    if (dial) R.string.callback_dial_review else R.string.callback_delete_review,
                    if (dial) row.number.orEmpty() else row.label,
                ),
                Modifier.sensitiveContent(),
            )
        },
        confirmButton = {
            ActionButton(
                stringResource(if (dial) R.string.callback_dial else R.string.callback_delete),
                "callback_confirm",
                true,
                {
                    onAction(
                        if (dial) CallbackAction.CONFIRM_DIAL else CallbackAction.CONFIRM_DELETE,
                        row,
                    )
                },
            )
        },
        dismissButton = {
            ActionButton(
                stringResource(android.R.string.cancel),
                "callback_dismiss",
                true,
                { onAction(CallbackAction.DISMISS, null) },
                style = ButtonStyle.Outlined,
            )
        },
    )
}
