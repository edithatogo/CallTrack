// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Additive authored-data migration: no annotation, ledger or import row is rewritten. */
internal object CallbackMigration {
    val ONE_TO_TWO =
        object : Migration(1, 2) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS callbacks (id TEXT NOT NULL PRIMARY KEY, " +
                        "annotationId TEXT, revision INTEGER NOT NULL, " +
                        "createdAtMilliseconds INTEGER NOT NULL, " +
                        "updatedAtMilliseconds INTEGER NOT NULL, " +
                        "label TEXT NOT NULL, number TEXT, " +
                        "dueAtMilliseconds INTEGER NOT NULL, timezone TEXT NOT NULL, " +
                        "completedAtMilliseconds INTEGER, reminderEnabled INTEGER NOT NULL, " +
                        "generation INTEGER NOT NULL, notifiedGeneration INTEGER NOT NULL, " +
                        "reminderState TEXT NOT NULL)",
                )
                connection.execSQL(
                    "CREATE INDEX IF NOT EXISTS callback_due ON callbacks " +
                        "(completedAtMilliseconds,dueAtMilliseconds)",
                )
            }
        }
}
