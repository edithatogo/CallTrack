// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Activity
import android.app.HandoffActivityData
import android.app.HandoffActivityDataRequestInfo
import android.app.HandoffActivityParams
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle

/**
 * Non-sensitive Android 17 Handoff contract for generic Journal resumption. Sends only the fixed
 * Journal component with empty extras and no web fallback; default is off.
 */
internal object JournalHandoff {
    fun params(): HandoffActivityParams =
        HandoffActivityParams.Builder().setAllowHandoffWithoutPackageInstalled(false).build()

    fun apply(activity: Activity, enabled: Boolean) {
        activity.setHandoffEnabled(enabled, params())
    }

    fun activityData(
        packageName: String,
        enabled: Boolean,
        requestInfo: HandoffActivityDataRequestInfo?,
    ): HandoffActivityData? {
        if (!enabled || packageName.isBlank() || requestInfo == null) return null
        val component = ComponentName(packageName, JournalShortcutActivity::class.java.name)
        return HandoffActivityData.Builder(component).build()
    }

    fun shouldConsumeEntry(
        savedInstanceState: Bundle?,
        hasActiveDraftOrReview: Boolean,
    ): Boolean = savedInstanceState == null && !hasActiveDraftOrReview

    fun sanitizeIncoming(packageName: String, incoming: Intent?): Intent {
        require(packageName.isNotBlank()) { "Package name required" }
        val sanitized =
            Intent()
                .setComponent(ComponentName(packageName, JournalShortcutActivity::class.java.name))
        if (incoming != null) {
            sanitized.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return sanitized
    }
}
