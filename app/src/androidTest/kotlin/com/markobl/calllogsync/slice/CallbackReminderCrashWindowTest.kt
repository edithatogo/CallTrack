// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import com.markobl.calllogsync.R
import dagger.hilt.android.EntryPointAccessors
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Opt-in, host-orchestrated native process-death phases. Both attach with --no-restart to the
 * already-running main process; the crash phase intentionally kills that process. These tests
 * replay the real coordinator over Room, WorkManager and NotificationManager. A future due time
 * excludes autonomous worker delivery, reboot, exact timing and physical-device qualification.
 */
class CallbackReminderCrashWindowTest {
    @Test
    fun crashAtReminderBoundary(): Unit = runBlocking {
        val fixture = fixture()
        ProductionGate(fixture.graph.coordinator(), fixture.id).use { gate ->
            var created = false
            try {
                assertFalse("Use a fresh fixture token", fixture.checkpoint.exists())
                assertFalse("Use a fresh fixture token", fixture.result.exists())
                assertTrue(
                    "The host must install an empty test app",
                    fixture.store.observe().first().isEmpty(),
                )
                assertTrue(fixture.active().isEmpty())
                val wrappedStore =
                    object : CallbackStore by fixture.store {
                        override suspend fun save(
                            record: CallbackRecord,
                            expectedRevision: Long?,
                        ): Boolean {
                            val saved = fixture.store.save(record, expectedRevision)
                            if (saved) {
                                created = true
                                if (fixture.boundary == "saved") fixture.checkpointAndDie(gate)
                            }
                            return saved
                        }

                        override suspend fun mark(
                            id: String,
                            generation: Long,
                            state: CallbackReminderState,
                            delivered: Boolean,
                        ): Boolean {
                            if (delivered && fixture.boundary == "submitted") {
                                assertEquals(fixture.id, id)
                                assertEquals(CallbackReminderState.POSTED, state)
                                fixture.checkpointAndDie(gate)
                            }
                            return fixture.store.mark(id, generation, state, delivered)
                        }
                    }
                val wrappedScheduler =
                    object : CallbackScheduler by fixture.scheduler {
                        override suspend fun schedule(record: CallbackRecord) {
                            fixture.scheduler.schedule(record)
                            if (fixture.boundary == "scheduled") fixture.checkpointAndDie(gate)
                        }
                    }
                var now = System.currentTimeMillis()
                val coordinator =
                    CallbackCoordinator(wrappedStore, wrappedScheduler, fixture.notifications) {
                        now
                    }
                assertEquals(CallbackChange.SAVED, coordinator.save(fixture.draft(now), null))
                val saved = checkNotNull(fixture.store.get(fixture.id))
                now = saved.dueAtMilliseconds + 1
                coordinator.deliver(saved.id, saved.generation)
                error("The requested crash boundary was not reached")
            } finally {
                // Process.killProcess bypasses this block. Normal test failures clean only a row
                // created by this phase; an existing row rejected above is never deleted.
                if (created) fixture.cleanup()
            }
        }
    }

    @Test
    fun recoverReminderBoundary(): Unit = runBlocking {
        val fixture = fixture()
        val checkpoint = JSONObject(fixture.checkpoint.readText(Charsets.UTF_8))
        fixture.assertCheckpoint(checkpoint)
        assertNotEquals(checkpoint.getInt("pid"), Process.myPid())
        ProductionGate(fixture.graph.coordinator(), fixture.id).use {
            val retained = checkNotNull(fixture.store.get(fixture.id))
            fixture.assertOwned(retained)
            try {
                fixture.assertRetained(checkpoint, retained)
                assertEquals(listOf(fixture.id), fixture.store.observe().first().map { it.id })
                var notificationCancellations = 0
                val observedNotifications =
                    object : CallbackNotifications by fixture.notifications {
                        override fun cancel(id: String) {
                            if (id == fixture.id) notificationCancellations++
                            fixture.notifications.cancel(id)
                        }
                    }
                val coordinator =
                    CallbackCoordinator(fixture.store, fixture.scheduler, observedNotifications) {
                        retained.dueAtMilliseconds + 1
                    }
                val before =
                    if (fixture.boundary == "submitted") {
                        fixture.awaitActive().also {
                            val submitted = checkpoint.getJSONObject("active_notification")
                            assertEquals(submitted.getString("tag"), it.tag)
                            assertEquals(submitted.getInt("id"), it.id)
                            assertEquals(submitted.getLong("post_time"), it.postTime)
                        }
                    } else {
                        assertTrue(fixture.active().isEmpty())
                        null
                    }
                coordinator.reconcile()
                val ready = checkNotNull(fixture.store.get(fixture.id))
                fixture.assertRetained(checkpoint, ready)
                assertEquals(CallbackReminderState.WAITING, ready.reminderState)
                assertEquals(1, fixture.unfinishedWork(CallbackWork.name(ready)))
                if (before != null) {
                    assertEquals(
                        "Reconciliation must not cancel a submitted reminder",
                        0,
                        notificationCancellations,
                    )
                    val after = fixture.awaitActive()
                    assertEquals(before.tag, after.tag)
                    assertEquals(before.id, after.id)
                    assertEquals(
                        "Reconciliation must preserve the active submission",
                        before.postTime,
                        after.postTime,
                    )
                }
                assertReplayAndCleanup(fixture, coordinator, ready)
                fixture.assertPermissions()
                writeRecoveryResult(fixture, checkpoint, before)
            } finally {
                fixture.cleanup()
            }
        }
    }

