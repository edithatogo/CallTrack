// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.markobl.calllogsync.R
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class CallbackShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setCallTrackContent {
            CallTrackScaffold(R.string.callback_title, onNavigateUp = { finish() }) {
                CallbackQueueScreen(reconcileOnResume = false)
            }
        }
    }
}

@AndroidEntryPoint
class RecoveryShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setCallTrackContent {
            CallTrackScaffold(R.string.recovery_title, onNavigateUp = { finish() }) {
                ReceiptRecoveryScreen(this@RecoveryShortcutActivity, expireOnEntry = false)
            }
        }
    }
}
