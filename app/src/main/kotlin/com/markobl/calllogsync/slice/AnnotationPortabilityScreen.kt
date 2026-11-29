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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.markobl.calllogsync.R

@Composable
internal fun AnnotationPortabilityScreen(model: AnnotationPortabilityViewModel = hiltViewModel()) {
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
    LifecycleResumeEffect(model.uiState) {
        onPauseOrDispose { model.pause() }
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    AnnotationPortabilityForm(
        state,
        onLoad = model::loadForExport,
        onImport = {
            model.chooseImport { input.launch(arrayOf(AnnotationBundleCodec.MIME_TYPE)) }
        },
        onSelection = model::changeSelection,
        onSave = { model.prepareExport { output.launch(it) } },
        onRestore = model::restoreSelected,
        onCancel = model::cancel,
    )
}

@Composable
internal fun AnnotationPortabilityForm(
    state: AnnotationPortabilityState,
    onLoad: () -> Unit,
    onImport: () -> Unit,
    onSelection: (Set<String>, Boolean) -> Unit,
    onSave: () -> Unit,
    onRestore: () -> Unit,
    onCancel: () -> Unit,
) {
    val enabled = !state.busy && !state.choosingDocument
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
                stringResource(R.string.portable_import),
                "portable_import",
                enabled,
                onImport,
            )
        }
        state.review?.let { review ->
            PortableReviewPanel(state, enabled, onSelection)
            val export = review.mode == PortableReviewMode.EXPORT
            ActionButton(
                stringResource(if (export) R.string.portable_save else R.string.portable_restore),
                if (export) "portable_save" else "portable_restore",
                state.canProceed,
                if (export) onSave else onRestore,
            )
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
