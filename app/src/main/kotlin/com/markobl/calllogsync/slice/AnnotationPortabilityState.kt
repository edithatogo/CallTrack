// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.markobl.calllogsync.R
import java.util.Collections

internal enum class PortableReviewMode {
    EXPORT,
    RESTORE,
}

internal enum class PortableDisposition {
    SAVED,
    NEW,
    UNCHANGED,
    CONFLICT,
}

internal interface PortableAuthoredRecord {
    val id: String
}

internal typealias PortableAnnotationRow = PortableArchiveRow<AnnotationRecord>

internal typealias PortableReview = PortableArchiveReview<AnnotationRecord>

internal typealias AnnotationPortabilityState = PortableArchiveState<AnnotationRecord>

/** No authored text in generated diagnostics or navigation state. */
internal class PortableArchiveRow<T : PortableAuthoredRecord>(
    val record: T,
    val disposition: PortableDisposition,
    val existing: T? = null,
) {
    val selectable: Boolean
        get() = disposition == PortableDisposition.SAVED || disposition == PortableDisposition.NEW
}

internal class PortableArchiveReview<T : PortableAuthoredRecord>(
    val mode: PortableReviewMode,
    rows: List<PortableArchiveRow<T>>,
    val available: Int,
    val limit: Int = AnnotationBundleCodec.MAX_RECORDS,
) {
    val rows: List<PortableArchiveRow<T>> = Collections.unmodifiableList(ArrayList(rows))
}

@Immutable
internal data class PortableArchiveState<T : PortableAuthoredRecord>(
    val busy: Boolean = false,
    val choosingDocument: Boolean = false,
    val passphraseFor: PortableReviewMode? = null,
    val review: PortableArchiveReview<T>? = null,
    val selected: Set<String> = emptySet(),
    val restored: PortableRestoreResult? = null,
    @get:StringRes val status: Int = R.string.portable_ready,
) {
    val enabled: Boolean
        get() = !busy && !choosingDocument && passphraseFor == null

    val canProceed: Boolean
        get() = enabled && review != null && selected.isNotEmpty()
}
