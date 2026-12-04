// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import java.util.UUID
import javax.inject.Inject

internal class RoomAnnotationRepository
internal constructor(
    private val room: AnnotationRoomDatabase,
    private val clock: () -> Long,
    private val newId: () -> String,
) : AnnotationRepository {
    @Inject
    constructor(
        room: AnnotationRoomDatabase,
    ) : this(room, System::currentTimeMillis, { UUID.randomUUID().toString() })

    private val dao = room.annotationDao()

    override suspend fun snapshot(): List<AnnotationRecord> = transaction {
        val size = dao.size()
        check(size.bytes <= MAX_SNAPSHOT_BYTES && size.count <= AnnotationContract.MAX_RECORDS) {
            "Annotation snapshot is too large"
        }
        records(dao.page("", null, null, AnnotationContract.MAX_RECORDS))
    }

    override suspend fun page(query: String, before: AnnotationCursor?): AnnotationPage {
        require(query.length <= AnnotationContract.MAX_NOTE_LENGTH) { "Search is too long" }
        return transaction {
            val rows =
                dao.page(
                    journalSearchText(query.trim()),
                    before?.updatedAtMilliseconds,
                    before?.id,
                    PAGE_SIZE + 1,
                )
            val shown = records(rows.take(PAGE_SIZE))
            val next =
                if (rows.size > PAGE_SIZE) {
                    shown.last().let { AnnotationCursor(it.updatedAtMilliseconds, it.id) }
                } else {
                    null
                }
            AnnotationPage(shown, next)
        }
    }

    override suspend fun get(id: String): AnnotationRecord? = transaction { read(id) }

    override suspend fun create(
        draft: AnnotationDraft,
        reference: HistoricalCallReference?,
    ): AnnotationRecord {
        val normalized = AnnotationContract.normalize(draft)
        val now = clock()
        val record =
            AnnotationRecord(
                newId(),
                0,
                now,
                now,
                normalized.note,
                normalized.tags,
                normalized.outcome,
                reference,
            )
        AnnotationContract.validate(record)
        return transaction {
            check(dao.size().count < AnnotationContract.MAX_RECORDS) { "Annotation limit reached" }
            insert(record)
            record
        }
    }

    override suspend fun update(
        id: String,
        expectedRevision: Long,
        draft: AnnotationDraft,
    ): AnnotationRecord? {
        val normalized = AnnotationContract.normalize(draft)
        return transaction {
            val stored = read(id)
            if (stored == null || stored.revision != expectedRevision) return@transaction null
            val next =
                stored.copy(
                    revision = Math.addExact(stored.revision, 1),
                    updatedAtMilliseconds = maxOf(clock(), stored.updatedAtMilliseconds),
                    note = normalized.note,
                    tags = normalized.tags,
                    outcome = normalized.outcome,
                )
            check(dao.claim(id, expectedRevision, next.revision, next.updatedAtMilliseconds) == 1) {
                "Annotation changed during update"
            }
            check(dao.content(id, next.note, next.outcome.name, searchText(next)) == 1) {
                "Annotation disappeared during update"
            }
            dao.clearTags(id)
            dao.insertTags(tags(next))
            next
        }
    }

    override suspend fun delete(id: String, expectedRevision: Long): Boolean = transaction {
        dao.delete(id, expectedRevision) == 1
    }

    override suspend fun restore(records: List<AnnotationRecord>): AnnotationRestoreResult {
        require(records.size <= MAX_RESTORE_RECORDS) { "Too many annotations to restore" }
        val incoming = records.map {
            it.copy(tags = it.tags.toList(), reference = null).also(AnnotationContract::validate)
        }
        require(incoming.map { it.id }.distinct().size == incoming.size) {
            "Duplicate annotation ID"
        }
        return transaction { restoreBatch(incoming) }
    }

    private suspend fun restoreBatch(incoming: List<AnnotationRecord>): AnnotationRestoreResult {
        var imported = 0
        var unchanged = 0
        var conflicts = 0
        val capacity = AnnotationContract.MAX_RECORDS - dao.size().count
        for (record in incoming) {
            val existing = read(record.id)
            when {
                existing == null -> {
                    check(imported < capacity) { "Annotation limit reached" }
                    insert(record)
                    imported++
                }

                existing.copy(reference = null) == record -> {
                    unchanged++
                }

                else -> {
                    conflicts++
                }
            }
        }
        return AnnotationRestoreResult(imported, unchanged, conflicts)
    }

    private suspend fun read(id: String): AnnotationRecord? =
        dao.get(id)?.let { records(listOf(it)).single() }

    private suspend fun records(rows: List<AnnotationEntity>): List<AnnotationRecord> {
        val tagRows =
            rows
                .map { it.id }
                .chunked(TAG_QUERY_BATCH)
                .flatMap { dao.tags(it) }
                .groupBy { it.annotationId }
        return rows.map { row ->
            AnnotationRecord(
                    row.id,
                    row.revision,
                    row.createdAt,
                    row.updatedAt,
                    row.note,
                    tagRows[row.id].orEmpty().map { it.label }.sortedBy(AnnotationContract::tagKey),
                    AnnotationOutcome.valueOf(row.outcome),
                    row.reference,
                )
                .also(AnnotationContract::validate)
        }
    }

    private suspend fun insert(record: AnnotationRecord) {
        dao.insert(
            AnnotationEntity(
                record.id,
                record.revision,
                record.createdAtMilliseconds,
                record.updatedAtMilliseconds,
                record.note,
                record.outcome.name,
                searchText(record),
                record.reference,
            ),
        )
        dao.insertTags(tags(record))
    }

    private fun tags(record: AnnotationRecord): List<AnnotationTagEntity> =
        record.tags.map { AnnotationTagEntity(record.id, AnnotationContract.tagKey(it), it) }

    private fun searchText(record: AnnotationRecord): String =
        journalSearchText(record.note + "\n" + record.tags.joinToString("\n"))

    private suspend fun <T> transaction(block: suspend () -> T): T =
        room.commitIndependently("Annotation changes must commit independently", block)

    companion object {
        const val PAGE_SIZE = 50
        const val MAX_RESTORE_RECORDS = 1_000
        const val MAX_SNAPSHOT_BYTES = 5L * 1024 * 1024
        private const val TAG_QUERY_BATCH = 500
    }
}