    private suspend fun assertReplayAndCleanup(
        fixture: Fixture,
        coordinator: CallbackCoordinator,
        ready: CallbackRecord,
    ) {
        assertEquals(CallbackDelivery.POSTED, coordinator.deliver(ready.id, ready.generation))
        val posted = checkNotNull(fixture.store.get(fixture.id))
        assertEquals(CallbackReminderState.POSTED, posted.reminderState)
        assertEquals(posted.generation, posted.notifiedGeneration)
        fixture.assertGeneric(fixture.awaitActive())
        assertEquals(CallbackDelivery.IGNORED, coordinator.deliver(posted.id, posted.generation))
        assertEquals(1, fixture.active().size)
        assertEquals(CallbackChange.SAVED, coordinator.complete(posted))
        val completed = checkNotNull(fixture.store.get(fixture.id))
        assertFalse(completed.pending)
        assertFalse(completed.reminderEnabled)
        assertEquals(CallbackDelivery.IGNORED, coordinator.deliver(posted.id, posted.generation))
        assertEquals(CallbackChange.SAVED, coordinator.delete(completed))
        fixture.assertClean()
    }

    private fun writeRecoveryResult(
        fixture: Fixture,
        checkpoint: JSONObject,
        before: StatusBarNotification?,
    ) {
        fixture.write(
            fixture.result,
            JSONObject()
                .put("format_version", 1)
                .put("kind", "callback-reminder-crash-result")
                .put("fixture_token", fixture.token)
                .put("boundary", fixture.boundary)
                .put("callback_id", fixture.id)
                .put("pid", Process.myPid())
                .put("previous_pid", checkpoint.getInt("pid"))
                .put("recovered", true)
                .put("cleanup_verified", true)
                .put("provider_permissions_denied", true)
                .put("notification_permission_granted", true)
                .put("one_unfinished_work_after_reconcile", true)
                .put("marker_advanced_after_replay", true)
                .put("repeat_delivery_ignored", true)
                .put(
                    "reconcile_preserved_active_notification",
                    if (before != null) true else JSONObject.NULL,
                )
                .put("automatic_delivery_qualified", false)
                .put("physical_notification_qualified", false),
        )
    }

    private fun fixture(): Fixture {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue(
            "Requires the isolated crash-window host runner",
            arguments.getString("callbackCrashWindow") == "true",
        )
        val token = arguments.getString("fixtureToken").orEmpty()
        check(token.matches(Regex("[a-f0-9]{32}"))) { "Owned fixture token required" }
        val boundary = arguments.getString("callbackCrashBoundary").orEmpty()
        check(boundary in setOf("saved", "scheduled", "submitted")) { "Unknown crash boundary" }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(Build.VERSION.SDK_INT == 37 && Build.HARDWARE == "ranchu") {
            "Requires an Android 17 emulator"
        }
        check(context.packageName == "org.calltrack.community.dev") { "Requires the test app" }
        check(Application.getProcessName() == context.packageName) {
            "Must execute in the app main process"
        }
        return Fixture(context, token, boundary).also { it.assertPermissions() }
    }

