// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnotationStoreTest {
    @Test
    fun followUpCountsReadOnlyAndExcludeCompletedCallbacks() = runBlocking {
        AnnotationStoreFixture(context()).use { fixture ->
            val notes = fixture.room.annotationDao()
            val callbacks = fixture.room.callbackDao()
            val overview = fixture.room.followUpDao()
            assertEquals(0, overview.followUpCount())
            assertEquals(FollowUpCallbackCounts(0, 0), overview.followUpCounts(1000))
            fixture.repository.create(
                AnnotationDraft("Review", outcome = AnnotationOutcome.FOLLOW_UP),
            )
            fixture.repository.create(
                AnnotationDraft("Done", outcome = AnnotationOutcome.COMPLETED),
            )
            fixture.repository.create(AnnotationDraft("No outcome"))
            val pending =
                CallbackEntity(
                    id = UUID.randomUUID().toString(),
                    annotationId = null,
                    revision = 1,
                    createdAtMilliseconds = 0,
                    updatedAtMilliseconds = 0,
                    label = "Synthetic callback",
                    number = null,
                    dueAtMilliseconds = 1000,
                    timezone = "UTC",
                    completedAtMilliseconds = null,
                    reminderEnabled = false,
                    generation = 1,
                    notifiedGeneration = 0,
                    reminderState = CallbackReminderState.OFF.name,
                )
            val future = pending.copy(id = UUID.randomUUID().toString(), dueAtMilliseconds = 1001)
            val completed =
                pending.copy(id = UUID.randomUUID().toString(), completedAtMilliseconds = 900)
            listOf(pending, future, completed).forEach { callbacks.insert(it) }
            assertEquals(1, overview.followUpCount())
            assertEquals(FollowUpCallbackCounts(2, 0), overview.followUpCounts(999))
            assertEquals(FollowUpCallbackCounts(2, 1), overview.followUpCounts(1000))
            assertEquals(FollowUpCallbackCounts(2, 2), overview.followUpCounts(1001))
            assertEquals(listOf("Review"), overview.notePreviews(10).map { it.label })
            assertEquals(listOf(1000L, 1001L), overview.callbackPreviews(10).map { it.whenMillis })
            assertEquals(listOf(1000L), overview.callbackPreviews(1).map { it.whenMillis })
            assertEquals(pending, callbacks.get(pending.id))
            assertEquals(future, callbacks.get(future.id))
            assertEquals(completed, callbacks.get(completed.id))
            assertEquals(3, notes.size().count)
        }
    }

    @Test
    fun authoredEditsAndIndependentDeletionSurviveReopen() = runBlocking {
        AnnotationStoreFixture(context()).use { fixture ->
            val reference =
                HistoricalCallReference.capture(
                    CallRecord("synthetic", "1", 1, 0, 3, null, null, 1, null),
                    2,
                )
            val saved =
                fixture.repository.create(AnnotationDraft("First", listOf("Review")), reference)
            fixture.reopen()
            assertEquals(saved, fixture.repository.get(saved.id))
            val changed =
                fixture.repository.update(
                    saved.id,
                    saved.revision,
                    AnnotationDraft("Edited", listOf("Follow-up"), AnnotationOutcome.COMPLETED),
                )
            assertNotNull(changed)
            fixture.reopen()
            assertEquals(changed, fixture.repository.get(saved.id))
            assertEquals(reference, changed?.reference)
            assertFalse(fixture.repository.delete(saved.id, saved.revision))
            assertTrue(fixture.repository.delete(saved.id, requireNotNull(changed).revision))
            fixture.reopen()
            assertNull(fixture.repository.get(saved.id))
            assertTrue(fixture.room.annotationDao().tags(listOf(saved.id)).isEmpty())
        }
    }

    @Test
    fun concurrentEditorsCommitExactlyOneCompleteRevision() = runBlocking {
        AnnotationStoreFixture(context()).use { fixture ->
            val repository = fixture.repository
            val saved = repository.create(AnnotationDraft("Original"))
            val results =
                listOf("First", "Second")
                    .map { label ->
                        async {
                            repository.update(
                                saved.id,
                                saved.revision,
                                AnnotationDraft(label, listOf(label)),
                            )
                        }
                    }
                    .awaitAll()
            val winner = results.filterNotNull().single()
            assertEquals(1L, winner.revision)
            assertEquals(listOf(winner.note), winner.tags)
            fixture.reopen()
            assertEquals(winner, fixture.repository.get(saved.id))
            assertNull(
                fixture.repository.update(saved.id, saved.revision, AnnotationDraft("Stale")),
            )
        }
    }

    @Test
    fun failedTagEditRollsBackContentRevisionAndTags() = runBlocking {
        AnnotationStoreFixture(context()).use { fixture ->
            val original = fixture.repository.create(AnnotationDraft("Keep", listOf("original")))
            fixture.failTagWrites()
            val failure = runCatching {
                fixture.repository.update(
                    original.id,
                    original.revision,
                    AnnotationDraft("Must roll back", listOf("fail")),
                )
            }
                .exceptionOrNull()
            assertNotNull(failure)
            fixture.reopen()
            assertEquals(original, fixture.repository.get(original.id))
        }
    }

    @Test
    fun restoreKeepsExistingAndNeverImportsSourceReferences() = runBlocking {
        AnnotationStoreFixture(context()).use { fixture ->
            val reference =
                HistoricalCallReference.capture(
                    CallRecord("synthetic", "2", 1, 0, 1, null, null, 1, null),
                    2,
                )
            val unchanged = fixture.repository.create(AnnotationDraft("Existing"), reference)
            val conflict = fixture.repository.create(AnnotationDraft("Local edit"))
            val imported = unchanged.copy(id = UUID.randomUUID().toString(), note = "Imported")
            val result =
                fixture.repository.restore(
                    listOf(
                        unchanged.copy(reference = null),
                        conflict.copy(note = "Older copy"),
                        imported,
                    ),
                )
            assertEquals(AnnotationRestoreResult(1, 1, 1), result)
            assertEquals(unchanged, fixture.repository.get(unchanged.id))
            assertEquals(conflict, fixture.repository.get(conflict.id))
            assertEquals(imported.copy(reference = null), fixture.repository.get(imported.id))
        }
    }

    @Test
    fun failedRestoreRollsBackEveryInsertedAnnotationAndTag() = runBlocking {
        AnnotationStoreFixture(context()).use { fixture ->
            val original = fixture.repository.create(AnnotationDraft("Existing"))
            fixture.failTagWrites()
            val first =
                original.copy(
                    id = UUID.randomUUID().toString(),
                    note = "First",
                    tags = listOf("normal"),
                )
            val second =
                original.copy(
                    id = UUID.randomUUID().toString(),
                    note = "Second",
                    tags = listOf("fail"),
                )
            assertNotNull(
                runCatching { fixture.repository.restore(listOf(first, second)) }.exceptionOrNull(),
            )
            fixture.reopen()
            assertEquals(listOf(original), fixture.repository.snapshot())
            assertTrue(fixture.room.annotationDao().tags(listOf(first.id, second.id)).isEmpty())
        }
    }

    @Test
    fun literalSearchPagesWithoutDroppingOlderAnnotations() = runBlocking {
        AnnotationStoreFixture(context()).use { fixture ->
            repeat(RoomAnnotationRepository.PAGE_SIZE + 1) { index ->
                fixture.repository.create(AnnotationDraft("Émilie 100% $index", listOf("Review")))
            }
            val first = fixture.repository.page("emilie 100%", null)
            assertEquals(RoomAnnotationRepository.PAGE_SIZE, first.records.size)
            assertNotNull(first.next)
            val second = fixture.repository.page("emilie 100%", first.next)
            assertEquals(1, second.records.size)
            assertNull(second.next)
            assertTrue(first.records.none { it.id == second.records.single().id })
            assertTrue(fixture.repository.page("_", null).records.isEmpty())
        }
    }

    @Test
    fun futureSchemaRefusalPreservesAuthoredRows() = runBlocking {
        AnnotationStoreFixture(context()).use { fixture ->
            val original =
                fixture.repository.create(AnnotationDraft("Preserve this", listOf("review")))
            fixture.room.close()
            val file = context().getDatabasePath(fixture.name).path
            val future =
                SQLiteDatabase.openDatabase(file, null, SQLiteDatabase.OPEN_READWRITE).use {
                    val version = it.version + 1
                    it.version = version
                    version
                }
            fixture.reopen()
            assertNotNull(runCatching { fixture.repository.snapshot() }.exceptionOrNull())
            fixture.room.close()
            SQLiteDatabase.openDatabase(file, null, SQLiteDatabase.OPEN_READONLY).use {
                assertEquals(future, it.version)
                it.rawQuery(
                        "SELECT note, revision FROM annotations WHERE id = ?",
                        arrayOf(original.id),
                    )
                    .use { cursor ->
                        assertTrue(cursor.moveToFirst())
                        assertEquals(original.note, cursor.getString(0))
                        assertEquals(original.revision, cursor.getLong(1))
                    }
            }
        }
    }

    private fun context() = InstrumentationRegistry.getInstrumentation().targetContext
}
