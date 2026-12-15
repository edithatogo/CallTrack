// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.sensitiveContent
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import java.math.BigInteger
import java.util.Locale

@Composable
internal fun JournalSummaryPanel(
    results: JournalResults,
    canChangeWorkingHours: Boolean,
    onWorkingHours: ((JournalWorkingHours?) -> Unit)?,
) {
    StatusCard {
        SectionHeading(stringResource(R.string.journal_summary))
        Text(
            stringResource(
                R.string.journal_coverage,
                results.count,
                results.loaded,
                results.captured,
                results.timezone,
            ),
        )
        if (results.truncated) {
            Text(stringResource(R.string.journal_truncated, CallJournal.MAX_CALLS))
        }
        val totals = results.summary
        Text(stringResource(R.string.journal_actual_seconds, journalDuration(totals.seconds)))
        Text(
            stringResource(
                R.string.journal_counts,
                totals.incoming,
                totals.outgoing,
                totals.missed,
                totals.other,
            ),
        )
        Text(stringResource(R.string.journal_duration_explanation))
        RecordedIntervalsText(totals.recordedIntervals)
        if (onWorkingHours != null) {
            JournalWorkingHoursControls(totals.workingHours, canChangeWorkingHours, onWorkingHours)
        }
        SectionHeading(stringResource(R.string.journal_by_source))
        totals.sources.take(SUMMARY_GROUP_LIMIT).forEach {
            Text(
                stringResource(
                    R.string.journal_group,
                    journalSourceLabel(it.label),
                    it.count,
                    journalDuration(it.seconds),
                ),
            )
        }
        if (totals.sources.size > SUMMARY_GROUP_LIMIT) {
            Text(stringResource(R.string.journal_more_sources))
        }
        SectionHeading(stringResource(R.string.journal_by_day, SUMMARY_DAY_LIMIT))
        totals.days.take(SUMMARY_DAY_LIMIT).forEach {
            Text(
                stringResource(
                    R.string.journal_group,
                    it.label,
                    it.count,
                    journalDuration(it.seconds),
                ),
            )
        }
    }
}

@Composable
private fun RecordedIntervalsText(intervals: RecordedCallIntervals) {
    Column {
        Text(
            stringResource(
                R.string.journal_recorded_intervals,
                journalDuration(intervals.coveredMillis / MILLIS_PER_SECOND),
                journalDuration(intervals.excessMillis / MILLIS_PER_SECOND),
            ),
            Modifier.testTag("journal_recorded_intervals"),
        )
        Text(stringResource(R.string.journal_recorded_intervals_scope))
    }
}

@Composable
internal fun JournalExportPanel(
    state: JournalUiState,
    onOptions: (JournalExportOptions) -> Unit,
    onExport: (JournalExportFormat) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading(stringResource(R.string.journal_export))
        Text(stringResource(R.string.journal_export_explanation, state.results?.count ?: 0))
        val enabled = !state.busy && !state.choosingDocument
        val options = state.exportOptions
        CallTypeOption(
            "journal_export_names",
            stringResource(R.string.journal_export_names),
            options.includeNames,
            { onOptions(options.copy(includeNames = it)) },
            enabled = enabled,
        )
        CallTypeOption(
            "journal_export_numbers",
            stringResource(R.string.journal_export_numbers),
            options.includeNumbers,
            { onOptions(options.copy(includeNumbers = it)) },
            enabled = enabled,
        )
        Text(stringResource(R.string.journal_export_csv_text))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JournalExportFormat.entries.forEach { format ->
                ActionButton(
                    stringResource(R.string.journal_export_format, format.name),
                    "journal_export_${format.extension}",
                    state.canExport,
                    onClick = { onExport(format) },
                    style = ButtonStyle.Outlined,
                )
            }
        }
    }
}

