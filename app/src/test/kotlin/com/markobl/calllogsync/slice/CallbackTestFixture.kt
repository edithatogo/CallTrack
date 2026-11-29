// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

internal class CallbackTestFixture {
    val store = Store()
    val scheduler = Scheduler()
    val notifications = Notifications()
    var now = Instant.parse("2026-11-29T12:00:00Z").toEpochMilli()
    val coordinator = CallbackCoordinator(store, scheduler, notifications) { now }

    fun draft(reminder: Boolean = true): CallbackDraft =
        CallbackDraft(
            label = "Synthetic callback",
            number = "+1 (202) 555-0100",
            date = "2026-11-29",
            time = "12:00",
            timezone = "UTC",
            reminderEnabled = reminder,
        )

    class Store : CallbackStore {
        val records = linkedMapOf<String, CallbackRecord>()
        private val state = MutableStateFlow<List<CallbackRecord>>(emptyList())
        var markStarted: CompletableDeferred<Unit>? = null
        var allowMark: CompletableDeferred<Unit>? = null
        var failMarkOnce = false

        override fun observe() = state

        override suspend fun get(id: String): CallbackRecord? = records[id]

        override suspend fun save(record: CallbackRecord, expectedRevision: Long?): Boolean {
            if (records[record.id]?.revision != expectedRevision) return false
            records[record.id] = record
            publish()
            return true
        }

        override suspend fun delete(id: String, revision: Long): Boolean {
            if (records[id]?.revision != revision) return false
            records.remove(id)
            publish()
            return true
        }

        override suspend fun mark(
            id: String,
            generation: Long,
            state: CallbackReminderState,
            delivered: Boolean,
        ): Boolean {
            if (failMarkOnce) {
                failMarkOnce = false
                error("Synthetic marker write failure")
            }
            markStarted?.complete(Unit)
            allowMark?.await()
            val row = records[id]
            val canNotify = row?.pending == true && row.reminderEnabled
            val mayMark = !delivered || canNotify
            return if (row != null && row.generation == generation && mayMark) {
                records[id] =
                    row.copy(
                        reminderState = state,
                        notifiedGeneration = if (delivered) generation else row.notifiedGeneration,
                    )
                publish()
                true
            } else {
                false
            }
        }

        override suspend fun pendingReminders(): List<CallbackRecord> =
            records.values.filter {
                it.needsReminder() || it.reminderState == CallbackReminderState.RETRY
            }

        private fun publish() {
            state.value =
                records.values.sortedWith(
                    compareBy<CallbackRecord> { !it.pending }
                        .thenBy { it.dueAtMilliseconds }
                        .thenBy { it.id },
                )
        }
    }

    class Scheduler : CallbackScheduler {
        val scheduled = mutableListOf<CallbackRecord>()
        val cancelled = mutableListOf<String>()
        var recoveries = 0
        var failRecovery = false
        var failSchedule = false
        var failCancel = false

        override suspend fun schedule(record: CallbackRecord) {
            check(!failSchedule) { "Synthetic scheduling failure" }
            scheduled.add(record)
        }

        override suspend fun cancel(id: String) {
            cancelled.add(id)
            check(!failCancel) { "Synthetic work cancellation failure" }
        }

        override suspend fun ensureRecovery() {
            check(!failRecovery) { "Synthetic recovery failure" }
            recoveries++
        }

        override suspend fun cancelRecovery() = Unit
    }

    class Notifications : CallbackNotifications {
        var allowed = true
        var postAllowed = true
        val active = mutableSetOf<String>()
        var posts = 0
        var failCancel = false
        var cancelAttempts = 0

        override fun permitted(): Boolean = allowed

        override fun post(id: String): Boolean {
            if (!postAllowed) return false
            active.add(id)
            posts++
            return true
        }

        override fun cancel(id: String) {
            cancelAttempts++
            check(!failCancel) { "Synthetic notification cancellation failure" }
            active.remove(id)
        }
    }
}
