// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PortableSettingsDocumentWritesTest {
    @Test
    fun anotherWriterCannotOpenUntilACancelledWriterFinishesClosing() = runTest {
        val opened = CompletableDeferred<Unit>()
        val closing = CompletableDeferred<Unit>()
        val finishClose = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        val first = launch {
            PortableSettingsDocumentWrites.serialized {
                events.add("first-open")
                opened.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) {
                        closing.complete(Unit)
                        finishClose.await()
                        events.add("first-closed")
                    }
                }
            }
        }
        var second: Job? = null
        try {
            opened.await()
            first.cancel()
            closing.await()
            second = launch {
                PortableSettingsDocumentWrites.serialized {
                    events.add("second-open")
                    events.add("second-closed")
                }
            }
            runCurrent()
            assertEquals(listOf("first-open"), events)
            assertFalse(first.isCompleted)
            assertFalse(second.isCompleted)
            finishClose.complete(Unit)
            first.join()
            second.join()
            assertTrue(first.isCancelled)
            assertEquals(
                listOf("first-open", "first-closed", "second-open", "second-closed"),
                events,
            )
        } finally {
            finishClose.complete(Unit)
            first.cancelAndJoin()
            second?.cancelAndJoin()
        }
    }

    @Test
    fun cancellingAWaitingWriterNeverOpensItsDocumentAfterTheLockIsReleased() = runTest {
        val opened = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var waitingOpens = 0
        var holderClosed = false
        val holder = launch {
            PortableSettingsDocumentWrites.serialized {
                opened.complete(Unit)
                try {
                    release.await()
                } finally {
                    holderClosed = true
                }
            }
        }
        var waiting: Job? = null
        try {
            opened.await()
            waiting = launch {
                PortableSettingsDocumentWrites.serialized { waitingOpens++ }
            }
            runCurrent()
            assertEquals(0, waitingOpens)
            waiting.cancelAndJoin()
            assertFalse(holderClosed)
            release.complete(Unit)
            holder.join()
            assertTrue(holderClosed)
            assertEquals(0, waitingOpens)
            var freshOpens = 0
            PortableSettingsDocumentWrites.serialized { freshOpens++ }
            assertEquals(1, freshOpens)
        } finally {
            release.complete(Unit)
            holder.cancelAndJoin()
            waiting?.cancelAndJoin()
        }
    }
}
