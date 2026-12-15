// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.markobl.calllogsync.R
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal enum class ColourMode {
    Loading,
    Lagoon,
    Android,
    Unavailable,
}

@Composable
internal fun AppAppearance(content: @Composable (ColourMode) -> Unit) {
    val context = LocalContext.current
    val preference =
        remember(context) {
            AndroidSettingsStore(context)
                .data
                .map { if (it.useAndroidColours) ColourMode.Android else ColourMode.Lagoon }
                .distinctUntilChanged()
                .catch { error ->
                    if (error is CancellationException) throw error
                    if (error !is IOException && error !is RuntimeException) throw error
                    emit(ColourMode.Unavailable)
                }
        }
    val mode by preference.collectAsStateWithLifecycle(initialValue = ColourMode.Loading)
    CallTrackTheme(mode) { content(mode) }
}

@Composable
internal fun androidColourScheme(dark: Boolean): ColorScheme {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, dark, configuration) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
}

@Composable
internal fun AppearanceSettings(activity: ComponentActivity, mode: ColourMode) {
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    if (mode == ColourMode.Loading) return
    SectionHeading(stringResource(R.string.appearance_title))
    if (mode == ColourMode.Unavailable) {
        Text(stringResource(R.string.appearance_unavailable))
        return
    }
    ColourSwitch(mode == ColourMode.Android, enabled = !saving) { useAndroid ->
        saving = true
        failed = false
        activity.lifecycleScope.launch {
            try {
                AndroidSettingsStore(activity).setAndroidColours(useAndroid)
            } catch (_: IOException) {
                failed = true
            } finally {
                saving = false
            }
        }
    }
    if (failed) {
        Text(
            stringResource(R.string.appearance_failed),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
internal fun ColourSwitch(checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("appearance_android")
                    .toggleable(
                        checked,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = onChange,
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    stringResource(R.string.appearance_android),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(R.string.appearance_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
    }
}
