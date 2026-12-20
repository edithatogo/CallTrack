// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telecom.TelecomManager
import com.markobl.calllogsync.R

/** Package visibility finds candidates. An attributed Android row is evidence of shared history. */
internal object AndroidCallSources {
    data class App(
        val packageName: String,
        val label: String,
        val observed: Boolean,
        val installed: Boolean = true,
    ) {
        fun option(context: Context): CalendarDestinationOption {
            val status =
                if (observed) R.string.auto_source_observed else R.string.auto_source_unverified
            return CalendarDestinationOption(packageName, context.getString(status, label))
        }
    }

    private val common =
        setOf(
            "com.facebook.orca",
            "com.microsoft.teams",
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.thoughtcrime.securesms",
            "org.telegram.messenger",
            "org.telegram.messenger.web",
        )

    fun apps(context: Context, configured: Set<String> = emptySet()): List<App> {
        val observed =
            try {
                AndroidCallLogSource(context, true).observedAppPackages()
            } catch (_: RuntimeException) {
                // Discovery can still show installed candidates while history access is
                // unavailable.
                emptySet()
            }
        return catalog(context.packageManager, configured, observed, configured)
    }

    /** Restore can review installed apps without inspecting call rows. */
    fun installedApps(context: Context, requested: Set<String>): List<App> =
        catalog(context.packageManager, requested, emptySet(), emptySet())

    private fun catalog(
        manager: PackageManager,
        requested: Set<String>,
        observed: Set<String>,
        retainUnavailable: Set<String>,
    ): List<App> {
        val advertised =
            try {
                manager
                    .queryIntentActivities(
                        Intent(TelecomManager.ACTION_CALL_BACK),
                        PackageManager.ResolveInfoFlags.of(0),
                    )
                    .map { it.activityInfo.packageName }
            } catch (_: RuntimeException) {
                // The optional callback catalog must not block other discovery sources.
                emptyList()
            }
        return (common + advertised + observed + requested - CallRecord.PHONE)
            .mapNotNull { id ->
                val label =
                    try {
                        manager
                            .getApplicationInfo(id, PackageManager.ApplicationInfoFlags.of(0))
                            .loadLabel(manager)
                            .toString()
                    } catch (_: PackageManager.NameNotFoundException) {
                        null
                    } catch (_: RuntimeException) {
                        null
                    }
                if (label == null && id !in observed && id !in retainUnavailable) {
                    return@mapNotNull null
                }
                App(id, label ?: id, id in observed, label != null)
            }
            .sortedWith(compareBy({ it.label }, { it.packageName }))
    }
}