    private class Fixture(val context: Context, val token: String, val boundary: String) {
        val id =
            UUID.nameUUIDFromBytes("callback-crash-$token".toByteArray(Charsets.UTF_8)).toString()
        val label = "Synthetic crash callback $token"
        val checkpoint = File(context.noBackupFilesDir, "callback-crash-$token.json")
        val result = File(context.noBackupFilesDir, "callback-crash-$token-result.json")
        val graph = EntryPointAccessors.fromApplication(context, CallbackEntryPoint::class.java)
        val store = graph.store()
        val scheduler = AndroidCallbackScheduler(context)
        val notifications = AndroidCallbackNotifications(context)
        private val manager =
            checkNotNull(context.getSystemService(NotificationManager::class.java))
        private val workManager = WorkManager.getInstance(context)
        private val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())

        fun draft(now: Long): CallbackDraft {
            val due =
                Instant.ofEpochMilli(now + CallbackPolicy.SNOOZE_MILLISECONDS)
                    .atZone(ZoneOffset.UTC)
            return CallbackDraft(
                id = id,
                label = label,
                date = due.toLocalDate().toString(),
                time = due.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")),
                timezone = "UTC",
                reminderEnabled = true,
            )
        }

        fun active(): List<StatusBarNotification> =
            manager.activeNotifications.filter { it.tag == AndroidCallbackNotifications.tag(id) }

        fun awaitActive(): StatusBarNotification {
            ui.await({ active().size == 1 }, "Expected one owned generic reminder", 10_000)
            return active().single()
        }

        fun unfinishedWork(name: String): Int =
            workManager.getWorkInfosForUniqueWork(name).get(10, TimeUnit.SECONDS).count {
                !it.state.isFinished
            }

        suspend fun checkpointAndDie(gate: ProductionGate): Nothing {
            gate.assertHolding()
            assertPermissions()
            val row = checkNotNull(store.get(id))
            assertOwned(row)
            assertTrue(row.pending && row.reminderEnabled && row.needsReminder())
            assertEquals(1L, row.revision)
            assertEquals(1L, row.generation)
            assertEquals(0L, row.notifiedGeneration)
            assertEquals(
                if (boundary == "saved") {
                    CallbackReminderState.RETRY
                } else {
                    CallbackReminderState.WAITING
                },
                row.reminderState,
            )
            assertTrue(
                "The real worker must remain in the future",
                row.dueAtMilliseconds > System.currentTimeMillis() + 60_000,
            )
            val work = unfinishedWork(CallbackWork.name(row))
            assertEquals(if (boundary == "saved") 0 else 1, work)
            val recovery = unfinishedWork(CallbackWork.RECOVERY_NAME)
            assertEquals(1, recovery)
            val notification =
                if (boundary == "submitted") {
                    awaitActive().also(::assertGeneric).let {
                        JSONObject()
                            .put("tag", it.tag)
                            .put("id", it.id)
                            .put("post_time", it.postTime)
                    }
                } else {
                    assertTrue(active().isEmpty())
                    JSONObject.NULL
                }
            writeCrashCheckpoint(row, work, recovery, notification)
            Process.killProcess(Process.myPid())
            error("Process.killProcess returned without terminating the fixture")
        }

        private fun writeCrashCheckpoint(
            row: CallbackRecord,
            work: Int,
            recovery: Int,
            notification: Any,
        ) {
            write(
                checkpoint,
                JSONObject()
                    .put("format_version", 1)
                    .put("kind", "callback-reminder-crash-checkpoint")
                    .put("checkpoint", "before_process_kill")
                    .put("fixture_token", token)
                    .put("boundary", boundary)
                    .put("callback_id", id)
                    .put("pid", Process.myPid())
                    .put("process", Application.getProcessName())
                    .put("label", row.label)
                    .put("timezone", row.timezone)
                    .put("created_at_milliseconds", row.createdAtMilliseconds)
                    .put("updated_at_milliseconds", row.updatedAtMilliseconds)
                    .put("due_at_milliseconds", row.dueAtMilliseconds)
                    .put("revision", row.revision)
                    .put("generation", row.generation)
                    .put("notified_generation", row.notifiedGeneration)
                    .put("reminder_state", row.reminderState.name)
                    .put("unfinished_work", work)
                    .put("unfinished_recovery", recovery)
                    .put("active_notification", notification),
            )
        }

        fun assertCheckpoint(saved: JSONObject) {
            assertEquals(1, saved.getInt("format_version"))
            assertEquals("callback-reminder-crash-checkpoint", saved.getString("kind"))
            assertEquals("before_process_kill", saved.getString("checkpoint"))
            assertEquals(token, saved.getString("fixture_token"))
            assertEquals(boundary, saved.getString("boundary"))
            assertEquals(id, saved.getString("callback_id"))
            assertEquals(context.packageName, saved.getString("process"))
        }

