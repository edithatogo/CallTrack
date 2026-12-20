// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [37],
    application = Application::class,
    qualifiers = "en-rUS-w360dp-h800dp-notnight-mdpi",
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DashboardScreenshotTest {
    private companion object {
        const val LARGE_TEXT = 1.4f
    }

    @get:Rule val compose = createComposeRule()

    @Test
    fun savedCalendarKeepsReviewSeparateFromAutomaticStatus() =
        checkSaved("home-saved-calendar.png")

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h800dp-night-mdpi")
    fun savedCalendarKeepsReviewSeparateAtNight() = checkSaved("home-saved-dark.png")

    private fun checkSaved(filename: String) {
        compose.setContent {
            CallTrackTheme {
                CallTrackScaffold(R.string.calltrack_title, onNavigateUp = null) {
                    ManualCalendarScreen(
                        intro = stringResource(R.string.slice_intro),
                        calendarState =
                            CalendarDestinationUiState(
                                listOf(CalendarDestinationOption("one", "Field notes")),
                                selectedToken = "one",
                                enabled = true,
                            ),
                        logState =
                            ManualLogUiState(stringResource(R.string.slice_log_latest), "", true),
                        chooseLabel = stringResource(R.string.slice_choose),
                        accessLabel = stringResource(R.string.slice_calendar_refresh),
                        unavailableLabel = null,
                        automaticLabel = stringResource(R.string.auto_open),
                        onRequestAccess = { error("Unexpected permission request") },
                        onSelect = { error("Unexpected selection") },
                        onLogLatest = { error("Unexpected review") },
                        onOpenAutomatic = {},
                        hasCalendarAccess = true,
                        policyEnabled = false,
                    )
                    HomeTools {}
                }
            }
        }
        compose.onNodeWithTag("home_automatic_summary").assertTextEquals("Automatic off")
        compose.onNodeWithTag("slice_log_latest").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithTag("slice_calendar_picker").assertTextEquals("Field notes")
        compose.onRoot().captureReference(filename)
    }

    @Test
    @Config(qualifiers = "en-rUS-w320dp-h880dp-notnight-mdpi")
    fun heldAndActiveCalendarsRemainDistinct() {
        val sections = heldSections()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(LARGE_TEXT)) {
                CallTrackTheme {
                    CallTrackScaffold(R.string.auto_title, onNavigateUp = {}) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            RouteSections(sections, true) { error("Unexpected route edit") }
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("route_0_0_mode").assertTextEquals("On hold · Automatic")
        compose.onNodeWithTag("route_0_1_mode").assertTextEquals("Review first")
        compose.onNodeWithTag("route_1_0_mode").assertTextEquals("Automatic")
        compose.onNodeWithTag("route_0_0_receipt").assertTextEquals("Delivery unverified")
        compose.onRoot().captureReference("account-routes-held-large.png")
    }

    @Test
    @Config(qualifiers = "de-rDE-w320dp-h640dp-notnight-mdpi")
    fun largeTextAppearanceOptionRemainsReadable() {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(LARGE_TEXT)) {
                CallTrackTheme { ColourSwitch(false, true) { error("Unexpected colour change") } }
            }
        }
        compose
            .onNodeWithTag("appearance_android")
            .assertIsDisplayed()
            .assertIsOff()
            .assertIsEnabled()
        compose.onRoot().captureReference("appearance-large-german.png")
    }

    private fun heldSections() =
        RoutingSections(
            listOf(
                RouteSection(
                    "first",
                    "SIM 1",
                    "Registered · Shared calls seen",
                    listOf(
                        RouteRow(
                            "a",
                            "Community appointments",
                            RouteChoice.AUTOMATIC,
                            false,
                            "The calendar has changed.",
                            "Delivery unverified",
                        ),
                        RouteRow(
                            "b",
                            "Personal",
                            RouteChoice.REVIEW,
                            true,
                            null,
                            "Verified locally",
                        ),
                    ),
                ),
                RouteSection(
                    "second",
                    "Chat",
                    "Shared calls seen",
                    listOf(
                        RouteRow(
                            "b",
                            "Personal",
                            RouteChoice.AUTOMATIC,
                            true,
                            null,
                            "Verified locally",
                        ),
                    ),
                ),
            ),
        )
}
