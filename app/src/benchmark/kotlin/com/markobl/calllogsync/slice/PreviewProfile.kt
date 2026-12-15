// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import android.util.Base64
import kotlin.concurrent.thread
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

/** Opt-in diagnostic for the fictional fixture only. Never run a sampler in a timing trial. */
internal class PreviewProfile private constructor(private val mode: String) {
    private val points = JSONArray()
    private val stacks = mutableListOf<List<StackTraceElement>>()

    @Volatile private var sampling = false

    fun mark(stage: String) {
        val runtime = Runtime.getRuntime()
        val point =
            JSONObject()
                .put("stage", stage)
                .put("ns", SystemClock.elapsedRealtimeNanos())
                .put("cpu", Process.getElapsedCpuTime())
                .put("managed", runtime.totalMemory() - runtime.freeMemory())
                .put("capacity", runtime.totalMemory())
                .put("native", Debug.getNativeHeapAllocatedSize())
                .put("allocated", counter("bytes-allocated"))
                .put("freed", counter("bytes-freed"))
                .put("gc", counter("gc-count"))
                .put("gc_ms", counter("gc-time"))
                .put("rss", anonymousRssKb())
        points.put(point)
    }

    private fun counter(name: String) =
        Debug.getRuntimeStat("art.gc.$name")?.toLongOrNull() ?: JSONObject.NULL

    fun page(index: Int) {
        if (index % PAGE_INTERVAL == 0) mark("page$index")
    }

    fun preview(store: SqliteImportStore) {
        val owner = Thread.currentThread()
        sampling = mode == "stacks"
        val sampler = if (sampling) thread(name = "PreviewSampler") { sample(owner) } else null
        try {
            BenchmarkHistoryFixture.measurePreview(store, this)
        } finally {
            sampling = false
            sampler?.join()
        }
    }

    private fun sample(owner: Thread) {
        while (sampling && stacks.size < MAX_SAMPLES) {
            val frames = owner.stackTrace.take(MAX_DEPTH)
            if (frames.isNotEmpty()) stacks.add(frames)
            SystemClock.sleep(INTERVAL_MS)
        }
    }

    suspend fun finish(token: String, context: Context) {
        mark("scroll")
        // Reuse the same process to observe natural collections without forcing a GC.
        SqliteImportStore(context).use { store ->
            repeat(REPEATS) { index ->
                BenchmarkHistoryFixture.measurePreview(store)
                mark("repeat${index + 1}")
            }
        }
        delay(SETTLE_MS)
        mark("idle")
        val data =
            JSONObject()
                .put("mode", mode)
                .put("points", points)
                .put("stacks", JSONArray(stacks.map { stack -> stack.map { it.toString() } }))
        val encoded =
            Base64.encodeToString(data.toString().toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)
        latest = "$token:$encoded"
    }

    companion object {
        private const val REPEATS = 2
        private const val MAX_SAMPLES = 64
        private const val MAX_DEPTH = 16
        private const val PAGE_INTERVAL = 5
        private const val INTERVAL_MS = 5L
        private const val SETTLE_MS = 500L

        @Volatile
        var latest: String? = null
            private set

        fun create(mode: String?): PreviewProfile? =
            if (mode == "counters" || mode == "stacks") PreviewProfile(mode) else null
    }
}
