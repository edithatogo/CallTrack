// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PortableSettingsUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(restoring())
    private var restores = 0
    private var saves = 0

    @Test
    fun largeTextRtlReviewRequiresExplicitSelectionAndKeepsConflictingSlotsDisabled() {
        render()
        assertEquals(0, restores)
        assertEquals(0, saves)
        assertTrue(state.selected.isEmpty())
        compose.onNodeWithTag("settings_portable_restore").performScrollTo().assertIsNotEnabled()
        for (slot in JournalSavedPreset.SLOTS) {
            val choice = compose.onNodeWithTag("settings_portable_select_$slot")
            choice.performScrollTo().assertIsDisplayed().assertIsOff()
            choice.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            assertEquals(
                Role.Checkbox,
                choice.fetchSemanticsNode().config[SemanticsProperties.Role],
            )
            assertEquals(
                listOf(compose.activity.getString(R.string.settings_portable_select, slot)),
                choice.fetchSemanticsNode().config[SemanticsProperties.ContentDescription],
            )
            if (slot == 1) choice.assertIsEnabled() else choice.assertIsNotEnabled()
        }
        compose
            .onNodeWithTag("settings_portable_disposition_2")
            .performScrollTo()
            .assertIsDisplayed()
        compose
            .onNodeWithTag("settings_portable_disposition_3")
            .performScrollTo()
            .assertIsDisplayed()
        assertSummaryField("settings_portable_incoming_3", R.string.journal_date_month)
        assertSummaryField("settings_portable_incoming_3", R.string.journal_all_sources)
        assertSummaryField("settings_portable_existing_3", R.string.journal_preset_any_date)
        assertSummaryField("settings_portable_existing_3", R.string.auto_source_phone)
        val first = compose.onNodeWithTag("settings_portable_select_1")
        first.performScrollTo().performClick().assertIsOn()
        assertEquals(setOf(1), state.selected)
        assertEquals(0, restores)
        val restore = compose.onNodeWithTag("settings_portable_restore")
        restore.performScrollTo().assertIsDisplayed().assertIsEnabled()
        restore.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        assertEquals(Role.Button, restore.fetchSemanticsNode().config[SemanticsProperties.Role])
        RenderedUi(InstrumentationRegistry.getInstrumentation())
            .capture("portable-settings-large-text-rtl-before-explicit-restore")
        restore.performClick()
        compose.runOnIdle {
            assertEquals(1, restores)
            assertEquals(0, saves)
            assertEquals(PortableSettingsRestoreResult(1, 0, 0), state.restored)
        }
        compose.onNodeWithTag("settings_portable_result").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("settings_portable_select_1").assertDoesNotExist()
    }

    @Test
    fun clearingASelectedPreviewNeverConfirmsRestoreOrExportsAFile() {
        render()
        compose.onNodeWithTag("settings_portable_select_1").performScrollTo().performClick()
        assertEquals(setOf(1), state.selected)
        val cancel = compose.onNodeWithTag("settings_portable_cancel")
        cancel.performScrollTo().assertIsDisplayed().assertIsEnabled()
        cancel.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        cancel.performClick()
        compose.runOnIdle {
            assertEquals(0, restores)
            assertEquals(0, saves)
            assertTrue(state.selected.isEmpty())
            assertNull(state.review)
        }
        compose.onNodeWithTag("settings_portable_restore").assertDoesNotExist()
        compose.onNodeWithTag("settings_portable_select_1").assertDoesNotExist()
        compose.onNodeWithTag("settings_portable_status").performScrollTo().assertIsDisplayed()
    }

    private fun assertSummaryField(tag: String, @StringRes text: Int) {
        compose
            .onNode(
                hasAnyAncestor(hasTestTag(tag)) and hasText(compose.activity.getString(text)),
                useUnmergedTree = true,
            )
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun sourceMappingUnlocksSelectionAtLargeTextWithRtlLayout() {
        val original =
            checkNotNull(state.review).rows.first().preset.copy(source = "org.example.old")
        val target =
            CalendarDestinationOption("org.example.local", "Fixture app (org.example.local)")
        val incoming = PortableSettingsRow(original, PortableDisposition.NEW)
        state =
            state.copy(
                review =
                    PortableSettingsReview(
                        PortableReviewMode.RESTORE,
                        listOf(incoming),
                        listOf(target),
                    ),
            )
        render { slot, source ->
            assertEquals(1, slot)
            assertEquals(target.token, source)
            state =
                state.copy(
                    review =
                        PortableSettingsReview(
                            PortableReviewMode.RESTORE,
                            listOf(incoming.copy(mappedSource = source)),
                            listOf(target),
                        ),
                )
        }
        val slot = compose.onNodeWithTag("settings_portable_select_1")
        slot.performScrollTo().assertIsNotEnabled()
        val picker = compose.onNodeWithTag("settings_portable_source_1_picker")
        picker.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        compose
            .onNodeWithTag("settings_portable_source_1_option_0")
            .performScrollTo()
            .performClick()
        slot.performScrollTo().assertIsEnabled().assertIsOff().performClick()
        assertEquals(0, restores)
        compose.onNodeWithTag("settings_portable_restore").performScrollTo().performClick()
        assertEquals(1, restores)
    }

    private fun render(onMap: (Int, String) -> Unit = { _, _ -> }) {
        check(Build.HARDWARE == "ranchu") { "Settings portability fixture requires an emulator" }
        compose.enableAccessibilityChecks()
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density, fontScale = 2f),
            ) {
                CallTrackTheme {
                    CallTrackScaffold(R.string.portable_title, null) {
                        PortableSettingsForm(
                            state,
                            onLoad = { error("The synthetic settings preview is already loaded") },
                            onImport = { error("The fixture must not open a document provider") },
                            onSelection = { slot, selected ->
                                val slots =
                                    if (selected) state.selected + slot else state.selected - slot
                                state = state.copy(selected = slots)
                            },
                            onSave = { saves++ },
                            onRestore = {
                                assertEquals(setOf(1), state.selected)
                                restores++
                                state =
                                    PortableSettingsState(
                                        restored = PortableSettingsRestoreResult(1, 0, 0),
                                        status = R.string.settings_portable_restored,
                                    )
                            },
                            onCancel = {
                                state =
                                    PortableSettingsState(
                                        status = R.string.settings_portable_cancelled,
                                    )
                            },
                            onMapSource = onMap,
                        )
                    }
                }
            }
        }
    }

    private companion object {
        fun restoring(): PortableSettingsState {
            val first =
                JournalSavedPreset(1, JournalDatePreset.TODAY, null, true, false, true, false)
            val second = first.copy(slot = 2, date = JournalDatePreset.WEEK)
            val third = first.copy(slot = 3, date = JournalDatePreset.MONTH)
            return PortableSettingsState(
                review =
                    PortableSettingsReview(
                        PortableReviewMode.RESTORE,
                        listOf(
                            PortableSettingsRow(first, PortableDisposition.NEW),
                            PortableSettingsRow(second, PortableDisposition.UNCHANGED, second),
                            PortableSettingsRow(
                                third,
                                PortableDisposition.CONFLICT,
                                third.copy(date = JournalDatePreset.ALL, source = CallRecord.PHONE),
                            ),
                        ),
                    ),
                status = R.string.settings_portable_review_restore,
            )
        }
    }
}
