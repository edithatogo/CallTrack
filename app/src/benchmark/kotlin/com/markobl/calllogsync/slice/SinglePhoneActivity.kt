// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import java.io.File
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Only in the synthetic benchmark APK. Scroll this window without sending device input. */
class SinglePhoneActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val token = intent.getStringExtra("trial")
        if (token == null || !token.matches(Regex("[a-f0-9]{32}"))) {
            finish()
            return
        }
        val profile = PreviewProfile.create(intent.getStringExtra("profile"))
        lifecycleScope.launch {
            val sample =
                withContext(Dispatchers.IO) {
                    profile?.mark("entry")
                    prepareSample(profile)
                }
            setCallTrackContent {
                val scroll = rememberScrollState()
                Column(
                    Modifier.safeDrawingPadding()
                        .wrapContentHeight(align = Alignment.Top)
                        .heightIn(max = 400.dp)
                        .verticalScroll(scroll)
                        .padding(16.dp),
                ) {
                    HistoricalImportHistoryPanel(sample.items, "Synthetic history", "", {})
                }
                LaunchedEffect(token) {
                    val frames = WindowSample()
                    val end =
                        withTimeout(DELIVERY_TIMEOUT) {
                            snapshotFlow { scroll.maxValue }.first { it in 1 until Int.MAX_VALUE }
                        }
                    withFrameNanos {}
                    withTimeout(DELIVERY_TIMEOUT) { while (!hasWindowFocus()) delay(FOCUS_POLL_MS) }
                    window.addOnFrameMetricsAvailableListener(
                        frames,
                        Handler(Looper.getMainLooper()),
                    )
                    try {
                        scroll.animateScrollTo(end, tween(SCROLL_MS, easing = LinearEasing))
                        repeat(SETTLE_FRAMES) { withFrameNanos {} }
                    } finally {
                        window.removeOnFrameMetricsAvailableListener(frames)
                    }
                    BenchmarkHistoryFixture.latestSample =
                        if (scroll.value == end && hasWindowFocus() && frames.valid()) {
                            val values =
                                withContext(Dispatchers.IO) {
                                    val result = frames.result(sample)
                                    profile?.finish(token, applicationContext)
                                    result
                                }
                            "$token:$values"
                        } else {
                            "$token:incomplete"
                        }
                }
            }
        }
    }

    private fun prepareSample(profile: PreviewProfile?): HistorySample =
        SqliteImportStore(applicationContext).use { store ->
            verifyRoutes()
            val items =
                store.sessions(-1, HISTORY_ROWS).mapIndexed { index, row ->
                    val session = checkNotNull(row.session)
                    HistoricalImportHistoryItem(
                        session.id,
                        "Fictional import ${index + 1} · ${session.phase.name}",
                    )
                }
            check(items.size == HISTORY_ROWS)
            profile?.mark("ready")
            val start = SystemClock.elapsedRealtimeNanos()
            if (profile == null) {
                BenchmarkHistoryFixture.measurePreview(store)
            } else {
                profile.preview(store)
            }
            profile?.mark("cancel")
            HistorySample(
                HistoricalImportHistoryUiState(items),
                SystemClock.elapsedRealtimeNanos() - start,
            )
        }

    private fun verifyRoutes() {
        val phone = CallRecord.PHONE
        val app = "org.calltrack.fictional"
        val draft = RouteDraft()
        check(draft.choice(1, phone) == RouteChoice.OFF)
        val chosen =
            draft
                .edit(1, "a", phone, RouteChoice.REVIEW)
                .edit(1, "a", app, RouteChoice.AUTOMATIC)
                .edit(2, "b", phone, RouteChoice.AUTOMATIC)
        val held = chosen.reconcile(chosen.bindings, setOf(app))
        check(held.held == mapOf(1L to setOf(app)))
        check(held.reconcile(held.bindings, emptySet()) == held)
        check(
            held.choice(1, phone) == RouteChoice.REVIEW &&
                held.choice(2, phone) == RouteChoice.AUTOMATIC,
        )
        check(held.edit(1, "different", app, RouteChoice.AUTOMATIC) == held)
        check(held.edit(1, "a", app, RouteChoice.REVIEW).held.isEmpty())
    }

    private companion object {
        const val HISTORY_ROWS = 10
        const val SETTLE_FRAMES = 3
        const val FOCUS_POLL_MS = 50L
        const val SCROLL_MS = 2500
        const val DELIVERY_TIMEOUT = 5000L
    }
}

private data class HistorySample(val items: HistoricalImportHistoryUiState, val previewNs: Long)

private class WindowSample : Window.OnFrameMetricsAvailableListener {
    private companion object {
        const val MINIMUM_FRAMES = 10
        const val NS_PER_MS = 1e6
        const val P95 = 0.95
    }

    private val overrun = mutableListOf<Long>()
    private var dropped = 0

    override fun onFrameMetricsAvailable(window: Window, metrics: FrameMetrics, dropCount: Int) {
        dropped += dropCount
        val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        val deadline = metrics.getMetric(FrameMetrics.DEADLINE)
        if (total > 0 && deadline > 0) overrun += total - deadline
    }

    fun valid() = overrun.size >= MINIMUM_FRAMES

    fun result(sample: HistorySample): String {
        val p95 = overrun.sorted()[ceil(overrun.size * P95).toInt() - 1]
        val memory = processMemoryKb()
        return listOf(
                sample.previewNs / NS_PER_MS,
                overrun.size,
                dropped,
                p95 / NS_PER_MS,
                memory.getValue("RssAnon"),
                memory.getValue("VmRSS"),
                memory.getValue("VmHWM"),
            )
            .joinToString(",")
    }
}

// Kernel high water covers all resident pages from process launch to this read.
internal fun processMemoryKb(): Map<String, Long> =
    File("/proc/self/status").useLines { lines ->
        lines
            .mapNotNull { line ->
                val field = line.substringBefore(':')
                if (field == "RssAnon" || field == "VmRSS" || field == "VmHWM") {
                    field to line.substringAfter(':').trim().removeSuffix(" kB").toLong()
                } else {
                    null
                }
            }
            .toMap()
    }

internal fun anonymousRssKb() = processMemoryKb().getValue("RssAnon")
