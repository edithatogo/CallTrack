// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import kotlinx.serialization.Serializable

@Serializable
private enum class RecordPane : NavKey {
    LIST,
    DETAIL,
    EDITOR,
}

/** The editor and selected record belong to the owner of this layout. */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
internal fun AdaptiveRecordReview(
    detailOpen: Boolean,
    editorOpen: Boolean,
    onBack: () -> Unit,
    list: @Composable ColumnScope.() -> Unit,
    detail: @Composable ColumnScope.() -> Unit,
    editor: @Composable ColumnScope.() -> Unit,
) {
    val stack =
        remember(detailOpen, editorOpen) {
            buildList<NavKey> {
                add(RecordPane.LIST)
                if (detailOpen) add(RecordPane.DETAIL)
                if (editorOpen) add(RecordPane.EDITOR)
            }
        }
    NavDisplay(
        backStack = stack,
        onBack = onBack,
        modifier = Modifier.fillMaxSize(),
        sceneStrategies = rememberListDetailScenes(),
        entryProvider =
            entryProvider {
                entry(RecordPane.LIST, metadata = ListDetailSceneStrategy.listPane()) {
                    ReviewPaneContent("record_list_pane", list)
                }
                entry(RecordPane.DETAIL, metadata = ListDetailSceneStrategy.detailPane()) {
                    ReviewPaneContent("record_detail_pane", detail)
                }
                entry(RecordPane.EDITOR, metadata = ListDetailSceneStrategy.detailPane()) {
                    ReviewPaneContent("record_editor_pane", editor)
                }
            },
    )
}

@Composable
private fun ReviewPaneContent(tag: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().testTag(tag).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}
