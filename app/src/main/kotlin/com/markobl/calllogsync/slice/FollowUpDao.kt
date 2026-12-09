// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.room3.Dao
import androidx.room3.Query

internal data class FollowUpCallbackCounts(val pending: Int, val due: Int)

/** Bounded aggregate and preview SELECTs only; mutation stays with the existing DAOs. */
@Dao
internal interface FollowUpDao {
    @Query("SELECT COUNT(*) FROM annotations WHERE outcome = 'FOLLOW_UP'")
    suspend fun followUpCount(): Int

    @Query(
        """
        SELECT COUNT(*) AS pending, COUNT(CASE WHEN dueAtMilliseconds <= :now THEN 1 END) AS due
        FROM callbacks WHERE completedAtMilliseconds IS NULL
        """,
    )
    suspend fun followUpCounts(now: Long): FollowUpCallbackCounts

    @Query(
        """
        SELECT updated_at AS whenMillis, substr(note, 1, 160) AS label
        FROM annotations WHERE outcome = 'FOLLOW_UP'
        ORDER BY updated_at DESC, id ASC LIMIT :limit
        """,
    )
    suspend fun notePreviews(limit: Int): List<FollowUpPreviewRow>

    @Query(
        """
        SELECT dueAtMilliseconds AS whenMillis, label FROM callbacks
        WHERE completedAtMilliseconds IS NULL
        ORDER BY dueAtMilliseconds ASC, id ASC LIMIT :limit
        """,
    )
    suspend fun callbackPreviews(limit: Int): List<FollowUpPreviewRow>
}
