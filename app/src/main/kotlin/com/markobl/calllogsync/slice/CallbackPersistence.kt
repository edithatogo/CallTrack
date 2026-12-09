// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(
    tableName = "callbacks",
    indices =
        [Index(value = ["completedAtMilliseconds", "dueAtMilliseconds"], name = "callback_due")],
)
internal data class CallbackEntity(
    @PrimaryKey val id: String,
    val annotationId: String?,
    val revision: Long,
    val createdAtMilliseconds: Long,
    val updatedAtMilliseconds: Long,
    val label: String,
    val number: String?,
    val dueAtMilliseconds: Long,
    val timezone: String,
    val completedAtMilliseconds: Long?,
    val reminderEnabled: Boolean,
    val generation: Long,
    val notifiedGeneration: Long,
    val reminderState: String,
) {
    fun record() =
        CallbackRecord(
            id,
            annotationId,
            revision,
            createdAtMilliseconds,
            updatedAtMilliseconds,
            label,
            number,
            dueAtMilliseconds,
            timezone,
            completedAtMilliseconds,
            reminderEnabled,
            generation,
            notifiedGeneration,
            CallbackReminderState.valueOf(reminderState),
        )

    companion object {
        fun of(record: CallbackRecord) =
            with(record) {
                CallbackEntity(
                    id,
                    annotationId,
                    revision,
                    createdAtMilliseconds,
                    updatedAtMilliseconds,
                    label,
                    number,
                    dueAtMilliseconds,
                    timezone,
                    completedAtMilliseconds,
                    reminderEnabled,
                    generation,
                    notifiedGeneration,
                    reminderState.name,
                )
            }
    }
}

@Dao
internal abstract class CallbackDao {
    @Query(
        "SELECT * FROM callbacks ORDER BY completedAtMilliseconds IS NOT NULL, dueAtMilliseconds, id LIMIT 1000",
    )
    abstract fun observe(): Flow<List<CallbackEntity>>

    @Query("SELECT * FROM callbacks WHERE id=:id")
    abstract suspend fun get(id: String): CallbackEntity?

    @Query("SELECT COUNT(*) FROM callbacks") abstract suspend fun count(): Int

    @Query(
        """
        SELECT COUNT(*) AS pending, COUNT(CASE WHEN dueAtMilliseconds <= :now THEN 1 END) AS due
        FROM callbacks WHERE completedAtMilliseconds IS NULL
        """,
    )
    abstract suspend fun followUpCounts(now: Long): FollowUpCallbackCounts

    @Query(
        """
        SELECT * FROM callbacks WHERE reminderState='RETRY' OR
        (completedAtMilliseconds IS NULL AND reminderEnabled=1 AND notifiedGeneration!=generation)
        ORDER BY dueAtMilliseconds,id LIMIT 1000
        """,
    )
    abstract suspend fun pendingReminders(): List<CallbackEntity>

    @Insert abstract suspend fun insert(row: CallbackEntity)

    @Update abstract suspend fun update(row: CallbackEntity): Int

    @Transaction
    open suspend fun create(row: CallbackEntity): Boolean {
        if (count() >= CallbackPolicy.MAX_RECORDS || get(row.id) != null) return false
        insert(row)
        return true
    }

    @Transaction
    open suspend fun replace(row: CallbackEntity, expectedRevision: Long): Boolean {
        if (get(row.id)?.revision != expectedRevision) return false
        return update(row) == 1
    }

    @Query("DELETE FROM callbacks WHERE id=:id AND revision=:revision")
    abstract suspend fun delete(id: String, revision: Long): Int

    @Query(
        """
        SELECT id, revision FROM callbacks WHERE :cutoff IS NULL OR
        (completedAtMilliseconds IS NOT NULL AND updatedAtMilliseconds < :cutoff)
        ORDER BY id LIMIT :limit
        """,
    )
    abstract suspend fun erasureCandidates(cutoff: Long?, limit: Int): List<AuthoredRevision>

    @Query(
        """
        UPDATE callbacks SET reminderState=:state,
        notifiedGeneration=CASE WHEN :delivered THEN :generation ELSE notifiedGeneration END
        WHERE id=:id AND generation=:generation
        AND (:delivered=0 OR (completedAtMilliseconds IS NULL AND reminderEnabled=1))
        """,
    )
    abstract suspend fun mark(id: String, generation: Long, state: String, delivered: Boolean): Int
}

internal class RoomCallbackStore(private val dao: CallbackDao) : CallbackStore {
    override fun observe(): Flow<List<CallbackRecord>> =
        dao.observe().map { rows -> rows.map(CallbackEntity::record) }

    override suspend fun get(id: String): CallbackRecord? = dao.get(id)?.record()

    override suspend fun save(record: CallbackRecord, expectedRevision: Long?): Boolean =
        if (expectedRevision == null) {
            dao.create(CallbackEntity.of(record))
        } else {
            dao.replace(CallbackEntity.of(record), expectedRevision)
        }

    override suspend fun delete(id: String, revision: Long): Boolean = dao.delete(id, revision) == 1

    override suspend fun mark(
        id: String,
        generation: Long,
        state: CallbackReminderState,
        delivered: Boolean,
    ): Boolean = dao.mark(id, generation, state.name, delivered) == 1

    override suspend fun pendingReminders(): List<CallbackRecord> =
        dao.pendingReminders().map(CallbackEntity::record)
}
