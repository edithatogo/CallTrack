// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.time.Duration
import java.util.Collections
import javax.inject.Inject

internal enum class AuthoredKind(val maximumRecords: Int) {
    ANNOTATIONS(AnnotationContract.MAX_RECORDS),
    CALLBACKS(CallbackPolicy.MAX_RECORDS),
}

internal enum class RetentionRange(val days: Int?) {
    MONTH(MONTH_DAYS),
    QUARTER(QUARTER_DAYS),
    YEAR(YEAR_DAYS),
    ALL(null),
}

private const val MONTH_DAYS = 30
private const val QUARTER_DAYS = 90
private const val YEAR_DAYS = 365

internal data class ErasureScope(val kind: AuthoredKind, val range: RetentionRange) {
    fun cutoff(now: Long): Long? {
        require(now >= 0) { "Invalid retention clock" }
        return range.days?.let { (now - Duration.ofDays(it.toLong()).toMillis()).coerceAtLeast(0) }
    }
}

internal data class AuthoredRevision(val id: String, val revision: Long) {
    override fun toString(): String = "AuthoredRevision(revision=$revision)"
}

internal class ErasurePreview(
    val scope: ErasureScope,
    val cutoff: Long?,
    records: List<AuthoredRevision>,
) {
    val records: List<AuthoredRevision> = Collections.unmodifiableList(ArrayList(records))
}

internal data class ErasureResult(val deleted: Int, val skipped: Int, val cleanupPending: Int = 0)

internal class AuthoredErasure
@Inject
constructor(private val room: AnnotationRoomDatabase, private val callbacks: CallbackCoordinator) {
    suspend fun preview(scope: ErasureScope, now: Long): ErasurePreview {
        val cutoff = scope.cutoff(now)
        val limit = scope.kind.maximumRecords
        val records =
            when (scope.kind) {
                AuthoredKind.ANNOTATIONS ->
                    room.annotationDao().erasureCandidates(cutoff, limit + 1)

                AuthoredKind.CALLBACKS -> room.callbackDao().erasureCandidates(cutoff, limit + 1)
            }
        check(records.size <= limit) { "Too many records for erasure review" }
        return ErasurePreview(scope, cutoff, records)
    }

    suspend fun erase(preview: ErasurePreview): ErasureResult =
        when (preview.scope.kind) {
            AuthoredKind.ANNOTATIONS -> eraseAnnotations(preview.records)
            AuthoredKind.CALLBACKS -> eraseCallbacks(preview.records)
        }

    private suspend fun eraseAnnotations(records: List<AuthoredRevision>): ErasureResult =
        room.commitIndependently("Annotation erasure must commit independently") {
            val dao = room.annotationDao()
            val removed = records.sumOf { dao.delete(it.id, it.revision) }
            ErasureResult(removed, records.size - removed)
        }

    private suspend fun eraseCallbacks(records: List<AuthoredRevision>): ErasureResult {
        var deleted = 0
        var pending = 0
        var skipped = 0
        for ((id, revision) in records) {
            when (callbacks.delete(id, revision)) {
                CallbackChange.SAVED,
                CallbackChange.REMINDER_RETRY -> deleted++

                CallbackChange.DELETION_RETRY -> pending++

                CallbackChange.CONFLICT -> skipped++
            }
        }
        return ErasureResult(deleted, skipped, pending)
    }
}