@Composable
internal fun JournalRowsPanel(
    results: JournalResults,
    enabled: Boolean,
    onAnnotate: ((String) -> Unit)? = null,
    onDetails: ((String) -> Unit)? = null,
    onPage: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading(stringResource(R.string.journal_calls))
        Text(stringResource(R.string.journal_page, results.page + 1, results.pages))
        if (results.count == 0) Text(stringResource(R.string.journal_empty))
        results.rows.forEachIndexed { index, row ->
            StatusCard {
                Text(row.label, Modifier.testTag("journal_row_$index").sensitiveContent())
                if (row.number.isNotBlank()) Text(row.number, Modifier.sensitiveContent())
                Text(row.date)
                Text(journalSourceLabel(row.source))
                Text(
                    stringResource(
                        R.string.journal_row_duration,
                        journalTypeLabel(row.type),
                        journalDuration(BigInteger.valueOf(row.seconds)),
                    ),
                    Modifier.testTag("journal_row_duration_$index"),
                )
                if (onDetails != null && row.annotationToken.isNotEmpty()) {
                    ActionButton(
                        stringResource(R.string.journal_details_open),
                        "journal_details_$index",
                        enabled,
                        { onDetails(row.annotationToken) },
                        style = ButtonStyle.Outlined,
                    )
                }
                if (onAnnotate != null && row.annotationToken.isNotEmpty()) {
                    ActionButton(
                        stringResource(R.string.annotations_add_to_call),
                        "journal_annotate_$index",
                        enabled,
                        { onAnnotate(row.annotationToken) },
                        style = ButtonStyle.Outlined,
                    )
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(
                stringResource(R.string.journal_newer),
                "journal_newer",
                enabled && results.page > 0,
                { onPage(true) },
                style = ButtonStyle.Outlined,
            )
            ActionButton(
                stringResource(R.string.journal_older),
                "journal_older",
                enabled && results.page + 1 < results.pages,
                { onPage(false) },
                style = ButtonStyle.Outlined,
            )
        }
    }
}

@Composable
internal fun JournalDetailPanel(
    detail: JournalDetail,
    onClose: () -> Unit,
    onAnnotate: (String) -> Unit,
    onCheckDelivery: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ActionButton(
            stringResource(R.string.journal_details_close),
            "journal_details_close",
            true,
            onClose,
            style = ButtonStyle.Outlined,
        )
        SectionHeading(stringResource(R.string.journal_details_open))
        StatusCard {
            JournalDetailFacts(detail.selected)
            ActionButton(
                stringResource(R.string.annotations_add_to_call),
                "journal_details_annotate",
                true,
                { onAnnotate(detail.selected.annotationToken) },
                style = ButtonStyle.Outlined,
            )
        }
        if (onCheckDelivery != null) JournalDeliveryPanel(detail.delivery, onCheckDelivery)
        SectionHeading(stringResource(R.string.journal_related_heading))
        Text(stringResource(R.string.journal_related_scope, detail.loaded))
        if (detail.truncated) {
            Text(stringResource(R.string.journal_truncated, CallJournal.MAX_CALLS))
        }
        val count = detail.relatedCount
        if (count == null) {
            Text(stringResource(R.string.journal_related_unavailable))
        } else {
            Text(stringResource(R.string.journal_related_count, detail.related.size, count))
            detail.related.forEach { row -> StatusCard { JournalDetailFacts(row) } }
        }
    }
}

@Composable
private fun JournalDetailFacts(row: JournalRow) {
    Column(Modifier.sensitiveContent(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(row.label)
        if (row.number.isNotBlank()) Text(row.number)
        Text(row.date)
        Text(journalSourceLabel(row.source))
        Text(
            stringResource(
                R.string.journal_row_duration,
                journalTypeLabel(row.type),
                journalDuration(BigInteger.valueOf(row.seconds)),
            ),
        )
    }
}

@Composable
@ReadOnlyComposable
private fun journalDuration(seconds: BigInteger): String =
    journalDuration(seconds, LocalConfiguration.current.locales[0])

/** Presentation only: exact integer source seconds remain authoritative in summaries and files. */
internal fun journalDuration(seconds: BigInteger, locale: Locale): String {
    require(seconds.signum() >= 0) { "Negative recorded duration" }
    val (hours, remainder) = seconds.divideAndRemainder(BigInteger.valueOf(SECONDS_PER_HOUR))
    val (minutes, rest) = remainder.divideAndRemainder(BigInteger.valueOf(SECONDS_PER_MINUTE))
    val measures =
        listOf(
                Measure(hours, MeasureUnit.HOUR),
                Measure(minutes, MeasureUnit.MINUTE),
                Measure(rest, MeasureUnit.SECOND),
            )
            .filter { it.number != BigInteger.ZERO }
            .ifEmpty { listOf(Measure(BigInteger.ZERO, MeasureUnit.SECOND)) }
    return MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT)
        .formatMeasures(*measures.toTypedArray())
}

@Composable
@ReadOnlyComposable
private fun journalTypeLabel(type: Int): String =
    stringResource(
        when (type) {
            CallRecord.INCOMING -> R.string.auto_incoming
            CallRecord.OUTGOING -> R.string.auto_outgoing
            CallRecord.MISSED -> R.string.auto_missed
            else -> R.string.journal_other
        },
    )

private const val SUMMARY_DAY_LIMIT = 14
private const val SUMMARY_GROUP_LIMIT = 20
private const val SECONDS_PER_HOUR = 3_600L
private const val SECONDS_PER_MINUTE = 60L
private val MILLIS_PER_SECOND = BigInteger.valueOf(1_000L)
