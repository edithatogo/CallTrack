// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.PaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.LocalListDetailSceneScope
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.ui.NavDisplay
import com.markobl.calllogsync.R
import kotlinx.serialization.Serializable

@Serializable
internal sealed interface CallTrackRoute : NavKey {
    @Serializable data object Review : CallTrackRoute

    @Serializable data object Manual : CallTrackRoute

    @Serializable data object Automatic : CallTrackRoute

    @Serializable data object Import : CallTrackRoute

    @Serializable data object Recovery : CallTrackRoute

    @Serializable data object Journal : CallTrackRoute

    @Serializable data object FollowUp : CallTrackRoute

    @Serializable data object Annotations : CallTrackRoute

    @Serializable data object AnnotationPortability : CallTrackRoute

    @Serializable data object CallbackPortability : CallTrackRoute

    @Serializable data object AuthoredPrivacy : CallTrackRoute

    @Serializable data class Callbacks(val annotationId: String? = null) : CallTrackRoute
}

internal fun MutableList<NavKey>.selectSettingsSection(section: CallTrackRoute) {
    when (last()) {
        section -> Unit

        CallTrackRoute.Automatic -> add(section)

        CallTrackRoute.Import,
        CallTrackRoute.Recovery -> {
            if (getOrNull(lastIndex - 1) != CallTrackRoute.Automatic) return
            if (section == CallTrackRoute.Automatic) {
                removeAt(lastIndex)
            } else {
                this[lastIndex] = section
            }
        }
    }
}

private fun MutableList<NavKey>.openFrom(expected: CallTrackRoute, next: CallTrackRoute) {
    if (last() == expected) add(next)
}

