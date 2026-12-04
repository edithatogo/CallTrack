// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
internal class AnnotationPortabilityViewModel
@Inject
constructor(repository: AnnotationRepository, documents: AnnotationDocuments) :
    AuthoredPortabilityViewModel<AnnotationRecord>(AnnotationArchive(repository), documents)

private class AnnotationArchive(private val repository: AnnotationRepository) :
    PortableArchive<AnnotationRecord> {
    override val maxRecords = AnnotationBundleCodec.MAX_RECORDS
    override val encryptedFormat = AnnotationDocumentFormat.ENCRYPTED
    override val readable = true

    override suspend fun snapshot(): List<AnnotationRecord> =
        repository.snapshot().map { it.copy(tags = it.tags.toList(), reference = null) }

    override fun same(incoming: AnnotationRecord, existing: AnnotationRecord): Boolean =
        AnnotationAuthoredContent.same(incoming, existing)

    override fun encode(records: List<AnnotationRecord>, exportedAt: Long): ByteArray =
        AnnotationBundleCodec.encode(records, exportedAt)

    override fun decode(bytes: ByteArray): List<AnnotationRecord> =
        AnnotationBundleCodec.decode(bytes).records

    override suspend fun restore(records: List<AnnotationRecord>): PortableRestoreResult =
        repository.restore(records)
}
