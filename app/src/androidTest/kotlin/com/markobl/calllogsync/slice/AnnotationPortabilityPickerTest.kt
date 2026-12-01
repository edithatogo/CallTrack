// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inspector.WindowInspector
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.markobl.calllogsync.R
import java.util.UUID
import java.util.concurrent.TimeoutException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AnnotationPortabilityPickerTest {
    @get:Rule val compose = createAndroidComposeRule<CalendarSliceActivity>()
    private val cancellationTrace = ArrayDeque<String>()
    private var pickerCancellationAttempted = false

    @Test
    fun nativeImportAndExportPickerCancellationNeedsNoProviderPermissions() {
        check(Build.HARDWARE == "ranchu") { "Annotation picker fixture requires an emulator" }
        ParityProviderTest().account()
        val context = compose.activity
        assertPermissionsDenied(context)
        val settings = SettingsTestFixture.snapshot(context)
        val grants = persistedGrants(context)
        val room = AnnotationStorage.open(context)
        val repository = RoomAnnotationRepository(room)
        val record = fixtureRecord()
        val before = runBlocking { repository.snapshot() }
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        try {
            assertTrue(runBlocking { repository.createWithId(record) })
            assertEquals(record.id, runBlocking { repository.snapshot().first().id })
            compose.onNodeWithTag("open_annotation_portability").performScrollTo().performClick()
            compose.waitUntilExactlyOneExists(hasTestTag("portable_import"), timeoutMillis = 10_000)
            openAndCancel(ui, "portable_import", "import")
            openAndCancel(ui, "portable_import_encrypted", "encrypted-import")
            reviewFirst()
            openAndCancel(ui, "portable_save", "export")
            compose.onNodeWithTag("portable_select_0").assertDoesNotExist()
            reviewFirst()
            encryptAndCancel(ui)
            assertEquals(record, runBlocking { repository.get(record.id) })
            assertEquals(grants, persistedGrants(context))
            assertEquals(settings, SettingsTestFixture.snapshot(context))
            assertPermissionsDenied(context)
        } finally {
            try {
                // Do not restart an indeterminate Back sequence during cleanup.
                if (!pickerCancellationAttempted && pickerVisible(ui)) cancelPicker(ui)
            } finally {
                runBlocking {
                    repository.get(record.id)?.let {
                        assertTrue(repository.delete(it.id, it.revision))
                    }
                    assertEquals(before, repository.snapshot())
                }
                room.close()
            }
        }
    }

    @Test
    fun savedFilterPickerCancelAndRecreationPreserveSettings() {
        check(Build.HARDWARE == "ranchu") { "Saved-filter picker fixture requires an emulator" }
        ParityProviderTest().account()
        val context = compose.activity.applicationContext
        val settings = SettingsTestFixture.snapshot(context)
        val grants = persistedGrants(context)
        assertPermissionsDenied(context)
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        compose.enableAccessibilityChecks()
        compose.onNodeWithTag("open_annotation_portability").performScrollTo().performClick()
        compose.onNodeWithTag("settings_portable_open").performScrollTo().performClick()
        val importTag = "settings_portable_import"
        compose.onNodeWithTag(importTag).performScrollTo().assertIsEnabled().performClick()
        ui.await({ pickerVisible(ui) }, "The saved-filter document picker did not open")
        cancelPicker(ui, importTag)
        val cancelled = context.getString(R.string.settings_portable_cancelled)
        compose.waitUntilExactlyOneExists(
            hasTestTag("settings_portable_status") and hasText(cancelled),
            timeoutMillis = 10_000,
        )
        compose.onNodeWithTag("settings_portable_load").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(
            hasTestTag("settings_portable_save"),
            timeoutMillis = 10_000,
        )
        compose.activityRule.scenario.recreate()
        compose.waitUntilExactlyOneExists(hasTestTag(importTag), timeoutMillis = 10_000)
        compose.onNodeWithTag("settings_portable_save").assertDoesNotExist()
        compose.onNodeWithTag("settings_portable_restore").assertDoesNotExist()
        compose.onNodeWithTag(importTag).performScrollTo().assertIsDisplayed()
        ui.capture("portable-settings-picker-cancel-recreation")
        assertTrue(ui.automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
        compose.waitUntilExactlyOneExists(
            hasTestTag("settings_portable_open"),
            timeoutMillis = 10_000,
        )
        assertEquals(settings, SettingsTestFixture.snapshot(context))
        assertEquals(grants, persistedGrants(context))
        assertPermissionsDenied(context)
    }

    private fun reviewFirst() {
        compose.onNodeWithTag("portable_load").performScrollTo().performClick()
        compose.waitUntilExactlyOneExists(hasTestTag("portable_select_0"), timeoutMillis = 10_000)
        compose.onNodeWithTag("portable_save").assertIsNotEnabled()
        compose.onNodeWithTag("portable_save_encrypted").assertIsNotEnabled()
        compose.onNodeWithTag("portable_select_0").performScrollTo().assertIsOff().performClick()
    }

    private fun encryptAndCancel(ui: RenderedUi) {
        compose.enableAccessibilityChecks()
        val create = compose.onNodeWithTag("portable_save_encrypted")
        create.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        val confirmation = compose.onNodeWithTag("portable_passphrase_confirmation")
        val passphrase = compose.onNodeWithTag("portable_passphrase")
        val submit = compose.onNodeWithTag("portable_submit_passphrase")
        submit.assertIsNotEnabled().assertHeightIsAtLeast(48.dp)
        assertSecureDialog()
        assertTrue(passphrase.fetchSemanticsNode().config.contains(SemanticsProperties.Password))
        assertTrue(confirmation.fetchSemanticsNode().config.contains(SemanticsProperties.Password))
        val synthetic = "Synthetic native backup test words"
        passphrase.performScrollTo().performTextInput(synthetic)
        confirmation.performScrollTo().performTextInput("Different synthetic input")
        submit.assertIsNotEnabled()
        confirmation.performTextReplacement(synthetic)
        pickerCancellationAttempted = false
        submit.assertIsEnabled().performClick()
        ui.await({ pickerVisible(ui) }, "The encrypted backup destination picker did not open")
        cancelPicker(ui)
        waitForCancelled(ui)
        compose.onNodeWithTag("portable_submit_passphrase").assertDoesNotExist()
        compose.onNodeWithTag("portable_select_0").assertDoesNotExist()
        ui.capture("annotation-encrypted-backup-picker-cancelled")
    }

    private fun assertSecureDialog() {
        val activityWindow = compose.activity.window.decorView
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.runOnIdle {
                WindowInspector.getGlobalWindowViews().any { view ->
                    val attributes = view.layoutParams as? WindowManager.LayoutParams
                    view !== activityWindow &&
                        view.hasWindowFocus() &&
                        attributes != null &&
                        attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
                }
            }
        }
    }

    private fun openAndCancel(ui: RenderedUi, tag: String, kind: String) {
        compose.onNodeWithTag(tag).performScrollTo().assertIsEnabled()
        ui.capture("annotation-portability-before-$kind-picker")
        pickerCancellationAttempted = false
        ui.tapId(tag)
        ui.await({ pickerVisible(ui) }, "The native annotation document picker did not open")
        cancelPicker(ui)
        waitForCancelled(ui)
        compose.onNodeWithTag("portable_status").performScrollTo()
        ui.capture("annotation-portability-cancelled-$kind")
    }

    private fun waitForCancelled(ui: RenderedUi) {
        try {
            compose.waitUntilExactlyOneExists(
                hasTestTag("portable_status") and
                    hasText(compose.activity.getString(R.string.portable_cancelled)),
                timeoutMillis = 10_000,
            )
        } catch (failure: ComposeTimeoutException) {
            val status = runCatching { portabilityStatus() }.getOrDefault("unavailable")
            val picker = runCatching { pickerVisible(ui) }.getOrNull()
            val keyboard = runCatching { ui.keyboardVisible() }.getOrNull()
            val route = runCatching { nodeExists("portable_import") }.getOrNull()
            val launcher = runCatching { nodeExists("open_annotation_portability") }.getOrNull()
            val resumed = runCatching {
                RenderedUi.isResumed(InstrumentationRegistry.getInstrumentation(), compose.activity)
            }
                .getOrNull()
            failure.addSuppressed(
                AssertionError(
                    "Document cancellation timed out: status=$status picker=$picker " +
                        "keyboard=$keyboard " +
                        "route=$route launcher=$launcher resumed=$resumed trace=$cancellationTrace",
                ),
            )
            throw failure
        }
    }

    private fun portabilityStatus(): String {
        val statuses =
            listOf(
                "cancelled" to R.string.portable_cancelled,
                "expired" to R.string.portable_expired,
                "choosing-encrypted-export" to R.string.portable_choose_encrypted_export,
                "working" to R.string.portable_working,
                "export-failed" to R.string.portable_export_failed,
                "export-partial" to R.string.portable_export_partial,
            )
        return statuses
            .firstOrNull { (_, id) ->
                compose
                    .onAllNodes(
                        hasTestTag("portable_status") and hasText(compose.activity.getString(id)),
                    )
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            ?.first ?: if (nodeExists("portable_status")) "other" else "absent"
    }

    private fun cancelPicker(ui: RenderedUi, routeTag: String = "portable_import") {
        pickerCancellationAttempted = true
        cancellationTrace.clear()
        try {
            val pickerId = activePickerWindowId(ui, routeTag)
            val coordinator = PickerBackCoordinator(pickerId)
            ui.await(
                {
                    val observation = observePickerWindows(ui, routeTag)
                    rememberCancellation("observe", observation)
                    when (val action = coordinator.next(observation)) {
                        PickerBackAction.RETURNED -> true

                        PickerBackAction.WAIT -> false

                        PickerBackAction.BACK_FOR_KEYBOARD,
                        PickerBackAction.BACK_FOR_PICKER -> {
                            rememberCancellation(action.name, observation)
                            assertTrue(
                                ui.automation.performGlobalAction(
                                    AccessibilityService.GLOBAL_ACTION_BACK,
                                ),
                            )
                            ui.automation.waitForIdle(700, 5_000)
                            false
                        }
                    }
                },
                "Native picker did not return to the portability route",
            )
            compose.waitUntilExactlyOneExists(hasTestTag(routeTag), timeoutMillis = 10_000)
        } catch (failure: Throwable) {
            if (
                failure is TimeoutException ||
                    failure is ComposeTimeoutException ||
                    failure is AssertionError
            ) {
                failure.addSuppressed(AssertionError("Picker window trace=$cancellationTrace"))
            }
            throw failure
        }
    }

    private fun activePickerWindowId(ui: RenderedUi, routeTag: String): Int {
        var pickerId: Int? = null
        ui.await(
            {
                val observation = observePickerWindows(ui, routeTag)
                rememberCancellation("capture-picker", observation)
                if (
                    observation.activeCategory == PickerWindowCategory.PICKER &&
                        observation.activeWindowId != null
                ) {
                    pickerId = observation.activeWindowId
                    true
                } else {
                    false
                }
            },
            "The active native picker window is unavailable",
        )
        return checkNotNull(pickerId)
    }

    private fun observePickerWindows(ui: RenderedUi, routeTag: String): PickerWindowObservation {
        val windows = ui.automation.windows
        val active = windows.firstOrNull { it.isActive }
        val focused = windows.firstOrNull { it.isFocused }
        val activePackage = active?.root?.packageName?.toString()
        val category =
            when {
                activePackage == null -> PickerWindowCategory.UNKNOWN
                isPickerPackage(activePackage) -> PickerWindowCategory.PICKER
                activePackage == compose.activity.packageName -> PickerWindowCategory.APP
                else -> PickerWindowCategory.OTHER
            }
        val resumed =
            RenderedUi.isResumed(InstrumentationRegistry.getInstrumentation(), compose.activity)
        return PickerWindowObservation(
            activeWindowId = active?.id,
            focusedWindowId = focused?.id,
            activeCategory = category,
            keyboardVisible = ui.keyboardVisible(),
            activityResumed = resumed,
            portabilityRouteVisible =
                category == PickerWindowCategory.APP && resumed && nodeExists(routeTag),
            focusedIsKeyboard = focused?.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD,
        )
    }

    private fun rememberCancellation(step: String, observation: PickerWindowObservation) {
        val entry = "$step $observation"
        if (cancellationTrace.lastOrNull() == entry) return
        if (cancellationTrace.size == 16) cancellationTrace.removeFirst()
        cancellationTrace.addLast(entry)
    }

    private fun nodeExists(tag: String): Boolean =
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun pickerVisible(ui: RenderedUi): Boolean =
        isPickerPackage(ui.automation.rootInActiveWindow?.packageName?.toString())

    private fun isPickerPackage(packageName: String?): Boolean =
        packageName.orEmpty().let { it.contains("documentsui") || it.contains("systempicker") }

    private fun assertPermissionsDenied(context: Context) {
        for (permission in
            listOf(
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
            )) {
            assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(permission))
        }
        assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic())
    }

    private fun persistedGrants(context: Context): Set<Triple<Uri, Boolean, Boolean>> =
        context.contentResolver.persistedUriPermissions
            .map { Triple(it.uri, it.isReadPermission, it.isWritePermission) }
            .toSet()

    private fun fixtureRecord(): AnnotationRecord {
        val now = System.currentTimeMillis()
        return AnnotationRecord(
            UUID.randomUUID().toString(),
            0,
            now,
            now,
            "Synthetic annotation picker fixture",
            listOf("Fixture"),
            AnnotationOutcome.COMPLETED,
        )
    }
}
