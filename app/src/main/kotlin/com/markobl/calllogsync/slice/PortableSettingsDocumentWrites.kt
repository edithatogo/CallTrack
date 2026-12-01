// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A cancelled provider stream must close before a new screen instance can open another writer. */
internal object PortableSettingsDocumentWrites {
    private val mutex = Mutex()

    suspend fun <T> serialized(operation: suspend () -> T): T = mutex.withLock {
        currentCoroutineContext().ensureActive()
        operation()
    }
}
