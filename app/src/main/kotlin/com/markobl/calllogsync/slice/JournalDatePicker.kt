// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

internal val journalPickerYears = 1900..2100

internal fun journalPickerInitialMillis(value: String, reference: LocalDate): Long? {
    val entered =
        try {
            LocalDate.parse(value.trim()).takeIf { it.year in journalPickerYears }
        } catch (_: DateTimeParseException) {
            null
        }
    val selected = entered ?: reference.takeIf { it.year in journalPickerYears }
    return selected?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
}

/** Material date-picker values encode calendar days at UTC midnight, not local instants. */
internal fun journalPickerDate(milliseconds: Long): String =
    Instant.ofEpochMilli(milliseconds).atOffset(ZoneOffset.UTC).toLocalDate().toString()
