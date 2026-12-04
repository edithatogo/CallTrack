// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.markobl.calllogsync.R
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

internal enum class CallbackWorkStatus {
    UNAVAILABLE,
    ENQUEUED,
    BLOCKED,
    RUNNING,
    SUCCEEDED,
    FAILED,
    CANCELLED,
}

internal fun callbackWorkStatus(work: List<WorkInfo>): CallbackWorkStatus =
    when (work.singleOrNull()?.state) {
        WorkInfo.State.ENQUEUED -> CallbackWorkStatus.ENQUEUED
        WorkInfo.State.BLOCKED -> CallbackWorkStatus.BLOCKED
        WorkInfo.State.RUNNING -> CallbackWorkStatus.RUNNING
        WorkInfo.State.SUCCEEDED -> CallbackWorkStatus.SUCCEEDED
        WorkInfo.State.FAILED -> CallbackWorkStatus.FAILED
        WorkInfo.State.CANCELLED -> CallbackWorkStatus.CANCELLED
        null -> CallbackWorkStatus.UNAVAILABLE
    }

@Composable
internal fun CallbackWorkStatusPanel(row: CallbackRecord) {
    if (!row.pending || !row.reminderEnabled) return
    val context = LocalContext.current.applicationContext
    val work =
        remember(row.id, row.generation, context) {
            WorkManager.getInstance(context)
                .getWorkInfosForUniqueWorkFlow(CallbackWork.name(row))
                .map(::callbackWorkStatus)
                .catch { emit(CallbackWorkStatus.UNAVAILABLE) }
        }
    val status by work.collectAsStateWithLifecycle(CallbackWorkStatus.UNAVAILABLE)
    Text(
        stringResource(
            when (status) {
                CallbackWorkStatus.UNAVAILABLE -> R.string.callback_work_unavailable
                CallbackWorkStatus.ENQUEUED -> R.string.callback_work_enqueued
                CallbackWorkStatus.BLOCKED -> R.string.callback_work_blocked
                CallbackWorkStatus.RUNNING -> R.string.callback_work_running
                CallbackWorkStatus.SUCCEEDED -> R.string.callback_work_succeeded
                CallbackWorkStatus.FAILED -> R.string.callback_work_failed
                CallbackWorkStatus.CANCELLED -> R.string.callback_work_cancelled
            },
        ),
        Modifier.testTag("callback_work_status"),
    )
}
