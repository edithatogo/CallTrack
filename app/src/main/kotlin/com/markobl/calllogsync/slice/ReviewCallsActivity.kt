// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.window.core.layout.WindowSizeClass
import com.markobl.calllogsync.R
import dagger.hilt.android.AndroidEntryPoint
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@AndroidEntryPoint
class ReviewCallsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setCallTrackNavigation(CallTrackRoute.Review)
    }
}

private class ReviewForm(private val context: Context) {
    private val writer = ReviewedCallWriter(context)
    var accounts by mutableStateOf(emptyList<AccountOption>())
    var choices by mutableStateOf(emptyList<AndroidCalendarSink.Choice>())
    var selected by mutableStateOf(emptySet<String>())
    var calendar by mutableStateOf<AndroidCalendarSink.Choice?>(null)
    var reviews by mutableStateOf(emptyList<ReviewCandidate>())
    var activation by mutableStateOf<ActivationControl.Settings?>(null)
    var preview by mutableStateOf<ReviewedCalls?>(null)
    var message by mutableStateOf("")
    var busy by mutableStateOf(false)
    var job: Job? = null
    val labels
        get() = calendarChoiceLabels(choices, context.getString(R.string.slice_unnamed_calendar))

    fun label(id: String) =
        accounts.firstOrNull { it.token == id }?.name
            ?: context.getString(R.string.source_unavailable)

    suspend fun load() {
        val data =
            withContext(Dispatchers.IO) {
                check(context.unlocked())
                val settings = AndroidSettingsStore(context).read()
                val options = sourceOptions(context, settings.reviewsList.map { it.source }.toSet())
                Triple(options, AndroidCalendarSink(context).choices(), settings)
            }
        accounts = data.first
        choices = data.second
        activation =
            if (data.third.hasAutomatic()) {
                AndroidActivationStore.decode(data.third.automatic)
            } else {
                null
            }
        reviews = data.third.reviewsList
        val prior = calendar
        calendar = choices.firstOrNull {
            if (prior != null) {
                it.id == prior.id && it.binding == prior.binding
            } else {
                data.third.hasSelectedCalendar() && it.id == data.third.selectedCalendar
            }
        }
        selected = selected.intersect(accounts.map { it.token }.toSet())
    }

    suspend fun prepare(latest: Boolean) {
        val target = checkNotNull(calendar)
        val plan = writer.preview(selected, target.id, checkNotNull(target.binding), latest)
        if (plan.rows.isEmpty()) {
            message =
                context.getString(
                    if (plan.partial) R.string.review_limited else R.string.review_empty,
                )
        } else {
            preview = plan
        }
    }

    suspend fun confirm(plan: ReviewedCalls) {
        preview = null
        check(
            selected == plan.sources &&
                calendar?.binding == plan.binding &&
                calendar?.id == plan.calendar,
        )
        message = context.getString(R.string.review_result, writer.confirm(plan), plan.rows.size)
    }

    suspend fun decide(candidate: ReviewCandidate, approve: Boolean) {
        val store = RouteReviewStore(context)
        withContext(Dispatchers.IO) {
            if (approve) {
                check(store.approve(candidate) == DeliveryEvidence.LOCAL_READBACK)
            } else {
                store.dismiss(candidate)
            }
            refreshAmbient(context)
        }
        if (approve) message = context.getString(R.string.local_verified)
        load()
    }
}

@Composable
internal fun ColumnScope.ReviewCallsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failure = stringResource(R.string.review_failed)
    val form = remember(context) { ReviewForm(context) }
    fun run(action: suspend () -> Unit) {
        if (form.busy) return
        form.busy = true
        form.message = ""
        form.job = scope.launch {
            try {
                action()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: RuntimeException) {
                form.message = failure
            } finally {
                form.busy = false
            }
        }
    }
    LifecycleResumeEffect(form) {
        run { form.load() }
        onPauseOrDispose {
            form.job?.cancel()
            form.preview = null
            form.reviews = emptyList()
            form.choices = emptyList()
            form.accounts = emptyList()
            form.busy = false
        }
    }
    if (form.message.isNotEmpty()) Text(form.message)
    PendingCalls(form, ::run)
    ReviewSelection(form, ::run)
    PreviewDialog(form, ::run)
}

private const val PENDING_PAGE = 20

private typealias ReviewAction = (suspend () -> Unit) -> Unit

