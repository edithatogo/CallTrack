// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PortabilityFollowupUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun erasureReviewAndConfirmationAreSeparateAtLargeTextWithRtlLayout() {
        val scope = ErasureScope(AuthoredKind.ANNOTATIONS, RetentionRange.MONTH)
        var state by mutableStateOf<AuthoredPrivacyState>(AuthoredPrivacyState.Choose())
        var deletions = 0
        render {
            AuthoredPrivacyForm(
                state,
                onKind = { state = (state as AuthoredPrivacyState.Choose).copy(kind = it) },
                onRange = { state = (state as AuthoredPrivacyState.Choose).copy(range = it) },
                onPreview = { state = AuthoredPrivacyState.Review(scope, 1_800_000_000_000, 2) },
                onConfirm = { deletions++ },
                onReset = { state = AuthoredPrivacyState.Choose() },
            )
        }
        val preview = compose.onNodeWithTag("authored_privacy_preview")
        preview.performScrollTo().assertIsNotEnabled()
        chooseErasureScope()
        assertEquals(0, deletions)
        compose.onNodeWithTag("authored_privacy_cancel").performScrollTo().performClick()
        assertEquals(0, deletions)
        chooseErasureScope()
        val confirm = compose.onNodeWithTag("authored_privacy_confirm").performScrollTo()
        confirm.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        RenderedUi(InstrumentationRegistry.getInstrumentation())
            .capture("authored-privacy-rtl-review")
        confirm.performClick()
        assertEquals(1, deletions)
    }

    @Test
    fun callbackTransferReviewRequiresExplicitSelectionAtLargeText() {
        val callback =
            PortableCallback(
                "00000000-0000-4000-8000-000000000011",
                1,
                1,
                2,
                "Synthetic callback",
                null,
                3,
                "UTC",
                null,
            )
        val review =
            PortableArchiveReview(
                PortableReviewMode.RESTORE,
                listOf(PortableArchiveRow(callback, PortableDisposition.NEW)),
                1,
            )
        var state by mutableStateOf(PortableArchiveState(review = review))
        var restores = 0
        render {
            CallbackPortabilityForm(
                state,
                onLoad = { error("Unexpected new review") },
                onImport = { error("Unexpected document picker") },
                onSelection = { ids, selected ->
                    state = state.copy(selected = if (selected) ids else emptySet())
                },
                onExport = { error("Unexpected export") },
                onRestore = { restores++ },
                onCancel = { state = PortableArchiveState() },
            )
        }
        val restore = compose.onNodeWithTag("callback_transfer_restore")
        restore.performScrollTo().assertIsNotEnabled()
        val select = compose.onNodeWithTag("portable_select_0").performScrollTo()
        select.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        assertEquals(0, restores)
        restore.performScrollTo().assertIsEnabled()
        RenderedUi(InstrumentationRegistry.getInstrumentation())
            .capture("callback-transfer-rtl-review")
        restore.performClick()
        assertEquals(1, restores)
    }

    private fun chooseErasureScope() {
        compose.onNodeWithTag("authored_privacy_kind_annotations").performScrollTo().performClick()
        compose.onNodeWithTag("authored_privacy_range_month").performScrollTo().performClick()
        compose
            .onNodeWithTag("authored_privacy_preview")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
    }

    private fun render(content: @Composable () -> Unit) {
        check(Build.HARDWARE == "ranchu")
        compose.enableAccessibilityChecks()
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density, fontScale = 2f),
            ) {
                CallTrackTheme { CallTrackScaffold(R.string.portable_title, null) { content() } }
            }
        }
    }
}
