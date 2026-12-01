// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.CallLog.Calls
import androidx.core.net.toUri
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal interface JournalDataSource {
    fun hasAccess(): Boolean

    suspend fun read(): JournalSnapshot

    suspend fun save(destination: String, bytes: ByteArray)
}

internal class AndroidJournalDataSource
@Inject
constructor(@ApplicationContext private val context: Context) : JournalDataSource {
    override fun hasAccess(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED

    override suspend fun read(): JournalSnapshot =
        withContext(Dispatchers.IO) {
            checkAccess()
            val namespace = AndroidSettingsStore(context).namespace()
            val running = currentCoroutineContext()
            CallJournal.read(
                page = { before, limit -> readPage(namespace, before, limit) },
                capturedAt = System.currentTimeMillis(),
                timezone = ZoneId.systemDefault().id,
                checkActive = {
                    running.ensureActive()
                    checkAccess()
                },
            )
        }

    override suspend fun save(destination: String, bytes: ByteArray) =
        withContext(Dispatchers.IO) {
            val uri = destination.toUri()
            require(uri.scheme == ContentResolver.SCHEME_CONTENT) { "Choose a document provider" }
            checkAccess()
            val output =
                context.contentResolver.openOutputStream(uri, "wt")
                    ?: throw IOException("Document unavailable")
            output.use {
                var offset = 0
                while (offset < bytes.size) {
                    currentCoroutineContext().ensureActive()
                    checkAccess()
                    val size = minOf(EXPORT_CHUNK_BYTES, bytes.size - offset)
                    it.write(bytes, offset, size)
                    offset += size
                }
                it.flush()
            }
            // Closing a remote document may fail, so success is reported only after use returns.
            currentCoroutineContext().ensureActive()
            checkAccess()
        }

    private fun readPage(
        namespace: String,
        before: JournalCursor?,
        limit: Int,
    ): List<CallRecord> {
        checkAccess()
        val uri =
            Calls.CONTENT_URI_WITH_VOIP_CALLS.buildUpon()
                .appendQueryParameter(Calls.LIMIT_PARAM_KEY, limit.toString())
                .build()
        val projection =
            AndroidCallLogSource.PROJECTION +
                arrayOf(Calls.UUID, Calls.PHONE_ACCOUNT_COMPONENT_NAME)
        return context.contentResolver
            .query(uri, projection, journalPageQuery(before, limit), null)
            .use { cursor ->
                checkNotNull(cursor) { "Call provider unavailable" }
                AndroidCallLogSource.pageRows(cursor, namespace, limit)
            }
    }

    private fun checkAccess() {
        if (!hasAccess()) throw SecurityException("Call-log permission required")
    }
}

internal fun journalPageQuery(before: JournalCursor?, limit: Int): Bundle {
    require(limit in 1..PagedCalls.MAX_PAGE_SIZE) { "Invalid journal page size" }
    return Bundle().apply {
        putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${Calls.DATE} DESC, ${Calls._ID} DESC")
        putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
        if (before != null) {
            putString(
                ContentResolver.QUERY_ARG_SQL_SELECTION,
                "(${Calls.DATE}<? OR (${Calls.DATE}=? AND ${Calls._ID}<?))",
            )
            putStringArray(
                ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                arrayOf(before.start.toString(), before.start.toString(), before.id.toString()),
            )
        }
    }
}

@Module
@InstallIn(ViewModelComponent::class)
internal interface JournalModule {
    @Binds fun dataSource(source: AndroidJournalDataSource): JournalDataSource

    @Binds fun savedFilters(store: AndroidJournalPresetStore): JournalPresetStore

    @Binds fun deliveryReview(source: AndroidJournalDeliveryDataSource): JournalDeliveryDataSource
}

private const val EXPORT_CHUNK_BYTES = 16 * 1024
