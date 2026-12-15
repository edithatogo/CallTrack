// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.room3.Dao
import androidx.room3.Query

internal data class FollowUpCallbackCounts(val pending: Int, val due: Int)

/** Aggregate SELECTs only; authored mutation stays with the existing DAOs. */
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
}
