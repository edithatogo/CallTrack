// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.annotation.MainThread
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.markobl.calllogsync.R
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
internal sealed interface AutomaticSettingsUiState {
    val form: AutomaticSettingsFormUiState

    data class Editing(override val form: AutomaticSettingsFormUiState) : AutomaticSettingsUiState

    data class Reviewing(
        override val form: AutomaticSettingsFormUiState,
        val review: AutomaticActivationReview,
    ) : AutomaticSettingsUiState
}

@Immutable
internal data class AutomaticSettingsFormUiState(
    val status: AutomaticStatusUiState = AutomaticStatusUiState("", "", "", ""),
    val actions: AutomaticSettingsActionsUiState = AutomaticSettingsActionsUiState(),
    val sources: CalendarDestinationUiState = CalendarDestinationUiState(),
    val routeSummary: String = "",
    val modeOptions: CalendarDestinationUiState = CalendarDestinationUiState(),
    val destinations: CalendarDestinationUiState = CalendarDestinationUiState(),
    val callTypes: AutomaticCallTypesUiState = AutomaticCallTypesUiState(),
    val callTypesEnabled: Boolean = true,
    val hasRequiredAccess: Boolean = false,
    val rules: AutomaticRoutingRulesUiState = AutomaticRoutingRulesUiState(),
)

@Immutable internal class AutomaticActivationReview(val message: String)

