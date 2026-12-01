// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.ContentResolver
import android.content.Context
import androidx.core.net.toUri
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal interface PortableSettingsDocuments {
    suspend fun read(source: String): ByteArray

    suspend fun write(destination: String, bytes: ByteArray)
}

/** One-shot system-document access, bounded independently of authored annotation backups. */
internal class AndroidPortableSettingsDocuments
@Inject
constructor(@ApplicationContext private val context: Context) : PortableSettingsDocuments {
    override suspend fun read(source: String): ByteArray =
        withContext(Dispatchers.IO) {
            val uri = source.toUri()
            require(uri.scheme == ContentResolver.SCHEME_CONTENT) { "Choose a document provider" }
            val input =
                context.contentResolver.openInputStream(uri)
                    ?: throw IOException("Document unavailable")
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(SETTINGS_DOCUMENT_CHUNK_BYTES)
            try {
                input.use {
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val limit =
                            minOf(buffer.size, PortableSettingsCodec.MAX_BYTES + 1 - output.size())
                        val count = it.read(buffer, 0, limit)
                        if (count < 0) break
                        require(count <= PortableSettingsCodec.MAX_BYTES - output.size()) {
                            "Saved-filter file exceeds size limit"
                        }
                        output.write(buffer, 0, count)
                    }
                }
                currentCoroutineContext().ensureActive()
                output.toByteArray()
            } finally {
                buffer.fill(0)
                output.close()
            }
        }

    override suspend fun write(destination: String, bytes: ByteArray) =
        withContext(Dispatchers.IO) {
            require(bytes.size <= PortableSettingsCodec.MAX_BYTES) {
                "Saved-filter file exceeds size limit"
            }
            val uri = destination.toUri()
            require(uri.scheme == ContentResolver.SCHEME_CONTENT) { "Choose a document provider" }
            PortableSettingsDocumentWrites.serialized {
                val output =
                    context.contentResolver.openOutputStream(uri, "wt")
                        ?: throw IOException("Document unavailable")
                output.use {
                    var offset = 0
                    while (offset < bytes.size) {
                        currentCoroutineContext().ensureActive()
                        val count = minOf(SETTINGS_DOCUMENT_CHUNK_BYTES, bytes.size - offset)
                        it.write(bytes, offset, count)
                        offset += count
                    }
                    it.flush()
                }
                // Hold the shared writer guard until the provider has finished closing.
                currentCoroutineContext().ensureActive()
            }
        }
}

@Module
@InstallIn(ViewModelComponent::class)
internal interface PortableSettingsDocumentsModule {
    @Binds fun documents(source: AndroidPortableSettingsDocuments): PortableSettingsDocuments
}

private const val SETTINGS_DOCUMENT_CHUNK_BYTES = 4 * 1024