        fun assertOwned(row: CallbackRecord) {
            assertEquals(id, row.id)
            assertEquals(label, row.label)
            assertNull(row.number)
            assertNull(row.annotationId)
        }

        fun assertRetained(saved: JSONObject, row: CallbackRecord) {
            assertOwned(row)
            assertTrue(row.pending && row.reminderEnabled)
            assertEquals(saved.getString("label"), row.label)
            assertEquals(saved.getString("timezone"), row.timezone)
            assertEquals(saved.getLong("created_at_milliseconds"), row.createdAtMilliseconds)
            assertEquals(saved.getLong("updated_at_milliseconds"), row.updatedAtMilliseconds)
            assertEquals(saved.getLong("due_at_milliseconds"), row.dueAtMilliseconds)
            assertEquals(saved.getLong("revision"), row.revision)
            assertEquals(saved.getLong("generation"), row.generation)
            assertEquals(saved.getLong("notified_generation"), row.notifiedGeneration)
            assertTrue(row.needsReminder())
        }

        fun assertGeneric(active: StatusBarNotification) {
            assertEquals(AndroidCallbackNotifications.tag(id), active.tag)
            assertEquals(AndroidCallbackNotifications.NOTIFICATION_ID, active.id)
            val notification = active.notification
            assertEquals(
                context.getString(R.string.callback_notification_title),
                notification.extras.getString(Notification.EXTRA_TITLE),
            )
            assertEquals(
                context.getString(R.string.callback_notification_body),
                notification.extras.getString(Notification.EXTRA_TEXT),
            )
            assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
            assertTrue(notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
            assertTrue(checkNotNull(notification.contentIntent).isImmutable)
        }

        fun assertPermissions() {
            listOf(
                    Manifest.permission.READ_CALL_LOG,
                    Manifest.permission.READ_PHONE_STATE,
                    Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR,
                )
                .forEach {
                    assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(it))
                }
            assertEquals(
                PackageManager.PERMISSION_GRANTED,
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS),
            )
        }

        fun write(file: File, value: JSONObject) {
            FileOutputStream(file).use {
                it.write((value.toString(2) + "\n").toByteArray(Charsets.UTF_8))
                it.fd.sync()
            }
        }

        suspend fun assertClean() {
            assertNull("Owned callback survived cleanup", store.get(id))
            ui.await({ active().isEmpty() }, "Owned notification survived cleanup", 10_000)
            assertEquals(
                0,
                workManager
                    .getWorkInfosByTag(CallbackWork.tag(id))
                    .get(10, TimeUnit.SECONDS)
                    .count { !it.state.isFinished },
            )
        }

        suspend fun cleanup() {
            store.get(id)?.let {
                assertOwned(it)
                val coordinator = CallbackCoordinator(store, scheduler, notifications)
                assertEquals(CallbackChange.SAVED, coordinator.delete(it))
            }
            notifications.cancel(id)
            scheduler.cancel(id)
            assertClean()
        }
    }

    /** Holds the production singleton's mutex without changing production code or durable state. */
    private class ProductionGate(coordinator: CallbackCoordinator, id: String) : Closeable {
        private val entered = CountDownLatch(1)
        private val release = CountDownLatch(1)
        private val failure = AtomicReference<Throwable?>()
        private val thread =
            Thread(
                {
                    try {
                        runBlocking {
                            coordinator.deliver(id, Long.MAX_VALUE) {
                                entered.countDown()
                                check(release.await(120, TimeUnit.SECONDS)) {
                                    "Production gate timed out"
                                }
                                throw CancellationException("Synthetic gate released")
                            }
                        }
                    } catch (_: CancellationException) {
                        // The callback above always exits before querying the fixture row.
                    } catch (problem: Throwable) {
                        failure.set(problem)
                        entered.countDown()
                    }
                },
                "callback-crash-gate",
            )

        init {
            thread.start()
            try {
                check(entered.await(20, TimeUnit.SECONDS)) {
                    "Production coordinator gate was not acquired"
                }
                assertHolding()
            } catch (problem: Throwable) {
                release.countDown()
                thread.join(10_000)
                throw problem
            }
        }

        fun assertHolding() {
            failure.get()?.let { throw it }
            assertEquals(1L, release.count)
            assertTrue("Production coordinator gate exited unexpectedly", thread.isAlive)
        }

        override fun close() {
            release.countDown()
            thread.join(10_000)
            assertFalse("Production gate did not stop", thread.isAlive)
            failure.get()?.let { throw it }
        }
    }
}
