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
    val sections: RoutingSections = RoutingSections(),
    val routesEnabled: Boolean = false,
    val routeSummary: String = "",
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

    private var calendarLabels = emptyMap<Long, String>()
    private var availableBindings = emptyMap<Long, String>()
    private var appSources = emptyList<AccountOption>()
    private var verifiedRoutes = emptySet<Pair<Long, String>>()
    private var draft: RouteDraft? = null
    private val routing
        get() = draft ?: RouteDraft()

    private var loadedSettings: ActivationControl.Settings? = null
    private var calendarTokens = emptyMap<Long, String>()
    private var busy = false
    private var resumed = false
    private var initialised = false
    private var reloadRequested = false
    private var reloadReconcile = false
    private var hasDraftCallTypes = false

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
        val retained = routing.destinations.values.flatten().toSet()
        viewModelScope.launch(worker) {
            try {
                val settings = AndroidActivationStore(context).checkedSettings(context)
                if (reconcile && settings?.enabled == true) AutomaticScheduling.reconcile(context)
                val loaded =
                    if (calendarAccess()) AndroidCalendarSink(context).choices() else emptyList()
                val apps =
                    sourceOptions(
                        context,
                        settings?.destinations.orEmpty().values.flatten().toSet() + retained,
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
                    showLoadedSettings(settings, loaded, apps, summary, workerStatus)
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
    fun editRoute(edit: RouteEdit) {
        if (!editable() || !calendarAccess()) return
        val row =
            form.sections.items
                .firstOrNull { it.source == edit.source }
                ?.rows
                ?.firstOrNull { it.token == edit.destination } ?: return
        if (!row.available && edit.choice != RouteChoice.OFF) return
        val calendar =
            calendarTokens.entries.singleOrNull { it.value == edit.destination }?.key ?: return
        dismissReview()
        rulesEditor.invalidate()
        draft = routing.edit(calendar, availableBindings[calendar], edit.source, edit.choice)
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
        val destinations = routing.destinations
        val callTypes = form.callTypes
        val directionLabels =
            context.callTypeLabels(callTypes.incoming, callTypes.outgoing, callTypes.missed)
        val message =
            listOf(
                    context.getString(R.string.auto_confirm),
                    form.routeSummary,
                    context.getString(R.string.auto_confirm_types, directionLabels),
                    reviewedRules.message,
                )
                .joinToString("\n\n")
        approval =
            PendingActivation(
                AutomaticActivationReview(message),
                destinations,
                routing.bindings,
                routing.reviews,
                routing.held,
                loadedSettings,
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
            synchronized(DurableDelivery.DELIVERY_LOCK) {
                val current = AndroidActivationStore(context).get()
                check(current?.same(pending.previous) ?: (pending.previous == null))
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
                    pending.held,
                )
            }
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
            routing.destinations,
            calendarTokens.mapValues { (id, token) ->
                CalendarDestinationOption(token, calendarLabel(id, routing.bindings))
            },
            callTypes,
            !busy && hasAccess,
            routing.held,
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
                                routing.destinations.any { (id, sources) ->
                                    sources.any { it !in routing.held[id].orEmpty() }
                                } &&
                                routing.bindings.keys == routing.destinations.keys &&
                                hasAccess &&
                                (callTypes.incoming || callTypes.outgoing || callTypes.missed),
                        pauseEnabled = !busy,
                        refreshEnabled = true,
                    ),
                routesEnabled = controlsEnabled && hasCalendarAccess,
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
    ) {
        busy = false
        appSources = apps
        calendarLabels =
            calendarChoiceLabels(loaded, context.getString(R.string.slice_unnamed_calendar))
        availableBindings = loaded.associate { it.id to checkNotNull(it.binding) }
        verifiedRoutes =
            verifiedRoutes.filterTo(mutableSetOf()) { (id, _) ->
                id in availableBindings &&
                    settings?.calendarBindings?.get(id) == availableBindings[id]
            }
        rulesEditor.load(settings)
        form = form.copy(status = workStatus(settings, summary, worker))
        loadedSettings = settings
        restoreRoutingDraft(settings)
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

                settings.destinations.values.singleOrNull() == setOf(CallRecord.PHONE) &&
                    settings.heldSources.isEmpty() &&
                    settings.reviewSources.isEmpty() ->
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
                            settings.heldSources,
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

    private fun restoreRoutingDraft(settings: ActivationControl.Settings?) {
        if (!calendarAccess()) {
            calendarTokens = emptyMap()
            return
        }
        val prior = draft ?: settings?.toDraft() ?: RouteDraft()
        val unavailable = appSources.filterNot { it.available }.map { it.token }.toSet()
        val saved = prior.reconcile(availableBindings, unavailable)
        val priorHolds = settings?.heldSources.orEmpty()
        val holds =
            saved.destinations
                .mapValues { (id, sources) ->
                    saved.held[id].orEmpty() + sources.intersect(priorHolds[id].orEmpty())
                }
                .filterValues { it.isNotEmpty() }
        draft =
            saved.copy(
                bindings =
                    availableBindings.filterKeys { it in saved.destinations } + prior.bindings,
                held = holds,
            )
        calendarTokens =
            (availableBindings.keys + saved.destinations.keys).associateWith {
                UUID.randomUUID().toString()
            }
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
        form =
            form.copy(
                sections =
                    RoutingSections(
                        appSources.map { account ->
                            RouteSection(
                                account.token,
                                account.name,
                                account.coverageLabel(context),
                                calendarTokens.mapNotNull { (id, token) ->
                                    routeRow(id, token, account)
                                },
                            )
                        },
                    ),
                routeSummary =
                    if (calendarAccess()) {
                        routeSummary(
                            routing.destinations,
                            routing.bindings,
                            routing.reviews,
                            routing.held,
                        )
                    } else {
                        ""
                    },
            )
        updateControls()
    }

    private fun routeRow(id: Long, token: String, account: AccountOption): RouteRow? {
        val source = account.token
        val choice = routing.choice(id, source)
        val bound =
            id in availableBindings &&
                (id !in routing.bindings || routing.bindings[id] == availableBindings[id])
        val available = account.available && bound
        if (!available && choice == RouteChoice.OFF) return null
        val reason =
            when {
                !bound -> R.string.routes_held_calendar
                !account.available -> R.string.routes_held_account
                source in routing.held[id].orEmpty() -> R.string.routes_held_confirm
                else -> null
            }
        return RouteRow(
            token,
            calendarLabel(id, routing.bindings),
            choice,
            available,
            reason?.let { context.getString(it) },
            context.getString(
                if (id to source in verifiedRoutes && bound) {
                    R.string.local_verified
                } else {
                    R.string.local_unknown
                },
            ),
        )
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
        reviews: Map<Long, Set<String>>,
        held: Map<Long, Set<String>>,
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
                        if (
                            calendar to id in verifiedRoutes &&
                                expected[calendar] == availableBindings[calendar]
                        ) {
                            R.string.local_verified
                        } else {
                            R.string.local_unknown
                        }
                    val label =
                        appSources.firstOrNull { it.token == id }?.option(context)?.label
                            ?: sourceLabel(id)
                    val status =
                        if (id in held[calendar].orEmpty()) {
                            context.getString(R.string.routes_held)
                        } else {
                            null
                        }
                    listOfNotNull(
                            label,
                            context.getString(mode),
                            status,
                            context.getString(verified),
                        )
                        .joinToString(" · ")
                },
            )
        }

    private fun restoreState(saved: Bundle?) {
        if (saved == null) return
        fun routes(name: String): Map<Long, Set<String>> =
            saved
                .getBundle(name)
                ?.let { values ->
                    values.keySet().associate {
                        it.toLong() to values.getStringArrayList(it).orEmpty().toSet()
                    }
                }
                .orEmpty()
        if (saved.containsKey(STATE_DESTINATIONS)) {
            draft =
                RouteDraft(
                    routes(STATE_DESTINATIONS),
                    saved
                        .getBundle(STATE_BINDINGS)
                        ?.let { values ->
                            values.keySet().associate {
                                it.toLong() to checkNotNull(values.getString(it))
                            }
                        }
                        .orEmpty(),
                    routes("route-review"),
                    routes("route-held"),
                )
        }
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
            fun selections(values: Map<Long, Set<String>>) =
                Bundle().apply {
                    values.forEach { (id, sources) ->
                        putStringArrayList(id.toString(), ArrayList(sources))
                    }
                }
            draft?.let { routes ->
                putBundle(STATE_DESTINATIONS, selections(routes.destinations))
                putBundle("route-review", selections(routes.reviews))
                putBundle("route-held", selections(routes.held))
                putBundle(
                    STATE_BINDINGS,
                    Bundle().apply {
                        routes.bindings.forEach { (id, binding) ->
                            putString(id.toString(), binding)
                        }
                    },
                )
            }
            putBoolean(STATE_INCOMING, form.callTypes.incoming)
            putBoolean(STATE_OUTGOING, form.callTypes.outgoing)
            putBoolean(STATE_MISSED, form.callTypes.missed)
        }

    private data class PendingActivation(
        val review: AutomaticActivationReview,
        val destinations: Map<Long, Set<String>>,
        val bindings: Map<Long, String>,
        val reviews: Map<Long, Set<String>>,
        val held: Map<Long, Set<String>>,
        val previous: ActivationControl.Settings?,
        val callTypes: AutomaticCallTypesUiState,
        val rules: ReviewedRoutingRules,
    )

    private companion object {
        const val STATE_DRAFT = "automatic-draft"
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
