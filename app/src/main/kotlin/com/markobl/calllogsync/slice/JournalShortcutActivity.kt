// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.HandoffActivityData
import android.app.HandoffActivityDataRequestInfo
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.markobl.calllogsync.R
import dagger.hilt.android.AndroidEntryPoint

/** An internal, reusable Journal task; opening it does not load history or authorize a write. */
@AndroidEntryPoint
class JournalShortcutActivity : ComponentActivity() {
    internal var handoffEnabled: Boolean = false
        private set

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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Strip caller payloads without recreating or overwriting an active Journal session.
        val hasPayload =
            intent.action != null ||
                intent.data != null ||
                intent.type != null ||
                intent.extras != null ||
                intent.clipData != null ||
                intent.selector != null
        if (hasPayload || this.intent?.action != Intent.ACTION_MAIN) {
            setIntent(JournalHandoff.sanitizeIncoming(packageName, intent))
        }
    }

    internal fun configureHandoff(enabled: Boolean) {
        handoffEnabled = enabled
        JournalHandoff.apply(this, enabled)
    }

    override fun onHandoffActivityDataRequested(
        requestInfo: HandoffActivityDataRequestInfo,
    ): HandoffActivityData? = JournalHandoff.activityData(packageName, handoffEnabled, requestInfo)
}
