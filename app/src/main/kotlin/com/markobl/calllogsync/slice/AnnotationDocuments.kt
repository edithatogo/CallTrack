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

internal interface AnnotationDocuments {
    suspend fun read(
        source: String,
        format: AnnotationDocumentFormat = AnnotationDocumentFormat.JSON,
    ): ByteArray

    suspend fun write(
        destination: String,
        bytes: ByteArray,
        format: AnnotationDocumentFormat = AnnotationDocumentFormat.JSON,
    )
}

internal enum class AnnotationDocumentFormat(
    val mime: String,
    val fileName: String,
    val maxBytes: Int,
    val encryption: PortableBackupKind? = null,
) {
    JSON(
        AnnotationBundleCodec.MIME_TYPE,
        AnnotationBundleCodec.FILE_NAME,
        AnnotationBundleCodec.MAX_BYTES,
    ),
    ENCRYPTED(
        EncryptedAnnotationBackup.MIME_TYPE,
        EncryptedAnnotationBackup.FILE_NAME,
        EncryptedAnnotationBackup.MAX_DOCUMENT_BYTES,
        PortableBackupKind.ANNOTATIONS,
    ),
    CALLBACKS(
        EncryptedAnnotationBackup.MIME_TYPE,
        CallbackBundleCodec.FILE_NAME,
        EncryptedAnnotationBackup.documentLimit(PortableBackupKind.CALLBACKS),
        PortableBackupKind.CALLBACKS,
    ),
}

/**
 * One-shot document grants only. Authored content never requires call-log or calendar permission.
 */
internal class AndroidAnnotationDocuments
@Inject
constructor(@ApplicationContext private val context: Context) : AnnotationDocuments {
    override suspend fun read(source: String, format: AnnotationDocumentFormat): ByteArray =
        withContext(Dispatchers.IO) {
            val uri = source.toUri()
            require(uri.scheme == ContentResolver.SCHEME_CONTENT) { "Choose a document provider" }
            val input =
                context.contentResolver.openInputStream(uri)
                    ?: throw IOException("Document unavailable")
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(DOCUMENT_CHUNK_BYTES)
            try {
                input.use {
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val limit = minOf(buffer.size, format.maxBytes + 1 - output.size())
                        val count = it.read(buffer, 0, limit)
                        if (count < 0) break
                        require(count <= format.maxBytes - output.size()) {
                            "Annotation file exceeds size limit"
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

    override suspend fun write(
        destination: String,
        bytes: ByteArray,
        format: AnnotationDocumentFormat,
    ) =
        withContext(Dispatchers.IO) {
            require(bytes.size <= format.maxBytes) {
                "Annotation file exceeds size limit"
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
                        val count = minOf(DOCUMENT_CHUNK_BYTES, bytes.size - offset)
                        it.write(bytes, offset, count)
                        offset += count
                    }
                    it.flush()
                }
                // Providers may fail while closing; report success only after close completes.
                currentCoroutineContext().ensureActive()
            }
        }
}

@Module
@InstallIn(ViewModelComponent::class)
internal interface AnnotationDocumentsModule {
    @Binds fun documents(source: AndroidAnnotationDocuments): AnnotationDocuments
}

private const val DOCUMENT_CHUNK_BYTES = 16 * 1024
