// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

internal data class HomeLoggingStatus(
    val policyEnabled: Boolean,
    val lastAttempt: HomeLoggingAttempt?,
)

internal data class HomeLoggingAttempt(val code: WorkStatus.Code, val at: Long, val review: Int)

/** The home screen exposes only the saved policy and the matching local attempt, not a receipt. */
internal fun homeLoggingStatus(
    policyGeneration: Long?,
    policyEnabled: Boolean,
    attempt: WorkStatus?,
): HomeLoggingStatus =
    HomeLoggingStatus(
        policyEnabled = policyGeneration != null && policyEnabled,
        lastAttempt =
            attempt?.takeIf { it.generation == policyGeneration }?.let {
                HomeLoggingAttempt(it.code, it.at, it.review)
            },
    )
