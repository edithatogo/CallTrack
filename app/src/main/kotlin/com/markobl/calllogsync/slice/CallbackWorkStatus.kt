// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.markobl.calllogsync.R
import java.text.DateFormat
import java.util.Date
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

internal data class WorkDiagnostics(
    val status: CallbackWorkStatus = CallbackWorkStatus.UNAVAILABLE,
    val eligibleAt: Long? = null,
    @get:StringRes val stopReason: Int? = null,
)

internal fun workDiagnostics(work: List<WorkInfo>): WorkDiagnostics {
    val request = work.singleOrNull() ?: return WorkDiagnostics()
    return WorkDiagnostics(
        callbackWorkStatus(work),
        request.nextScheduleTimeMillis.takeIf {
            request.state == WorkInfo.State.ENQUEUED && it in 1 until Long.MAX_VALUE
        },
        stopReasonLabel(request.stopReason),
    )
}

@StringRes
private fun stopReasonLabel(reason: Int): Int? =
    when (reason) {
        WorkInfo.STOP_REASON_NOT_STOPPED,
        WorkInfo.STOP_REASON_UNKNOWN -> null

        WorkInfo.STOP_REASON_QUOTA -> R.string.work_stop_quota

        WorkInfo.STOP_REASON_TIMEOUT,
        WorkInfo.STOP_REASON_FOREGROUND_SERVICE_TIMEOUT -> R.string.work_stop_timeout

        WorkInfo.STOP_REASON_BACKGROUND_RESTRICTION,
        WorkInfo.STOP_REASON_APP_STANDBY,
        WorkInfo.STOP_REASON_DEVICE_STATE -> R.string.work_stop_device

        else -> R.string.work_previous_attempt_stopped
    }

@Composable
internal fun CallbackWorkStatusPanel(row: CallbackRecord) {
    if (!row.pending || !row.reminderEnabled) return
    PendingWorkStatusPanel(CallbackWork.name(row), "callback_work_status")
}

@Composable
internal fun PendingWorkStatusPanel(name: String, tag: String) {
    val context = LocalContext.current.applicationContext
    val work =
        remember(name, context) {
            WorkManager.getInstance(context)
                .getWorkInfosForUniqueWorkFlow(name)
                .map(::workDiagnostics)
                .catch { emit(WorkDiagnostics()) }
        }
    val status by work.collectAsStateWithLifecycle(WorkDiagnostics())
    Column {
        AutomaticStatusLine(
            stringResource(
                when (status.status) {
                    CallbackWorkStatus.UNAVAILABLE -> R.string.callback_work_unavailable
                    CallbackWorkStatus.ENQUEUED -> R.string.callback_work_enqueued
                    CallbackWorkStatus.BLOCKED -> R.string.callback_work_blocked
                    CallbackWorkStatus.RUNNING -> R.string.callback_work_running
                    CallbackWorkStatus.SUCCEEDED -> R.string.callback_work_succeeded
                    CallbackWorkStatus.FAILED -> R.string.callback_work_failed
                    CallbackWorkStatus.CANCELLED -> R.string.callback_work_cancelled
                },
            ),
            tag,
        )
        status.eligibleAt?.let { at ->
            val time = remember(at) { DateFormat.getDateTimeInstance().format(Date(at)) }
            Text(stringResource(R.string.work_earliest_eligibility, time))
        }
        status.stopReason?.let { Text(stringResource(it)) }
    }
}
