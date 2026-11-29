// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilExactlyOneExists
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [37],
    qualifiers = "en-rUS-w1024dp-h640dp-land-notnight-mdpi",
    application = CallTrackApplication::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExpandedSettingsScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<AutomaticSettingsActivity>()

    @Test
    fun expandedSettingsRecovery() {
        compose.onNodeWithTag("open_recovery").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(
            hasTestTag("recovery_empty_message"),
            timeoutMillis = 10_000,
        )
        val navigation = compose.onNodeWithTag("section_recovery").assertIsSelected()
        val details =
            compose.onNodeWithTag("recovery_refresh_action").assertIsEnabled().assertIsDisplayed()
        assertTrue(
            "Recovery must open alongside settings navigation",
            navigation.getUnclippedBoundsInRoot().right < details.getUnclippedBoundsInRoot().left,
        )
        compose.onRoot().captureReference("expanded-settings-recovery.png")
    }
}
