// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

internal data class HomeDestinationReadiness(
    val configured: Int,
    val ready: Int,
    val missingOrChanged: Int,
    val unverified: Int,
)

/** No provider access means unknown, never an empty destination set. */
internal fun homeDestinationReadiness(
    expected: Map<Long, String?>,
    available: Map<Long, String?>?,
): HomeDestinationReadiness? {
    if (available == null) return null
    var ready = 0
    var missing = 0
    var unverified = 0
    for ((id, binding) in expected) {
        when {
            id !in available -> missing++
            binding == null || available[id] == null -> unverified++
            binding != available[id] -> missing++
            else -> ready++
        }
    }
    return HomeDestinationReadiness(expected.size, ready, missing, unverified)
}
