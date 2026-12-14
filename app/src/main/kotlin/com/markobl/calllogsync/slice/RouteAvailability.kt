// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager

/** Only add holds to the exact activation we inspected. Never revive or replace one here. */
internal fun AndroidActivationStore.checkedSettings(context: Context): ActivationControl.Settings? {
    val control = ActivationControl(this)
    val saved = control.current() ?: return null
    val configured = saved.destinations.values.flatten().toSet()
    val exact = configured.filter(::isAccount)
    val missing =
        if (exact.isEmpty()) {
            emptySet()
        } else {
            exact.toSet() - AccountDirectory.read(context).available
        }
    val bindings =
        if (context.calendarPermissions()) {
            val sink = AndroidCalendarSink(context)
            saved.destinations.keys
                .mapNotNull { id ->
                    sink.writableBinding(id)?.let { id to it }
                }
                .toMap()
        } else {
            // Shared permission loss blocks the provider. It does not establish replacement.
            saved.calendarBindings
        }
    val checked = saved.withUnavailableRoutes(bindings, missing)
    if (checked === saved) return saved
    return synchronized(DurableDelivery.DELIVERY_LOCK) {
        val current = get()
        if (saved.same(current)) {
            put(checked)
            checked
        } else {
            current
        }
    }
}

private fun Context.calendarPermissions() =
    checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
        checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED
