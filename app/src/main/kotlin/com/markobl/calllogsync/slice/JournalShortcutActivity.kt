// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.markobl.calllogsync.R
import dagger.hilt.android.AndroidEntryPoint

/** An internal, reusable Journal task; opening it does not load history or authorize a write. */
@AndroidEntryPoint
class JournalShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setCallTrackContent {
            CallTrackScaffold(
                R.string.journal_title,
                onNavigateUp = { finish() },
                scrollContent = false,
            ) {
                // Keep resumable entry out of callback/recovery screens with open-time effects.
                CallJournalScreen(onOpenAnnotations = null)
            }
        }
    }
}
