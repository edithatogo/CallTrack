// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A fresh read checks the initial selection only. It never discovers or reattaches saved notes. */
internal class AndroidAnnotationVerifier
@Inject
constructor(@ApplicationContext private val context: Context) : AnnotationCallVerifier {
    override suspend fun unchanged(call: CallRecord): Boolean =
        withContext(Dispatchers.IO) {
            val id = call.id.toLongOrNull() ?: return@withContext false
            if (id < 0 || id.toString() != call.id) return@withContext false
            val current = AndroidCallLogSource(context, true).at(id) ?: return@withContext false
            HistoricalCallReference.fingerprint(call) ==
                HistoricalCallReference.fingerprint(current)
        }
}
