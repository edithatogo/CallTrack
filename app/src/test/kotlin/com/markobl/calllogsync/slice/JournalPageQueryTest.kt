// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import android.content.ContentResolver
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class JournalPageQueryTest {
    @Test
    fun equalTimestampsUseAnExclusiveIdTieBreakerWithBoundArguments() {
        val query = journalPageQuery(JournalCursor(1234, 9), 25)
        assertEquals(
            "date DESC, _id DESC",
            query.getString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER),
        )
        assertEquals(
            "(date<? OR (date=? AND _id<?))",
            query.getString(ContentResolver.QUERY_ARG_SQL_SELECTION),
        )
        assertArrayEquals(
            arrayOf("1234", "1234", "9"),
            query.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS),
        )
        assertEquals(25, query.getInt(ContentResolver.QUERY_ARG_LIMIT))
        assertFalse(query.containsKey(ContentResolver.QUERY_ARG_OFFSET))
    }

    @Test
    fun firstPageHasNoOffsetOrSelectionAndRejectsUnboundedRequests() {
        val query = journalPageQuery(null, 500)
        assertFalse(query.containsKey(ContentResolver.QUERY_ARG_SQL_SELECTION))
        assertFalse(query.containsKey(ContentResolver.QUERY_ARG_OFFSET))
        assertThrows(IllegalArgumentException::class.java) { journalPageQuery(null, 0) }
        assertThrows(IllegalArgumentException::class.java) { journalPageQuery(null, 501) }
    }
}
