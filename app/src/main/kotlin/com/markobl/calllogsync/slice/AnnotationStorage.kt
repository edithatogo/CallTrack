// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import androidx.room3.ColumnInfo
import androidx.room3.Database
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.PrimaryKey
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Entity(tableName = "annotations")
internal data class AnnotationEntity(
    @PrimaryKey val id: String,
    val revision: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val note: String,
    val outcome: String,
    @ColumnInfo(name = "search_text") val searchText: String,
    @Embedded(prefix = "reference_") val reference: HistoricalCallReference?,
)

@Entity(
    tableName = "annotation_tags",
    primaryKeys = ["annotation_id", "tag_key"],
    foreignKeys =
        [
            ForeignKey(
                entity = AnnotationEntity::class,
                parentColumns = ["id"],
                childColumns = ["annotation_id"],
                onDelete = ForeignKey.CASCADE,
            ),
        ],
)
internal data class AnnotationTagEntity(
    @ColumnInfo(name = "annotation_id") val annotationId: String,
    @ColumnInfo(name = "tag_key") val tagKey: String,
    val label: String,
)

@Database(
    entities = [AnnotationEntity::class, AnnotationTagEntity::class, CallbackEntity::class],
    version = 2,
    exportSchema = true,
)
internal abstract class AnnotationRoomDatabase : RoomDatabase() {
    abstract fun annotationDao(): AnnotationDao

    abstract fun callbackDao(): CallbackDao

    abstract fun followUpDao(): FollowUpDao
}

/** Independent authored-data owner. All future upgrades require preserving migrations. */
internal object AnnotationStorage {
    const val FILE_NAME = "calltrack-annotations.db"

    fun open(context: Context, name: String = FILE_NAME): AnnotationRoomDatabase =
        Room.databaseBuilder<AnnotationRoomDatabase>(context.applicationContext, name)
            .setDriver(AndroidSQLiteDriver())
            .addMigrations(CallbackMigration.ONE_TO_TWO)
            .build()
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class AnnotationModule {
    @Binds
    @Singleton
    abstract fun repository(repository: RoomAnnotationRepository): AnnotationRepository

    @Binds abstract fun verifier(verifier: AndroidAnnotationVerifier): AnnotationCallVerifier

    companion object {
        @Provides
        @Singleton
        fun database(@ApplicationContext context: Context): AnnotationRoomDatabase =
            AnnotationStorage.open(context)
    }
}
