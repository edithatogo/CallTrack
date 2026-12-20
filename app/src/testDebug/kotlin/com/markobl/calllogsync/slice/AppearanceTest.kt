// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class, qualifiers = "en-rUS-notnight-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceTest {
    private companion object {
        val Teal = Color(0xFF006358)
        val Mint = Color(0xFF74E6CB)
    }

    @get:Rule val compose = createComposeRule()

    @Test fun lagoonIsTheDefault() = assertDefault(Teal)

    @Test @Config(qualifiers = "en-rUS-night-mdpi") fun darkModeUsesMint() = assertDefault(Mint)

    @Test fun androidColoursApplyImmediatelyAndSwitchBack() = verifySwitch(dark = false)

    @Test
    @Config(qualifiers = "en-rUS-night-mdpi")
    fun androidColoursAlsoFollowNightMode() = verifySwitch(dark = true)

    private fun verifySwitch(dark: Boolean) {
        val mode = mutableStateOf(ColourMode.Lagoon)
        var primary = Color.Unspecified
        var system = Color.Unspecified
        val lagoon = if (dark) CallTrackDark.primary else CallTrackLight.primary
        compose.setContent {
            val context = LocalContext.current
            system =
                if (dark) {
                    dynamicDarkColorScheme(context).primary
                } else {
                    dynamicLightColorScheme(context).primary
                }
            CallTrackTheme(mode.value) {
                primary = MaterialTheme.colorScheme.primary
                ColourSwitch(mode.value == ColourMode.Android, enabled = true) {
                    mode.value = if (it) ColourMode.Android else ColourMode.Lagoon
                }
            }
        }
        val toggle = compose.onNodeWithTag("appearance_android")
        toggle.assertIsOff().performClick()
        toggle.assertIsOn()
        compose.runOnIdle { assertEquals(system, primary) }
        toggle.performClick().assertIsOff()
        compose.runOnIdle { assertEquals(lagoon, primary) }
        compose.runOnIdle { mode.value = ColourMode.Unavailable }
        compose.runOnIdle { assertEquals(lagoon, primary) }
    }

    private fun assertDefault(expected: Color) {
        var primary = Color.Unspecified
        compose.setContent { CallTrackTheme { primary = MaterialTheme.colorScheme.primary } }
        compose.runOnIdle { assertEquals(expected, primary) }
    }
}
