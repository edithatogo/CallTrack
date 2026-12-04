// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import android.content.Intent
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

/** Static launcher entry. Widget rendering has no history, calendar or scheduler dependency. */
internal class CallTrackJournalWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val stateDefinition: GlanceStateDefinition<*>? = null

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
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
                Box(
                    modifier =
                        GlanceModifier.fillMaxSize()
                            .background(GlanceTheme.colors.widgetBackground)
                            .cornerRadius(android.R.dimen.system_app_widget_background_radius)
                            .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Button(
                        text = app.getString(R.string.shortcut_journal_short),
                        onClick = openJournal,
                        modifier =
                            GlanceModifier.fillMaxSize().semantics {
                                contentDescription = app.getString(R.string.shortcut_journal_long)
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
