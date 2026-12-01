// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.markobl.calllogsync.R
import java.util.Collections

internal class PortableSettingsRow(
    val preset: JournalSavedPreset,
    val disposition: PortableDisposition,
    val existing: JournalSavedPreset? = null,
) {
    val selectable: Boolean
        get() = disposition == PortableDisposition.SAVED || disposition == PortableDisposition.NEW
}

internal class PortableSettingsReview(
    val mode: PortableReviewMode,
    rows: List<PortableSettingsRow>,
    val excluded: Int = 0,
) {
    val rows: List<PortableSettingsRow> = Collections.unmodifiableList(ArrayList(rows))
}

@Immutable
internal data class PortableSettingsState(
    val busy: Boolean = false,
    val choosingDocument: Boolean = false,
    val review: PortableSettingsReview? = null,
    val selected: Set<Int> = emptySet(),
    val restored: PortableSettingsRestoreResult? = null,
    @get:StringRes val status: Int = R.string.settings_portable_ready,
) {
    val enabled: Boolean
        get() = !busy && !choosingDocument

    val canProceed: Boolean
        get() = enabled && review != null && selected.isNotEmpty()
}
