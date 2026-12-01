// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity

internal const val OPEN_JOURNAL_SHORTCUT = "com.markobl.calllogsync.action.OPEN_JOURNAL"

/** Isolate the launcher's CLEAR_TASK flag and discard all caller-supplied payloads. */
class LauncherShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (savedInstanceState == null && intent.action == OPEN_JOURNAL_SHORTCUT) {
                startActivity(
                    Intent(this, JournalShortcutActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                )
            }
        } finally {
            finish()
        }
    }
}
