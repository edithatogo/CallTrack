// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import androidx.room3.useWriterConnection
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallbackPersistenceTest {
    @Test
    fun selectedCallbackRestoreRollsBackAndReopensWithRemindersOff() = runBlocking {
        check(Build.HARDWARE == "ranchu")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertDenied(context)
        val filename = "callback-transfer-${UUID.randomUUID()}.db"
        val first =
            PortableCallback(
                "00000000-0000-4000-8000-000000000011",
                2,
                1,
                2,
                "First fixture",
                null,
                4,
                "UTC",
                null,
            )
        val second =
            first.copy(id = "00000000-0000-4000-8000-000000000012", label = "Second fixture")
        try {
            val room = AnnotationStorage.open(context, filename)
            try {
                val store = RoomCallbackStore(room.callbackDao())
                val archive = CallbackArchive(room, store)
                assertTransferRollback(room, archive, first, second)
                assertEquals(PortableRestoreResult(2, 0, 0), archive.restore(listOf(first, second)))
                assertEquals(
                    PortableRestoreResult(0, 1, 1),
                    archive.restore(listOf(first, second.copy(label = "Conflict"))),
                )
            } finally {
                room.close()
            }
            val reopened = AnnotationStorage.open(context, filename)
            try {
                val store = RoomCallbackStore(reopened.callbackDao())
                assertEquals(first.restored(), store.get(first.id))
                assertEquals(second.restored(), store.get(second.id))
                assertTrue(store.pendingReminders().isEmpty())
            } finally {
                reopened.close()
            }
            assertDenied(context)
        } finally {
            assertTrue(
                "Owned callback transfer fixture cleanup failed",
                context.deleteDatabase(filename),
            )
        }
    }

    private suspend fun assertTransferRollback(
        room: AnnotationRoomDatabase,
        archive: CallbackArchive,
        first: PortableCallback,
        second: PortableCallback,
    ) {
        room.useWriterConnection {
            it.usePrepared(
                "CREATE TRIGGER reject_callback BEFORE INSERT ON callbacks " +
                    "WHEN NEW.id = '${second.id}' BEGIN SELECT RAISE(ABORT, 'fixture'); END",
            ) { statement ->
                statement.step()
            }
        }
        assertTrue(runCatching { archive.restore(listOf(first, second)) }.isFailure)
        assertNull(room.callbackDao().get(first.id))
        room.useWriterConnection {
            it.usePrepared("DROP TRIGGER reject_callback") { statement -> statement.step() }
        }
    }

    @Test
    fun schemaOneNotesSurviveMigrationAndCallbacksSurviveNoteDeletionAndReopen() = runBlocking {
        check(Build.HARDWARE == "ranchu") { "Authored migration fixture requires an emulator" }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertDenied(context)
        val filename = "callback-migration-${UUID.randomUUID()}.db"
        val draft =
            CallbackDraft(
                label = "Synthetic callback",
                number = "5550100",
                date = "2026-11-29",
                time = "10:00",
                timezone = "UTC",
                annotationId = NOTE,
            )
        val row = CallbackPolicy.record(draft, null, 1_700_000_000_000)
        try {
            legacy(context, filename)
            val upgraded = AnnotationStorage.open(context, filename)
            try {
                val note = checkNotNull(upgraded.annotationDao().get(NOTE))
                assertEquals("Preserved authored fixture é", note.note)
                assertEquals(0L, note.revision)
                assertEquals(
                    listOf("Fixture tag"),
                    upgraded.annotationDao().tags(listOf(NOTE)).map { it.label },
                )
                assertNull(note.reference)
                val store = RoomCallbackStore(upgraded.callbackDao())
                assertTrue(store.save(row, null))
                assertEquals(1, upgraded.annotationDao().delete(NOTE, 0))
                assertTrue(upgraded.annotationDao().tags(listOf(NOTE)).isEmpty())
                assertEquals(row, store.get(row.id))
            } finally {
                upgraded.close()
            }
            val reopened = AnnotationStorage.open(context, filename)
            try {
                assertNull(reopened.annotationDao().get(NOTE))
                val store = RoomCallbackStore(reopened.callbackDao())
                assertEquals(row, store.get(row.id))
                val completed =
                    row.copy(
                        revision = 2,
                        generation = 2,
                        completedAtMilliseconds = 1_700_000_100_000,
                    )
                assertTrue(store.save(completed, row.revision))
                assertEquals(completed, store.get(row.id))
                assertTrue(store.pendingReminders().isEmpty())
                assertNotNull(store.get(row.id)?.annotationId)
            } finally {
                reopened.close()
            }
        } finally {
            assertTrue("Owned authored fixture cleanup failed", context.deleteDatabase(filename))
        }
    }

    private fun legacy(context: Context, filename: String) {
        context.openOrCreateDatabase(filename, 0, null).use { sqlite ->
            retainedSchemaOne(sqlite)
            sqlite.execSQL(
                "INSERT INTO annotations " +
                    "(id,revision,created_at,updated_at,note,outcome,search_text) " +
                    "VALUES (?,0,1000,1000,?,'FOLLOW_UP','fixture')",
                arrayOf(NOTE, "Preserved authored fixture é"),
            )
            sqlite.execSQL(
                "INSERT INTO annotation_tags VALUES (?,'fixture','Fixture tag')",
                arrayOf(NOTE),
            )
        }
    }

    private fun retainedSchemaOne(sqlite: SQLiteDatabase) {
        val testContext = InstrumentationRegistry.getInstrumentation().context
        val document =
            testContext.assets.open(SCHEMA_ONE).bufferedReader().use { JSONObject(it.readText()) }
        assertEquals(1, document.getInt("formatVersion"))
        val schema = document.getJSONObject("database")
        assertEquals(1, schema.getInt("version"))
        val entities = schema.getJSONArray("entities")
        val tables = (0 until entities.length()).map { entities.getJSONObject(it) }
        assertEquals(
            setOf("annotations", "annotation_tags"),
            tables.map { it.getString("tableName") }.toSet(),
        )
        tables.forEach { createEntity(sqlite, it) }
        schema.optJSONArray("views")?.let { views ->
            for (index in 0 until views.length()) {
                sqlite.execSQL(views.getJSONObject(index).getString("createSql"))
            }
        }
        val setup = schema.getJSONArray("setupQueries")
        for (index in 0 until setup.length()) sqlite.execSQL(setup.getString(index))
        sqlite.rawQuery("SELECT identity_hash FROM room_master_table WHERE id = 42", null).use {
            assertTrue("Retained schema did not install its Room identity", it.moveToFirst())
            assertEquals(schema.getString("identityHash"), it.getString(0))
        }
        sqlite.version = schema.getInt("version")
    }

    private fun createEntity(sqlite: SQLiteDatabase, entity: JSONObject) {
        val table = entity.getString("tableName")
        sqlite.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
        entity.optJSONArray("indices")?.let { indices ->
            for (index in 0 until indices.length()) {
                val sql = indices.getJSONObject(index).getString("createSql")
                sqlite.execSQL(sql.replace("\${TABLE_NAME}", table))
            }
        }
    }

    private fun assertDenied(context: Context) {
        for (permission in
            listOf(
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
            )) {
            assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(permission))
        }
    }

    private companion object {
        const val NOTE = "c0ffee12-abcd-4abc-8def-123456abcdef"
        const val SCHEMA_ONE = "com.markobl.calllogsync.slice.AnnotationRoomDatabase/1.json"
    }
}
