// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.state.GlanceStateDefinition
import com.markobl.calllogsync.R
import com.markobl.calllogsync.settings.CallTrackSettings
import com.markobl.calllogsync.settings.ExecutionStatus

/** Optional aggregate status only. Never query history or calendars from the widget. */
internal class CallTrackJournalWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val stateDefinition: GlanceStateDefinition<*>? = null

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val settings = AndroidSettingsStore(context)
        provideContent {
            val state by settings.data.collectAsState(initial = null)
            GlanceTheme {
                val app = LocalContext.current
                val openJournal =
                    remember(app) {
                        actionStartActivity(
                            Intent(app, JournalShortcutActivity::class.java)
                                .addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                                ),
                        )
                    }
                val snapshot = state
                val label = widgetSummary(app, snapshot)
                Box(
                    modifier =
                        GlanceModifier.fillMaxSize()
                            .background(GlanceTheme.colors.widgetBackground)
                            .cornerRadius(android.R.dimen.system_app_widget_background_radius)
                            .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Button(
                        text = label,
                        onClick = openJournal,
                        modifier =
                            GlanceModifier.fillMaxSize().semantics {
                                contentDescription =
                                    if (snapshot?.widgetStatus == true) {
                                        label
                                    } else {
                                        app.getString(R.string.shortcut_journal_long)
                                    }
                            },
                    )
                }
            }
        }
    }
}

class CallTrackJournalWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CallTrackJournalWidget()
}

internal fun widgetSummary(
    app: Context,
    snapshot: CallTrackSettings?,
): String =
    if (snapshot != null && snapshot.widgetStatus && snapshot.hasAutomatic()) {
        val execution =
            snapshot.execution.takeIf {
                it.generation == snapshot.automatic.generation
            }
        val status =
            if (snapshot.automatic.enabled) {
                R.string.tile_active
            } else {
                R.string.tile_paused
            }
        val attention =
            execution?.needsRecovery() == true ||
                snapshot.reviewsList.any {
                    it.held || it.generation != snapshot.automatic.generation
                }
        val label =
            if (attention) {
                app.getString(R.string.recovery_title) + " · " + app.getString(status)
            } else {
                app.getString(status)
            }
        app.getString(
            R.string.widget_summary,
            label,
            execution?.delivered ?: 0,
            snapshot.reviewsCount,
        )
    } else {
        app.getString(R.string.shortcut_journal_short)
    }

private fun ExecutionStatus.needsRecovery(): Boolean =
    when (WorkStatus.Code.parse(code)) {
        WorkStatus.Code.COMPLETE,
        WorkStatus.Code.NOTHING_PENDING,
        WorkStatus.Code.PAUSED -> review > 0

        else -> true
    }
