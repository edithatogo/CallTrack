// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import kotlinx.coroutines.flow.Flow

internal interface CallbackStore {
    fun observe(): Flow<List<CallbackRecord>>

    suspend fun get(id: String): CallbackRecord?

    suspend fun save(record: CallbackRecord, expectedRevision: Long?): Boolean

    suspend fun delete(id: String, revision: Long): Boolean

    suspend fun mark(
        id: String,
        generation: Long,
        state: CallbackReminderState,
        delivered: Boolean,
    ): Boolean

    /** Includes RETRY cleanup for completed/disabled rows; recovery must never re-enable them. */
    suspend fun pendingReminders(): List<CallbackRecord>
}
