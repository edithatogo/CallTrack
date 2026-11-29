// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Actual resolver and Room integration; the system picker is qualified by the separate UI test. */
class AnnotationPortabilityDocumentTest {
    @Test
    fun nativeDocumentsPreviewCancelRestoreAndRollbackWithoutProviderPermissions() = runBlocking {
        check(Build.HARDWARE == "ranchu") { "Annotation document fixture requires an emulator" }
        ParityProviderTest().account()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertPermissionsDenied(context)
        val settings = SettingsTestFixture.snapshot(context)
        val grants = persistedGrants(context)
        val token = UUID.randomUUID().toString()
        val name = "fixture-portable-$token.db"
        val directory = File(context.cacheDir, "journal-export-fixture/$token")
        check(directory.mkdirs()) { "Fixture directory unavailable" }
        val file = File(directory, "annotations.json")
        val room = AnnotationStorage.open(context, name)
        try {
            val repository = RoomAnnotationRepository(room)
            val documents = AndroidAnnotationDocuments(context)
            val uri = roundTrip(context, documents, file)
            verifyReviewRestoreAndRollback(repository, room, documents, uri)
            verifyDocumentLimits(documents, uri, file)
            assertEquals(grants, persistedGrants(context))
            assertEquals(settings, SettingsTestFixture.snapshot(context))
            assertPermissionsDenied(context)
        } finally {
            room.close()
            val databaseRemoved =
                !context.getDatabasePath(name).exists() || context.deleteDatabase(name)
            val fileRemoved = !file.exists() || file.delete()
            val directoryRemoved = directory.delete()
            assertTrue(
                "Owned portability fixture cleanup failed",
                databaseRemoved && fileRemoved && directoryRemoved,
            )
        }
    }

    private suspend fun roundTrip(
        context: Context,
        documents: AnnotationDocuments,
        file: File,
    ): String {
        val bytes = AnnotationBundleCodec.encode(listOf(first, second), 300)
        assertTrue("Exercise multiple resolver chunks", bytes.size > 16_384)
        file.writeBytes(ByteArray(bytes.size + 37) { 0x5a })
        val uri =
            FileProvider.getUriForFile(context, context.packageName + ".journal.fixture", file)
        documents.write(uri.toString(), bytes)
        assertEquals(bytes.size.toLong(), file.length())
        val read = documents.read(uri.toString())
        assertArrayEquals(bytes, read)
        val restored = AnnotationBundleCodec.decode(read)
        assertEquals(listOf(first.id, second.id), restored.records.map { it.id })
        assertTrue(restored.records.all { it.reference == null })
        read.fill(0)
        bytes.fill(0)
        return uri.toString()
    }

    private suspend fun verifyReviewRestoreAndRollback(
        repository: AnnotationRepository,
        room: AnnotationRoomDatabase,
        documents: AnnotationDocuments,
        uri: String,
    ) {
        withModel(repository, documents) { model ->
            preview(model, uri)
            assertTrue(model.uiState.value.selected.isEmpty())
            assertTrue(repository.snapshot().isEmpty())
            withContext(Dispatchers.Main) { model.cancel() }
            assertNull(model.uiState.value.review)
            assertTrue(repository.snapshot().isEmpty())
            preview(model, uri)
            execute(
                room,
                "CREATE TRIGGER reject_portable BEFORE INSERT ON annotations " +
                    "WHEN NEW.id = '$SECOND_ID' BEGIN SELECT RAISE(ABORT, 'fixture'); END",
            )
            try {
                restoreBoth(model)
                assertEquals(R.string.portable_restore_failed, model.uiState.value.status)
                assertTrue("Earlier records must roll back", repository.snapshot().isEmpty())
                assertEquals("Child tags must roll back", 0, tagCount(room))
            } finally {
                execute(room, "DROP TRIGGER reject_portable")
            }
            restoreBoth(model)
            assertEquals(AnnotationRestoreResult(2, 0, 0), model.uiState.value.restored)
            assertEquals(
                AnnotationRestoreResult(0, 2, 0),
                repository.restore(listOf(first, second)),
            )
            val conflict = first.copy(note = "Incoming conflict must not replace the saved note")
            assertEquals(AnnotationRestoreResult(0, 0, 1), repository.restore(listOf(conflict)))
            assertEquals(first.note, repository.get(first.id)?.note)
            assertNull(repository.get(first.id)?.reference)
            preview(model, uri)
            assertTrue(
                checkNotNull(model.uiState.value.review).rows.all {
                    it.disposition == PortableDisposition.UNCHANGED
                },
            )
            assertFalse(model.uiState.value.canProceed)
            verifyRestoreCountBound(repository)
        }
    }

