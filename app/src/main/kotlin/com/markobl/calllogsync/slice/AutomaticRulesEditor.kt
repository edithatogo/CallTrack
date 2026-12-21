// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import com.markobl.calllogsync.R
import java.util.TimeZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ReviewedRoutingRules(
    val rules: Map<Long, RouteRules>,
    val timezone: String,
    val message: String,
)

/** Screen-owned drafts and count-only previews; no persisted approval or automatic activation. */
internal class AutomaticRulesEditor(
    private val context: Context,
    private val journal: JournalDataSource,
    private val scope: CoroutineScope,
    private val worker: CoroutineDispatcher,
    private val access: () -> Boolean,
    private val onChanged: () -> Unit,
) {
    private var drafts = emptyMap<Long, RouteRuleDraft>()
    private var loaded = false
    private var changed = false
    private var persistedHasRules = false
    private var selected: Long? = null
    private var routes = emptyMap<Long, Set<String>>()
    private var held = emptyMap<Long, Set<String>>()
    private var options = emptyMap<Long, CalendarDestinationOption>()
    private var types = AutomaticCallTypesUiState()
    private var enabled = false
    private var resumed = false
    private var counts: RoutingPreview? = null
    private var job: Job? = null
    private var ticket = 0L
    private var feedback = ""
    var busy = false
        private set

    val valid: Boolean
        get() = parsed() != null

    val uiState: AutomaticRoutingRulesUiState
        get() =
            AutomaticRoutingRulesUiState(
                destinations =
                    CalendarDestinationUiState(
                        options.filterKeys { it in routes }.values.toList(),
                        options[selected]?.token,
                        enabled && !busy,
                    ),
                draft = drafts[selected] ?: RouteRuleDraft(),
                valid = valid,
                previewEnabled = canPreview(),
                preview = counts?.let(::previewSummary) ?: feedback,
            )

    fun load(settings: ActivationControl.Settings?) {
        persistedHasRules = !settings?.routingRules.isNullOrEmpty()
        if (loaded) return
        drafts = settings?.routingRules.orEmpty().mapValues { RouteRuleDraft.from(it.value) }
        loaded = true
    }

    fun update(
        routes: Map<Long, Set<String>>,
        options: Map<Long, CalendarDestinationOption>,
        types: AutomaticCallTypesUiState,
        enabled: Boolean,
        held: Map<Long, Set<String>> = emptyMap(),
    ) {
        val routesChanged = this.routes != routes || this.held != held
        if (routesChanged || this.types != types || !enabled) invalidate()
        this.held = held
        this.routes = routes
        this.options = options
        this.types = types
        this.enabled = enabled
        if (selected !in routes) selected = routes.keys.firstOrNull()
    }

    fun setResumed(value: Boolean) {
        resumed = value
        if (!value) invalidate()
    }

    fun invalidate() {
        ticket++
        job?.cancel()
        job = null
        counts = null
        feedback = ""
        busy = false
    }

    fun selectDestination(token: String) {
        if (!editable()) return
        val calendar = options.entries.firstOrNull { it.value.token == token }?.key ?: return
        if (calendar !in routes) return
        selected = calendar
        onChanged()
    }

    fun change(value: RouteRuleDraft) {
        val calendar = selected ?: return
        if (!editable() || calendar !in routes) return
        invalidate()
        drafts = drafts + (calendar to value)
        changed = true
        onChanged()
    }

    fun preview() {
        if (!resumed || !canPreview() || !access()) return
        val rules = parsed() ?: return
        val destinations = routes
        val holds = held
        val callTypes = types
        invalidate()
        val attempt = ticket
        busy = true
        onChanged()
        job =
            scope.launch(worker) {
                try {
                    // Discard raw history as soon as evaluation returns; retain aggregate counts
                    // only.
                    val result =
                        RoutingPreview.evaluate(
                            journal.read(),
                            destinations,
                            rules,
                            callTypes.incoming,
                            callTypes.outgoing,
                            callTypes.missed,
                            AccountDirectory.read(context),
                            holds,
                        )
                    withContext(Dispatchers.Main.immediate) {
                        if (attempt != ticket || !resumed) return@withContext
                        busy = false
                        if (access() && journal.hasAccess()) counts = result
                        onChanged()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: RuntimeException) {
                    withContext(Dispatchers.Main.immediate) {
                        if (attempt != ticket) return@withContext
                        busy = false
                        feedback = context.getString(R.string.rules_preview_failed)
                        onChanged()
                    }
                }
            }
    }

    fun review(): ReviewedRoutingRules? {
        if (!editable() || !access()) return null
        val rules = parsed() ?: return null
        val requiresPreview = rules.isNotEmpty() || persistedHasRules || changed
        if (requiresPreview && counts == null) return null
        val timezone = counts?.timezone ?: TimeZone.getDefault().id
        return ReviewedRoutingRules(
            rules,
            timezone,
            listOf(
                    rulesSummary(rules),
                    context.getString(R.string.rules_timezone, timezone),
                    counts?.let(::previewSummary).orEmpty(),
                )
                .filter(String::isNotEmpty)
                .joinToString("\n\n"),
        )
    }

    private fun editable(): Boolean = resumed && enabled && !busy

    private fun canPreview(): Boolean {
        val ready = editable() && routes.isNotEmpty()
        val directions = types.incoming || types.outgoing || types.missed
        return ready && valid && directions
    }

    private fun parsed(): Map<Long, RouteRules>? =
        try {
            routes.keys
                .associateWith { (drafts[it] ?: RouteRuleDraft()).parse() }
                .filterValues { it != RouteRules.DEFAULT }
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun rulesSummary(rules: Map<Long, RouteRules>): String =
        routes.keys.joinToString("\n") { calendar ->
            val rule = rules[calendar] ?: RouteRules.DEFAULT
            val summary =
                context.getString(
                    R.string.rules_review_row,
                    options[calendar]?.label.orEmpty(),
                    context.getString(scheduleLabel(rule.schedule)),
                    context.getString(callerDetailsLabel(rule.callerDetails)),
                    rule.minimumSeconds,
                    context.getString(
                        if (rule.excludeHidden) R.string.rules_yes else R.string.rules_no,
                    ),
                    rule.excludedNumbers.size,
                )
            if (rule.excludedNumbers.isEmpty()) {
                summary
            } else {
                summary +
                    "\n" +
                    context.getString(
                        R.string.rules_review_exclusions,
                        rule.excludedNumbers.sorted().joinToString(", "),
                    )
            }
        }

    private fun previewSummary(value: RoutingPreview): String = buildList {
        add(
            context.resources.getQuantityString(
                R.plurals.rules_preview_scope,
                value.loaded,
                value.loaded,
                value.timezone,
            ),
        )
        if (value.truncated) add(context.getString(R.string.rules_preview_limited))
        for (destination in value.destinations) {
            add(
                context.getString(
                    R.string.rules_preview_row,
                    options[destination.calendar]?.label.orEmpty(),
                    destination.selected,
                    destination.matched,
                ),
            )
        }
    }
        .joinToString("\n")
}
