// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent

internal enum class GenericEntryDestination {
    JOURNAL,
}

internal data class GenericEntryRequest(
    val destination: GenericEntryDestination,
    val callerPackage: String?,
    val extraKeys: Set<String> = emptySet(),
) {
    override fun toString(): String = "GenericEntryRequest(destination=$destination)"
}

internal sealed interface GenericEntryOutcome {
    data class Ready(val pendingIntent: PendingIntent) : GenericEntryOutcome

    data object Unavailable : GenericEntryOutcome

    data object Disabled : GenericEntryOutcome

    data object Unauthorized : GenericEntryOutcome

    data object InvalidRequest : GenericEntryOutcome
}

internal fun interface AppFunctionAuthorizationChecker {
    fun isAuthorized(expectedPackage: String, callerPackage: String?): Boolean
}

internal object SamePackageCallerPolicy : AppFunctionAuthorizationChecker {
    override fun isAuthorized(expectedPackage: String, callerPackage: String?): Boolean =
        expectedPackage.isNotBlank() && callerPackage == expectedPackage
}

/**
 * Disabled-by-default generic entry harness for Android AppFunctions experiments. Returns only a
 * fixed immutable Journal PendingIntent with empty extras and zero write authority.
 */
internal class GenericEntryAppFunctions(
    private val context: Context,
    private val hostAvailable: () -> Boolean,
    private val enabled: () -> Boolean = { false },
    private val authorization: AppFunctionAuthorizationChecker = SamePackageCallerPolicy,
) {
    fun resolveEntry(request: GenericEntryRequest): GenericEntryOutcome {
        if (!hostAvailable()) return GenericEntryOutcome.Unavailable
        if (!enabled()) return GenericEntryOutcome.Disabled
        if (!authorization.isAuthorized(context.packageName, request.callerPackage)) {
            return GenericEntryOutcome.Unauthorized
        }
        if (
            request.extraKeys.isNotEmpty() || request.destination != GenericEntryDestination.JOURNAL
        ) {
            return GenericEntryOutcome.InvalidRequest
        }
        val intent = buildEntryIntent(context.packageName)
        val pendingIntent =
            PendingIntent.getActivity(
                context,
                JOURNAL_ENTRY_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        return GenericEntryOutcome.Ready(pendingIntent)
    }

    companion object {
        const val JOURNAL_ENTRY_REQUEST_CODE = 32_001

        fun buildEntryIntent(packageName: String): Intent {
            require(packageName.isNotBlank()) { "Package name required" }
            return Intent()
                .setComponent(ComponentName(packageName, JournalShortcutActivity::class.java.name))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
    }
}
