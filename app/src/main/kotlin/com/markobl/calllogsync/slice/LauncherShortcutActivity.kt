// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity

internal const val OPEN_JOURNAL_SHORTCUT = "com.markobl.calllogsync.action.OPEN_JOURNAL"
internal const val OPEN_CALLBACKS_SHORTCUT = "com.markobl.calllogsync.action.OPEN_CALLBACKS"
internal const val OPEN_RECOVERY_SHORTCUT = "com.markobl.calllogsync.action.OPEN_RECOVERY"

/** Isolate the launcher's CLEAR_TASK flag and discard all caller-supplied payloads. */
class LauncherShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val destination =
                when (intent.action) {
                    OPEN_JOURNAL_SHORTCUT -> JournalShortcutActivity::class.java
                    OPEN_CALLBACKS_SHORTCUT -> CallbackShortcutActivity::class.java
                    OPEN_RECOVERY_SHORTCUT -> RecoveryShortcutActivity::class.java
                    else -> null
                }
            if (savedInstanceState == null && destination != null) {
                startActivity(
                    Intent(this, destination)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                )
            }
        } finally {
            finish()
        }
    }
}
