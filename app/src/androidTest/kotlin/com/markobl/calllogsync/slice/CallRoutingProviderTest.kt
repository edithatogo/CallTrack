// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.provider.CalendarContract.Events
import android.provider.CallLog.Calls
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.markobl.calllogsync.R
import java.util.UUID
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallRoutingProviderTest {
    @Test
    fun installedSourceWithoutHistoryCannotReuseStaleReviewOrAnotherAppsCall() {
        check(Build.HARDWARE == "ranchu")
        val fixture = ParityProviderTest()
        val context = fixture.context()
        // Use our installed test target as the candidate. No calling service is required.
        val source = context.packageName
        val other = "org.calltrack.other"
        val account = fixture.account()
        val control = "$account.control"
        val calendar = fixture.insertCalendar("History")
        val writer = ReviewedCallWriter(context)
        try {
            val binding = checkNotNull(AndroidCalendarSink(context).writableBinding(calendar))
            val now = System.currentTimeMillis()
            val otherId = insertSharedHistory(context, control, now, other, "org.calltrack.extra")
            val id = insertSharedHistory(context, account, now + 1, source, other)
            kotlinx.coroutines.runBlocking {
                val old = writer.preview(setOf(source), calendar, binding, true)
                assertEquals(id, old.rows.single().id)
                assertTrue(
                    AndroidCallSources.apps(context).single { it.packageName == source }.observed,
                )
                clearSharedHistory(context, account)
                val app =
                    AndroidCallSources.apps(context, setOf(source)).single {
                        it.packageName == source
                    }
                assertTrue(app.installed)
                assertFalse(app.observed)
                assertEquals(
                    context.getString(R.string.auto_source_unverified, app.label),
                    app.option(context).label,
                )
                assertNull(AndroidCallLogSource.forApp(context, source).upper())
                assertTrue(writer.preview(setOf(source), calendar, binding, true).rows.isEmpty())
                assertTrue(
                    runCatching { writer.confirm(old) }.exceptionOrNull() is IllegalStateException,
                )
                assertEquals(0, fixture.events(calendar))
                val combined = writer.preview(setOf(source, other), calendar, binding, false)
                assertEquals(otherId, combined.rows.single().id)
                assertEquals(1, writer.confirm(combined))
                assertEquals(1, fixture.events(calendar))
            }
        } finally {
            clearSharedHistory(context, account)
            clearSharedHistory(context, control)
            fixture.cleanupFixture()
        }
    }

    @Test
    fun combinedReviewRejectsStaleRowsAndDeduplicatesOverlappingConfirmations() {
        check(Build.HARDWARE == "ranchu")
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val account = fixture.account()
        val calendar = fixture.insertCalendar("Combined")
        val binding = checkNotNull(AndroidCalendarSink(context).writableBinding(calendar))
        val writer = ReviewedCallWriter(context)
        val first = "org.calltrack.chat"
        val second = "org.calltrack.other"
        val sources = setOf(first, second)
        val now = System.currentTimeMillis()
        try {
            kotlinx.coroutines.runBlocking {
                val id = insertSharedHistory(context, account, now, first, second)
                val latest = writer.preview(setOf(first), calendar, binding, true)
                assertEquals(id, latest.rows.single().id)
                val stale = writer.preview(sources, calendar, binding, false)
                assertEquals(2, stale.rows.size)
                assertEquals(0, fixture.events(calendar))
                insertSharedHistory(context, account, now + 1, first, second)
                val failure = runCatching { writer.confirm(stale) }.exceptionOrNull()
                assertTrue(failure is IllegalStateException)
                assertEquals(0, fixture.events(calendar))
                val combined = writer.preview(sources, calendar, binding, false)
                assertEquals(4, combined.rows.size)
                assertEquals(4, writer.confirm(combined))
                assertEquals(4, fixture.events(calendar))
                val newest = writer.preview(sources, calendar, binding, true)
                assertEquals(1, writer.confirm(newest))
                assertEquals(4, fixture.events(calendar))
            }
        } finally {
            clearSharedHistory(context, account)
            fixture.cleanupFixture()
        }
    }

    @Test
    fun reviewedRoutesSurviveRecreationAndNeverWriteAfterCancellationOrPause() {
        check(Build.HARDWARE == "ranchu")
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val account = fixture.account()
        val shared = fixture.insertCalendar("Shared")
        val automatic = fixture.insertCalendar("Independent")
        val control = ActivationControl(AndroidActivationStore(context))
        val store = AndroidSettingsStore(context)
        val manager = WorkManager.getInstance(context)
        val sink = AndroidCalendarSink(context)
        val now = System.currentTimeMillis()
        val app = "org.calltrack.chat"
        try {
            val binding =
                listOf(shared, automatic).associateWith { checkNotNull(sink.writableBinding(it)) }
            val settings =
                control.activate(
                    mapOf(shared to setOf(CallRecord.PHONE, app), automatic to setOf(app)),
                    "UTC",
                    now,
                    true,
                    true,
                    true,
                    binding,
                    reviewSources = mapOf(shared to setOf(app)),
                )
            insertSharedHistory(context, account, now, app, "org.calltrack.second")
            repeat(2) { assertEquals("COMPLETE", runWorker(manager, settings)) }
            assertEquals(1, fixture.events(shared))
            assertEquals(1, fixture.events(automatic))
            val first = store.read().reviewsList.single { it.generation == settings.generation }
            approveOnlyOnce(context, first)
            assertEquals(2, fixture.events(shared))
            insertSharedHistory(context, account, now + 1, app, "org.calltrack.second")
            assertEquals("COMPLETE", runWorker(manager, settings))
            val second = store.read().reviewsList.single { it.generation == settings.generation }
            RouteReviewStore(context).dismiss(second)
            assertEquals(DeliveryEvidence.UNRESOLVED, RouteReviewStore(context).approve(second))
            assertEquals(3, fixture.events(shared))
            insertSharedHistory(context, account, now + 2, app, "org.calltrack.second")
            assertEquals("COMPLETE", runWorker(manager, settings))
            val stale = store.read().reviewsList.single { it.generation == settings.generation }
            control.pause()
            assertEquals(DeliveryEvidence.UNRESOLVED, RouteReviewStore(context).approve(stale))
            assertEquals(4, fixture.events(shared))
            assertEquals(3, fixture.events(automatic))
        } finally {
            control.pause()
            manager.cancelAllWorkByTag(AutomaticScheduling.TAG).result.get(15, TimeUnit.SECONDS)
            store
                .read()
                .reviewsList
                .filter { it.calendar == shared }
                .forEach { RouteReviewStore(context).dismiss(it) }
            clearSharedHistory(context, account)
            fixture.cleanupFixture()
        }
    }

    private fun approveOnlyOnce(context: Context, first: ReviewCandidate) {
        val restored = com.markobl.calllogsync.settings.PendingReview.parseFrom(first.toByteArray())
        val reviews = RouteReviewStore(context)
        assertEquals(DeliveryEvidence.LOCAL_READBACK, reviews.approve(restored))
        assertEquals(DeliveryEvidence.UNRESOLVED, reviews.approve(first))
    }

    @Test
    fun confirmedLocalCalendarIsWritableIdempotentAndNeverPreselected() {
        check(Build.HARDWARE == "ranchu")
        val context = ParityProviderTest().context()
        val storage = AndroidSettingsStore(context)
        val before = storage.selectedCalendar()
        val calendars = android.provider.CalendarContract.Calendars.CONTENT_URI
        val resolver = context.contentResolver
        val existing =
            resolver
                .query(
                    calendars,
                    arrayOf("_id"),
                    "account_name=?",
                    arrayOf(context.packageName),
                    null,
                )
                .use { checkNotNull(it).count }
        check(existing == 0)
        val id = createLocalCalendar(context)
        try {
            assertEquals(id, createLocalCalendar(context))
            assertTrue(AndroidCalendarSink(context).writable(id))
            assertEquals(before, storage.selectedCalendar())
        } finally {
            val owned =
                ContentUris.withAppendedId(calendars, id)
                    .buildUpon()
                    .appendQueryParameter(
                        android.provider.CalendarContract.CALLER_IS_SYNCADAPTER,
                        "true",
                    )
                    .appendQueryParameter("account_name", context.packageName)
                    .appendQueryParameter(
                        "account_type",
                        android.provider.CalendarContract.ACCOUNT_TYPE_LOCAL,
                    )
                    .build()
            assertEquals(1, resolver.delete(owned, null, null))
        }
    }

    @Test
    fun nativeRulesFilterEachCalendarAndPreserveRedactedEventsOnRetry() {
        check(Build.HARDWARE == "ranchu") { "Call provider fixture requires an emulator" }
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val account = fixture.account()
        val full = fixture.insertCalendar("Full rules fixture")
        val restricted = fixture.insertCalendar("Restricted rules fixture")
        val control = ActivationControl(AndroidActivationStore(context))
        val manager = WorkManager.getInstance(context)
        val sink = AndroidCalendarSink(context)
        val now = System.currentTimeMillis()
        try {
            val bindings =
                listOf(full, restricted).associateWith { checkNotNull(sink.writableBinding(it)) }
            val settings =
                control.activate(
                    mapOf(full to setOf(CallRecord.PHONE), restricted to setOf(CallRecord.PHONE)),
                    "UTC",
                    now,
                    true,
                    true,
                    true,
                    bindings,
                    mapOf(
                        restricted to
                            RouteRules(
                                callerDetails = CallerDetails.NONE,
                                excludedNumbers = setOf("111111"),
                            ),
                    ),
                )
            val row = insertRulesHistory(context, account, now)
            val call = checkNotNull(AndroidCallLogSource(context).at(row))
            repeat(2) {
                assertEquals("COMPLETE", runWorker(manager, settings))
                assertEquals(2, fixture.events(full))
                assertEquals(1, fixture.events(restricted))
            }
            assertRuleRedaction(context, sink, settings, full, restricted, call)
            assertEquals(1, fixture.events(restricted))
        } finally {
            control.pause()
            manager.cancelAllWorkByTag(AutomaticScheduling.TAG).result.get(15, TimeUnit.SECONDS)
            clearSharedHistory(context, account)
            fixture.cleanupFixture()
        }
    }

    private fun assertRuleRedaction(
        context: Context,
        sink: AndroidCalendarSink,
        settings: ActivationControl.Settings,
        full: Long,
        restricted: Long,
        call: CallRecord,
    ) {
        val event = checkNotNull(sink.find(restricted, CallEvent.from(call, "UTC").marker).single())
        val redacted = checkNotNull(event.event)
        assertFalse(redacted.title!!.contains("Synthetic rules person"))
        assertFalse(redacted.description!!.contains("222222"))
        assertTrue(
            sink.find(full, redacted.marker).single()!!.event!!.description!!.contains("222222"),
        )
        val values = ContentValues().apply { put(Events.TITLE, "Human-edited rules fixture") }
        assertEquals(
            1,
            context.contentResolver.update(
                ContentUris.withAppendedId(Events.CONTENT_URI, event.id),
                values,
                null,
                null,
            ),
        )
        SqliteLedger(context).use { ledger ->
            assertEquals(
                DurableDelivery.Result.REVIEW_REQUIRED,
                DurableDelivery(
                        ledger.outbox(),
                        AndroidCalendarSink(context, settings.calendarBindings),
                    )
                    .deliver(
                        call,
                        restricted,
                        "UTC",
                        settings.operation(restricted),
                        { true },
                        CallerDetails.NONE,
                    ),
            )
        }
        assertEquals("Human-edited rules fixture", sink.read(event.id)!!.event!!.title)
    }

    private fun insertRulesHistory(context: Context, account: String, now: Long): Long {
        var last = -1L
        FixtureCallLog.asShell {
            for (number in listOf("111111", "222222")) {
                val values =
                    ContentValues().apply {
                        put(Calls.PHONE_ACCOUNT_ID, account)
                        put(Calls.TYPE, Calls.INCOMING_TYPE)
                        put(Calls.DATE, now)
                        put(Calls.NUMBER, number)
                        put(Calls.CACHED_NAME, "Synthetic rules person")
                        put(Calls.NUMBER_PRESENTATION, Calls.PRESENTATION_ALLOWED)
                        put(Calls.DURATION, 60L)
                    }
                last = ContentUris.parseId(checkNotNull(FixtureCallLog.insert(context, values)))
            }
        }
        return last
    }

    @Test
    fun nativeSharedHistoryRoutesIndependentlyAndRetriesWithoutDuplicates() {
        check(Build.HARDWARE == "ranchu") { "Call provider fixture requires an emulator" }
        val fixture = ParityProviderTest()
        val account = fixture.account()
        val context = fixture.context()
        val store = AndroidActivationStore(context)
        val control = ActivationControl(store)
        val manager = WorkManager.getInstance(context)
        val unavailable = fixture.insertCalendar("Unavailable route")
        val combined = fixture.insertCalendar("Phone and app")
        val appOnly = fixture.insertCalendar("App only")
        val oldCalendar = fixture.insertCalendar("Original destination")
        val app = "org.calltrack.example.calls"
        val other = "org.calltrack.example.other"
        val now = System.currentTimeMillis()
        try {
            assertLegacyActivation(context, account, combined, now)

            val sink = AndroidCalendarSink(context)
            val bindings =
                listOf(unavailable, combined, appOnly, oldCalendar).associateWith {
                    checkNotNull(sink.writableBinding(it))
                }
            val settings =
                control.activate(
                    mapOf(
                        unavailable to setOf(app),
                        combined to setOf(CallRecord.PHONE, app),
                        appOnly to setOf(app),
                        oldCalendar to setOf(app),
                    ),
                    "UTC",
                    now,
                    true,
                    true,
                    true,
                    bindings,
                )
            assertTrue(settings.same(store.get()))
            fixture.removeCalendar(unavailable)
            val replacement = replaceBoundCalendar(fixture, sink, context, oldCalendar, bindings)
            val appRow = insertSharedHistory(context, account, now, app, other)
            val shared = readSharedCall(context, appRow, app)

            repeat(2) {
                assertEquals("DESTINATION_UNAVAILABLE", runWorker(manager, settings))
                assertEquals(2, fixture.events(combined))
                assertEquals(1, fixture.events(appOnly))
                assertEquals(0, fixture.events(replacement))
                assertHolds(settings, checkNotNull(store.get()), setOf(unavailable, oldCalendar))
                val marker = CallEvent.from(shared, "UTC").marker
                assertEquals(1, sink.find(combined, marker).size)
                assertEquals(1, sink.find(appOnly, marker).size)
            }
        } finally {
            control.pause()
            manager.cancelAllWorkByTag(AutomaticScheduling.TAG).result.get(15, TimeUnit.SECONDS)
            clearSharedHistory(context, account)
            fixture.cleanupFixture()
        }
    }

    @Test
    fun renderedHistoricalAppImportPersistsItsSourceAndWritesOnlyTheSelectedCall() {
        check(Build.HARDWARE == "ranchu") { "Call provider fixture requires an emulator" }
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val account = fixture.account()
        val calendarLabel = "Shared history fixture"
        val calendar = fixture.insertCalendar(calendarLabel)
        val app = "org.calltrack.example_app.calls"
        val other = "org.calltrack.exampleXapp.calls"
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        try {
            val now = System.currentTimeMillis() - 60_000
            val appRow = insertSharedHistory(context, account, now, app, other)
            assertSharedHistoryScope(context, appRow, app)

            ActivityScenario.launch(HistoricalImportActivity::class.java).use { scenario ->
                selectHistoricalRoute(ui, context, app, calendarLabel)
                ui.tapId("import_create")
                ui.await(
                    { lastImport(context)?.phase == HistoricalImport.Phase.PREVIEW },
                    "App history preview did not complete",
                )
                val preview = checkNotNull(lastImport(context))
                assertEquals(app, preview.callSource)
                assertEquals(calendar, preview.calendar)
                assertEquals(
                    AndroidCalendarSink(context).writableBinding(calendar),
                    preview.calendarBinding,
                )
                assertEquals(1L, preview.count)
                assertEquals(0, fixture.events(calendar))

                scenario.recreate()
                ui.revealId("import_summary_text")
                ui.await(
                    { ui.find("import_summary_text", true)?.text?.contains(app) == true },
                    "Reopened preview did not display its saved source",
                )
                ui.capture("import-shared-call-preview")
                ui.revealStableTouchTarget("import_confirm")
                ui.tapIdWithinViewport("import_confirm", "calltrack_screen")
                ui.tapDialogPositive()
                ui.await(
                    { lastImport(context)?.phase == HistoricalImport.Phase.COMPLETE },
                    "Confirmed app history import did not complete",
                )
                val complete = checkNotNull(lastImport(context))
                assertEquals(preview.id, complete.id)
                assertEquals(app, complete.callSource)
                assertEquals(1L, complete.saved)
                assertEquals(0L, complete.review)
                assertEquals(1, fixture.events(calendar))
                ui.capture("import-shared-call-complete")
            }
        } finally {
            clearSharedHistory(context, account)
            fixture.removeCalendar(calendar)
        }
    }

    private fun assertHolds(
        settings: ActivationControl.Settings,
        retained: ActivationControl.Settings,
        held: Set<Long>,
    ) {
        assertEquals(settings.destinations, retained.destinations)
        assertEquals(settings.calendarBindings, retained.calendarBindings)
        assertEquals(held, retained.heldSources.keys)
        assertEquals(settings.generation, retained.generation)
    }

    private fun assertSharedHistoryScope(context: Context, appRow: Long, app: String) {
        val source = AndroidCallLogSource.forApp(context, app)
        assertEquals(appRow.toString(), checkNotNull(source.upper()).id)
        assertEquals(listOf(app), source.page(-1, Long.MAX_VALUE, 10)?.map { it?.source })
    }

    private fun selectHistoricalRoute(
        ui: RenderedUi,
        context: Context,
        app: String,
        calendarLabel: String,
    ) {
        ui.revealId("import_source_picker")
        val picker = checkNotNull(ui.shown("import_source_picker", true))
        val bounds = Rect().also(picker::getBoundsInScreen)
        val minimum = (48 * context.resources.displayMetrics.density).toInt()
        assertTrue(picker.isFocusable && picker.isClickable)
        assertTrue(bounds.width() >= minimum && bounds.height() >= minimum)
        ui.tapId("import_source_picker")
        ui.tapText(context.getString(R.string.auto_source_observed, app))
        ui.tapId("import_calendar_picker")
        ui.tapText(calendarLabel)
    }

    private fun lastImport(context: Context): HistoricalImport.Session? =
        SqliteImportStore(context).use { store -> store.sessions(-1, 1).firstOrNull()?.session }

    private fun replaceBoundCalendar(
        fixture: ParityProviderTest,
        sink: AndroidCalendarSink,
        context: Context,
        oldCalendar: Long,
        bindings: Map<Long, String>,
    ): Long {
        fixture.removeCalendar(oldCalendar)
        val replacement = fixture.insertCalendar("Replacement destination")
        assertEquals("Calendar provider can reuse a deleted row ID", oldCalendar, replacement)
        assertTrue(sink.writable(replacement))
        assertFalse(AndroidCalendarSink(context, bindings).writable(replacement))
        return replacement
    }

    private fun readSharedCall(context: Context, appRow: Long, app: String): CallRecord {
        assertNull(AndroidCallLogSource(context).at(appRow))
        val shared = checkNotNull(AndroidCallLogSource(context, true).at(appRow))
        assertEquals(app, shared.source)
        assertTrue(
            AndroidCallSources.apps(context).any { it.packageName == app && it.observed },
        )
        return shared
    }

    private fun assertLegacyActivation(
        context: Context,
        account: String,
        combined: Long,
        now: Long,
    ) {
        val old = context.getSharedPreferences(account, Context.MODE_PRIVATE)
        assertTrue(
            old.edit()
                .putString(
                    "automaticActivation",
                    """{"version":1,"generation":8,"enabled":true,"calendar":$combined,""" +
                        """"timezone":"UTC","start":$now,"incoming":true,""" +
                        """"outgoing":false,"missed":true}""",
                )
                .commit(),
        )
        val upgraded =
            SettingsTestFixture(context, account).use { migration ->
                checkNotNull(migration.activation().get()).also {
                    assertTrue(migration.disk().hasAutomatic())
                    assertFalse(old.contains("automaticActivation"))
                }
            }
        assertEquals(mapOf(combined to setOf(CallRecord.PHONE)), upgraded.destinations)
        assertEquals("automatic", upgraded.operation().owner)
        assertEquals(8L, upgraded.generation)
        assertEquals(now, upgraded.start)
        assertTrue(upgraded.enabled)
        assertFalse(upgraded.outgoing)
    }

    private fun insertSharedHistory(
        context: Context,
        account: String,
        now: Long,
        app: String,
        other: String,
    ): Long {
        var appRow = -1L
        FixtureCallLog.asShell {
            for (source in listOf(null, app, other)) {
                val values =
                    ContentValues().apply {
                        put(Calls.PHONE_ACCOUNT_ID, account)
                        put(Calls.TYPE, Calls.OUTGOING_TYPE)
                        put(Calls.DATE, now)
                        put(Calls.NUMBER, "5550100")
                        put(Calls.NUMBER_PRESENTATION, Calls.PRESENTATION_ALLOWED)
                        put(Calls.DURATION, 1L)
                        if (source != null) {
                            put(Calls.UUID, UUID.randomUUID().toString())
                            put(Calls.PHONE_ACCOUNT_COMPONENT_NAME, "$source/.Calls")
                        }
                    }
                val id = ContentUris.parseId(checkNotNull(FixtureCallLog.insert(context, values)))
                if (source == app) appRow = id
            }
        }
        return appRow
    }

    private fun clearSharedHistory(context: Context, account: String) {
        val resolver = context.contentResolver
        val where = "${Calls.PHONE_ACCOUNT_ID}=?"
        val args = arrayOf(account)
        FixtureCallLog.asShell {
            resolver.delete(Calls.CONTENT_URI_WITH_VOIP_CALLS, where, args)
            resolver
                .query(Calls.CONTENT_URI_WITH_VOIP_CALLS, arrayOf(Calls._ID), where, args, null)
                .use { assertEquals(0, checkNotNull(it).count) }
        }
    }

    private fun runWorker(manager: WorkManager, settings: ActivationControl.Settings): String? {
        val request = AutomaticScheduling.prompt(settings)
        manager.enqueue(request).result.get(15, TimeUnit.SECONDS)
        val deadline = SystemClock.elapsedRealtime() + 30_000
        do {
            val info = manager.getWorkInfoById(request.id).get(5, TimeUnit.SECONDS)
            if (info?.state?.isFinished == true) {
                assertEquals(WorkInfo.State.SUCCEEDED, info.state)
                return info.outputData.getString("status")
            }
            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < deadline)
        throw AssertionError("Route worker did not finish")
    }
}
