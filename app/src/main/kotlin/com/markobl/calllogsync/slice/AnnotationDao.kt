// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query

internal data class AnnotationStorageSize(val count: Int, val bytes: Long)

@Dao
internal interface AnnotationDao {
    @Query("SELECT * FROM annotations WHERE id = :id")
    suspend fun get(id: String): AnnotationEntity?

    @Query(
        """
        SELECT * FROM annotations
        WHERE (:query = '' OR instr(search_text, :query) > 0)
          AND (:beforeTime IS NULL OR updated_at < :beforeTime
            OR (updated_at = :beforeTime AND id > :beforeId))
        ORDER BY updated_at DESC, id ASC LIMIT :limit
        """,
    )
    suspend fun page(
        query: String,
        beforeTime: Long?,
        beforeId: String?,
        limit: Int,
    ): List<AnnotationEntity>

    @Query(
        "SELECT * FROM annotation_tags WHERE annotation_id IN (:ids) ORDER BY annotation_id, tag_key",
    )
    suspend fun tags(ids: List<String>): List<AnnotationTagEntity>

    @Query(
        """
        SELECT COUNT(*) AS count, COALESCE(SUM(length(CAST(note AS BLOB))), 0) + COUNT(*) * 1024
          + (SELECT COALESCE(SUM(length(CAST(label AS BLOB))), 0) FROM annotation_tags) AS bytes
        FROM annotations
        """,
    )
    suspend fun size(): AnnotationStorageSize

    @Query("SELECT COUNT(*) FROM annotations WHERE outcome = 'FOLLOW_UP'")
    suspend fun followUpCount(): Int

    @Insert suspend fun insert(row: AnnotationEntity)

    @Insert suspend fun insertTags(tags: List<AnnotationTagEntity>)

    @Query(
        """
        UPDATE annotations SET revision = :revision, updated_at = :updatedAt
        WHERE id = :id AND revision = :expected
        """,
    )
    suspend fun claim(id: String, expected: Long, revision: Long, updatedAt: Long): Int

    @Query(
        "UPDATE annotations SET note = :note, outcome = :outcome, search_text = :searchText WHERE id = :id",
    )
    suspend fun content(id: String, note: String, outcome: String, searchText: String): Int

    @Query("DELETE FROM annotation_tags WHERE annotation_id = :id")
    suspend fun clearTags(id: String)

    @Query("DELETE FROM annotations WHERE id = :id AND revision = :expected")
    suspend fun delete(id: String, expected: Long): Int

    @Query(
        "SELECT id, revision FROM annotations WHERE :cutoff IS NULL OR updated_at < :cutoff ORDER BY id LIMIT :limit",
    )
    suspend fun erasureCandidates(cutoff: Long?, limit: Int): List<AuthoredRevision>
}
