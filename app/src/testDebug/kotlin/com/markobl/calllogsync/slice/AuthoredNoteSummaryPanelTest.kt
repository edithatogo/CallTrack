// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import org.junit.Assert.assertEquals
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
class AuthoredNoteSummaryPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test
    @Config(qualifiers = "en-rUS-w320dp-h640dp-notnight-mdpi")
    fun disabledByDefaultBlocksModelActionsAndKeepsAccessibleTargetsAtLargeRtlText() {
        val state =
            mutableStateOf(NoteSummaryUiState(selectedAnnotationId = "id-1", selectedRevision = 1L))
        var checks = 0
        compose.setContent {
            LargeRtlSummaryHost(
                state.value,
                NoteSummaryActions(
                    onToggleEnabled = { state.value = state.value.copy(enabled = it) },
                    onCheckAvailability = { checks++ },
                    onDownloadModel = {},
                    onSummarize = {},
                    onDismissPreview = {},
                ),
            )
        }
        compose.onNodeWithTag("note_summary_check").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("note_summary_download").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("note_summary_run").performScrollTo().assertIsNotEnabled()

        compose
            .onNodeWithTag("note_summary_enable")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose
            .onNodeWithTag("note_summary_check")
            .performScrollTo()
            .assertIsEnabled()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.runOnIdle { assertEquals(1, checks) }
    }

    @Test
    fun enabledStepsProgressFromDownloadToPreviewAndDismiss() {
        val state =
            mutableStateOf(
                NoteSummaryUiState(
                    enabled = true,
                    availability = SummarizerAvailability.DOWNLOADABLE,
                    selectedAnnotationId = "id-1",
                    selectedRevision = 1L,
                ),
            )
        var downloads = 0
        var runs = 0
        var dismissals = 0
        compose.setContent {
            LargeRtlSummaryHost(
                state.value,
                NoteSummaryActions(
                    onToggleEnabled = {},
                    onCheckAvailability = {},
                    onDownloadModel = { downloads++ },
                    onSummarize = { runs++ },
                    onDismissPreview = { dismissals++ },
                ),
            )
        }
        compose
            .onNodeWithTag("note_summary_download")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        compose.onNodeWithTag("note_summary_run").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle { assertEquals(1, downloads) }

        compose.runOnIdle {
            state.value =
                state.value.copy(
                    availability = SummarizerAvailability.AVAILABLE,
                    preview = NoteSummaryPreview("id-1", 1L, "Synthetic local preview"),
                )
        }
        compose.onNodeWithTag("note_summary_run").performScrollTo().assertIsEnabled().performClick()
        compose
            .onNodeWithTag("note_summary_preview")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("Synthetic local preview")
        compose
            .onNodeWithTag("note_summary_dismiss")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.runOnIdle {
            assertEquals(1, runs)
            assertEquals(1, dismissals)
        }
    }
}

@Composable
private fun LargeRtlSummaryHost(state: NoteSummaryUiState, actions: NoteSummaryActions) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, 2f),
        LocalLayoutDirection provides LayoutDirection.Rtl,
    ) {
        CallTrackTheme {
            CallTrackScaffold(R.string.annotations_title, null) {
                AuthoredNoteSummaryPanel(state, actions)
            }
        }
    }
}
