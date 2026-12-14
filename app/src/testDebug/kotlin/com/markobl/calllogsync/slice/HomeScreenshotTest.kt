// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = CallTrackApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<CalendarSliceActivity>()

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h800dp-notnight-mdpi")
    fun firstRunLight() = checkFirstRun("home-first-run-light.png")

    @Test
    @Config(qualifiers = "en-rUS-w320dp-h640dp-night-mdpi")
    fun firstRunCompactDark() = checkFirstRun("home-first-run-compact-dark.png")

    private fun checkFirstRun(filename: String) {
        // The host cannot read Lite Proto settings with Unsafe denied. CallJournalNavigationTest
        // verifies the persisted policy on Android. Check the initial permission controls here.
        compose.waitUntilExactlyOneExists(
            hasTestTag("slice_calendar_access"),
            timeoutMillis = 10_000,
        )
        compose
            .onNodeWithTag("slice_status")
            .assertTextEquals(compose.activity.getString(R.string.slice_permission_needed))
        compose.onNodeWithTag("slice_log_latest").assertIsNotEnabled()
        val access =
            compose
                .onNodeWithTag("slice_calendar_access")
                .assertIsEnabled()
                .assertIsDisplayed()
                .assertTextEquals(compose.activity.getString(R.string.slice_calendar_access))
        val viewport = compose.onNodeWithTag("calltrack_screen").getUnclippedBoundsInRoot()
        val target = access.getUnclippedBoundsInRoot()
        assertTrue(
            "Calendar access must be fully visible and tappable without scrolling",
            target.top >= viewport.top &&
                target.bottom <= viewport.bottom &&
                target.left >= viewport.left &&
                target.right <= viewport.right &&
                target.bottom - target.top >= 48.dp &&
                target.right - target.left >= 48.dp,
        )
        val review = compose.onNodeWithTag("open_reviews").getUnclippedBoundsInRoot()
        val journal = compose.onNodeWithTag("open_journal").getUnclippedBoundsInRoot()
        assertTrue(
            "Setup before review and journal tools",
            target.bottom <= review.top && review.bottom <= journal.top,
        )
        compose.onRoot().captureReference(filename)
    }
}
