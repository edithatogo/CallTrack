// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeDestinationReadinessTest {
    @Test
    fun destinationReadinessRequiresMatchingBindingNotJustRowId() {
        val expected = mapOf(1L to "a", 2L to "b", 3L to null, 4L to "d")
        val actual = mapOf(1L to "a", 2L to "changed", 3L to "c")
        assertEquals(
            HomeDestinationReadiness(4, 1, 2, 1),
            homeDestinationReadiness(expected, actual),
        )
    }

    @Test
    fun unavailableProviderIsUnknownRatherThanAnEmptySet() {
        assertNull(homeDestinationReadiness(mapOf(1L to "a"), null))
        assertEquals(
            HomeDestinationReadiness(1, 0, 1, 0),
            homeDestinationReadiness(mapOf(1L to "a"), emptyMap()),
        )
    }

    @Test
    fun unboundOrUnreadableIdentityCannotCountAsVerified() {
        assertEquals(
            HomeDestinationReadiness(1, 0, 0, 1),
            homeDestinationReadiness(mapOf(1L to null), mapOf(1L to "a")),
        )
        assertEquals(
            HomeDestinationReadiness(1, 0, 0, 1),
            homeDestinationReadiness(mapOf(1L to "a"), mapOf(1L to null)),
        )
        assertEquals(
            HomeDestinationReadiness(0, 0, 0, 0),
            homeDestinationReadiness(emptyMap(), emptyMap()),
        )
    }
}