@HiltViewModel
internal class AutomaticSettingsViewModel
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    savedState: SavedStateHandle,
    journal: JournalDataSource,
) : ViewModel() {
    private val worker = Dispatchers.IO.limitedParallelism(1)
    val rulesEditor =
        AutomaticRulesEditor(context, journal, viewModelScope, worker, ::hasRequiredAccess) {
            dismissReview()
            updateControls()
        }
    private var form = AutomaticSettingsFormUiState()
    private var approval: PendingActivation? = null
    private val state =
        MutableStateFlow<AutomaticSettingsUiState>(AutomaticSettingsUiState.Editing(form))

    private var choices = emptyList<AndroidCalendarSink.Choice>()
    private var calendarLabels = emptyMap<Long, String>()
    private var availableBindings = emptyMap<Long, String>()
    private var appSources = emptyList<AccountOption>()
    private var reviewSources = emptyMap<Long, Set<String>>()
    private var verifiedRoutes = emptySet<Pair<Long, String>>()
    private var source = CallRecord.PHONE
    private var draft: Map<Long, Set<String>>? = null
    private var draftBindings = emptyMap<Long, String>()
    private var busy = false
    private var resumed = false
    private var initialised = false
    private var reloadRequested = false
    private var reloadReconcile = false
    private var hasDraftCallTypes = false
    private var destinationOptionTokens = emptyList<String>()

    init {
        restoreState(savedState[STATE_DRAFT])
        savedState.setSavedStateProvider(STATE_DRAFT) { saveState() }
        updateControls()
    }

    val uiState: StateFlow<AutomaticSettingsUiState> =
        state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), state.value)

    @MainThread
    fun setResumed(value: Boolean) {
        resumed = value
        rulesEditor.setResumed(value)
        if (value) refresh(reconcile = true) else dismissReview()
    }

    @MainThread
    fun pauseLogging() {
        if (!resumed) return
        rulesEditor.invalidate()
        change { AutomaticScheduling.pause(context) }
    }

    @MainThread
    fun refresh(reconcile: Boolean = false) {
        rulesEditor.invalidate()
        dismissReview()
        if (busy) {
            reloadRequested = true
            reloadReconcile = reloadReconcile || reconcile
            return
        }
        busy = true
        updateControls()
        viewModelScope.launch(worker) {
            try {
                val settings = ActivationControl(AndroidActivationStore(context)).current()
                if (reconcile && settings?.enabled == true) AutomaticScheduling.reconcile(context)
                val loaded =
                    if (calendarAccess()) AndroidCalendarSink(context).choices() else emptyList()
                val preferred =
                    if (loaded.isEmpty()) -1L else AndroidSettingsStore(context).selectedCalendar()
                val apps =
                    sourceOptions(
                        context,
                        settings?.destinations.orEmpty().values.flatten().toSet(),
                    )
                val receipts =
                    AndroidSettingsStore(context)
                        .read()
                        .routeReceiptsList
                        .filter { it.generation == settings?.generation }
                        .map { it.calendar to it.source }
                        .toSet()
                val summary =
                    SqliteLedger(context).use { ledger ->
                        ledger.expirePayloads(RECEIPT_RETENTION_BATCH_SIZE)
                        ledger.counts()
                    }
                val workerStatus = settings?.let {
                    AndroidWorkStatusStore(context).read(it.generation)
                }
                withContext(Dispatchers.Main.immediate) {
                    verifiedRoutes = receipts
                    showLoadedSettings(settings, loaded, apps, summary, workerStatus, preferred)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                withContext(Dispatchers.Main.immediate) {
                    busy = false
                    form =
                        form.copy(
                            status =
                                form.status.copy(
                                    state = context.getString(R.string.auto_action_failed),
                                ),
                        )
                    updateControls()
                    reloadIfRequested()
                }
            }
        }
    }

    @MainThread
    fun selectSource(token: String) {
        if (!editable() || form.sources.options.none { it.token == token }) return
        rulesEditor.invalidate()
        source = token
        updateRoutingForm()
    }

    @MainThread
    fun setCallTypes(callTypes: AutomaticCallTypesUiState) {
        if (!editable()) return
        rulesEditor.invalidate()
        hasDraftCallTypes = true
        form = form.copy(callTypes = callTypes)
        updateControls()
    }

    @MainThread
    fun toggleDestination(token: String) {
        if (!editable() || !calendarAccess()) return
        rulesEditor.invalidate()
        val index = destinationOptionTokens.indexOf(token)
        val calendar = choices.getOrNull(index)?.id ?: return
        val updated = draft.orEmpty().toMutableMap()
        val existing = updated[calendar].orEmpty()
        val sources = if (source in existing) existing - source else existing + source
        if (sources.isEmpty()) updated.remove(calendar) else updated[calendar] = sources
        draft = updated
        reviewSources =
            reviewSources
                .mapValues { (id, chosen) -> chosen.intersect(updated[id].orEmpty()) }
                .filterValues { it.isNotEmpty() }
        draftBindings = availableBindings.filterKeys { it in updated }
        updateRoutingForm()
    }

    @MainThread
    fun toggleReview(token: String) {
        if (!editable()) return
        val calendar = choices.getOrNull(destinationOptionTokens.indexOf(token))?.id ?: return
        if (source !in draft?.get(calendar).orEmpty()) return
        dismissReview()
        val previous = reviewSources[calendar].orEmpty()
        reviewSources =
            (reviewSources +
                    (calendar to
                        (if (source in previous) previous - source else previous + source)))
                .filterValues { it.isNotEmpty() }
        updateRoutingForm()
    }

    @MainThread
    fun requestReview() {
        if (!resumed || !form.actions.enableEnabled || !hasRequiredAccess()) return
        val reviewedRules = rulesEditor.review()
        if (reviewedRules == null) {
            form =
                form.copy(
                    status =
                        form.status.copy(
                            feedback = context.getString(R.string.rules_preview_required),
                        ),
                )
            updateControls()
            return
        }
        val destinations = draft.orEmpty()
        val callTypes = form.callTypes
        val directionLabels =
            context.callTypeLabels(callTypes.incoming, callTypes.outgoing, callTypes.missed)
        val message =
            listOf(
                    context.getString(R.string.auto_confirm),
                    routeSummary(destinations),
                    context.getString(R.string.auto_confirm_types, directionLabels),
                    reviewedRules.message,
                )
                .joinToString("\n\n")
        approval =
            PendingActivation(
                AutomaticActivationReview(message),
                destinations,
                draftBindings,
                reviewSources,
                callTypes,
                reviewedRules,
            )
        publish()
    }

    @MainThread
    fun confirmReview(review: AutomaticActivationReview) {
        val pending = approval ?: return
        if (pending.review !== review) return
        dismissReview()
        if (!resumed || busy) return
        if (!hasRequiredAccess()) {
            refresh()
            return
        }
        change {
            check(hasRequiredAccess()) { "Automatic logging permissions required" }
            AutomaticScheduling.activate(
                context,
                pending.destinations,
                pending.rules.timezone,
                pending.callTypes.incoming,
                pending.callTypes.outgoing,
                pending.callTypes.missed,
                pending.bindings,
                pending.rules.rules,
                pending.reviews,
            )
        }
    }

    @MainThread
    fun dismissReview() {
        if (approval == null) return
        approval = null
        publish()
    }

    @MainThread
    fun systemHistoryUnavailable() {
        form =
            form.copy(
                status =
                    form.status.copy(
                        feedback = context.getString(R.string.auto_system_history_unavailable),
                    ),
            )
        publish()
    }

    private fun calendarAccess(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED &&
            context.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) ==
                PackageManager.PERMISSION_GRANTED

    private fun callAccess(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED

    private fun hasRequiredAccess(): Boolean = calendarAccess() && callAccess()

    private fun editable(): Boolean = resumed && !busy && !rulesEditor.busy

    private fun updateControls() {
        val hasCalendarAccess = calendarAccess()
        val hasAccess = hasCalendarAccess && callAccess()
        val callTypes = form.callTypes
        rulesEditor.update(
            draft.orEmpty(),
            choices
                .mapIndexed { index, choice ->
                    choice.id to
                        CalendarDestinationOption(
                            destinationOptionTokens[index],
                            calendarLabel(choice.id),
                        )
                }
                .toMap(),
            callTypes,
            !busy && hasAccess,
        )
        val controlsEnabled = !busy && !rulesEditor.busy
        form =
            form.copy(
                hasRequiredAccess = hasAccess,
                actions =
                    AutomaticSettingsActionsUiState(
                        enableEnabled =
                            controlsEnabled &&
                                rulesEditor.valid &&
                                !draft.isNullOrEmpty() &&
                                hasAccess &&
                                (callTypes.incoming || callTypes.outgoing || callTypes.missed),
                        pauseEnabled = !busy,
                        refreshEnabled = true,
                    ),
                destinations =
                    if (hasCalendarAccess) {
                        form.destinations.copy(enabled = controlsEnabled)
                    } else {
                        CalendarDestinationUiState()
                    },
                sources = form.sources.copy(enabled = controlsEnabled),
                modeOptions = form.modeOptions.copy(enabled = controlsEnabled),
                callTypesEnabled = controlsEnabled,
                rules = rulesEditor.uiState,
            )
        publish()
    }

    private fun publish() {
        state.value =
            approval?.let { AutomaticSettingsUiState.Reviewing(form, it.review) }
                ?: AutomaticSettingsUiState.Editing(form)
    }

    private fun change(action: () -> Unit) {
        if (busy) return
        busy = true
        updateControls()
        viewModelScope.launch(worker) {
            val done =
                try {
                    action()
                    refreshAmbient(context)
                    true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: RuntimeException) {
                    false
                }
            withContext(Dispatchers.Main.immediate) {
                busy = false
                val result = if (done) R.string.auto_action_saved else R.string.auto_action_failed
                form = form.copy(status = form.status.copy(feedback = context.getString(result)))
                refresh()
            }
        }
    }

    private fun showLoadedSettings(
        settings: ActivationControl.Settings?,
        loaded: List<AndroidCalendarSink.Choice>,
        apps: List<AccountOption>,
        summary: DeliveryCounts,
        worker: WorkStatus?,
        preferred: Long,
    ) {
        busy = false
        choices = loaded
        appSources = apps
        calendarLabels =
            calendarChoiceLabels(loaded, context.getString(R.string.slice_unnamed_calendar))
        availableBindings = loaded.associate { it.id to checkNotNull(it.binding) }
        rulesEditor.load(settings)
        form = form.copy(status = workStatus(settings, summary, worker))
        destinationOptionTokens = loaded.map { UUID.randomUUID().toString() }
        restoreRoutingDraft(settings, preferred)
        if (!initialised && settings != null && !hasDraftCallTypes) {
            form =
                form.copy(
                    callTypes =
                        AutomaticCallTypesUiState(
                            settings.incoming,
                            settings.outgoing,
                            settings.missed,
                        ),
                )
        }
        initialised = calendarAccess()
        updateRoutingForm()
        reloadIfRequested()
    }

    private fun workStatus(
        settings: ActivationControl.Settings?,
        summary: DeliveryCounts,
        worker: WorkStatus?,
    ): AutomaticStatusUiState {
        val status =
            when {
                settings?.enabled != true -> context.getString(R.string.auto_disabled)

                settings.destinations.values.singleOrNull() == setOf(CallRecord.PHONE) ->
                    context.getString(
                        R.string.auto_enabled,
                        calendarLabel(settings.calendar, settings.calendarBindings),
                    )

                else ->
                    context.getString(
                        R.string.auto_enabled_routes,
                        routeSummary(
                            settings.destinations,
                            settings.calendarBindings,
                            settings.reviewSources,
                        ),
                    )
            }
        val counts =
            context.getString(
                R.string.auto_count_text,
                summary.pending,
                summary.verified,
                summary.review,
                summary.suppressed,
            )
        val lastRun =
            context.getString(
                R.string.auto_status_summary,
                context.getString(workerMessage(worker?.code?.name)),
                context.getString(R.string.auto_failure_count, worker?.failures ?: 0L),
            )
        return AutomaticStatusUiState(status, counts, form.status.feedback, lastRun)
    }

    private fun restoreRoutingDraft(settings: ActivationControl.Settings?, preferred: Long) {
        if (!calendarAccess()) return
        val fallback =
            if (preferred >= 0) mapOf(preferred to setOf(CallRecord.PHONE)) else emptyMap()
        if (draft == null) reviewSources = settings?.reviewSources.orEmpty()
        val priorBindings =
            if (draft == null) settings?.calendarBindings.orEmpty() else draftBindings
        draft =
            (draft ?: settings?.destinations ?: fallback).filterKeys {
                it in availableBindings &&
                    (it !in priorBindings || priorBindings[it] == availableBindings[it])
            }
        draftBindings = availableBindings.filterKeys { it in draft.orEmpty() }
        reviewSources = reviewSources.filterKeys { it in draft.orEmpty() }
    }

    private fun reloadIfRequested() {
        if (reloadRequested) {
            val reconcile = reloadReconcile
            reloadRequested = false
            reloadReconcile = false
            refresh(reconcile)
        }
    }

    private fun updateRoutingForm() {
        val options = appSources.map { it.option(context) }
        val selected = choices.indices.filter { source in draft?.get(choices[it].id).orEmpty() }
        if (options.none { it.token == source }) source = CallRecord.PHONE
        form =
            form.copy(
                sources = CalendarDestinationUiState(options, source),
                routeSummary = routeSummary(draft.orEmpty()),
                modeOptions =
                    CalendarDestinationUiState(
                        options =
                            selected.map {
                                CalendarDestinationOption(
                                    destinationOptionTokens[it],
                                    calendarLabel(choices[it].id),
                                )
                            },
                        checkedTokens =
                            selected
                                .filter { source in reviewSources[choices[it].id].orEmpty() }
                                .map { destinationOptionTokens[it] }
                                .toSet(),
                        enabled = true,
                    ),
                destinations =
                    CalendarDestinationUiState(
                        options =
                            choices.mapIndexed { index, choice ->
                                CalendarDestinationOption(
                                    destinationOptionTokens[index],
                                    calendarLabel(choice.id),
                                )
                            },
                        checkedTokens =
                            choices
                                .mapIndexedNotNull { index, choice ->
                                    destinationOptionTokens[index].takeIf {
                                        source in draft?.get(choice.id).orEmpty()
                                    }
                                }
                                .toSet(),
                    ),
            )
        updateControls()
    }

    private fun calendarLabel(id: Long, expected: Map<Long, String> = emptyMap()): String =
        calendarLabels[id]?.takeIf { id !in expected || expected[id] == availableBindings[id] }
            ?: context.getString(R.string.auto_destination_unavailable)

    private fun sourceLabel(id: String): String =
        if (id == CallRecord.PHONE) {
            context.getString(R.string.auto_source_phone)
        } else {
            appSources.firstOrNull { it.token == id }?.name
                ?: context.getString(R.string.source_unavailable)
        }

    private fun routeSummary(
        routes: Map<Long, Set<String>>,
        expected: Map<Long, String> = emptyMap(),
        reviews: Map<Long, Set<String>> = reviewSources,
    ): String =
        routes.entries.joinToString("\n") { (calendar, sources) ->
            context.getString(
                R.string.auto_route_row,
                calendarLabel(calendar, expected),
                sources.joinToString { id ->
                    val mode =
                        if (id in reviews[calendar].orEmpty()) {
                            R.string.mode_review
                        } else {
                            R.string.mode_auto
                        }
                    val verified =
                        if (calendar to id in verifiedRoutes) {
                            R.string.local_verified
                        } else {
                            R.string.local_unknown
                        }
                    val label =
                        appSources.firstOrNull { it.token == id }?.option(context)?.label
                            ?: sourceLabel(id)
                    "$label · ${context.getString(mode)} · ${context.getString(verified)}"
                },
            )
        }

    private fun restoreState(saved: Bundle?) {
        if (saved == null) return
        source = saved.getString(STATE_SOURCE) ?: CallRecord.PHONE
        draft =
            saved.getBundle(STATE_DESTINATIONS)?.let { routes ->
                routes.keySet().associate {
                    it.toLong() to routes.getStringArrayList(it).orEmpty().toSet()
                }
            }
        reviewSources =
            saved
                .getBundle("route-review")
                ?.let { savedModes ->
                    savedModes.keySet().associate {
                        it.toLong() to savedModes.getStringArrayList(it).orEmpty().toSet()
                    }
                }
                .orEmpty()
        draftBindings =
            saved
                .getBundle(STATE_BINDINGS)
                ?.let { stored ->
                    stored.keySet().associate { it.toLong() to checkNotNull(stored.getString(it)) }
                }
                .orEmpty()
        form =
            form.copy(
                callTypes =
                    AutomaticCallTypesUiState(
                        incoming = saved.getBoolean(STATE_INCOMING, true),
                        outgoing = saved.getBoolean(STATE_OUTGOING, true),
                        missed = saved.getBoolean(STATE_MISSED, true),
                    ),
            )
        hasDraftCallTypes = true
    }

    private fun saveState(): Bundle =
        Bundle().apply {
            putString(STATE_SOURCE, source)
            putBundle(
                "route-review",
                Bundle().apply {
                    reviewSources.forEach { (id, sources) ->
                        putStringArrayList(id.toString(), ArrayList(sources))
                    }
                },
            )
            draft?.let { routes ->
                putBundle(
                    STATE_DESTINATIONS,
                    Bundle().apply {
                        for ((id, sources) in routes) {
                            putStringArrayList(id.toString(), ArrayList(sources))
                        }
                    },
                )
            }
            putBundle(
                STATE_BINDINGS,
                Bundle().apply {
                    for ((id, binding) in draftBindings) putString(id.toString(), binding)
                },
            )
            putBoolean(STATE_INCOMING, form.callTypes.incoming)
            putBoolean(STATE_OUTGOING, form.callTypes.outgoing)
            putBoolean(STATE_MISSED, form.callTypes.missed)
        }

    private data class PendingActivation(
        val review: AutomaticActivationReview,
        val destinations: Map<Long, Set<String>>,
        val bindings: Map<Long, String>,
        val reviews: Map<Long, Set<String>>,
        val callTypes: AutomaticCallTypesUiState,
        val rules: ReviewedRoutingRules,
    )

    private companion object {
        const val STATE_DRAFT = "automatic-draft"
        const val STATE_SOURCE = "automatic-source"
        const val STATE_DESTINATIONS = "automatic-destinations"
        const val STATE_BINDINGS = "automatic-destination-bindings"
        const val STATE_INCOMING = "automatic-call-types-incoming"
        const val STATE_OUTGOING = "automatic-call-types-outgoing"
        const val STATE_MISSED = "automatic-call-types-missed"
    }
}

internal fun workerMessage(code: String?): Int =
    when (code) {
        null -> R.string.auto_not_run

        "COMPLETE" -> R.string.auto_complete

        "PAUSED" -> R.string.auto_paused

        "BACKLOG" -> R.string.auto_backlog

        "PERMISSION_REQUIRED" -> R.string.slice_permission_needed

        "DESTINATION_UNAVAILABLE" -> R.string.slice_calendar_unavailable

        "SOURCE_CHANGED",
        "REVIEW_REQUIRED" -> R.string.slice_review

        "INVALID_CALL" -> R.string.slice_invalid

        "FAILED" -> R.string.auto_run_failed

        else -> R.string.auto_unknown
    }
