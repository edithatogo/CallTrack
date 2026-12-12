// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.sensitiveContent
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.markobl.calllogsync.R

@Composable
internal fun CallbackPortabilityScreen(model: CallbackPortabilityViewModel = hiltViewModel()) {
    val format = AnnotationDocumentFormat.CALLBACKS
    val input =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            model.readImport(it?.toString())
        }
    val output =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mime)) {
            model.saveExport(it?.toString(), format)
        }
    LifecycleResumeEffect(model.uiState) {
        onPauseOrDispose { model.pause() }
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    CallbackPortabilityForm(
        state,
        onLoad = model::loadForExport,
        onImport = {
            model.chooseImport(format) {
                input.launch(arrayOf(format.mime, "application/octet-stream"))
            }
        },
        onSelection = model::changeSelection,
        onExport = { model.prepareExport() },
        onRestore = model::restoreSelected,
        onCancel = model::cancel,
    )
    state.passphraseFor?.let { mode ->
        AnnotationBackupPassphraseDialog(
            exporting = mode == PortableReviewMode.EXPORT,
            onClose = model::cancel,
            onSubmit = { passphrase -> model.submitPassphrase(passphrase) { output.launch(it) } },
        )
    }
}

@Composable
internal fun CallbackPortabilityForm(
    state: PortableArchiveState<PortableCallback>,
    onLoad: () -> Unit,
    onImport: () -> Unit,
    onSelection: (Set<String>, Boolean) -> Unit,
    onExport: () -> Unit,
    onRestore: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.callback_transfer_intro))
        Text(
            stringResource(state.status),
            Modifier.testTag("callback_transfer_status").semantics {
                liveRegion = LiveRegionMode.Polite
            },
        )
        state.restored?.let {
            Text(
                stringResource(
                    R.string.portable_restore_result,
                    it.imported,
                    it.unchanged,
                    it.conflicts,
                ),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(
                stringResource(R.string.callback_transfer_load),
                "callback_transfer_load",
                state.enabled,
                onLoad,
            )
            ActionButton(
                stringResource(R.string.callback_transfer_import),
                "callback_transfer_import",
                state.enabled,
                onImport,
                style = ButtonStyle.Outlined,
            )
        }
        CallbackTransferReview(state, onSelection, onExport, onRestore)
        ActionButton(
            stringResource(R.string.portable_cancel),
            "callback_transfer_cancel",
            !state.choosingDocument,
            onCancel,
            style = ButtonStyle.Outlined,
        )
    }
}

@Composable
private fun CallbackTransferReview(
    state: PortableArchiveState<PortableCallback>,
    onSelection: (Set<String>, Boolean) -> Unit,
    onExport: () -> Unit,
    onRestore: () -> Unit,
) {
    val review = state.review ?: return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AuthoredArchiveReviewPanel(
            state,
            state.enabled,
            onSelection,
            R.string.callback_transfer_record,
        ) {
            CallbackTransferSummary(it)
        }
        if (review.mode == PortableReviewMode.EXPORT) {
            ActionButton(
                stringResource(R.string.portable_save_encrypted),
                "callback_transfer_export",
                state.canProceed,
                onExport,
            )
        } else {
            ActionButton(
                stringResource(R.string.callback_transfer_restore),
                "callback_transfer_restore",
                state.canProceed,
                onRestore,
            )
        }
    }
}

@Composable
private fun CallbackTransferSummary(record: PortableCallback) {
    Column(Modifier.sensitiveContent(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(record.label)
        record.number?.let { Text(it) }
        val completed = record.completedAt
        Text(
            stringResource(
                if (completed == null) {
                    R.string.callback_transfer_due
                } else {
                    R.string.callback_transfer_completed
                },
                CallbackPresentation.time(completed ?: record.dueAt, record.timezone),
            ),
        )
    }
}
