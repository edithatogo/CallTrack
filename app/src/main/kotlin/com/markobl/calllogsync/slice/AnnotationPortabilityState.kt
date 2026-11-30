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

/** No authored text in generated diagnostics or navigation state. */
internal class PortableAnnotationRow(
    val record: AnnotationRecord,
    val disposition: PortableDisposition,
    val existing: AnnotationRecord? = null,
) {
    val selectable: Boolean
        get() = disposition == PortableDisposition.SAVED || disposition == PortableDisposition.NEW
}

internal class PortableReview(
    val mode: PortableReviewMode,
    rows: List<PortableAnnotationRow>,
    val available: Int,
) {
    val rows: List<PortableAnnotationRow> = Collections.unmodifiableList(ArrayList(rows))
}

@Immutable
internal data class AnnotationPortabilityState(
    val busy: Boolean = false,
    val choosingDocument: Boolean = false,
    val passphraseFor: PortableReviewMode? = null,
    val review: PortableReview? = null,
    val selected: Set<String> = emptySet(),
    val restored: AnnotationRestoreResult? = null,
    @get:StringRes val status: Int = R.string.portable_ready,
) {
    val enabled: Boolean
        get() = !busy && !choosingDocument && passphraseFor == null

    val canProceed: Boolean
        get() = enabled && review != null && selected.isNotEmpty()
}
