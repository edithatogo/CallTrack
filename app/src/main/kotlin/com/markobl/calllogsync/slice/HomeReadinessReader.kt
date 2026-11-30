// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import com.markobl.calllogsync.settings.CallTrackSettings
import java.io.IOException
import kotlinx.coroutines.CancellationException

internal data class HomeAccess(
    val callLog: Boolean,
    val calendar: Boolean,
    val phoneState: Boolean,
)

internal data class HomeAttention(val pending: Long, val review: Long)

internal data class HomeReadinessSnapshot(
    val access: HomeAccess,
    val manualSelected: Boolean,
    val manualWritable: Boolean?,
    val automaticConfigured: Int,
    val destinations: HomeDestinationReadiness?,
    val attention: HomeAttention?,
    val checkedAt: Long,
)

internal fun readHomeReadiness(
    context: Context,
    settings: CallTrackSettings,
    policy: ActivationControl.Settings?,
): HomeReadinessSnapshot {
    val before = homeAccess(context)
    val choices =
        if (before.calendar) {
            readHomeValue {
                val calendars = AndroidCalendarSink(context).choices()
                calendars.associate { it.id to it.binding }
            }
        } else {
            null
        }
    val attention =
        readHomeValue {
            SqliteLedger(context).use {
                val counts = it.counts()
                HomeAttention(counts.pending, counts.review)
            }
        }
    val access = homeAccess(context)
    val available = choices.takeIf { access.calendar }
    val bindings = policy?.calendarBindings.orEmpty()
    val expected = policy?.destinations.orEmpty().keys.associateWith { bindings[it] }
    val selected = settings.hasSelectedCalendar() && settings.selectedCalendar >= 0
    return HomeReadinessSnapshot(
        access,
        selected,
        available?.containsKey(settings.selectedCalendar)?.takeIf { selected },
        expected.size,
        homeDestinationReadiness(expected, available),
        attention,
        System.currentTimeMillis(),
    )
}

private fun homeAccess(context: Context): HomeAccess {
    fun granted(permission: String): Boolean {
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }

    return HomeAccess(
        granted(Manifest.permission.READ_CALL_LOG),
        granted(Manifest.permission.READ_CALENDAR) && granted(Manifest.permission.WRITE_CALENDAR),
        granted(Manifest.permission.READ_PHONE_STATE),
    )
}

private inline fun <T> readHomeValue(block: () -> T): T? =
    try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        null
    }