    private suspend fun verifyRestoreCountBound(repository: AnnotationRepository) {
        val oversized =
            List(AnnotationBundleCodec.MAX_RECORDS + 1) { index ->
                first.copy(
                    id =
                        UUID.nameUUIDFromBytes("fixture-$index".toByteArray(StandardCharsets.UTF_8))
                            .toString(),
                    note = "Bounded fixture",
                )
            }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.restore(oversized) }
        }
        assertEquals(2, repository.snapshot().size)
    }

    private fun verifyDocumentLimits(documents: AnnotationDocuments, uri: String, file: File) {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { documents.read(Uri.fromFile(file).toString()) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { documents.write(Uri.fromFile(file).toString(), byteArrayOf(1)) }
        }
        assertThrows(IOException::class.java) {
            runBlocking {
                documents.read("content://org.calltrack.fixture.missing/annotations.json")
            }
        }
        RandomAccessFile(file, "rw").use {
            it.setLength(AnnotationBundleCodec.MAX_BYTES.toLong() + 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { documents.read(uri) }
        }
    }

    private suspend fun preview(model: AnnotationPortabilityViewModel, uri: String) {
        withContext(Dispatchers.Main) {
            model.chooseImport {}
            model.readImport(uri)
        }
        withTimeout(20_000) { model.uiState.first { !it.busy } }
        assertEquals(R.string.portable_review_restore, model.uiState.value.status)
    }

    private suspend fun restoreBoth(model: AnnotationPortabilityViewModel) {
        withContext(Dispatchers.Main) {
            model.changeSelection(setOf(first.id, second.id), true)
            model.restoreSelected()
        }
        withTimeout(20_000) { model.uiState.first { !it.busy } }
    }

    private suspend fun withModel(
        repository: AnnotationRepository,
        documents: AnnotationDocuments,
        verify: suspend (AnnotationPortabilityViewModel) -> Unit,
    ) {
        val store = ViewModelStore()
        val factory = viewModelFactory {
            initializer { AnnotationPortabilityViewModel(repository, documents) }
        }
        val model =
            withContext(Dispatchers.Main) {
                ViewModelProvider.create(store, factory)[AnnotationPortabilityViewModel::class]
            }
        try {
            verify(model)
        } finally {
            withContext(Dispatchers.Main) { store.clear() }
        }
    }

    private suspend fun execute(room: AnnotationRoomDatabase, sql: String) {
        room.useWriterConnection { connection ->
            connection.usePrepared(sql) { it.step() }
        }
    }

    private suspend fun tagCount(room: AnnotationRoomDatabase): Long =
        room.useReaderConnection { connection ->
            connection.usePrepared("SELECT COUNT(*) FROM annotation_tags") {
                check(it.step())
                it.getLong(0)
            }
        }

    private fun assertPermissionsDenied(context: Context) {
        for (permission in
            listOf(
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
            )) {
            assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(permission))
        }
    }

    private fun persistedGrants(context: Context): Set<Triple<Uri, Boolean, Boolean>> =
        context.contentResolver.persistedUriPermissions
            .map { Triple(it.uri, it.isReadPermission, it.isWritePermission) }
            .toSet()

    private companion object {
        const val SECOND_ID = "00000000-0000-4000-8000-000000000002"
        val first =
            AnnotationRecord(
                "00000000-0000-4000-8000-000000000001",
                3,
                100,
                200,
                "Fixture Renée 😀\n".repeat(900),
                listOf("Work"),
                AnnotationOutcome.FOLLOW_UP,
            )
        val second = first.copy(id = SECOND_ID, note = "Second fixture", tags = listOf("Personal"))
    }
}
