// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import androidx.work.WorkManager
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/** Debug-only barrier for querying work from the app's normal process. */
class WorkManagerProbeProvider : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        require(method == "awaitWork" || method == "awaitCompletion")
        val manager = WorkManager.getInstance(checkNotNull(context))
        val id = UUID.fromString(checkNotNull(arg))
        val finished =
            if (method == "awaitCompletion") {
                runBlocking {
                    withTimeoutOrNull(30_000) {
                        manager.getWorkInfoByIdFlow(id).filterNotNull().first {
                            it.state.isFinished
                        }
                    }
                }
            } else {
                null
            }
        val work = finished ?: manager.getWorkInfoById(id).get(30, TimeUnit.SECONDS)
        return Bundle().apply {
            putString("state", checkNotNull(work).state.name)
            putBoolean("observed", work.outputData.getBoolean("observed", false))
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor = throw UnsupportedOperationException()

    override fun getType(uri: Uri): String = throw UnsupportedOperationException()

    override fun insert(uri: Uri, values: ContentValues?): Uri =
        throw UnsupportedOperationException()

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException()
}
