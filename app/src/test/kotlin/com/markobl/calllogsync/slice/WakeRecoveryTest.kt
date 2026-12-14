// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeRecoveryTest {
    @Test
    fun delayedSignalsCarryOnlyActivationAndNeverChooseAService() {
        val active = ActivationControl.Settings(4, true, 1, "UTC", 0, true, true, true)
        assertTrue(WakeRecovery.shouldQueue(active, true))
        assertFalse(WakeRecovery.shouldQueue(active.paused(), true))
        assertFalse(WakeRecovery.shouldQueue(null, true))
        assertFalse(WakeRecovery.shouldQueue(active, false))
        assertEquals("calltrack.automatic.late.4", WakeRecovery.name(active))
    }

    @Test
    fun pausePreventsCommitsWhileWaitingForAnEarlierWorker() {
        assertTrue(WakeRecovery.permitted())
        WakeRecovery.pausing { assertFalse(WakeRecovery.permitted()) }
        assertTrue(WakeRecovery.permitted())
    }
}
