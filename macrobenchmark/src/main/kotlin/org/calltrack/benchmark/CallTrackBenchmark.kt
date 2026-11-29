// SPDX-License-Identifier: Apache-2.0
package org.calltrack.benchmark

import android.content.Intent
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class CallTrackBenchmark(private val withBaselineProfile: Boolean) {
    @get:Rule val benchmark = MacrobenchmarkRule()

    private val compilation =
        if (withBaselineProfile) {
            CompilationMode.Partial(BaselineProfileMode.Require)
        } else {
            CompilationMode.None()
        }

    @Test
    fun coldStart() {
        benchmark.measureRepeated(
            packageName = TARGET,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = compilation,
            startupMode = StartupMode.COLD,
            iterations = ITERATIONS,
            setupBlock = { pressHome() },
        ) {
            startActivityAndWait()
        }
    }

    @Test
    fun importHistoryScroll() {
        benchmark.measureRepeated(
            packageName = TARGET,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilation,
            iterations = ITERATIONS,
            setupBlock = {
                val fixture = "$TARGET/com.markobl.calllogsync.slice.BenchmarkHistoryFixture"
                val result =
                    device.executeShellCommand(
                        "am broadcast --include-stopped-packages -n $fixture",
                    )
                check("result=-1" in result) { "Fictional history setup failed: $result" }
                startActivityAndWait { it.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK) }
                scrollTo("open_automatic").click()
                awaitScreen("auto_intro_text")
                scrollTo("open_imports").click()
                awaitScreen("import_intro_text")
                revealFirstHistoryRow()
                check(!device.hasObject(By.res("import_history_item_9"))) {
                    "The last session must start outside the viewport to measure a scroll"
                }
            },
        ) {
            scrollTo("import_history_item_9")
        }
    }

    private fun MacrobenchmarkScope.revealFirstHistoryRow() {
        val firstRow = "import_history_item_0"
        val first = By.res(firstRow)
        val empty = By.res("import_history_empty")
        val screen = By.res("calltrack_screen").scrollable(true)
        for (attempt in 1..MAX_SWIPES) {
            // The placeholder occupies the first row's position while history loads.
            if (device.hasObject(first) || device.hasObject(empty)) break
            checkNotNull(device.findObject(screen)) { "Import screen is not scrollable" }
                .scroll(Direction.DOWN, SETUP_SCROLL_FRACTION)
            device.waitForIdle()
        }
        awaitScreen(firstRow)
    }

    private fun MacrobenchmarkScope.awaitScreen(tag: String) {
        check(device.wait(Until.hasObject(By.res(tag)), TIMEOUT_MS)) { "Screen missing $tag" }
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.scrollTo(tag: String): UiObject2 {
        val selector = By.res(tag)
        val x = device.displayWidth / 2
        val quarter = device.displayHeight / 4
        // Compose can replace accessibility nodes while scrolling. Each swipe targets the screen.
        repeat(MAX_SWIPES) {
            device.findObject(selector)?.let { node ->
                return node
            }
            check(device.swipe(x, device.displayHeight - quarter, x, quarter, SWIPE_STEPS))
            device.waitForIdle()
        }
        return checkNotNull(device.findObject(selector)) { "Could not reach $tag" }
    }

    companion object {
        private const val TARGET = "org.calltrack.community.dev.benchmark"
        private const val ITERATIONS = 8
        private const val TIMEOUT_MS = 10_000L
        private const val MAX_SWIPES = 16
        private const val SETUP_SCROLL_FRACTION = 0.2f
        private const val SWIPE_STEPS = 35

        @JvmStatic
        @Parameterized.Parameters(name = "withBaselineProfile={0}")
        fun profiles() = listOf(false, true)
    }
}
