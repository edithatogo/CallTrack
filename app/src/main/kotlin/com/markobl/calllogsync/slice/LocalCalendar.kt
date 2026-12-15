// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import com.markobl.calllogsync.R

/** Invoked only by the in-app confirmation action. Never selects a destination. */
internal fun createLocalCalendar(context: Context): Long =
    synchronized(DurableDelivery.DELIVERY_LOCK) {
        check(context.unlocked())
        val account = context.packageName
        val name = "calltrack-local-v1"
        val local = CalendarContract.ACCOUNT_TYPE_LOCAL
        val identity = AndroidCalendarSink.bind(listOf(account, local, name, account))
        val resolver = context.contentResolver
        val existing =
            resolver
                .query(
                    Calendars.CONTENT_URI,
                    arrayOf(Calendars._ID),
                    "${Calendars.ACCOUNT_NAME}=? AND ${Calendars.ACCOUNT_TYPE}=? AND ${Calendars.NAME}=?",
                    arrayOf(account, local, name),
                    null,
                )
                .use {
                    checkNotNull(it)
                    check(it.count <= 1)
                    if (it.moveToFirst()) it.getLong(0) else null
                }
        val id =
            existing
                ?: run {
                    val uri =
                        Calendars.CONTENT_URI.buildUpon()
                            .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
                            .appendQueryParameter(Calendars.ACCOUNT_NAME, account)
                            .appendQueryParameter(Calendars.ACCOUNT_TYPE, local)
                            .build()
                    val values =
                        ContentValues().apply {
                            put(Calendars.ACCOUNT_TYPE, local)
                            put(Calendars.ACCOUNT_NAME, account)
                            put(Calendars.OWNER_ACCOUNT, account)
                            put(Calendars.NAME, name)
                            put(
                                Calendars.CALENDAR_DISPLAY_NAME,
                                context.getString(R.string.local_name),
                            )
                            put(Calendars.CALENDAR_COLOR, 0xff00796b.toInt())
                            put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER)
                            put(Calendars.CALENDAR_TIME_ZONE, java.util.TimeZone.getDefault().id)
                            put(Calendars.VISIBLE, 1)
                            put(Calendars.SYNC_EVENTS, 1)
                        }
                    ContentUris.parseId(checkNotNull(resolver.insert(uri, values)))
                }
        check(AndroidCalendarSink(context).writableBinding(id) == identity)
        id
    }
