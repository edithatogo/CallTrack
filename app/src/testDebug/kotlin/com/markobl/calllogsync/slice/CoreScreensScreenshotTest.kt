// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.markobl.calllogsync.R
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
    qualifiers = "en-rUS-w360dp-h800dp-notnight-mdpi",
    application = Application::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoreScreensScreenshotTest {
    private companion object {
        const val PILOT_FONT_SCALE = 1.4f
    }

    @get:Rule val compose = createComposeRule()

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h800dp-night-mdpi")
    fun reviewRoutesDarkLargeText() {
        compose.setContent {
            CallTrackTheme {
                Surface {
                    DeviceConfigurationOverride(
                        DeviceConfigurationOverride.FontScale(PILOT_FONT_SCALE),
                    ) {
                        Column(Modifier.width(360.dp)) {
                            RouteSections(
                                RoutingSections(
                                    listOf(
                                        RouteSection(
                                            "first",
                                            "SIM 1",
                                            "Registered · Shared calls seen",
                                            listOf(
                                                RouteRow(
                                                    "a",
                                                    "Local",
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
                                                    "Team calendar",
                                                    RouteChoice.AUTOMATIC,
                                                    true,
                                                    null,
                                                    "Local delivery unverified",
                                                ),
                                            ),
                                        ),
                                    ),
                                ),
                                enabled = true,
                                onEdit = {},
                            )
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("auto_source_0").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("route_1_0_mode").assertTextEquals("Automatic")
        compose.onNodeWithTag("route_1_0_receipt").assertTextEquals("Local delivery unverified")
        compose.onRoot().captureReference("account-routes-dark-large-text.png")
    }

    @Test
    fun manualCalendarBeforeAccess() {
        capture("manual-calendar-before-access.png") {
            ManualCalendarScreen(
                intro = "Log a call to your calendar",
                calendarState = CalendarDestinationUiState(),
                logState =
                    ManualLogUiState(
                        "Log latest call",
                        "Choose a calendar first",
                        false,
                    ),
                chooseLabel = "Choose calendar",
                accessLabel = "Allow calendar access",
                unavailableLabel = null,
                automaticLabel = "Automatic settings",
                onRequestAccess = {},
                onSelect = {},
                onLogLatest = {},
                onOpenAutomatic = {},
            )
        }
    }

    @Test
    fun automaticSettingsNavigation() {
        capture("automatic-settings-navigation.png") {
            Column { SettingsNavigationPane(CallTrackRoute.Automatic, onSelect = {}) }
        }
    }

    @Test
    fun historicalImportFilters() {
        capture("historical-import-filters.png") {
            HistoricalImportFiltersPanel(
                state = HistoricalImportFiltersUiState("2026-01-01", "2026-02-01", missed = false),
                fromLabel = stringResource(R.string.import_from),
                toLabel = stringResource(R.string.import_to),
                incomingLabel = stringResource(R.string.auto_incoming),
                outgoingLabel = stringResource(R.string.auto_outgoing),
                missedLabel = stringResource(R.string.auto_missed),
                onStateChange = {},
            )
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h800dp-night-mdpi")
    fun historicalImportDarkLargeText() {
        val form =
            HistoricalImportFormUiState(
                zone = "UTC",
                filters =
                    HistoricalImportFiltersUiState("2026-01-01", "2026-02-01", missed = false),
                summary = "",
            )
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                CallTrackTheme {
                    CallTrackScaffold(R.string.import_open, onNavigateUp = {}) {
                        HistoricalImportForm(form, {}, {}, {})
                    }
                }
            }
        }
        compose.onNodeWithTag("import_from").performScrollTo().assertIsDisplayed()
        compose.onRoot().captureReference("historical-import-dark-large-text.png")
    }

    @Test
    fun recoveryReceipt() {
        val card =
            RecoveryCardUiState(
                token = 1L,
                detail = "Calendar entry awaiting review",
                checkEnabled = true,
                suppressEnabled = true,
                reapproveVisible = false,
                openEventVisible = true,
            )
        capture("recovery-receipt.png") {
            RecoveryCardsPanel(
                page = RecoveryPageUiState(cards = listOf(card)),
                busy = false,
                checkLabel = stringResource(R.string.recovery_check),
                suppressLabel = stringResource(R.string.recovery_suppress),
                reapproveLabel = stringResource(R.string.reapproval_open),
                openEventLabel = stringResource(R.string.recovery_open_event),
                onCheck = {},
                onSuppress = {},
                onReapprove = {},
                onOpenEvent = {},
            )
        }
        val check = compose.onNodeWithTag("recovery_check_1").getUnclippedBoundsInRoot()
        val open = compose.onNodeWithTag("recovery_open_event_1").getUnclippedBoundsInRoot()
        val stop = compose.onNodeWithTag("recovery_suppress_1").getUnclippedBoundsInRoot()
        assertTrue(
            "Check before open, then stop retries",
            check.bottom <= open.top && open.bottom <= stop.top,
        )
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    private fun capture(filename: String, content: @Composable () -> Unit) {
        compose.setContent {
            MaterialExpressiveTheme { Surface { Box(Modifier.width(360.dp)) { content() } } }
        }
        compose.onRoot().captureReference(filename)
    }
}

internal fun SemanticsNodeInteraction.captureReference(filename: String) {
    captureRoboImage(
        filename,
        roborazziOptions =
            RoborazziOptions(
                compareOptions =
                    RoborazziOptions.CompareOptions(
                        imageComparator = SimpleImageComparator(maxDistance = 0f),
                    ),
            ),
    )
}
