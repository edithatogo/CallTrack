// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.markobl.calllogsync.R
import org.junit.Assert.assertArrayEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val HOME_ACTION_COUNT = 3

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [37],
    qualifiers = "en-rUS-w360dp-h800dp-notnight-mdpi",
    application = Application::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeSetupGuidancePanelTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun freshSetupAdvancesOnlyWhenTheSnapshotChanges() {
        val state =
            mutableStateOf<HomeStatusUiState>(
                available(access = HomeAccess(false, false, false), selected = false),
            )
        val actions = IntArray(HOME_ACTION_COUNT)
        compose.setContent { TestHome(state.value, actions) }
        assertStep(R.string.home_setup_calendar_access, R.string.slice_calendar_access)
        compose.runOnIdle {
            state.value = available(access = HomeAccess(false, true, false), selected = false)
        }
        assertStep(R.string.home_setup_choose_calendar, R.string.slice_choose)
        compose.runOnIdle { state.value = available(access = HomeAccess(false, true, false)) }
        assertStep(R.string.home_setup_call_log_access, R.string.slice_log_latest)
        compose.runOnIdle { state.value = available() }
        assertStep(R.string.home_setup_ready, R.string.slice_log_latest)
        compose.runOnIdle { assertArrayEquals(IntArray(HOME_ACTION_COUNT), actions) }
    }

    @Test
    fun unknownCalendarAvailabilityReplacesPreviouslyReadyGuidance() {
        val state = mutableStateOf<HomeStatusUiState>(available())
        val actions = IntArray(HOME_ACTION_COUNT)
        compose.setContent { TestHome(state.value, actions) }
        assertStep(R.string.home_setup_ready, R.string.slice_log_latest)
        compose.runOnIdle { state.value = available(writable = null) }
        assertStep(
            R.string.home_setup_check_calendar,
            R.string.slice_calendar_refresh,
            R.string.home_readiness_refresh,
        )
        compose.runOnIdle { state.value = available(writable = false) }
        assertStep(
            R.string.home_setup_replace_calendar,
            R.string.slice_calendar_refresh,
            R.string.slice_choose,
        )
        compose.runOnIdle { assertArrayEquals(IntArray(HOME_ACTION_COUNT), actions) }
    }

    @Test
    fun loadingAndUnavailableRemoveStaleSetupAndRecoveryGuidance() {
        val state = mutableStateOf<HomeStatusUiState>(available(attention = HomeAttention(0, 1)))
        val actions = IntArray(HOME_ACTION_COUNT)
        compose.setContent { TestHome(state.value, actions) }
        assertStep(R.string.home_setup_ready, R.string.slice_log_latest)
        compose
            .onNodeWithTag("home_setup_recovery")
            .assertTextEquals(text(R.string.home_setup_review, R.string.recovery_open))
        compose.runOnIdle { state.value = HomeStatusUiState.Loading }
        assertStep(R.string.home_setup_loading)
        compose.onNodeWithTag("home_setup_recovery").assertDoesNotExist()
        compose.runOnIdle { state.value = HomeStatusUiState.Unavailable }
        assertStep(R.string.home_setup_unavailable, R.string.home_readiness_refresh)
        compose.onNodeWithTag("home_setup_recovery").assertDoesNotExist()
        compose.runOnIdle { assertArrayEquals(IntArray(HOME_ACTION_COUNT), actions) }
    }

    @Test
    fun unknownReceiptCountsStayDistinctFromNoReceipts() {
        val state = mutableStateOf<HomeStatusUiState>(available(attention = null))
        val actions = IntArray(HOME_ACTION_COUNT)
        compose.setContent { TestHome(state.value, actions) }
        compose
            .onNodeWithTag("home_setup_recovery")
            .assertTextEquals(
                text(R.string.home_setup_review_unknown, R.string.home_readiness_refresh),
            )
        compose.runOnIdle { state.value = available(attention = HomeAttention(1, 0)) }
        compose
            .onNodeWithTag("home_setup_recovery")
            .assertTextEquals(text(R.string.home_setup_review, R.string.recovery_open))
        compose.runOnIdle { state.value = available() }
        compose.onNodeWithTag("home_setup_recovery").assertDoesNotExist()
        compose.runOnIdle { assertArrayEquals(IntArray(HOME_ACTION_COUNT), actions) }
    }

    @Test
    fun compositionRestorationDoesNotDispatchActions() {
        val actions = IntArray(HOME_ACTION_COUNT)
        val restoration = StateRestorationTester(compose)
        restoration.setContent { TestHome(available(), actions) }
        compose.onNodeWithTag("home_open_recovery").performScrollTo()
        restoration.emulateSavedInstanceStateRestore()
        assertStep(R.string.home_setup_ready, R.string.slice_log_latest)
        compose.runOnIdle { assertArrayEquals(IntArray(HOME_ACTION_COUNT), actions) }
    }

    @Test
    fun actionsDispatchOnlyTheirOwnExplicitCallback() {
        val actions = IntArray(HOME_ACTION_COUNT)
        compose.setContent { TestHome(HomeStatusUiState.Unavailable, actions) }
        compose.runOnIdle { assertArrayEquals(IntArray(HOME_ACTION_COUNT), actions) }
        compose.onNodeWithTag("home_refresh_readiness").performScrollTo().performClick()
        compose.runOnIdle { assertArrayEquals(intArrayOf(1, 0, 0), actions) }
        compose.onNodeWithTag("home_open_settings").performScrollTo().performClick()
        compose.runOnIdle { assertArrayEquals(intArrayOf(1, 1, 0), actions) }
        compose.onNodeWithTag("home_open_recovery").performScrollTo().performClick()
        compose.runOnIdle { assertArrayEquals(intArrayOf(1, 1, 1), actions) }
    }

    @Test
    @Config(qualifiers = "en-rUS-w320dp-h640dp-notnight-mdpi")
    fun narrowLargeTextAndRtlKeepLabeledActionsReachable() {
        compose.setContent { TestHome(available(), IntArray(HOME_ACTION_COUNT), largeRtl = true) }
        compose.onNodeWithTag("home_setup_heading").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("home_setup_step").performScrollTo().assertIsDisplayed()
        assertAccessibleActions()
    }

    @Test
    @Config(qualifiers = "en-rUS-w1024dp-h800dp-land-notnight-mdpi")
    fun expandedWindowRetainsAdaptiveWidthAndKeyboardActionOrder() {
        val actions = IntArray(HOME_ACTION_COUNT)
        lateinit var inputMode: InputModeManager
        compose.setContent {
            inputMode = LocalInputModeManager.current
            TestHome(available(), actions)
        }
        compose.onNodeWithTag("calltrack_screen").assertWidthIsEqualTo(720.dp)
        assertAccessibleActions()
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        val refresh = compose.onNodeWithTag("home_refresh_readiness").performScrollTo()
        refresh.performSemanticsAction(SemanticsActions.RequestFocus) { it() }
        refresh.assertIsFocused().performKeyInput { pressKey(Key.Tab) }
        compose.onNodeWithTag("home_open_settings").assertIsFocused().performKeyInput {
            pressKey(Key.Tab)
        }
        val recovery = compose.onNodeWithTag("home_open_recovery").assertIsFocused()
        compose.runOnIdle { assertArrayEquals(IntArray(HOME_ACTION_COUNT), actions) }
        recovery.performKeyInput { pressKey(Key.Enter) }
        compose.runOnIdle { assertArrayEquals(intArrayOf(0, 0, 1), actions) }
    }

    private fun assertAccessibleActions() {
        listOf(
                "home_refresh_readiness" to R.string.home_readiness_refresh,
                "home_open_settings" to R.string.auto_open,
                "home_open_recovery" to R.string.recovery_open,
            )
            .forEach { (tag, label) ->
                compose
                    .onNodeWithTag(tag)
                    .performScrollTo()
                    .assertIsDisplayed()
                    .assertIsEnabled()
                    .assertTextEquals(text(label))
                    .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                    .assertHeightIsAtLeast(48.dp)
                    .assertWidthIsAtLeast(48.dp)
            }
    }

    private fun assertStep(resource: Int, vararg arguments: Int) {
        compose.onNodeWithTag("home_setup_step").assertTextEquals(text(resource, *arguments))
    }

    private fun text(resource: Int, vararg arguments: Int): String {
        val context: Application = RuntimeEnvironment.getApplication()
        return context.getString(resource, *arguments.map(context::getString).toTypedArray())
    }

    @Composable
    private fun TestHome(state: HomeStatusUiState, actions: IntArray, largeRtl: Boolean = false) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, if (largeRtl) 2f else density.fontScale),
            LocalLayoutDirection provides
                if (largeRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        ) {
            CallTrackTheme {
                CallTrackScaffold(R.string.calltrack_title, onNavigateUp = null) {
                    HomeReadinessActions(
                        state,
                        { actions[0]++ },
                        { actions[1]++ },
                        { actions[2]++ },
                    )
                }
            }
        }
    }

    private fun available(
        writable: Boolean? = true,
        attention: HomeAttention? = HomeAttention(0, 0),
        access: HomeAccess = HomeAccess(callLog = true, calendar = true, phoneState = false),
        selected: Boolean = true,
    ) =
        HomeStatusUiState.Available(
            HomeLoggingStatus(policyEnabled = false, lastAttempt = null),
            HomeReadinessSnapshot(
                access = access,
                manualSelected = selected,
                manualWritable = writable,
                automaticConfigured = 0,
                destinations = null,
                attention = attention,
                checkedAt = 0,
            ),
        )
}
