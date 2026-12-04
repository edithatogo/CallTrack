// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object CallbackModule {
    @Provides
    @Singleton
    fun store(database: AnnotationRoomDatabase): CallbackStore =
        RoomCallbackStore(database.callbackDao())

    @Provides
    @Singleton
    fun scheduler(@ApplicationContext context: Context): CallbackScheduler =
        AndroidCallbackScheduler(context)

    @Provides
    @Singleton
    fun notifications(@ApplicationContext context: Context): CallbackNotifications =
        AndroidCallbackNotifications(context)

    @Provides
    fun contacts(@ApplicationContext context: Context): CallbackContacts =
        CallbackContactSource(context)

    @Provides
    @Singleton
    fun coordinator(
        store: CallbackStore,
        scheduler: CallbackScheduler,
        notifications: CallbackNotifications,
    ): CallbackCoordinator = CallbackCoordinator(store, scheduler, notifications)
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface CallbackEntryPoint {
    fun coordinator(): CallbackCoordinator

    fun store(): CallbackStore
}
