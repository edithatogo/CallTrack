// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.time.Instant
import java.time.ZoneId

internal data class PortableCallback(
    override val id: String,
    val revision: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val label: String,
    val number: String?,
    val dueAt: Long,
    val timezone: String,
    val completedAt: Long?,
) : PortableAuthoredRecord {
    init {
        require(CallbackPolicy.validId(id) && revision in 1 until Long.MAX_VALUE) {
            "Invalid callback identity or revision"
        }
        require(createdAt >= 0 && updatedAt >= createdAt && dueAt >= 0) { "Invalid callback times" }
        require(completedAt == null || completedAt in createdAt..updatedAt) {
            "Invalid callback completion time"
        }
        require(
            label.isNotBlank() && label == label.trim() && label.length <= CallbackPolicy.MAX_LABEL,
        ) {
            "Invalid callback label"
        }
        require(label.none(Char::isISOControl)) { "Invalid callback label" }
        PortableText.validate(label)
        number?.let {
            require(it == it.trim()) { "Invalid callback number" }
            CallbackPolicy.dialable(it)
        }
        require(
            timezone.length <= MAX_CALLBACK_TIMEZONE &&
                Instant.ofEpochMilli(dueAt).atZone(ZoneId.of(timezone)).year <=
                    CallbackPolicy.MAX_YEAR,
        ) {
            "Invalid callback due date"
        }
    }

    fun restored(): CallbackRecord =
        CallbackRecord(
            id,
            null,
            revision,
            createdAt,
            updatedAt,
            label,
            number,
            dueAt,
            timezone,
            completedAt,
            false,
            0,
            0,
            CallbackReminderState.OFF,
        )

    override fun toString(): String =
        "PortableCallback(revision=$revision, completed=${completedAt != null})"

    companion object {
        fun from(record: CallbackRecord): PortableCallback =
            with(record) {
                PortableCallback(
                    id,
                    revision,
                    createdAtMilliseconds,
                    updatedAtMilliseconds,
                    label,
                    number,
                    dueAtMilliseconds,
                    timezone,
                    completedAtMilliseconds,
                )
            }
    }
}

internal const val MAX_CALLBACK_TIMEZONE = 128
