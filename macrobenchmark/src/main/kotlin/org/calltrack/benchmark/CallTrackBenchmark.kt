// SPDX-License-Identifier: Apache-2.0
package org.calltrack.benchmark

import android.content.Intent
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@OptIn(androidx.benchmark.macro.ExperimentalMetricApi::class)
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
            metrics = listOf(StartupTimingMetric(), MemoryUsageMetric(MemoryUsageMetric.Mode.Max)),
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
            metrics = listOf(FrameTimingMetric(), MemoryUsageMetric(MemoryUsageMetric.Mode.Max)),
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
                positionHistoryStart()
            },
        ) {
            swipeBy(device.displayHeight / 2)
            scrollTo(LAST_SESSION)
        }
    }

    @Test
    fun historicalPreview() {
        benchmark.measureRepeated(
            packageName = TARGET,
            metrics =
                listOf(
                    TraceSectionMetric("CallTrack.importHistory"),
                    MemoryUsageMetric(MemoryUsageMetric.Mode.Max),
                ),
            compilationMode = compilation,
            iterations = ITERATIONS,
            setupBlock = { startActivityAndWait() },
        ) {
            val fixture = "$TARGET/com.markobl.calllogsync.slice.BenchmarkHistoryFixture"
            val result = device.executeShellCommand("am broadcast --ez preview true -n $fixture")
            check("result=-1" in result) { "Synthetic preview failed" }
        }
    }

    private fun MacrobenchmarkScope.positionHistoryStart() {
        val first = By.res("import_history_item_0")
        val last = By.res(LAST_SESSION)
        val step = device.displayHeight / 8
        repeat(MAX_POSITION_SWIPES) {
            val lastVisible = device.hasObject(last)
            if (!lastVisible && device.hasObject(first)) return
            // A fling can put both ends of the history on screen on a tall phone.
            swipeBy(if (lastVisible) -step else step)
        }
        error("Could not position the first session on screen with the last session off screen")
    }

    private fun MacrobenchmarkScope.awaitScreen(tag: String) {
        check(device.wait(Until.hasObject(By.res(tag)), TIMEOUT_MS)) { "Screen missing $tag" }
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.scrollTo(tag: String): UiObject2 {
        val selector = By.res(tag)
        repeat(MAX_SWIPES) {
            device.findObject(selector)?.let { node ->
                return node
            }
            swipeBy(device.displayHeight / 2)
        }
        return checkNotNull(device.findObject(selector)) { "Could not reach $tag" }
    }

    private fun MacrobenchmarkScope.swipeBy(distance: Int) {
        val x = device.displayWidth / 2
        val middle = device.displayHeight / 2
        // Compose can replace accessibility nodes while scrolling. Each swipe targets the screen.
        check(device.swipe(x, middle + distance / 2, x, middle - distance / 2, SWIPE_STEPS))
        device.waitForIdle()
    }

    companion object {
        private const val TARGET = "org.calltrack.community.dev.benchmark"
        private const val LAST_SESSION = "import_history_item_9"
        private const val ITERATIONS = 8
        private const val TIMEOUT_MS = 10_000L
        private const val MAX_SWIPES = 16
        private const val MAX_POSITION_SWIPES = 40
        private const val SWIPE_STEPS = 35

        @JvmStatic
        @Parameterized.Parameters(name = "withBaselineProfile={0}")
        fun profiles() = listOf(false, true)
    }
}
