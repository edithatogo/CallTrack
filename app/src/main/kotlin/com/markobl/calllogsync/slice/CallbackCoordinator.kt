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

    fun access(): CallbackNotificationAccess =
        if (permitted()) {
            CallbackNotificationAccess.AVAILABLE
        } else {
            CallbackNotificationAccess.APP_BLOCKED
        }

    fun post(id: String): Boolean

    fun cancel(id: String)
}

internal enum class CallbackNotificationAccess {
    AVAILABLE,
    PERMISSION_REQUIRED,
    APP_BLOCKED,
    CHANNEL_BLOCKED,
}

internal enum class CallbackChange {
    SAVED,
    REMINDER_RETRY,
    DELETION_RETRY,
    CONFLICT,
}

internal enum class CallbackDelivery {
    POSTED,
    IGNORED,
    BLOCKED,
    EARLY,
    RECOVERY_REQUIRED,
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

    suspend fun delete(expected: CallbackRecord): CallbackChange =
        delete(expected.id, expected.revision)

    suspend fun delete(id: String, expectedRevision: Long): CallbackChange = gate.withLock {
        val current = store.get(id)
        if (current == null || current.revision != expectedRevision) {
            return@withLock CallbackChange.CONFLICT
        }
        // Recover cancellation of existing effects without reactivating a callback under erasure.
        val disabled =
            current.copy(reminderEnabled = false, reminderState = CallbackReminderState.RETRY)
        if (!store.save(disabled, expectedRevision)) return@withLock CallbackChange.CONFLICT
        if (!cancelEffects(id)) {
            retry(disabled)
            return@withLock CallbackChange.DELETION_RETRY
        }
        // Keep the durable identity until both cancellation paths have been confirmed.
        if (!store.delete(id, expectedRevision)) return@withLock CallbackChange.CONFLICT
        try {
            stopRecoveryIfIdle()
            CallbackChange.SAVED
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            // The row is gone and its own notification/work were already cancelled.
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
        // A saved edit may still own effects from the previous generation. Recovery must
        // confirm their cancellation before a worker can submit the new generation.
        if (row.reminderState == CallbackReminderState.RETRY) {
            return@withLock CallbackDelivery.RECOVERY_REQUIRED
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
        val recoveryReady =
            try {
                if (row.needsReminder()) scheduler.ensureRecovery()
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                false
            }
        // Record cleanup intent in the same commit, including completed or disabled callbacks.
        if (!store.save(row.copy(reminderState = CallbackReminderState.RETRY), expectedRevision)) {
            return CallbackChange.CONFLICT
        }
        if (!recoveryReady) {
            cancelEffects(row.id)
            return retry(row)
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
                if (row.reminderState == CallbackReminderState.RETRY) {
                    reschedule(row)
                } else {
                    // Preserve current-generation work and any post whose marker was lost.
                    // KEEP deduplicates work; cancelling here defeats onlyAlertOnce.
                    // Let failures reach the caller without reclassifying this as cleanup.
                    schedulePending(row)
                }
            }
        }
    }

    private suspend fun reschedule(row: CallbackRecord): CallbackChange {
        if (!cancelEffects(row.id)) return retry(row)
        return try {
            if (row.needsReminder()) {
                schedulePending(row)
            } else {
                val state =
                    if (row.pending && row.reminderEnabled) {
                        CallbackReminderState.POSTED
                    } else {
                        CallbackReminderState.OFF
                    }
                check(store.mark(row.id, row.generation, state, false))
                stopRecoveryIfIdle()
            }
            CallbackChange.SAVED
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            retry(row)
        }
    }

    private suspend fun schedulePending(row: CallbackRecord) {
        scheduler.ensureRecovery()
        val permitted = notifications.permitted()
        val state = if (permitted) CallbackReminderState.WAITING else CallbackReminderState.BLOCKED
        // Commit cleanup completion before enqueue can resume in another process. A crash
        // on either side of enqueue is repaired by the already-durable periodic recovery.
        check(store.mark(row.id, row.generation, state, false))
        if (permitted) scheduler.schedule(row)
    }

    private suspend fun cancelEffects(id: String): Boolean {
        var confirmed = true
        try {
            notifications.cancel(id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            confirmed = false
        }
        try {
            scheduler.cancel(id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            confirmed = false
        }
        return confirmed
    }

    private suspend fun markCleanup(row: CallbackRecord): Boolean =
        try {
            store.mark(row.id, row.generation, CallbackReminderState.RETRY, false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            false
        }

    private suspend fun retry(row: CallbackRecord): CallbackChange {
        // The committed RETRY row survives even if the platform cannot schedule recovery.
        markCleanup(row)
        try {
            scheduler.ensureRecovery()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            // Explicit queue reopen retries; no background-delivery guarantee on this path.
        }
        return CallbackChange.REMINDER_RETRY
    }

    private suspend fun stopRecoveryIfIdle() {
        if (store.pendingReminders().isEmpty()) scheduler.cancelRecovery()
    }
}
