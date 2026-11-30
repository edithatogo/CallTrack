// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.markobl.calllogsync.R

@Composable
internal fun AnnotationBackupPassphraseDialog(
    exporting: Boolean,
    onClose: () -> Unit,
    onSubmit: (CharArray) -> Unit,
) {
    val passphrase = remember { TextFieldState() }
    val confirmation = remember { TextFieldState() }
    DisposableEffect(passphrase, confirmation) {
        onDispose {
            passphrase.erase()
            confirmation.erase()
        }
    }
    val label = if (exporting) R.string.portable_passphrase_create else R.string.portable_unlock
    val ready =
        if (exporting) {
            EncryptedAnnotationBackup.strongEnough(passphrase.text) &&
                passphrase.text.sameText(confirmation.text)
        } else {
            passphrase.text.isNotEmpty()
        }
    AlertDialog(
        onDismissRequest = onClose,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        title = { Text(stringResource(label)) },
        text = { BackupPassphraseInput(exporting, passphrase, confirmation) },
        confirmButton = {
            ActionButton(
                stringResource(
                    if (exporting) R.string.portable_passphrase_next else R.string.portable_unlock,
                ),
                "portable_submit_passphrase",
                ready,
                {
                    val text = passphrase.text
                    val secret = CharArray(text.length) { text[it] }
                    passphrase.erase()
                    confirmation.erase()
                    onSubmit(secret)
                },
                style = ButtonStyle.Text,
            )
        },
        dismissButton = {
            ActionButton(
                stringResource(android.R.string.cancel),
                "portable_cancel_passphrase",
                true,
                onClose,
                style = ButtonStyle.Text,
            )
        },
    )
}

@Composable
private fun BackupPassphraseInput(
    exporting: Boolean,
    passphrase: TextFieldState,
    confirmation: TextFieldState,
) {
    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (exporting) {
            Text(
                pluralStringResource(
                    R.plurals.portable_passphrase_guidance,
                    EncryptedAnnotationBackup.MIN_PASSPHRASE_LENGTH,
                    EncryptedAnnotationBackup.MIN_PASSPHRASE_LENGTH,
                ),
            )
        }
        BackupPassphraseField(passphrase, confirmation = false)
        if (exporting) BackupPassphraseField(confirmation, confirmation = true)
    }
}

@Composable
private fun BackupPassphraseField(state: TextFieldState, confirmation: Boolean) {
    val label =
        if (confirmation) {
            R.string.portable_passphrase_confirm
        } else {
            R.string.portable_passphrase
        }
    OutlinedSecureTextField(
        state,
        Modifier.fillMaxWidth()
            .testTag(
                if (confirmation) "portable_passphrase_confirmation" else "portable_passphrase",
            ),
        inputTransformation =
            InputTransformation.maxLengthReject(EncryptedAnnotationBackup.MAX_PASSPHRASE_LENGTH),
        textObfuscationMode = TextObfuscationMode.Hidden,
        label = { Text(stringResource(label)) },
    )
}

private fun TextFieldState.erase() = edit { replace(0, length, "") }

private fun CharSequence.sameText(other: CharSequence): Boolean =
    length == other.length && indices.all { this[it] == other[it] }