private fun ReviewForm.canApprove(candidate: ReviewCandidate): Boolean {
    val current = activation ?: return false
    if (candidate.held || !current.enabled || current.generation != candidate.generation) {
        return false
    }
    if (candidate.source in current.heldSources[candidate.calendar].orEmpty()) return false
    return choices.any { it.id == candidate.calendar && it.binding == candidate.binding }
}

@Composable
private fun ColumnScope.PendingCalls(form: ReviewForm, run: ReviewAction) {
    if (form.reviews.isNotEmpty()) SectionHeading(stringResource(R.string.review_pending))
    form.reviews.take(PENDING_PAGE).forEachIndexed { index, candidate ->
        StatusCard {
            val target =
                form.labels[candidate.calendar]
                    ?: stringResource(R.string.auto_destination_unavailable)
            val time = DateFormat.getDateTimeInstance().format(Date(candidate.start))
            Text("${form.label(candidate.source)} · $time → $target")
            val active = form.activation
            val details =
                active?.routingRules?.get(candidate.calendar)?.callerDetails ?: CallerDetails.FULL
            Text(stringResource(R.string.review_policy, details.name))
            if (!form.canApprove(candidate)) {
                Text(stringResource(R.string.review_held))
            } else {
                ActionButton(
                    stringResource(R.string.review_approve),
                    "review_approve_$index",
                    !form.busy,
                    { run { form.decide(candidate, true) } },
                )
            }
            ActionButton(
                stringResource(R.string.review_cancel),
                "review_dismiss_$index",
                !form.busy,
                { run { form.decide(candidate, false) } },
                ButtonStyle.Text,
            )
        }
    }
}

@Composable
private fun ColumnScope.ReviewSelection(form: ReviewForm, run: ReviewAction) {
    val wide =
        currentWindowAdaptiveInfoV2()
            .windowSizeClass
            .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    if (wide) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) { ReviewSourcePicker(form) }
            Column(Modifier.weight(1f)) { ReviewCalendarPicker(form) }
        }
    } else {
        ReviewSourcePicker(form)
        ReviewCalendarPicker(form)
    }
    val ready = form.selected.isNotEmpty() && form.calendar != null && !form.busy
    ActionButton(
        stringResource(R.string.review_latest),
        "preview_latest",
        ready,
        { run { form.prepare(true) } },
    )
    ActionButton(
        stringResource(R.string.review_history),
        "preview_combined",
        ready,
        { run { form.prepare(false) } },
        ButtonStyle.Tonal,
    )
}

@Composable
private fun PreviewDialog(form: ReviewForm, run: ReviewAction) {
    val resources = LocalResources.current
    form.preview?.let { plan ->
        val target = form.labels[plan.calendar].orEmpty()
        val body = buildList {
            add(resources.getString(R.string.review_scope, plan.rows.size, target, plan.excluded))
            add(resources.getString(R.string.review_policy, plan.details.name))
            if (plan.partial) add(resources.getString(R.string.review_partial))
            for (row in plan.rows) {
                add(
                    "${form.label(
                    row.source,
                )} · ${DateFormat.getDateTimeInstance().format(Date(row.start))}",
                )
            }
        }
            .joinToString("\n")
        ConfirmationDialog(
            title = stringResource(R.string.review_title),
            message = body,
            actionLabel = stringResource(R.string.review_confirm),
            onConfirm = { run { form.confirm(plan) } },
            onDismiss = { form.preview = null },
        )
    }
}

@Composable
private fun ReviewSourcePicker(form: ReviewForm) {
    val context = LocalContext.current
    CalendarDestinationPicker(
        state =
            CalendarDestinationUiState(
                options = form.accounts.map { it.option(context) },
                checkedTokens = form.selected,
                enabled = !form.busy,
            ),
        chooseLabel = stringResource(R.string.review_choose),
        tagPrefix = "combined_sources",
    ) { token ->
        form.selected = if (token in form.selected) form.selected - token else form.selected + token
    }
}

@Composable
private fun ReviewCalendarPicker(form: ReviewForm) {
    CalendarDestinationPicker(
        state =
            CalendarDestinationUiState(
                options =
                    form.labels.map { CalendarDestinationOption(it.key.toString(), it.value) },
                selectedToken = form.calendar?.id?.toString(),
                enabled = !form.busy,
            ),
        chooseLabel = stringResource(R.string.slice_choose),
        tagPrefix = "combined_calendar",
    ) { token ->
        form.calendar = form.choices.firstOrNull { it.id.toString() == token }
    }
}
