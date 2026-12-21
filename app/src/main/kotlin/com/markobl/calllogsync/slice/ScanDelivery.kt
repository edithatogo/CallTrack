package com.markobl.calllogsync.slice

import java.util.function.BooleanSupplier

/** One bounded step; durable receipts precede progress so replay cannot duplicate inserts. */
class ScanDelivery
@JvmOverloads
constructor(
    private val source: PagedCalls.Source?,
    private val progress: Progress?,
    private val delivery: DurableDelivery?,
    private val reviews: RouteReviewStore? = null,
) {
    interface Progress {
        fun get(operation: DurableDelivery.Operation?): PagedCalls.Checkpoint?

        fun put(operation: DurableDelivery.Operation?, checkpoint: PagedCalls.Checkpoint?)
    }

    class Policy
    @JvmOverloads
    constructor(
        @JvmField val activationStart: Long,
        @JvmField val incoming: Boolean,
        @JvmField val outgoing: Boolean,
        @JvmField val missed: Boolean,
        private val sources: Set<String> = setOf(CallRecord.PHONE),
        private val rules: RouteRules = RouteRules.DEFAULT,
        private val timezone: String = "UTC",
        private val reviewSources: Set<String> = emptySet(),
        private val heldSources: Set<String> = emptySet(),
    ) {
        init {
            require(activationStart >= 0) { "Invalid activation boundary" }
        }

        private val selection = CallSelection(incoming, outgoing, missed)

        fun includes(call: CallRecord?): Boolean =
            mode(checkNotNull(call), AccountDirectory.EMPTY) == DeliveryMode.AUTOMATIC

        private val exact = sources.any(::isAccount)

        internal fun matched(call: CallRecord, directory: AccountDirectory): Set<String> =
            listOfNotNull(call.source, if (exact) directory.match(call) else null).filterTo(
                mutableSetOf(),
            ) {
                it in sources
            }

        internal fun mode(call: CallRecord, directory: AccountDirectory): DeliveryMode? {
            if (
                call.start < activationStart ||
                    !selection.accepts(call) ||
                    !rules.includes(call, timezone)
            ) {
                return null
            }
            val matches = matched(call, directory)
            if (matches.any { it in heldSources }) return DeliveryMode.HELD
            if (matches.any { it in reviewSources }) return DeliveryMode.REVIEW_REQUIRED
            if (exact && directory.affected(call, sources) && directory.match(call) !in matches) {
                return DeliveryMode.HELD
            }
            return if (matches.isEmpty()) null else DeliveryMode.AUTOMATIC
        }

        val callerDetails: CallerDetails
            get() = rules.callerDetails
    }

    class Batch(
        @JvmField val handled: Int,
        @JvmField val delivered: Int,
        @JvmField val excluded: Int,
        @JvmField val review: Int,
        @JvmField val complete: Boolean,
        @JvmField val stopped: DurableDelivery.Result?,
    )

    fun run(
        operation: DurableDelivery.Operation?,
        policy: Policy?,
        calendar: Long,
        timezone: String?,
        limit: Int,
        allowed: BooleanSupplier?,
    ): Batch {
        require(
            operation != null &&
                policy != null &&
                allowed != null &&
                limit in 1..PagedCalls.MAX_PAGE_SIZE,
        ) {
            "Invalid scan request"
        }
        return synchronized(DurableDelivery.DELIVERY_LOCK) {
            val counts = Counts()
            try {
                if (!allowed.asBoolean) {
                    return@synchronized counts.batch(stopped = DurableDelivery.Result.PAUSED)
                }
                val storage = progress!!
                var checkpoint =
                    storage.get(operation)
                        ?: PagedCalls.capture(source).also { storage.put(operation, it) }
                val rows = PagedCalls.read(source, checkpoint, limit)
                val directory = reviews?.directory() ?: AccountDirectory.EMPTY
                val page = Page(operation, policy, calendar, timezone, allowed)
                for (call in rows) {
                    if (!allowed.asBoolean) {
                        return@synchronized counts.batch(stopped = DurableDelivery.Result.PAUSED)
                    }
                    verifySource(call)
                    val stopped = page.handle(call, directory, counts)
                    if (stopped != null) return@synchronized counts.batch(stopped = stopped)
                    checkpoint = checkpoint.advance(call)
                    storage.put(operation, checkpoint)
                    counts.handled++
                }
                counts.batch(complete = checkpoint.lastId == checkpoint.upperId)
            } catch (ignored: PagedCalls.SourceChanged) {
                counts.batch(stopped = DurableDelivery.Result.SOURCE_CHANGED)
            } catch (ignored: SecurityException) {
                counts.batch(stopped = DurableDelivery.Result.PERMISSION_REQUIRED)
            } catch (ignored: RuntimeException) {
                counts.batch(stopped = DurableDelivery.Result.FAILED)
            }
        }
    }

    private inner class Page(
        private val operation: DurableDelivery.Operation,
        private val policy: Policy,
        private val calendar: Long,
        private val timezone: String?,
        private val allowed: BooleanSupplier,
    ) {
        fun handle(
            call: CallRecord,
            directory: AccountDirectory,
            counts: Counts,
        ): DurableDelivery.Result? {
            val mode = policy.mode(call, directory)
            if (mode == DeliveryMode.HELD || mode == DeliveryMode.REVIEW_REQUIRED) {
                checkNotNull(reviews).hold(call, calendar, operation.generation, mode, directory)
                counts.review++
            } else if (mode == DeliveryMode.AUTOMATIC) {
                val stopped =
                    deliver(
                        call,
                        calendar,
                        timezone,
                        operation,
                        BooleanSupplier {
                            allowed.asBoolean && (reviews == null || eligible(call, policy))
                        },
                        counts,
                        policy.callerDetails,
                    )
                if (stopped != null) return stopped
                if (reviews != null && delivery!!.previouslyConfirmed(call.key(), calendar)) {
                    reviews.verified(
                        calendar,
                        operation.generation,
                        policy.matched(call, directory),
                    )
                }
            } else {
                counts.excluded++
            }
            return null
        }

        private fun eligible(call: CallRecord, policy: Policy): Boolean {
            val current = source!!.at(PagedCalls.id(call)) ?: return false
            return reviewFingerprint(call) == reviewFingerprint(current) &&
                policy.mode(current, checkNotNull(reviews).directory()) == DeliveryMode.AUTOMATIC
        }

        private fun deliver(
            call: CallRecord,
            calendar: Long,
            timezone: String?,
            operation: DurableDelivery.Operation,
            allowed: BooleanSupplier,
            counts: Counts,
            details: CallerDetails,
        ): DurableDelivery.Result? {
            val wasConfirmed = delivery!!.previouslyConfirmed(call.key(), calendar)
            val result = delivery.deliver(call, calendar, timezone, operation, allowed, details)
            when (result) {
                DurableDelivery.Result.SAVED,
                DurableDelivery.Result.RECOVERED,
                DurableDelivery.Result.ALREADY_LOGGED -> if (!wasConfirmed) counts.delivered++

                DurableDelivery.Result.REVIEW_REQUIRED,
                DurableDelivery.Result.SOURCE_CHANGED -> counts.review++

                else -> return result
            }
            return null
        }
    }

    private fun verifySource(call: CallRecord) {
        val current = source!!.at(PagedCalls.id(call)) ?: throw PagedCalls.SourceChanged()
        if (
            call.id != current.id ||
                call.namespace != current.namespace ||
                PagedCalls.binding(call) != PagedCalls.binding(current)
        ) {
            throw PagedCalls.SourceChanged()
        }
    }

    private class Counts {
        var handled = 0
        var delivered = 0
        var excluded = 0
        var review = 0

        fun batch(complete: Boolean = false, stopped: DurableDelivery.Result? = null): Batch =
            Batch(handled, delivered, excluded, review, complete, stopped)
    }
}
