// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal interface CallbackScheduler {
    suspend fun schedule(record: CallbackRecord)

    suspend fun cancel(id: String)

    suspend fun ensureRecovery()

    suspend fun cancelRecovery()
}

internal interface CallbackNotifications {
    fun permitted(): Boolean

    fun post(id: String): Boolean

    fun cancel(id: String)
}

internal enum class CallbackChange {
    SAVED,
    REMINDER_RETRY,
    CONFLICT,
}

internal enum class CallbackDelivery {
    POSTED,
    IGNORED,
    BLOCKED,
    EARLY,
}

/** Serialize UI mutations and notification posting; the persisted generation rejects stale work. */
internal class CallbackCoordinator(
    private val store: CallbackStore,
    private val scheduler: CallbackScheduler,
    private val notifications: CallbackNotifications,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val gate = Mutex()

    suspend fun save(draft: CallbackDraft, previous: CallbackRecord?): CallbackChange =
        gate.withLock {
            val record = CallbackPolicy.record(draft, previous, clock())
            persist(record, previous?.revision)
        }

    suspend fun complete(expected: CallbackRecord): CallbackChange = gate.withLock {
        val now = clock()
        val record =
            expected.copy(
                revision = Math.addExact(expected.revision, 1),
                updatedAtMilliseconds = now,
                completedAtMilliseconds = now,
                reminderEnabled = false,
                generation = Math.addExact(expected.generation, 1),
                reminderState = CallbackReminderState.OFF,
            )
        persist(record, expected.revision)
    }

    suspend fun snooze(expected: CallbackRecord): CallbackChange = gate.withLock {
        if (!expected.pending) return@withLock CallbackChange.CONFLICT
        val now = clock()
        val record =
            expected.copy(
                revision = Math.addExact(expected.revision, 1),
                updatedAtMilliseconds = now,
                dueAtMilliseconds =
                    Math.addExact(
                        maxOf(now, expected.dueAtMilliseconds),
                        CallbackPolicy.SNOOZE_MILLISECONDS,
                    ),
                generation = Math.addExact(expected.generation, 1),
                reminderState =
                    if (expected.reminderEnabled) {
                        CallbackReminderState.WAITING
                    } else {
                        CallbackReminderState.OFF
                    },
            )
        persist(record, expected.revision)
    }

    suspend fun delete(expected: CallbackRecord): CallbackChange = gate.withLock {
        if (!store.delete(expected.id, expected.revision)) return@withLock CallbackChange.CONFLICT
        notifications.cancel(expected.id)
        try {
            scheduler.cancel(expected.id)
            stopRecoveryIfIdle()
            CallbackChange.SAVED
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            // Deleted rows are absent to workers even if platform cancellation was unavailable.
            CallbackChange.REMINDER_RETRY
        }
    }

    suspend fun deliver(
        id: String,
        generation: Long,
        checkActive: () -> Unit = {},
    ): CallbackDelivery = gate.withLock {
        checkActive()
        val row = store.get(id) ?: return@withLock CallbackDelivery.IGNORED
        if (row.generation != generation || !row.needsReminder()) {
            return@withLock CallbackDelivery.IGNORED
        }
        if (row.dueAtMilliseconds > clock()) return@withLock CallbackDelivery.EARLY
        checkActive()
        if (!notifications.permitted() || !notifications.post(id)) {
            store.mark(id, generation, CallbackReminderState.BLOCKED, false)
            return@withLock CallbackDelivery.BLOCKED
        }
        // A crash between post and this marker can repeat the stable notification tag quietly.
        if (!store.mark(id, generation, CallbackReminderState.POSTED, true)) {
            notifications.cancel(id)
            return@withLock CallbackDelivery.IGNORED
        }
        CallbackDelivery.POSTED
    }

    private suspend fun persist(row: CallbackRecord, expectedRevision: Long?): CallbackChange {
        // Try durable recovery before saving. If scheduling fails, retain the row with a visible
        // RETRY state; reopening the queue retries recovery instead of promising delivery.
        val recoveryReady =
            try {
                if (row.needsReminder()) scheduler.ensureRecovery()
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                false
            }
        if (!store.save(row, expectedRevision)) return CallbackChange.CONFLICT
        if (!recoveryReady) {
            notifications.cancel(row.id)
            store.mark(row.id, row.generation, CallbackReminderState.RETRY, false)
            return CallbackChange.REMINDER_RETRY
        }
        return reschedule(row)
    }

    suspend fun reconcile() = gate.withLock {
        val rows = store.pendingReminders()
        if (rows.isEmpty()) {
            scheduler.cancelRecovery()
        } else {
            scheduler.ensureRecovery()
            for (row in rows) {
                if (notifications.permitted()) {
                    scheduler.schedule(row)
                    store.mark(row.id, row.generation, CallbackReminderState.WAITING, false)
                } else {
                    scheduler.cancel(row.id)
                    notifications.cancel(row.id)
                    store.mark(row.id, row.generation, CallbackReminderState.BLOCKED, false)
                }
            }
        }
    }

    private suspend fun reschedule(row: CallbackRecord): CallbackChange {
        notifications.cancel(row.id)
        return try {
            scheduler.cancel(row.id)
            if (row.needsReminder()) {
                scheduler.ensureRecovery()
                if (notifications.permitted()) {
                    scheduler.schedule(row)
                } else {
                    store.mark(row.id, row.generation, CallbackReminderState.BLOCKED, false)
                }
            } else {
                stopRecoveryIfIdle()
            }
            CallbackChange.SAVED
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            if (row.needsReminder()) {
                store.mark(row.id, row.generation, CallbackReminderState.RETRY, false)
            }
            CallbackChange.REMINDER_RETRY
        }
    }

    private suspend fun stopRecoveryIfIdle() {
        if (store.pendingReminders().isEmpty()) scheduler.cancelRecovery()
    }
}
