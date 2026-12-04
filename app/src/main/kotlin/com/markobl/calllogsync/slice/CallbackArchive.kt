// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Authored transfer writes directly to Room and has no reminder or provider dependencies. */
internal class CallbackArchive
@Inject
constructor(private val room: AnnotationRoomDatabase, private val store: CallbackStore) :
    PortableArchive<PortableCallback> {
    private val dao = room.callbackDao()
    override val maxRecords = CallbackPolicy.MAX_RECORDS
    override val encryptedFormat = AnnotationDocumentFormat.CALLBACKS
    override val readable = false

    override suspend fun snapshot(): List<PortableCallback> =
        store.observe().first().map(PortableCallback::from)

    override fun same(incoming: PortableCallback, existing: PortableCallback): Boolean =
        incoming == existing

    override fun encode(records: List<PortableCallback>, exportedAt: Long): ByteArray =
        CallbackBundleCodec.encode(records, exportedAt)

    override fun decode(bytes: ByteArray): List<PortableCallback> =
        CallbackBundleCodec.decode(bytes)

    override suspend fun restore(records: List<PortableCallback>): PortableRestoreResult {
        val selected = CallbackBundleCodec.freeze(records)
        return room.commitIndependently("Callback transfer must commit independently") {
            val capacity = maxRecords - dao.count()
            var imported = 0
            var unchanged = 0
            var conflicts = 0
            for (row in selected) {
                val stored = dao.get(row.id)
                when {
                    stored == null -> {
                        check(imported < capacity) { "Callback storage limit reached" }
                        dao.insert(CallbackEntity.of(row.restored()))
                        imported++
                    }

                    PortableCallback.from(stored.record()) == row -> unchanged++

                    else -> conflicts++
                }
            }
            PortableRestoreResult(imported, unchanged, conflicts)
        }
    }
}
