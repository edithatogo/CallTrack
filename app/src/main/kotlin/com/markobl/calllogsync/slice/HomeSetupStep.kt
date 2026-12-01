// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

internal enum class HomeSetupStep {
    AllowCalendarAccess,
    ChooseCalendar,
    CheckCalendar,
    ReplaceCalendar,
    AllowCallLogAccess,
    ReadyToLog,
}

/** A suggestion from the last foreground snapshot, never permission or delivery authority. */
internal fun homeSetupStep(
    calendarAccess: Boolean,
    manualSelected: Boolean,
    manualWritable: Boolean?,
    callLogAccess: Boolean,
): HomeSetupStep =
    when {
        !calendarAccess -> HomeSetupStep.AllowCalendarAccess
        !manualSelected -> HomeSetupStep.ChooseCalendar
        manualWritable == null -> HomeSetupStep.CheckCalendar
        !manualWritable -> HomeSetupStep.ReplaceCalendar
        !callLogAccess -> HomeSetupStep.AllowCallLogAccess
        else -> HomeSetupStep.ReadyToLog
    }
