// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.KeyguardManager
import android.content.Context
import com.markobl.calllogsync.settings.PendingReview
import com.markobl.calllogsync.settings.RouteReceipt

internal typealias ReviewCandidate = PendingReview

internal fun DurableDelivery.State.evidence() =
    when (this) {
        DurableDelivery.State.ATTEMPTED -> DeliveryEvidence.INSERTED
        DurableDelivery.State.CONFIRMED -> DeliveryEvidence.LOCAL_READBACK
        else -> DeliveryEvidence.UNRESOLVED
    }

internal fun DurableDelivery.Result.evidence() =
    when (this) {
        DurableDelivery.Result.SAVED,
        DurableDelivery.Result.RECOVERED,
        DurableDelivery.Result.ALREADY_LOGGED -> DeliveryEvidence.LOCAL_READBACK

        else -> DeliveryEvidence.UNRESOLVED
    }

internal fun Context.unlocked() =
    getSystemService(KeyguardManager::class.java)?.isDeviceLocked == false

/** The checkpoint advances only after a candidate or verified delivery is durable. */
class RouteReviewStore internal constructor(private val context: Context) {
    private val storage = AndroidSettingsStore(context)

    internal fun directory() = AccountDirectory.read(context)

    internal fun hold(
        call: CallRecord,
        calendar: Long,
        generation: Long,
        mode: DeliveryMode,
        directory: AccountDirectory,
    ) {
        storage.update { state ->
            val active = AndroidActivationStore.decode(state.automatic)
            check(active.enabled && active.generation == generation)
            val candidate =
                PendingReview.newBuilder()
                    .setVersion(1)
                    .setGeneration(generation)
                    .setRowId(PagedCalls.id(call))
                    .setCalendar(calendar)
                    .setStart(call.start)
                    .setFingerprint(reviewFingerprint(call))
                    .setBinding(active.calendarBindings.getValue(calendar))
                    .setSource(directory.match(call) ?: call.source.orEmpty())
                    .setHeld(mode == DeliveryMode.HELD)
                    .build()
            if (
                state.reviewsList.any {
                    it.generation == generation &&
                        it.calendar == calendar &&
                        it.rowId == candidate.rowId
                }
            ) {
                state
            } else {
                state.toBuilder().addReviews(candidate).build()
            }
        }
    }

    internal fun verified(calendar: Long, generation: Long, sources: Set<String>) {
        storage.update { state ->
            if (state.automatic.generation != generation) return@update state
            val existing = state.routeReceiptsList.filter { it.generation == generation }
            val additions = sources.map {
                RouteReceipt.newBuilder()
                    .setGeneration(generation)
                    .setSource(it)
                    .setCalendar(calendar)
                    .build()
            }
            state
                .toBuilder()
                .clearRouteReceipts()
                .addAllRouteReceipts((existing + additions).distinct())
                .build()
        }
    }

    internal fun dismiss(candidate: ReviewCandidate) =
        synchronized(DurableDelivery.DELIVERY_LOCK) {
            storage.update { state ->
                state
                    .toBuilder()
                    .clearReviews()
                    .addAllReviews(state.reviewsList - candidate)
                    .build()
            }
            Unit
        }

    private fun valid(candidate: ReviewCandidate, settings: ActivationControl.Settings): Boolean {
        if (candidate.held || candidate.version != 1 || !settings.enabled) return false
        return candidate.generation == settings.generation &&
            candidate.binding == settings.calendarBindings[candidate.calendar] &&
            candidate in storage.read().reviewsList
    }

    internal fun approve(candidate: ReviewCandidate): DeliveryEvidence =
        synchronized(DurableDelivery.DELIVERY_LOCK) {
            val settings =
                ActivationControl(AndroidActivationStore(context)).current()
                    ?: return DeliveryEvidence.UNRESOLVED
            val calendar = candidate.calendar
            if (!valid(candidate, settings)) return DeliveryEvidence.UNRESOLVED
            val source = AndroidCallLogSource(context, true)
            val call = source.at(candidate.rowId) ?: return DeliveryEvidence.UNRESOLVED
            val policy = settings.policy(calendar)
            val sink = AndroidCalendarSink(context, settings.calendarBindings)
            val directory = directory()
            val allowed = {
                WakeRecovery.permitted() &&
                    context.unlocked() &&
                    ActivationControl(AndroidActivationStore(context)).allowed(settings) &&
                    source.at(candidate.rowId)?.let { current ->
                        reviewFingerprint(current) == candidate.fingerprint &&
                            policy.mode(current, directory()) == DeliveryMode.REVIEW_REQUIRED
                    } == true &&
                    sink.writable(calendar)
            }
            if (!allowed() || reviewFingerprint(call) != candidate.fingerprint) {
                return DeliveryEvidence.UNRESOLVED
            }
            val result =
                SqliteLedger(context)
                    .use {
                        DurableDelivery(it.outbox(), sink)
                            .deliver(
                                call,
                                calendar,
                                settings.timezone,
                                DurableDelivery.Operation("review/$calendar", settings.generation),
                                allowed,
                                policy.callerDetails,
                            )
                    }
                    .evidence()
            if (result == DeliveryEvidence.LOCAL_READBACK) {
                verified(calendar, settings.generation, policy.matched(call, directory))
                dismiss(candidate)
            }
            result
        }
}
