// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext

internal data class ReviewedRow(
    val id: Long,
    val start: Long,
    val source: String,
    val fingerprint: String,
)

internal data class ReviewedCalls(
    val sources: Set<String>,
    val calendar: Long,
    val binding: String,
    val generation: Long,
    val timezone: String,
    val latest: Boolean,
    val rows: List<ReviewedRow>,
    val excluded: Int,
    val partial: Boolean,
    val details: CallerDetails,
)

private const val MAX_REVIEW = 50

/** Retain only the bounded references while this review is open. */
internal class ReviewedCallWriter(private val context: Context) {
    private val control = ActivationControl(AndroidActivationStore(context))
    private val history = AndroidJournalDataSource(context)

    suspend fun preview(
        sources: Set<String>,
        calendar: Long,
        binding: String,
        latest: Boolean,
    ): ReviewedCalls =
        withContext(Dispatchers.IO) {
            require(sources.isNotEmpty() && context.unlocked())
            val settings = control.current()
            val zone = settings?.timezone ?: TimeZone.getDefault().id
            val rules =
                settings?.routingRules?.get(calendar)
                    ?: RouteRules(callerDetails = CallerDetails.NONE)
            val policy =
                ScanDelivery.Policy(
                    0,
                    settings?.incoming ?: true,
                    settings?.outgoing ?: true,
                    settings?.missed ?: true,
                    sources,
                    rules,
                    zone,
                )
            check(AndroidCalendarSink(context).writableBinding(calendar) == binding)
            val directory = AccountDirectory.read(context)
            check(directory.available.containsAll(sources.filter(::isAccount)))
            val snapshot = history.read()
            val matches = reviewRows(snapshot.calls, policy, directory)
            val rows =
                matches.take(if (latest) 1 else MAX_REVIEW).map { call ->
                    val source =
                        directory.match(call)?.takeIf { it in sources } ?: checkNotNull(call.source)
                    ReviewedRow(PagedCalls.id(call), call.start, source, reviewFingerprint(call))
                }
            ReviewedCalls(
                sources.toSet(),
                calendar,
                binding,
                settings?.generation ?: 0,
                zone,
                latest,
                rows,
                snapshot.calls.size - matches.size,
                snapshot.truncated || (!latest && matches.size > MAX_REVIEW),
                rules.callerDetails,
            )
        }

    private fun read(source: AndroidCallLogSource, row: ReviewedRow): CallRecord? =
        source.at(row.id)?.takeIf { current ->
            reviewFingerprint(current) == row.fingerprint &&
                (if (isAccount(row.source)) {
                    AccountDirectory.read(context).match(current)
                } else {
                    current.source
                }) == row.source
        }

    suspend fun confirm(plan: ReviewedCalls): Int =
        withContext(Dispatchers.IO) {
            check(
                plan.rows.isNotEmpty() &&
                    plan == preview(plan.sources, plan.calendar, plan.binding, plan.latest),
            )
            val job = currentCoroutineContext().job
            val source = AndroidCallLogSource(context, true)
            val sink = AndroidCalendarSink(context, mapOf(plan.calendar to plan.binding))
            SqliteLedger(context).use { ledger ->
                val writer = DurableDelivery(ledger.outbox(), sink)
                var verified = 0
                for (row in plan.rows) {
                    job.ensureActive()
                    val call = read(source, row) ?: return@use verified
                    val result =
                        writer.deliver(
                            call,
                            plan.calendar,
                            plan.timezone,
                            null,
                            {
                                job.isActive &&
                                    context.unlocked() &&
                                    (control.current()?.generation ?: 0L) == plan.generation &&
                                    read(source, row) != null &&
                                    sink.writable(plan.calendar)
                            },
                            plan.details,
                        )
                    if (result.evidence() != DeliveryEvidence.LOCAL_READBACK) break
                    verified++
                }
                verified
            }
        }
}
