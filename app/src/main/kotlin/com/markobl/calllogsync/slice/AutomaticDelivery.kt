package com.markobl.calllogsync.slice

import java.util.function.BooleanSupplier

/** One-page activation-bound runner; stale workers fail closed. */
class AutomaticDelivery
@JvmOverloads
constructor(
    private val activation: ActivationControl?,
    private val source: PagedCalls.Source?,
    private val progress: Progress?,
    private val delivery: DurableDelivery?,
    private val reviews: RouteReviewStore? = null,
) {
    interface Progress : ScanDelivery.Progress {
        fun pending(
            operation: DurableDelivery.Operation?,
            calendar: Long,
            limit: Int,
        ): List<String?>?

        fun rollover(
            operation: DurableDelivery.Operation?,
            expected: PagedCalls.Checkpoint?,
            next: PagedCalls.Checkpoint?,
        )
    }

    private val scan = ScanDelivery(source, progress, delivery, reviews)

    fun run(worker: ActivationControl.Settings?, limit: Int): ScanDelivery.Batch =
        run(worker, limit, BooleanSupplier { true })

    fun run(
        worker: ActivationControl.Settings?,
        limit: Int,
        running: BooleanSupplier?,
    ): ScanDelivery.Batch = runForCalendar(worker, worker?.calendar ?: -1, limit, running)

    fun runForCalendar(
        worker: ActivationControl.Settings?,
        calendar: Long,
        limit: Int,
        running: BooleanSupplier?,
    ): ScanDelivery.Batch {
        require(limit in 1..PagedCalls.MAX_PAGE_SIZE) { "Invalid page limit" }
        return synchronized(DurableDelivery.DELIVERY_LOCK) {
            try {
                if (!permitted(worker, running)) {
                    return@synchronized stopped(DurableDelivery.Result.PAUSED)
                }
                val settings = worker!!
                val operation = settings.operation(calendar)
                val pending = progress!!.pending(operation, calendar, limit)
                check(
                    pending != null &&
                        pending.size <= limit &&
                        HashSet(pending).size == pending.size,
                ) {
                    "Invalid pending batch"
                }
                if (pending.isNotEmpty()) {
                    return@synchronized resumePending(
                        pending,
                        calendar,
                        operation,
                        settings.policy(calendar),
                    ) {
                        permitted(worker, running)
                    }
                }
                val checkpoint = progress.get(operation)
                if (checkpoint != null && checkpoint.lastId == checkpoint.upperId) {
                    val next = PagedCalls.extend(source, checkpoint)
                    if (!permitted(worker, running)) {
                        return@synchronized stopped(DurableDelivery.Result.PAUSED)
                    }
                    progress.rollover(operation, checkpoint, next)
                }
                scan.run(
                    operation,
                    settings.policy(calendar),
                    calendar,
                    settings.timezone,
                    limit,
                ) {
                    permitted(worker, running)
                }
            } catch (ignored: PagedCalls.SourceChanged) {
                stopped(DurableDelivery.Result.SOURCE_CHANGED)
            } catch (ignored: SecurityException) {
                stopped(DurableDelivery.Result.PERMISSION_REQUIRED)
            } catch (ignored: RuntimeException) {
                stopped(DurableDelivery.Result.FAILED)
            }
        }
    }

    private fun resumePending(
        pending: List<String?>,
        calendar: Long,
        operation: DurableDelivery.Operation,
        policy: ScanDelivery.Policy,
        allowed: BooleanSupplier,
    ): ScanDelivery.Batch {
        var handled = 0
        var delivered = 0
        var review = 0
        for (key in pending) {
            check(!key.isNullOrEmpty()) { "Invalid pending key" }
            val result =
                if (reviews == null) {
                    delivery!!.resume(key, calendar, operation, allowed)
                } else {
                    delivery!!.resumeChecked(key, calendar, operation, allowed) { intent ->
                        val id = key.substringAfterLast(':').toLongOrNull()
                        val row = id?.let { source!!.at(it) }
                        row != null &&
                            row.key() == key &&
                            intent.sourceSignature == CallIdentity.signature(row) &&
                            intent.facts?.agrees(row) != false &&
                            policy.mode(row, reviews.directory()) == DeliveryMode.AUTOMATIC
                    }
                }
            when (result) {
                DurableDelivery.Result.SAVED,
                DurableDelivery.Result.RECOVERED,
                DurableDelivery.Result.ALREADY_LOGGED -> delivered++

                DurableDelivery.Result.REVIEW_REQUIRED,
                DurableDelivery.Result.SOURCE_CHANGED -> review++

                else ->
                    return ScanDelivery.Batch(
                        handled,
                        delivered,
                        0,
                        review,
                        false,
                        result,
                    )
            }
            handled++
        }
        // Recovery and source scanning remain separate invocations.
        return ScanDelivery.Batch(handled, delivered, 0, review, false, null)
    }

    private fun permitted(worker: ActivationControl.Settings?, running: BooleanSupplier?): Boolean =
        running!!.asBoolean && activation!!.allowed(worker)

    private fun stopped(result: DurableDelivery.Result): ScanDelivery.Batch =
        ScanDelivery.Batch(0, 0, 0, 0, false, result)
}
