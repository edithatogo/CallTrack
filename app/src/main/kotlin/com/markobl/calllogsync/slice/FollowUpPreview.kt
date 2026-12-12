// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

internal const val FOLLOW_UP_PREVIEW_LIMIT = 10
private const val FOLLOW_UP_PREVIEW_LABEL_LIMIT = 160

/** A transient read-only preview, not a source identity or navigation token. */
internal data class FollowUpPreviewRow(val whenMillis: Long, val label: String?) {
    override fun toString(): String = "FollowUpPreviewRow(redacted)"
}

/** The bounded Journal snapshot is already ordered newest first. Never copy a phone number. */
internal fun missedFollowUpRows(calls: List<CallRecord>): List<FollowUpPreviewRow> =
    calls
        .asSequence()
        .filter { it.type == CallRecord.MISSED }
        .take(FOLLOW_UP_PREVIEW_LIMIT)
        .map { call ->
            val label = call.name?.takeIf { call.identityAllowed && it.isNotBlank() }
            FollowUpPreviewRow(
                call.start,
                label?.take(FOLLOW_UP_PREVIEW_LABEL_LIMIT)?.trimEnd { it.isHighSurrogate() },
            )
        }
        .toList()
