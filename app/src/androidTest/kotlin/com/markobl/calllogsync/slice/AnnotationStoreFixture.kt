// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import androidx.room3.useWriterConnection
import java.util.UUID

/** Each fixture owns exactly one randomly named private database and never opens a provider. */
internal class AnnotationStoreFixture(private val context: Context) : AutoCloseable {
    val name = "annotation-fixture-${UUID.randomUUID()}.db"
    var room = AnnotationStorage.open(context, name)
        private set

    val repository: RoomAnnotationRepository
        get() = RoomAnnotationRepository(room)

    fun reopen() {
        room.close()
        room = AnnotationStorage.open(context, name)
    }

    suspend fun failTagWrites() {
        room.useWriterConnection { connection ->
            connection.usePrepared(
                "CREATE TRIGGER annotation_fixture_failure BEFORE INSERT ON annotation_tags " +
                    "WHEN NEW.label = 'fail' BEGIN SELECT RAISE(ABORT, 'synthetic failure'); END",
            ) {
                it.step()
            }
        }
    }

    override fun close() {
        room.close()
        check(context.deleteDatabase(name)) { "Synthetic annotation database was not deleted" }
    }
}
