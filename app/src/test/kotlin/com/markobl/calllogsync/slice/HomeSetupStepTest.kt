// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeSetupStepTest {
    @Test
    fun freshInstallationStartsWithExplicitCalendarAccess() {
        assertEquals(
            HomeSetupStep.AllowCalendarAccess,
            homeSetupStep(false, false, null, false),
        )
    }

    @Test
    fun permissionRevocationOverridesPreviouslyReadySelection() {
        assertEquals(
            HomeSetupStep.AllowCalendarAccess,
            homeSetupStep(false, true, true, true),
        )
    }

    @Test
    fun missingSelectionCannotBeMadeReadyByStaleWritability() {
        for (writable in listOf(null, false, true)) {
            assertEquals(
                HomeSetupStep.ChooseCalendar,
                homeSetupStep(true, false, writable, true),
            )
        }
    }

    @Test
    fun unknownAvailabilityRequiresCheckingRatherThanReselectionOrLogging() {
        assertEquals(HomeSetupStep.CheckCalendar, homeSetupStep(true, true, null, true))
        assertEquals(HomeSetupStep.CheckCalendar, homeSetupStep(true, true, null, false))
    }

    @Test
    fun disappearedCalendarRequiresAnExplicitNewChoiceBeforeCallAccess() {
        assertEquals(HomeSetupStep.ReplaceCalendar, homeSetupStep(true, true, false, true))
        assertEquals(HomeSetupStep.ReplaceCalendar, homeSetupStep(true, true, false, false))
    }

    @Test
    fun writableCalendarStillNeedsCallLogAccess() {
        assertEquals(HomeSetupStep.AllowCallLogAccess, homeSetupStep(true, true, true, false))
    }

    @Test
    fun manualReadinessNeedsBothPermissionsAndAWritableSelectedCalendar() {
        assertEquals(HomeSetupStep.ReadyToLog, homeSetupStep(true, true, true, true))
    }
}
