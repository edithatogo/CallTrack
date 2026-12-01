// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Native resolver readback through a debug-only, non-exported provider; no user documents. */
class CallJournalDocumentTest {
    @Test
    fun nativeDocumentExportsRoundTripAndRejectFileUris() {
        check(Build.HARDWARE == "ranchu") { "Journal document fixture requires an emulator" }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(
            PackageManager.PERMISSION_GRANTED,
            context.checkSelfPermission(Manifest.permission.READ_CALL_LOG),
        )
        val authority = "${context.packageName}.journal.fixture"
        val provider =
            checkNotNull(
                context.packageManager.resolveContentProvider(
                    authority,
                    PackageManager.ComponentInfoFlags.of(0L),
                ),
            )
        assertFalse(provider.exported)
        assertTrue(provider.grantUriPermissions)
        assertEquals(context.applicationInfo.uid, provider.applicationInfo.uid)
        val grantsBefore = persistedGrants(context)
        val directory = File(context.cacheDir, "journal-export-fixture/${UUID.randomUUID()}")
        check(!directory.exists() && directory.mkdirs()) { "Fixture directory unavailable" }
        val files = mutableListOf<File>()
        try {
            val data = AndroidJournalDataSource(context)
            for (format in JournalExportFormat.entries) {
                val expected =
                    CallJournalExport.encode(
                        format,
                        fixtureCalls(),
                        JournalExportOptions(true, true),
                        JournalExportMetadata(CAPTURED, CAPTURED + 2_000, false, "UTC"),
                    )
                assertTrue("Exercise multiple resolver writes", expected.size > 16_384)
                val file = File(directory, "journal.${format.extension}")
                files.add(file)
                // A longer existing document proves that the writer truncates the destination.
                file.writeBytes(ByteArray(expected.size + 37) { 0x5a })
                val uri = FileProvider.getUriForFile(context, authority, file)
                runBlocking { data.save(uri.toString(), expected) }
                val actual =
                    checkNotNull(context.contentResolver.openInputStream(uri)).use {
                        it.readBytes()
                    }
                assertArrayEquals("Closed document bytes differ", expected, actual)
                assertEquals(expected.size.toLong(), file.length())
            }
            val forbidden = File(directory, "file-uri-must-not-be-written.txt")
            files.add(forbidden)
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { data.save(Uri.fromFile(forbidden).toString(), byteArrayOf(1)) }
            }
            assertFalse(forbidden.exists())
            assertEquals(grantsBefore, persistedGrants(context))
        } finally {
            // Attempt every exact file cleanup even when an earlier deletion fails.
            val removed = files.map { !it.exists() || it.delete() }.all { it }
            val directoryRemoved = !directory.exists() || directory.delete()
            assertTrue("Owned document fixture cleanup failed", removed && directoryRemoved)
        }
    }

    private fun persistedGrants(context: Context): Set<Triple<Uri, Boolean, Boolean>> =
        context.contentResolver.persistedUriPermissions
            .map { Triple(it.uri, it.isReadPermission, it.isWritePermission) }
            .toSet()

    private fun fixtureCalls(): List<CallRecord> {
        val name = ("""Fixture Renée 😀; "quoted", line""" + '\n').repeat(80)
        return (1..8).map {
            CallRecord(
                "fixture-namespace",
                it.toString(),
                CAPTURED - it * 1_000L,
                it.toLong(),
                CallRecord.INCOMING,
                name,
                "00123456789",
                1,
                null,
            )
        }
    }

    private companion object {
        const val CAPTURED = 1_700_000_000_000L
    }
}
