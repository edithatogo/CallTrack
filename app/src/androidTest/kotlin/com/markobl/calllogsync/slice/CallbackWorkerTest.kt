// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.EntryPointAccessors
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallbackWorkerTest {
    @Test
    fun dueReminderRunsThroughWorkManagerAndCompletionCancelsIt() = runBlocking {
        check(Build.HARDWARE == "ranchu") { "Callback worker fixture requires an emulator" }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assertEquals(
            PackageManager.PERMISSION_GRANTED,
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS),
        )
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.READ_CALL_LOG),
        )
        val graph = EntryPointAccessors.fromApplication(context, CallbackEntryPoint::class.java)
        val store = graph.store()
        val coordinator = graph.coordinator()
        val manager = checkNotNull(context.getSystemService(NotificationManager::class.java))
        val draft = dueDraft()
        val tag = AndroidCallbackNotifications.tag(draft.id)
        val ui = RenderedUi(instrumentation)
        try {
            assertEquals(CallbackChange.SAVED, coordinator.save(draft, null))
            ui.await(
                {
                    runBlocking {
                        store.get(draft.id)?.reminderState == CallbackReminderState.POSTED
                    }
                },
                "Persisted reminder worker did not submit its generation",
                30_000,
            )
            assertEquals(1, manager.activeNotifications.count { it.tag == tag })
            val row = checkNotNull(store.get(draft.id))
            assertEquals(row.generation, row.notifiedGeneration)
            assertEquals(CallbackChange.SAVED, coordinator.complete(row))
            ui.await(
                { manager.activeNotifications.none { it.tag == tag } },
                "Completed callback retained its notification",
            )
            assertTrue(checkNotNull(store.get(draft.id)).completedAtMilliseconds != null)
        } finally {
            store.get(draft.id)?.let { coordinator.delete(it) }
            AndroidCallbackNotifications(context).cancel(draft.id)
            coordinator.reconcile()
            assertNull("Owned callback fixture survived cleanup", store.get(draft.id))
        }
    }

    private fun dueDraft(): CallbackDraft {
        val due = Instant.ofEpochMilli(System.currentTimeMillis() - 60_000).atZone(ZoneOffset.UTC)
        return CallbackDraft(
            label = "Synthetic worker fixture",
            date = due.toLocalDate().toString(),
            time = due.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")),
            timezone = "UTC",
            reminderEnabled = true,
        )
    }
}
