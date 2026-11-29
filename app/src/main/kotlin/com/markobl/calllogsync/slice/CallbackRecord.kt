// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

internal enum class CallbackReminderState {
    OFF,
    WAITING,
    BLOCKED,
    POSTED,
    RETRY,
}

/** User-authored work, independent of provider rows, call permissions and calendar delivery. */
internal data class CallbackRecord(
    val id: String,
    val annotationId: String?,
    val revision: Long,
    val createdAtMilliseconds: Long,
    val updatedAtMilliseconds: Long,
    val label: String,
    val number: String?,
    val dueAtMilliseconds: Long,
    val timezone: String,
    val completedAtMilliseconds: Long?,
    val reminderEnabled: Boolean,
    val generation: Long,
    val notifiedGeneration: Long,
    val reminderState: CallbackReminderState,
) {
    val pending: Boolean
        get() = completedAtMilliseconds == null

    fun needsReminder(): Boolean = pending && reminderEnabled && notifiedGeneration != generation

    override fun toString(): String =
        "CallbackRecord(revision=$revision, pending=$pending, reminderState=$reminderState)"
}

internal data class CallbackDraft(
    val label: String = "",
    val number: String = "",
    val date: String = "",
    val time: String = "",
    val timezone: String = ZoneId.systemDefault().id,
    val reminderEnabled: Boolean = false,
    val annotationId: String? = null,
    val id: String = UUID.randomUUID().toString(),
) {
    override fun toString(): String =
        "CallbackDraft(reminderEnabled=$reminderEnabled, linked=${annotationId != null})"
}

internal object CallbackPolicy {
    const val MAX_RECORDS = 1_000
    const val PAGE_SIZE = 25
    const val MAX_LABEL = 160
    const val MAX_NUMBER = 64
    const val DATE_LENGTH = 10
    const val TIME_LENGTH = 5
    private const val MAX_YEAR = 9_999
    const val SNOOZE_MILLISECONDS = 60 * 60 * 1_000L
    private val numberCharacters = Regex("[+0-9 ().-]+")
    private val dialNumber = Regex("\\+?[0-9]{3,32}")

    fun validId(id: String): Boolean = runCatching {
        UUID.fromString(id).toString() == id
    }
        .getOrDefault(false)

    fun dialable(number: String): String {
        require(number.length <= MAX_NUMBER && numberCharacters.matches(number)) {
            "Use an ordinary reviewed phone number"
        }
        val normalized = number.filter { it.isDigit() || it == '+' }
        require(dialNumber.matches(normalized)) { "Invalid phone number" }
        return normalized
    }

    fun due(draft: CallbackDraft): Long {
        require(draft.date.length == DATE_LENGTH && draft.time.length == TIME_LENGTH) {
            "Use YYYY-MM-DD and HH:MM"
        }
        val local = LocalDateTime.of(LocalDate.parse(draft.date), LocalTime.parse(draft.time))
        val zone = ZoneId.of(draft.timezone)
        val offsets = zone.rules.getValidOffsets(local)
        require(offsets.size == 1) { "Choose an unambiguous local time" }
        return local.toInstant(offsets.single()).toEpochMilli().also {
            require(it >= 0 && local.year <= MAX_YEAR) { "Unsupported due date" }
        }
    }

    fun fresh(now: Long, annotationId: String? = null): CallbackDraft {
        val zone = ZoneId.systemDefault()
        val local = Instant.ofEpochMilli(Math.addExact(now, SNOOZE_MILLISECONDS)).atZone(zone)
        return CallbackDraft(
            date = local.toLocalDate().toString(),
            time = local.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")),
            timezone = zone.id,
            annotationId = annotationId,
        )
    }

    fun edit(record: CallbackRecord): CallbackDraft {
        val local =
            Instant.ofEpochMilli(record.dueAtMilliseconds).atZone(ZoneId.of(record.timezone))
        return CallbackDraft(
            record.label,
            record.number.orEmpty(),
            local.toLocalDate().toString(),
            local.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")),
            record.timezone,
            record.reminderEnabled,
            record.annotationId,
            record.id,
        )
    }

    fun record(draft: CallbackDraft, previous: CallbackRecord?, now: Long): CallbackRecord {
        val label = draft.label.trim()
        require(label.isNotBlank() && label.length <= MAX_LABEL && label.none(Char::isISOControl)) {
            "Invalid callback label"
        }
        require(draft.annotationId == null || validId(draft.annotationId)) { "Invalid annotation" }
        require(validId(draft.id) && (previous == null || previous.id == draft.id)) {
            "Invalid callback"
        }
        val number = draft.number.trim().takeIf(String::isNotEmpty)?.also { dialable(it) }
        return CallbackRecord(
            draft.id,
            draft.annotationId,
            Math.addExact(previous?.revision ?: 0, 1),
            previous?.createdAtMilliseconds ?: now,
            now,
            label,
            number,
            due(draft),
            draft.timezone,
            previous?.completedAtMilliseconds,
            draft.reminderEnabled && previous?.pending != false,
            Math.addExact(previous?.generation ?: 0, 1),
            previous?.notifiedGeneration ?: 0,
            if (draft.reminderEnabled && previous?.pending != false) {
                CallbackReminderState.WAITING
            } else {
                CallbackReminderState.OFF
            },
        )
    }
}
