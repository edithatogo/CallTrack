// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Requires the separate authorised Android acceptance harness; never run against personal data. */
class PortableSettingsDocumentTest {
    @Test
    fun nativeDocumentsTruncateRoundTripAndEnforceBoundsWithoutProviderAuthority() = runBlocking {
        check(Build.HARDWARE == "ranchu") { "Saved-filter document fixture requires an emulator" }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val permissions =
            listOf(
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        permissions.forEach {
            assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(it))
        }
        val before = SettingsTestFixture.snapshot(context)
        val grants = context.contentResolver.persistedUriPermissions.toList()
        val directory =
            File(context.cacheDir, "journal-export-fixture/settings-${UUID.randomUUID()}")
        check(directory.mkdirs()) { "Fixture directory unavailable" }
        val file = File(directory, PortableSettingsCodec.FILE_NAME)
        try {
            val uri =
                FileProvider.getUriForFile(
                        context,
                        context.packageName + ".journal.fixture",
                        file,
                    )
                    .toString()
            val documents = AndroidPortableSettingsDocuments(context)
            val presets =
                listOf(
                    JournalSavedPreset(1, JournalDatePreset.MONTH, null, true, false, true, false),
                    JournalSavedPreset(3, JournalDatePreset.TODAY, null, false, true, false, true),
                )
            val bytes = PortableSettingsCodec.encode(presets, 0)
            file.writeBytes(ByteArray(bytes.size + 50) { 0x5a })
            documents.write(uri, bytes)
            assertEquals(bytes.size.toLong(), file.length())
            val read = documents.read(uri)
            assertArrayEquals(bytes, read)
            assertEquals(presets, PortableSettingsCodec.decode(read).presets)
            read.fill(0)

            assertRejectedDocuments(documents, file, uri, bytes)
            bytes.fill(0)
            assertEquals(before, SettingsTestFixture.snapshot(context))
            assertEquals(grants, context.contentResolver.persistedUriPermissions.toList())
            permissions.forEach {
                assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(it))
            }
        } finally {
            assertTrue(!file.exists() || file.delete())
            assertTrue(directory.delete())
        }
    }

    private fun assertRejectedDocuments(
        documents: PortableSettingsDocuments,
        file: File,
        uri: String,
        bytes: ByteArray,
    ) {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { documents.write(uri, ByteArray(PortableSettingsCodec.MAX_BYTES + 1)) }
        }
        assertArrayEquals(bytes, file.readBytes())
        val fileUri = Uri.fromFile(file).toString()
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { documents.read(fileUri) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { documents.write(fileUri, bytes) }
        }
        assertThrows(IOException::class.java) {
            runBlocking { documents.read("content://org.calltrack.fixture.absent/settings") }
        }
        RandomAccessFile(file, "rw").use {
            it.setLength(PortableSettingsCodec.MAX_BYTES.toLong() + 1)
        }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { documents.read(uri) } }
    }
}
