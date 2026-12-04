// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.markobl.calllogsync.R

@Composable
internal fun AnnotationPortabilityScreen(
    onOpenCallbackTransfer: () -> Unit,
    onOpenPrivacy: () -> Unit,
    model: AnnotationPortabilityViewModel = hiltViewModel(),
) {
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    if (settingsOpen) {
        PortableSettingsScreen(onClose = { settingsOpen = false })
        return
    }
    val input =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            model.readImport(it?.toString())
        }
    val output =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(AnnotationBundleCodec.MIME_TYPE),
        ) {
            model.saveExport(it?.toString())
        }
    val encryptedOutput =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(EncryptedAnnotationBackup.MIME_TYPE),
        ) {
            model.saveExport(it?.toString(), AnnotationDocumentFormat.ENCRYPTED)
        }
    LifecycleResumeEffect(model.uiState) {
        onPauseOrDispose { model.pause() }
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AnnotationPortabilityForm(
            state,
            onLoad = model::loadForExport,
            onImport = { format ->
                model.chooseImport(format) { input.launch(format.openDocumentMimeTypes()) }
            },
            onSelection = model::changeSelection,
            onSave = { model.prepareExport { output.launch(it) } },
            onEncrypt = { model.prepareExport() },
            onRestore = model::restoreSelected,
            onCancel = model::cancel,
        )
        state.passphraseFor?.let { mode ->
            AnnotationBackupPassphraseDialog(
                exporting = mode == PortableReviewMode.EXPORT,
                onClose = model::cancel,
                onSubmit = { passphrase ->
                    model.submitPassphrase(passphrase) { encryptedOutput.launch(it) }
                },
            )
        }
        PortableDestinations(
            enabled = state.enabled && state.review == null,
            onOpenSettings = {
                model.cancel()
                settingsOpen = true
            },
            onOpenCallbackTransfer = onOpenCallbackTransfer,
            onOpenPrivacy = onOpenPrivacy,
        )
    }
}

@Composable
private fun PortableDestinations(
    enabled: Boolean,
    onOpenSettings: () -> Unit,
    onOpenCallbackTransfer: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionButton(
            stringResource(R.string.settings_portable_open),
            "settings_portable_open",
            enabled,
            onOpenSettings,
            style = ButtonStyle.Outlined,
        )
        ActionButton(
            stringResource(R.string.callback_transfer_title),
            "callback_transfer_open",
            enabled,
            onOpenCallbackTransfer,
            style = ButtonStyle.Outlined,
        )
        ActionButton(
            stringResource(R.string.authored_privacy_title),
            "authored_privacy_open",
            enabled,
            onOpenPrivacy,
            style = ButtonStyle.Outlined,
        )
    }
}

private fun AnnotationDocumentFormat.openDocumentMimeTypes(): Array<String> =
    if (this == AnnotationDocumentFormat.ENCRYPTED) {
        arrayOf(mime, "application/octet-stream")
    } else {
        arrayOf(mime)
    }

@Composable
internal fun AnnotationPortabilityForm(
    state: AnnotationPortabilityState,
    onLoad: () -> Unit,
    onImport: (AnnotationDocumentFormat) -> Unit,
    onSelection: (Set<String>, Boolean) -> Unit,
    onSave: () -> Unit,
    onEncrypt: () -> Unit,
    onRestore: () -> Unit,
    onCancel: () -> Unit,
) {
    val enabled = state.enabled
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.portable_intro))
        Text(stringResource(R.string.portable_sensitive))
        Text(stringResource(R.string.portable_scope))
        Text(stringResource(state.status), Modifier.testTag("portable_status"))
        state.restored?.let {
            Text(
                stringResource(
                    R.string.portable_restore_result,
                    it.imported,
                    it.unchanged,
                    it.conflicts,
                ),
                Modifier.testTag("portable_restore_result"),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(stringResource(R.string.portable_load), "portable_load", enabled, onLoad)
            ActionButton(
                stringResource(R.string.portable_import_encrypted),
                "portable_import_encrypted",
                enabled,
                { onImport(AnnotationDocumentFormat.ENCRYPTED) },
                style = ButtonStyle.Tonal,
            )
            ActionButton(
                stringResource(R.string.portable_import),
                "portable_import",
                enabled,
                { onImport(AnnotationDocumentFormat.JSON) },
                style = ButtonStyle.Outlined,
            )
        }
        state.review?.let { review ->
            PortableReviewPanel(state, enabled, onSelection)
            PortableCompletionButtons(review.mode, state.canProceed, onSave, onEncrypt, onRestore)
        }
        ActionButton(
            stringResource(R.string.portable_cancel),
            "portable_cancel",
            !state.choosingDocument,
            onCancel,
            style = ButtonStyle.Outlined,
        )
        Text(stringResource(R.string.portable_privacy))
    }
}

@Composable
private fun PortableCompletionButtons(
    mode: PortableReviewMode,
    enabled: Boolean,
    onSave: () -> Unit,
    onEncrypt: () -> Unit,
    onRestore: () -> Unit,
) {
    if (mode == PortableReviewMode.RESTORE) {
        ActionButton(
            stringResource(R.string.portable_restore),
            "portable_restore",
            enabled,
            onRestore,
        )
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(
                stringResource(R.string.portable_save_encrypted),
                "portable_save_encrypted",
                enabled,
                onEncrypt,
            )
            ActionButton(
                stringResource(R.string.portable_save),
                "portable_save",
                enabled,
                onSave,
                style = ButtonStyle.Outlined,
            )
        }
    }
}
