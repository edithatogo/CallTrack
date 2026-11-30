// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLoggingStatusTest {
    private val attempt =
        WorkStatus(4, 12345, "synthetic", WorkStatus.Code.REVIEW_REQUIRED, 2, 3, 1)

    @Test
    fun absentPolicyDoesNotExposeAnOldAttempt() {
        assertEquals(HomeLoggingStatus(false, null), homeLoggingStatus(null, false, attempt))
    }

    @Test
    fun newerPolicyDoesNotReuseAnOlderAttempt() {
        assertEquals(HomeLoggingStatus(true, null), homeLoggingStatus(5, true, attempt))
    }

    @Test
    fun matchingGenerationExposesOnlyTheLocalResult() {
        val expected = HomeLoggingAttempt(WorkStatus.Code.REVIEW_REQUIRED, 12345, 3)
        assertEquals(HomeLoggingStatus(true, expected), homeLoggingStatus(4, true, attempt))
    }

    @Test
    fun pausedPolicyIsNotDescribedAsEnabled() {
        val expected = HomeLoggingAttempt(WorkStatus.Code.REVIEW_REQUIRED, 12345, 3)
        assertEquals(HomeLoggingStatus(false, expected), homeLoggingStatus(4, false, attempt))
    }

    @Test
    fun enabledPolicyWithoutAnAttemptDoesNotImplyDelivery() {
        assertEquals(HomeLoggingStatus(true, null), homeLoggingStatus(4, true, null))
    }
}
