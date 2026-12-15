// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.glance.appwidget.updateAll
import com.markobl.calllogsync.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal object ReviewAlerts {
    private const val CHANNEL = "review"
    private const val ID = 3201

    fun cancel(context: Context) =
        context.getSystemService(NotificationManager::class.java)?.cancel(ID)

    fun refresh(context: Context) {
        val state = AndroidSettingsStore(context).read()
        if (
            !state.reviewAlerts ||
                state.reviewsCount == 0 ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
        ) {
            cancel(context)
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val title = context.getString(R.string.review_title)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, title, NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open =
            PendingIntent.getActivity(
                context,
                ID,
                Intent(context, ReviewCallsActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val notification =
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.shortcut_recovery)
                .setContentTitle(title)
                .setContentText(context.getString(R.string.review_alert))
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_SECRET)
                .setContentIntent(open)
                .addAction(Notification.Action.Builder(null, title, open).build())
                .build()
        manager.notify(ID, notification)
    }
}

internal fun refreshAmbient(context: Context) {
    CoroutineScope(Dispatchers.IO).launch {
        try {
            TileService.requestListeningState(
                context,
                ComponentName(context, LoggingTile::class.java),
            )
            CallTrackJournalWidget().updateAll(context)
            ReviewAlerts.refresh(context)
        } catch (_: RuntimeException) {
            // Optional surfaces must never change the outcome of a committed delivery.
        }
    }
}

class LoggingTile : TileService() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onStartListening() {
        super.onStartListening()
        update(false)
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { update(true) } else update(true)
    }

    private fun update(clicked: Boolean) {
        scope.launch {
            val active =
                try {
                    val control = ActivationControl(AndroidActivationStore(this@LoggingTile))
                    val previous = AndroidActivationStore(this@LoggingTile).get()
                    if (clicked && unlocked() && previous != null) {
                        toggle(previous, control)
                        refreshAmbient(this@LoggingTile)
                    }
                    control.current()?.enabled
                } catch (_: RuntimeException) {
                    null
                }
            withContext(Dispatchers.Main) {
                qsTile?.apply {
                    state =
                        when (active) {
                            true -> Tile.STATE_ACTIVE
                            false -> Tile.STATE_INACTIVE
                            null -> Tile.STATE_UNAVAILABLE
                        }
                    subtitle =
                        getString(
                            when (active) {
                                true -> R.string.tile_active
                                false -> R.string.tile_paused
                                null -> R.string.source_unavailable
                            },
                        )
                    updateTile()
                }
            }
        }
    }

    private fun toggle(previous: ActivationControl.Settings, control: ActivationControl) {
        if (previous.enabled) {
            WakeRecovery.pausing {
                synchronized(DurableDelivery.DELIVERY_LOCK) {
                    check(previous.same(control.current()))
                    AutomaticScheduling.pause(this@LoggingTile)
                }
            }
        } else {
            synchronized(DurableDelivery.DELIVERY_LOCK) {
                check(previous.same(control.current()))
                check(
                    checkSelfPermission(Manifest.permission.READ_CALL_LOG) ==
                        PackageManager.PERMISSION_GRANTED,
                )
                AutomaticScheduling.activate(
                    this@LoggingTile,
                    previous.destinations,
                    previous.timezone,
                    previous.incoming,
                    previous.outgoing,
                    previous.missed,
                    previous.calendarBindings,
                    previous.routingRules,
                    previous.reviewSources,
                    previous.heldSources,
                )
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
