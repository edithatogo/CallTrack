// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.markobl.calllogsync.R
import java.time.ZoneId

@Composable
internal fun AuthoredPrivacyScreen(model: AuthoredPrivacyViewModel = hiltViewModel()) {
    LifecycleResumeEffect(model.uiState) { onPauseOrDispose { model.clearUnconfirmed() } }
    val state by model.uiState.collectAsStateWithLifecycle()
    AuthoredPrivacyForm(
        state,
        model::chooseKind,
        model::chooseRange,
        model::preview,
        model::confirm,
        model::reset,
    )
}

@Composable
internal fun AuthoredPrivacyForm(
    state: AuthoredPrivacyState,
    onKind: (AuthoredKind) -> Unit,
    onRange: (RetentionRange) -> Unit,
    onPreview: () -> Unit,
    onConfirm: () -> Unit,
    onReset: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.authored_privacy_scope))
        when (state) {
            is AuthoredPrivacyState.Choose -> PrivacyChoices(state, onKind, onRange, onPreview)

            is AuthoredPrivacyState.Review -> PrivacyReview(state, onConfirm, onReset)

            is AuthoredPrivacyState.Complete -> PrivacyResult(state.result, onReset)

            AuthoredPrivacyState.Loading ->
                PrivacyStatus(stringResource(R.string.authored_privacy_loading))

            AuthoredPrivacyState.Deleting ->
                PrivacyStatus(stringResource(R.string.authored_privacy_deleting))

            AuthoredPrivacyState.Failed -> PrivacyResult(null, onReset)
        }
    }
}

@Composable
private fun PrivacyChoices(
    state: AuthoredPrivacyState.Choose,
    onKind: (AuthoredKind) -> Unit,
    onRange: (RetentionRange) -> Unit,
    onPreview: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeading(stringResource(R.string.authored_privacy_kind))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AuthoredKind.entries.forEach { kind ->
                FilterChip(
                    selected = state.kind == kind,
                    onClick = { onKind(kind) },
                    label = { Text(authoredKindLabel(kind)) },
                    modifier =
                        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("authored_privacy_kind_${kind.name.lowercase()}"),
                )
            }
        }
        SectionHeading(stringResource(R.string.authored_privacy_age))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RetentionRange.entries.forEach { range ->
                FilterChip(
                    selected = state.range == range,
                    onClick = { onRange(range) },
                    label = { Text(retentionRangeLabel(range)) },
                    modifier =
                        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("authored_privacy_range_${range.name.lowercase()}"),
                )
            }
        }
        if (state.kind == AuthoredKind.CALLBACKS) {
            Text(stringResource(R.string.authored_privacy_callback_age))
        }
        ActionButton(
            stringResource(R.string.authored_privacy_preview),
            "authored_privacy_preview",
            state.kind != null && state.range != null,
            onPreview,
        )
    }
}

@Composable
private fun PrivacyReview(
    state: AuthoredPrivacyState.Review,
    onConfirm: () -> Unit,
    onReset: () -> Unit,
) {
    StatusCard {
        SectionHeading(authoredKindLabel(state.scope.kind))
        Text(retentionRangeLabel(state.scope.range))
        state.cutoff?.let {
            Text(
                stringResource(
                    R.string.authored_privacy_cutoff,
                    CallbackPresentation.time(it, ZoneId.systemDefault().id),
                ),
            )
        }
        PrivacyStatus(stringResource(R.string.authored_privacy_count, state.count))
        ActionButton(
            stringResource(R.string.authored_privacy_confirm),
            "authored_privacy_confirm",
            state.count > 0,
            onConfirm,
            style = ButtonStyle.Outlined,
        )
        ActionButton(
            stringResource(android.R.string.cancel),
            "authored_privacy_cancel",
            true,
            onReset,
            style = ButtonStyle.Text,
        )
    }
}

@Composable
private fun PrivacyResult(result: ErasureResult?, onReset: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PrivacyStatus(
            if (result == null) {
                stringResource(R.string.authored_privacy_failed)
            } else {
                stringResource(
                    R.string.authored_privacy_result,
                    result.deleted,
                    result.skipped,
                    result.cleanupPending,
                )
            },
        )
        ActionButton(
            stringResource(R.string.authored_privacy_choose_again),
            "authored_privacy_choose_again",
            true,
            onReset,
        )
    }
}

@Composable
private fun PrivacyStatus(label: String) {
    Text(
        label,
        Modifier.testTag("authored_privacy_status").semantics {
            liveRegion = LiveRegionMode.Polite
        },
    )
}

@Composable
@ReadOnlyComposable
private fun authoredKindLabel(kind: AuthoredKind): String =
    stringResource(
        when (kind) {
            AuthoredKind.ANNOTATIONS -> R.string.annotations_title
            AuthoredKind.CALLBACKS -> R.string.callback_title
        },
    )

@Composable
@ReadOnlyComposable
private fun retentionRangeLabel(range: RetentionRange): String =
    range.days?.let { pluralStringResource(R.plurals.authored_privacy_older, it, it) }
        ?: stringResource(R.string.authored_privacy_all)
