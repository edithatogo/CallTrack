// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

internal data class PortableRestoreResult(
    val imported: Int,
    val unchanged: Int,
    val conflicts: Int,
)

internal typealias AnnotationRestoreResult = PortableRestoreResult

internal data class AnnotationCursor(val updatedAtMilliseconds: Long, val id: String)

internal data class AnnotationPage(val records: List<AnnotationRecord>, val next: AnnotationCursor?)

/** Suspend persistence only: no provider writes, calendar delivery or scheduling authority. */
internal interface AnnotationRepository {
    suspend fun snapshot(): List<AnnotationRecord>

    suspend fun page(query: String, before: AnnotationCursor?): AnnotationPage

    suspend fun get(id: String): AnnotationRecord?

    suspend fun create(
        draft: AnnotationDraft,
        reference: HistoricalCallReference? = null,
    ): AnnotationRecord

    /** A null result means that the expected revision no longer exists. */
    suspend fun update(
        id: String,
        expectedRevision: Long,
        draft: AnnotationDraft,
    ): AnnotationRecord?

    suspend fun delete(id: String, expectedRevision: Long): Boolean

    /** One atomic batch; retain existing UUIDs, and discard imported source references. */
    suspend fun restore(records: List<AnnotationRecord>): AnnotationRestoreResult

    suspend fun createWithId(record: AnnotationRecord): Boolean =
        restore(listOf(record)).imported == 1
}