internal fun ComponentActivity.setCallTrackNavigation(root: CallTrackRoute) {
    setCallTrackContent { CallTrackNavigation(this, root) }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun CallTrackNavigation(activity: ComponentActivity, root: CallTrackRoute) {
    val stack = rememberNavBackStack(root)
    val popEntry: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    val navigateUp: () -> Unit = {
        if (stack.size > 1) {
            popEntry()
        } else {
            activity.finish()
        }
    }
    NavDisplay(
        backStack = stack,
        onBack = popEntry,
        sceneStrategies = rememberListDetailScenes(),
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider =
            entryProvider {
                entry<CallTrackRoute.Manual> {
                    ManualEntry(activity) { section ->
                        stack.openFrom(CallTrackRoute.Manual, section)
                    }
                }
                entry<CallTrackRoute.Automatic>(metadata = ListDetailSceneStrategy.listPane()) {
                    SettingsEntry(activity, stack.last(), navigateUp, stack::selectSettingsSection)
                }
                entry<CallTrackRoute.Review> {
                    CallTrackScaffold(R.string.review_title, navigateUp) { ReviewCallsScreen() }
                }
                entry<CallTrackRoute.Journal> {
                    JournalEntry(navigateUp) {
                        stack.openFrom(CallTrackRoute.Journal, CallTrackRoute.Annotations)
                    }
                }
                followUpEntry(stack, navigateUp)
                entry<CallTrackRoute.Annotations> {
                    AnnotationEntry(navigateUp) { section ->
                        stack.openFrom(CallTrackRoute.Annotations, section)
                    }
                }
                portabilityEntries(stack, navigateUp)
                entry<CallTrackRoute.Callbacks> { route ->
                    CallbackEntry(route.annotationId, navigateUp)
                }
                entry<CallTrackRoute.Import>(metadata = ListDetailSceneStrategy.detailPane()) {
                    SettingsDetail(R.string.import_open, navigateUp) {
                        HistoricalImportScreen(activity)
                    }
                }
                entry<CallTrackRoute.Recovery>(metadata = ListDetailSceneStrategy.detailPane()) {
                    SettingsDetail(R.string.recovery_title, navigateUp) {
                        ReceiptRecoveryScreen(activity)
                    }
                }
            },
    )
}

private fun EntryProviderScope<NavKey>.followUpEntry(
    stack: MutableList<NavKey>,
    navigateUp: () -> Unit,
) {
    entry<CallTrackRoute.FollowUp> {
        CallTrackScaffold(R.string.follow_up_title, navigateUp) {
            FollowUpOverviewScreen(
                onOpenSection = { section -> stack.openFrom(CallTrackRoute.FollowUp, section) },
            )
        }
    }
}

private fun EntryProviderScope<NavKey>.portabilityEntries(
    stack: MutableList<NavKey>,
    navigateUp: () -> Unit,
) {
    entry<CallTrackRoute.AnnotationPortability> {
        CallTrackScaffold(R.string.portable_title, navigateUp) {
            AnnotationPortabilityScreen(
                onOpenCallbackTransfer = {
                    stack.openFrom(
                        CallTrackRoute.AnnotationPortability,
                        CallTrackRoute.CallbackPortability,
                    )
                },
                onOpenPrivacy = {
                    stack.openFrom(
                        CallTrackRoute.AnnotationPortability,
                        CallTrackRoute.AuthoredPrivacy,
                    )
                },
            )
        }
    }
    entry<CallTrackRoute.CallbackPortability> {
        CallTrackScaffold(R.string.callback_transfer_title, navigateUp) {
            CallbackPortabilityScreen()
        }
    }
    entry<CallTrackRoute.AuthoredPrivacy> {
        CallTrackScaffold(R.string.authored_privacy_title, navigateUp) {
            AuthoredPrivacyScreen()
        }
    }
}

@Composable
private fun JournalEntry(navigateUp: () -> Unit, onOpenAnnotations: () -> Unit) {
    CallTrackScaffold(R.string.journal_title, navigateUp, scrollContent = false) {
        CallJournalScreen(onOpenAnnotations = onOpenAnnotations)
    }
}

@Composable
private fun AnnotationEntry(navigateUp: () -> Unit, onOpenSection: (CallTrackRoute) -> Unit) {
    CallTrackScaffold(R.string.annotations_title, navigateUp, scrollContent = false) {
        AnnotationScreen(
            onOpenPortability = { onOpenSection(CallTrackRoute.AnnotationPortability) },
            onOpenCallbacks = { annotationId ->
                onOpenSection(CallTrackRoute.Callbacks(annotationId))
            },
        )
    }
}

@Composable
private fun CallbackEntry(annotationId: String?, navigateUp: () -> Unit) {
    CallTrackScaffold(R.string.callback_title, navigateUp) { CallbackQueueScreen(annotationId) }
}

@Composable
private fun ManualEntry(activity: ComponentActivity, openSection: (CallTrackRoute) -> Unit) {
    CallTrackScaffold(R.string.calltrack_title, onNavigateUp = null) {
        NavigationItem(stringResource(R.string.annotations_title), "open_annotations") {
            openSection(CallTrackRoute.Annotations)
        }
        NavigationItem(stringResource(R.string.journal_open), "open_journal") {
            openSection(CallTrackRoute.Journal)
        }
        NavigationItem(stringResource(R.string.portable_open), "open_annotation_portability") {
            openSection(CallTrackRoute.AnnotationPortability)
        }
        NavigationItem(stringResource(R.string.callback_title), "open_callbacks") {
            openSection(CallTrackRoute.Callbacks())
        }
        NavigationItem(stringResource(R.string.follow_up_title), "open_follow_up") {
            openSection(CallTrackRoute.FollowUp)
        }
        NavigationItem(stringResource(R.string.review_title), "open_reviews") {
            openSection(CallTrackRoute.Review)
        }
        ManualLoggingScreen(
            activity,
            onOpenAutomatic = { openSection(CallTrackRoute.Automatic) },
            onPreview = { openSection(CallTrackRoute.Review) },
        )
        HomeStatusScreen(
            onOpenSettings = { openSection(CallTrackRoute.Automatic) },
            onOpenRecovery = { openSection(CallTrackRoute.Recovery) },
        )
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
internal fun rememberListDetailScenes(): List<SceneStrategy<NavKey>> {
    val window = currentWindowAdaptiveInfoV2()
    val directive =
        remember(window) {
            with(calculatePaneScaffoldDirective(window)) {
                PaneScaffoldDirective(
                    maxHorizontalPartitions = maxHorizontalPartitions,
                    horizontalPartitionSpacerSize = horizontalPartitionSpacerSize,
                    maxVerticalPartitions = maxVerticalPartitions,
                    verticalPartitionSpacerSize = verticalPartitionSpacerSize,
                    defaultPanePreferredWidth = defaultPanePreferredWidth,
                    defaultPanePreferredHeight = defaultPanePreferredHeight,
                    excludedBounds = excludedBounds,
                    // Opening a screen must not focus a date field and raise the keyboard.
                    shouldAutoFocusCurrentDestination = false,
                )
            }
        }
    val listDetail =
        rememberListDetailSceneStrategy<NavKey>(
            backNavigationBehavior = BackNavigationBehavior.PopLatest,
            directive = directive,
        )
    return remember(listDetail) {
        val pairedScene =
            SceneStrategy<NavKey> { entries ->
                // Leave standalone routes full width while retaining list and detail history.
                with(listDetail) { calculateScene(entries) }?.takeIf { it.entries.size >= 2 }
            }
        listOf(pairedScene)
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun SettingsEntry(
    activity: ComponentActivity,
    currentSection: NavKey,
    navigateUp: () -> Unit,
    openSettingsSection: (CallTrackRoute) -> Unit,
) {
    if (LocalListDetailSceneScope.current != null) {
        CallTrackScaffold(
            R.string.settings_title,
            onNavigateUp = null,
            screenTag = "settings_navigation",
        ) {
            SettingsNavigationPane(currentSection, openSettingsSection)
        }
    } else {
        CallTrackScaffold(R.string.auto_title, navigateUp) {
            AutomaticSettingsScreen(
                activity = activity,
                onOpenImports = { openSettingsSection(CallTrackRoute.Import) },
                onOpenRecovery = { openSettingsSection(CallTrackRoute.Recovery) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun SettingsDetail(
    @StringRes title: Int,
    navigateUp: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val back = navigateUp.takeIf { LocalListDetailSceneScope.current == null }
    CallTrackScaffold(title, onNavigateUp = back, content = content)
}
