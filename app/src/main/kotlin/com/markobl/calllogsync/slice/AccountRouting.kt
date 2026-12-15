// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import android.os.UserManager
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

internal enum class SourceCoverage {
    REGISTERED,
    OBSERVED,
    UNAVAILABLE,
    ACCESS_REQUIRED,
    DISCOVERED,
}

internal enum class DeliveryEvidence {
    UNRESOLVED,
    INSERTED,
    LOCAL_READBACK,
}

enum class DeliveryMode {
    AUTOMATIC,
    REVIEW_REQUIRED,
    HELD,
}

internal data class CalendarRoute(
    val source: String,
    val calendar: Long,
    val rules: RouteRules,
    val mode: DeliveryMode,
)

internal fun accountDigest(vararg parts: String?) =
    CallEvent.hash(parts.joinToString("") { CallEvent.field(it) })

// The prefix lets a changed subscription hold the affected route even if its label is reused.
internal data class CallSourceIdentity(
    val profile: String,
    val component: String,
    val opaqueId: String,
    val group: String,
    val subscription: Int?,
) {
    val handle = accountDigest(profile, component, opaqueId)
    val token =
        "account-v1:${accountDigest(group)}:$handle:${accountDigest(subscription?.toString())}"

    override fun toString() = "CallSourceIdentity(redacted)"
}

internal fun isAccount(id: String) = id.startsWith("account-v1:")

class AccountDirectory
internal constructor(
    private val profile: String,
    accounts: List<CallSourceIdentity>,
    internal val labels: Map<String, String> = emptyMap(),
) {
    private val byHandle =
        accounts
            .filter {
                it.profile == profile && it.opaqueId.isNotBlank() && it.component.isNotBlank()
            }
            .groupBy { it.handle }
    internal val available = byHandle.values.mapNotNull { it.singleOrNull()?.token }.toSet()

    private fun handle(call: CallRecord) =
        accountDigest(profile, call.accountComponent, call.phoneAccountId)

    internal fun match(call: CallRecord): String? =
        match(call.accountComponent, call.phoneAccountId, call.source)

    internal fun match(component: String?, id: String?, group: String?): String? =
        byHandle[accountDigest(profile, component, id)]
            ?.singleOrNull()
            ?.takeIf { it.group == group }
            ?.token

    internal fun affected(call: CallRecord, selection: Set<String>): Boolean {
        val prefix = "account-v1:${accountDigest(call.source)}:"
        val handle = handle(call)
        return selection.any {
            it.startsWith(prefix) &&
                (it.startsWith("$prefix$handle:") ||
                    (match(call) == null && it !in available) ||
                    call.accountComponent.isNullOrBlank() ||
                    call.phoneAccountId.isNullOrBlank())
        }
    }

    internal companion object {
        val EMPTY = AccountDirectory("", emptyList())

        fun read(context: Context): AccountDirectory {
            if (
                context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) !=
                    PackageManager.PERMISSION_GRANTED
            ) {
                return EMPTY
            }
            return try {
                val profile =
                    context
                        .getSystemService(UserManager::class.java)
                        ?.getSerialNumberForUser(Process.myUserHandle())
                        ?.takeIf { it >= 0 }
                        ?.toString() ?: error("Profile unavailable")
                val telecom =
                    context.getSystemService(TelecomManager::class.java)
                        ?: error("Telecom unavailable")
                val telephony = context.getSystemService(TelephonyManager::class.java)
                val labels = mutableMapOf<String, String>()
                val accounts =
                    telecom.callCapablePhoneAccounts.mapNotNull { handle ->
                        readAccount(context, profile, handle, telecom, telephony, labels)
                    }
                AccountDirectory(profile, accounts, labels)
            } catch (_: RuntimeException) {
                EMPTY
            }
        }

        private fun readAccount(
            context: Context,
            profile: String,
            handle: PhoneAccountHandle,
            telecom: TelecomManager,
            telephony: TelephonyManager?,
            labels: MutableMap<String, String>,
        ): CallSourceIdentity? {
            if (handle.userHandle != Process.myUserHandle() || handle.id.isNullOrBlank()) {
                return null
            }
            return try {
                val sub =
                    try {
                        telephony
                            ?.getSubscriptionId(handle)
                            ?.takeIf(SubscriptionManager::isValidSubscriptionId)
                    } catch (_: SecurityException) {
                        null
                    }
                val account =
                    try {
                        telecom.getPhoneAccount(handle)
                    } catch (_: SecurityException) {
                        null
                    }
                if (account?.isEnabled == false || (account == null && sub == null)) {
                    null
                } else {
                    val sim =
                        sub != null ||
                            account?.hasCapabilities(
                                PhoneAccount.CAPABILITY_SIM_SUBSCRIPTION,
                            ) == true
                    val group = if (sim) CallRecord.PHONE else handle.componentName.packageName
                    val source =
                        CallSourceIdentity(
                            profile,
                            handle.componentName.flattenToString(),
                            handle.id,
                            group,
                            sub,
                        )
                    labels[source.token] =
                        account?.label?.toString()?.takeIf { it.isNotBlank() }
                            ?: context.getString(
                                com.markobl.calllogsync.R.string.auto_source_phone,
                            )
                    source
                }
            } catch (_: RuntimeException) {
                null
            }
        }
    }
}

internal fun reviewFingerprint(call: CallRecord) =
    accountDigest(
        PagedCalls.binding(call),
        call.accountComponent,
        call.phoneAccountId,
        call.name,
        call.telecomUuid,
    )

internal fun reviewRows(
    rows: List<CallRecord>,
    policy: ScanDelivery.Policy,
    directory: AccountDirectory,
): List<CallRecord> =
    rows
        .filter {
            policy.mode(it, directory) in
                setOf(DeliveryMode.AUTOMATIC, DeliveryMode.REVIEW_REQUIRED)
        }
        .distinctBy { it.key() }
        .sortedWith(
            compareByDescending<CallRecord> { it.start }.thenByDescending { PagedCalls.id(it) },
        )
