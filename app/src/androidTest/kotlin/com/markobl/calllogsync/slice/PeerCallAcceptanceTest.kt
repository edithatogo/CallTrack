// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Notification
import android.app.NotificationManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import com.markobl.calllogsync.R
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Host-coordinated, isolated Android 17 emulator pair. No source row injection. */
class PeerCallAcceptanceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val args = InstrumentationRegistry.getArguments()
    private val fixture = ParityProviderTest()
    private val app
        get() = instrumentation.targetContext

    private val store
        get() = AndroidSettingsStore(app)

    private val preferences
        get() = app.getSharedPreferences(fixture.account(), 0)

    private val automatic
        get() = preferences.getLong("auto", -1)

    private val review
        get() = preferences.getLong("review", -1)

    private val expected
        get() = checkNotNull(args.getString("expected")).toLong().also { require(it in 1L..10L) }

    private fun guard() {
        check(Build.HARDWARE == "ranchu" && Build.VERSION.SDK_INT == 37)
        val name = instrumentation.uiAutomation.executeShellCommand("getprop ro.boot.qemu.avd_name")
        val avd =
            android.os.ParcelFileDescriptor.AutoCloseInputStream(name).bufferedReader().use {
                it.readLine()
            }
        check(avd in setOf("calltrack-17-peer-a", "calltrack-17-peer-b"))
        check(app.packageName == "org.calltrack.community.dev")
        fixture.account()
    }

    @Test
    fun prepare() {
        guard()
        check(!store.read().hasAutomatic() && store.read().reviewsCount == 0)
        check(AndroidCallLogSource(app, true).latest() == null)
        val first = fixture.insertCalendar("Peer Auto")
        val second = fixture.insertCalendar("Peer Review")
        check(preferences.edit().putLong("auto", first).putLong("review", second).commit())
        val ids = listOf(first, second)
        val sink = AndroidCalendarSink(app)
        val directory = AccountDirectory.read(app)
        val exact = directory.available.singleOrNull()
        val sources = setOfNotNull(CallRecord.PHONE, exact)
        store.update { it.toBuilder().setReviewAlerts(true).setWidgetStatus(true).build() }
        AutomaticScheduling.activate(
            app,
            ids.associateWith { sources },
            "UTC",
            true,
            true,
            true,
            ids.associateWith { checkNotNull(sink.writableBinding(it)) },
            ids.associateWith { RouteRules(callerDetails = CallerDetails.NONE) },
            mapOf(second to sources),
        )
        instrumentation.sendStatus(
            0,
            Bundle().apply {
                putLong("automaticCalendar", first)
                putLong("reviewCalendar", second)
                putInt("registeredAccounts", directory.available.size)
            },
        )
        assertEquals(0, fixture.events(first))
        assertEquals(0, fixture.events(second))
    }

    private fun candidate(): ReviewCandidate {
        val current = store.read()
        check(automatic > 0 && review > 0 && current.automatic.enabled)
        val pending = current.reviewsList.single()
        assertFalse(pending.held)
        assertEquals(review, pending.calendar)
        assertEquals(expected, fixture.events(automatic))
        assertEquals(expected - 1, fixture.events(review))
        val call = checkNotNull(AndroidCallLogSource(app, true).at(pending.rowId))
        assertEquals(reviewFingerprint(call), pending.fingerprint)
        assertEquals(checkNotNull(args.getString("direction")).toInt(), call.type)
        assertEquals(CallRecord.PHONE, call.source)
        val directory = AccountDirectory.read(app)
        instrumentation.sendStatus(
            0,
            Bundle().apply {
                putBoolean("exactMatch", directory.match(call) != null)
                putLong("duration", call.seconds)
                putInt("direction", call.type)
                putInt("process", android.os.Process.myPid())
            },
        )
        SqliteLedger(app).use {
            val record = checkNotNull(it.outbox().get(call.key(), automatic))
            assertEquals(DurableDelivery.State.CONFIRMED, record.state)
            val event =
                checkNotNull(AndroidCalendarSink(app).find(automatic, record.marker).single())
            assertEquals(record.eventId, event.id)
            assertEquals(record.fingerprint, checkNotNull(event.event).fingerprint())
        }
        return pending
    }

    @Test
    fun pendingAndNotification() {
        guard()
        candidate()
        ReviewAlerts.refresh(app)
        val manager = checkNotNull(app.getSystemService(NotificationManager::class.java))
        val end = SystemClock.elapsedRealtime() + 10000
        while (
            manager.activeNotifications.none { it.id == 3201 } &&
                SystemClock.elapsedRealtime() < end
        ) {
            SystemClock.sleep(100)
        }
        val notice = manager.activeNotifications.single { it.id == 3201 }.notification
        assertEquals(Notification.VISIBILITY_SECRET, notice.visibility)
        assertEquals(
            app.getString(R.string.review_title),
            notice.extras.getString(Notification.EXTRA_TITLE),
        )
        assertEquals(
            app.getString(R.string.review_alert),
            notice.extras.getString(Notification.EXTRA_TEXT),
        )
        val action = notice.actions.single().actionIntent
        assertTrue(action.isActivity && action.isImmutable)
        assertEquals(notice.contentIntent, action)
        assertEquals(app.packageName, action.creatorPackage)
        assertEquals(expected - 1, fixture.events(review))
    }

    @Test
    fun lockedReviewCannotWrite() {
        guard()
        check(!app.unlocked())
        val pending = candidate()
        assertEquals(DeliveryEvidence.UNRESOLVED, RouteReviewStore(app).approve(pending))
        assertEquals(pending, candidate())
    }

    @Test
    fun approveAfterRestart() {
        guard()
        check(app.unlocked())
        val pending = candidate()
        val reviews = RouteReviewStore(app)
        assertEquals(DeliveryEvidence.LOCAL_READBACK, reviews.approve(pending))
        assertEquals(DeliveryEvidence.UNRESOLVED, reviews.approve(pending))
        assertEquals(0, store.read().reviewsCount)
        assertEquals(expected, fixture.events(automatic))
        assertEquals(expected, fixture.events(review))
        ReviewAlerts.refresh(app)
        val call = checkNotNull(AndroidCallLogSource(app, true).at(pending.rowId))
        SqliteLedger(app).use {
            val record = checkNotNull(it.outbox().get(call.key(), review))
            assertEquals(DurableDelivery.State.CONFIRMED, record.state)
            val event = checkNotNull(AndroidCalendarSink(app).find(review, record.marker).single())
            assertEquals(record.eventId, event.id)
            assertEquals(record.fingerprint, checkNotNull(event.event).fingerprint())
        }
    }

    @Test
    fun verifyCounts() {
        guard()
        assertTrue(automatic > 0 && review > 0)
        assertEquals(expected, fixture.events(automatic))
        assertEquals(expected, fixture.events(review))
        assertEquals(0, store.read().reviewsCount)
    }

    private fun contains(view: View, expectedText: String): Boolean =
        when (view) {
            is TextView -> view.text.toString() == expectedText

            is ViewGroup ->
                (0 until view.childCount).any { contains(view.getChildAt(it), expectedText) }

            else -> false
        }

    private fun awaitLabel(view: AppWidgetHostView, expectedText: String) {
        val end = SystemClock.elapsedRealtime() + 60000
        while (SystemClock.elapsedRealtime() < end) {
            var found = false
            instrumentation.runOnMainSync { found = contains(view, expectedText) }
            if (found) return
            SystemClock.sleep(300)
        }
        error("Live widget label failed to update")
    }

    @Test
    fun widgetOptInRoundTrip() {
        guard()
        val before = store.read()
        check(before.widgetStatus && before.automatic.enabled)
        val host = AppWidgetHost(app, 5721)
        val manager = AppWidgetManager.getInstance(app)
        val widget = ComponentName(app, CallTrackJournalWidgetReceiver::class.java)
        val id = host.allocateAppWidgetId()
        try {
            check(manager.bindAppWidgetIdIfAllowed(id, widget))
            val info = checkNotNull(manager.getAppWidgetInfo(id))
            lateinit var view: AppWidgetHostView
            instrumentation.runOnMainSync {
                host.startListening()
                view = host.createView(app, id, info)
            }
            refreshAmbient(app)
            awaitLabel(view, widgetSummary(app, before))
            store.update { it.toBuilder().setWidgetStatus(false).build() }
            refreshAmbient(app)
            awaitLabel(view, app.getString(R.string.shortcut_journal_short))
            store.update { it.toBuilder().setWidgetStatus(true).build() }
            refreshAmbient(app)
            awaitLabel(view, widgetSummary(app, store.read()))
        } finally {
            store.update { it.toBuilder().setWidgetStatus(before.widgetStatus).build() }
            host.stopListening()
            host.deleteAppWidgetId(id)
            host.deleteHost()
        }
    }

    @Test
    fun cleanup() {
        guard()
        AutomaticScheduling.pause(app)
        WorkManager.getInstance(app)
            .cancelAllWorkByTag(AutomaticScheduling.TAG)
            .result
            .get(20, TimeUnit.SECONDS)
        ReviewAlerts.cancel(app)
        fixture.cleanupFixture()
        check(preferences.edit().clear().commit())
    }
}
