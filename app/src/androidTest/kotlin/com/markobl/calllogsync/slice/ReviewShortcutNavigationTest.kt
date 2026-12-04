// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import com.markobl.calllogsync.R
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.function.LongSupplier
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Exercises the shortcuts with synthetic data on the guarded Android 17 emulator. */
class ReviewShortcutNavigationTest {
    @Test
    fun shortcutsOpenWithoutReconcilingRemindersOrExpiringPayloads() {
        check(Build.HARDWARE == "ranchu" && Build.VERSION.SDK_INT == 37)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val token = InstrumentationRegistry.getArguments().getString("fixtureToken").orEmpty()
        check(token.matches(Regex("[a-f0-9]{32}")))
        val context = instrumentation.targetContext
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS),
        )
        val ui = RenderedUi(instrumentation)
        val now = System.currentTimeMillis()
        val callback = fixtureCallback(token, now)
        val call = CallRecord("shortcut-fixture", token, now, 1, "Incoming", null, null, false)
        val calendar = 987654L
        val manager = WorkManager.getInstance(context)
        assertNoCallbackWork(manager, callback.id)
        withStore(context) { store -> assertTrue(store.save(callback, null)) }
        try {
            seedExpiredPayload(context, call, calendar, now)
            assertNotNull(storedTitle(context, call.key()))

            openShortcut(context, ui, OPEN_CALLBACKS_SHORTCUT)
            ui.await(
                { ui.shown("callback_row_${callback.id}", true) != null },
                "Callback not shown",
            )
            instrumentation.waitForIdleSync()
            assertEquals(callback, withStore(context) { it.get(callback.id) })
            assertNoCallbackWork(manager, callback.id)

            openShortcut(context, ui, OPEN_RECOVERY_SHORTCUT)
            ui.await({ ui.shown("recovery_detail_0", true) != null }, "Delivery record not shown")
            instrumentation.waitForIdleSync()
            assertTrue(
                ui.shown("recovery_detail_0", true)
                    .text
                    .toString()
                    .contains(context.getString(R.string.recovery_expired)),
            )
            assertNotNull(storedTitle(context, call.key()))
            assertNull(ui.shown("recovery_reapprove_0", true))
        } finally {
            ui.automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            withStore(context) { store ->
                store.get(callback.id)?.let { assertTrue(store.delete(it.id, it.revision)) }
            }
            SqliteLedger(context).use { ledger ->
                RoomFixtures.execute(
                    ledger,
                    "DELETE FROM outbox WHERE source=? AND calendar=?",
                    call.key(),
                    calendar,
                )
            }
        }
    }

    private fun fixtureCallback(token: String, now: Long) =
        CallbackRecord(
            UUID.nameUUIDFromBytes(token.toByteArray()).toString(),
            null,
            1,
            now,
            now,
            "Synthetic shortcut callback",
            null,
            now + TimeUnit.DAYS.toMillis(1),
            "UTC",
            null,
            true,
            1,
            0,
            CallbackReminderState.WAITING,
        )

    private fun assertNoCallbackWork(manager: WorkManager, id: String) {
        assertTrue(
            manager
                .getWorkInfosForUniqueWork(CallbackWork.RECOVERY_NAME)
                .get(10, TimeUnit.SECONDS)
                .isEmpty(),
        )
        assertTrue(
            manager.getWorkInfosByTag(CallbackWork.tag(id)).get(10, TimeUnit.SECONDS).isEmpty(),
        )
    }

    private fun seedExpiredPayload(context: Context, call: CallRecord, calendar: Long, now: Long) {
        val event = CallEvent.from(call, "UTC")
        val expired = now - PayloadRetention.WINDOW_MILLIS - 1_000
        SqliteLedger(context, "calltrack-ledger.db", LongSupplier { expired }).use { ledger ->
            ledger
                .outbox()
                .put(
                    DurableDelivery.Intent(
                        DurableDelivery.State.READY,
                        call.key(),
                        calendar,
                        CallIdentity.signature(call),
                        event.marker,
                        event.fingerprint(),
                        -1,
                        event,
                        DurableDelivery.Operation("shortcut-fixture", 1),
                        DurableDelivery.SourceFacts.from(call),
                    ),
                )
        }
    }

    private fun openShortcut(context: Context, ui: RenderedUi, action: String) {
        ui.automation.adoptShellPermissionIdentity(
            "android.permission.START_ACTIVITIES_FROM_BACKGROUND",
        )
        try {
            context.startActivity(
                Intent(context, LauncherShortcutActivity::class.java)
                    .setAction(action)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } finally {
            ui.automation.dropShellPermissionIdentity()
        }
    }

    private fun storedTitle(context: Context, source: String): String? =
        SqliteLedger(context).use { ledger ->
            RoomFixtures.query(
                    ledger,
                    "SELECT payload_title FROM outbox WHERE source=?",
                    arrayOf(source),
                )
                .use { cursor ->
                    check(cursor.moveToFirst())
                    cursor.getString(0)
                }
        }

    private fun <T> withStore(context: Context, action: suspend (CallbackStore) -> T): T =
        runBlocking {
            val database = AnnotationStorage.open(context)
            try {
                action(RoomCallbackStore(database.callbackDao()))
            } finally {
                database.close()
            }
        }
}
