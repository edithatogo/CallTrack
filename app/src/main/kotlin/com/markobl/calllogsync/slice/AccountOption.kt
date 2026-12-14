// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import com.markobl.calllogsync.R

internal data class AccountOption(
    val token: String,
    val name: String,
    val coverage: Set<SourceCoverage>,
) {
    val available: Boolean
        get() =
            SourceCoverage.UNAVAILABLE !in coverage &&
                (!isAccount(token) || SourceCoverage.REGISTERED in coverage)

    fun option(context: Context) =
        CalendarDestinationOption(token, "$name · ${coverageLabel(context)}")

    fun coverageLabel(context: Context): String {
        val status = coverage.map {
            context.getString(
                when (it) {
                    SourceCoverage.REGISTERED -> R.string.source_registered
                    SourceCoverage.OBSERVED -> R.string.source_observed
                    SourceCoverage.UNAVAILABLE -> R.string.source_unavailable
                    SourceCoverage.ACCESS_REQUIRED -> R.string.source_access_needed
                    SourceCoverage.DISCOVERED -> R.string.source_discovered
                },
            )
        }
        val limited =
            if (
                available &&
                    SourceCoverage.OBSERVED !in coverage &&
                    SourceCoverage.ACCESS_REQUIRED !in coverage
            ) {
                listOf(context.getString(R.string.routes_not_seen))
            } else {
                emptyList()
            }
        return (status + limited).joinToString(" · ")
    }
}

internal fun sourceOptions(context: Context, configured: Set<String>): List<AccountOption> {
    val directory = AccountDirectory.read(context)
    val observed =
        try {
            AndroidCallLogSource(context, true).observedAccounts(directory)
        } catch (_: RuntimeException) {
            null
        }
    val apps = AndroidCallSources.apps(context, configured.filterNot(::isAccount).toSet())
    val options = mutableListOf<AccountOption>()
    fun coverage(id: String, status: SourceCoverage): Set<SourceCoverage> = buildSet {
        add(status)
        if (observed == null) {
            add(SourceCoverage.ACCESS_REQUIRED)
        } else if (id in observed) {
            add(SourceCoverage.OBSERVED)
        }
    }
    options +=
        AccountOption(
            CallRecord.PHONE,
            context.getString(R.string.auto_source_phone),
            coverage(CallRecord.PHONE, SourceCoverage.DISCOVERED),
        )
    directory.available.sorted().forEach { id ->
        options +=
            AccountOption(
                id,
                directory.labels.getValue(id),
                coverage(id, SourceCoverage.REGISTERED),
            )
    }
    for (app in apps) {
        val label =
            if (apps.count { it.label == app.label } > 1) {
                "${app.label} (${app.packageName})"
            } else {
                app.label
            }
        val status =
            when {
                app.installed -> SourceCoverage.DISCOVERED
                app.observed -> SourceCoverage.OBSERVED
                else -> SourceCoverage.UNAVAILABLE
            }
        val evidence = coverage(app.packageName, status)
        options +=
            AccountOption(
                app.packageName,
                label,
                if (app.observed) evidence + SourceCoverage.OBSERVED else evidence,
            )
    }
    val denied =
        context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) !=
            PackageManager.PERMISSION_GRANTED
    (configured.filter(::isAccount) - directory.available).forEachIndexed { index, id ->
        options +=
            AccountOption(
                id,
                context.getString(R.string.source_saved, index + 1),
                setOf(if (denied) SourceCoverage.ACCESS_REQUIRED else SourceCoverage.UNAVAILABLE),
            )
    }
    return labelAccounts(options) { label, number ->
        context.getString(R.string.source_named_account, label, number)
    }
}

// Account names can also match a group. The ordinal is for display only, never for routing.
internal fun labelAccounts(
    options: List<AccountOption>,
    numbered: (String, Int) -> String,
): List<AccountOption> {
    val ordinals =
        options
            .groupBy { it.name }
            .values
            .filter { it.size > 1 }
            .flatMap { sameName ->
                sameName
                    .filter { isAccount(it.token) }
                    .sortedBy { it.token }
                    .mapIndexed { index, account -> account.token to index + 1 }
            }
            .toMap()
    return options.map { option ->
        ordinals[option.token]?.let { option.copy(name = numbered(option.name, it)) } ?: option
    }
}
