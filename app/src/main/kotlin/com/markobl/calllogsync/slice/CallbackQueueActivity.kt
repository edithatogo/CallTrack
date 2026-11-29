// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Bundle
import androidx.activity.ComponentActivity
import dagger.hilt.android.AndroidEntryPoint

/** Notification entry only; the screen shares the application's Navigation 3 stack. */
@AndroidEntryPoint
class CallbackQueueActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setCallTrackNavigation(CallTrackRoute.Callbacks())
    }
}
