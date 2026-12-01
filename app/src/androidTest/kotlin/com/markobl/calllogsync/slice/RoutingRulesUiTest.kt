// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.CallLog.Calls
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import com.markobl.calllogsync.R
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutingRulesUiTest {
    @Test
    fun renderedRulesPreviewAndCancelWriteNothingAndConfirmationStartsANewPeriod() {
        check(Build.HARDWARE == "ranchu") { "Rules fixture requires an emulator" }
        val fixture = ParityProviderTest()
        val context = fixture.context()
        val account = fixture.account()
        val label = CALENDAR_LABEL
        val calendar = fixture.insertCalendar(label)
        val control = ActivationControl(AndroidActivationStore(context))
        val ui = RenderedUi(InstrumentationRegistry.getInstrumentation())
        control.pause()
        val priorGeneration = control.current()?.generation ?: 0
        val historyAt = System.currentTimeMillis() - 60_000
        try {
            insertPreviewCall(context, account, historyAt)
            ActivityScenario.launch(AutomaticSettingsActivity::class.java).use {
                try {
                    reviewRules(ui, fixture, control, calendar, priorGeneration, historyAt)
                } catch (failure: Throwable) {
                    // Retain the live screen before ActivityScenario closes the app.
                    try {
                        ui.capture("rules-ui-failure")
                    } catch (evidenceFailure: Throwable) {
                        failure.addSuppressed(evidenceFailure)
                    }
                    throw failure
                }
            }
        } finally {
            control.pause()
            WorkManager.getInstance(context)
                .cancelAllWorkByTag(AutomaticScheduling.TAG)
                .result
                .get(15, TimeUnit.SECONDS)
            FixtureCallLog.asShell {
                context.contentResolver.delete(
                    Calls.CONTENT_URI,
                    "${Calls.PHONE_ACCOUNT_ID}=?",
                    arrayOf(account),
                )
            }
            fixture.cleanupFixture()
        }
    }

    private fun insertPreviewCall(context: Context, account: String, historyAt: Long) {
        FixtureCallLog.asShell {
            FixtureCallLog.insert(
                context,
                ContentValues().apply {
                    put(Calls.PHONE_ACCOUNT_ID, account)
                    put(Calls.TYPE, Calls.INCOMING_TYPE)
                    put(Calls.DATE, historyAt)
                    put(Calls.NUMBER, "5550100")
                    put(Calls.CACHED_NAME, "Synthetic preview caller")
                    put(Calls.NUMBER_PRESENTATION, Calls.PRESENTATION_ALLOWED)
                    put(Calls.DURATION, 60L)
                },
            )
        }
    }

    private fun reviewRules(
        ui: RenderedUi,
        fixture: ParityProviderTest,
        control: ActivationControl,
        calendar: Long,
        priorGeneration: Long,
        historyAt: Long,
    ) {
        selectCalendarAndOpenRules(ui)
        ui.tapId("rules_details_picker")
        ui.tapId("rules_details_option_2")
        ui.tapId("rules_preview")
        ui.await(
            { ui.find("rules_preview_summary", true)?.text?.contains(CALENDAR_LABEL) == true },
            "Rule preview did not display its count summary",
        )
        assertEquals(0, fixture.events(calendar))
        assertFalse(control.current()?.enabled == true)
        ui.capture("rules-read-only-preview")
        requestReview(ui, control, "rules-cancel-review")
        ui.tapId("calltrack_dialog_cancel")
        assertEquals(priorGeneration, control.current()?.generation ?: 0)
        assertFalse(control.current()?.enabled == true)
        assertEquals(0, fixture.events(calendar))
        requestReview(ui, control, "rules-explicit-review")
        ui.tapDialogPositive()
        ui.await(
            { control.current()?.enabled == true },
            "Rules did not activate after confirmation",
        )
        val activated = checkNotNull(control.current())
        assertEquals(priorGeneration + 1, activated.generation)
        assertTrue(activated.start > historyAt)
        assertEquals(
            CallerDetails.NONE,
            activated.routingRules.getValue(calendar).callerDetails,
        )
        assertEquals(0, fixture.events(calendar))
        ui.capture("rules-activated-without-history-replay")
    }

    private fun selectCalendarAndOpenRules(ui: RenderedUi) {
        ui.tapId("auto_calendar_picker")
        val calendarOption = checkNotNull(ui.shown(CALENDAR_LABEL, false))
        assertTrue("Fixture calendar must be checkable", calendarOption.isCheckable)
        assertEquals(AccessibilityNodeInfo.CHECKED_STATE_FALSE, calendarOption.checked)
        val calendarOptionTag = checkNotNull(calendarOption.viewIdResourceName)
        assertTrue(calendarOptionTag.substringAfterLast('/').startsWith("auto_calendar_option_"))
        ui.tapText(CALENDAR_LABEL)
        ui.await(
            {
                ui.shown(calendarOptionTag, true)?.let {
                    it.text?.toString() == CALENDAR_LABEL &&
                        it.isCheckable &&
                        it.checked == AccessibilityNodeInfo.CHECKED_STATE_TRUE
                } == true
            },
            "Fixture calendar selection did not become checked",
        )
        ui.revealStableTouchTarget("rules_edit")
        ui.tapIdWithinViewport("rules_edit", "calltrack_screen")
        val expandedLabel =
            InstrumentationRegistry.getInstrumentation()
                .targetContext
                .getString(R.string.rules_hide)
        try {
            ui.await(
                { ui.shown("rules_edit", true)?.text?.toString() == expandedLabel },
                "Rules editor did not expand after the touch",
            )
        } catch (failure: AssertionError) {
            val summary = runCatching {
                ui.touchTargetSummary("rules_edit", "calltrack_screen")
            }
                .getOrDefault("unavailable")
            throw AssertionError("${failure.message}; $summary", failure)
        }
    }

    private fun requestReview(ui: RenderedUi, control: ActivationControl, checkpoint: String) {
        ui.revealId("auto_enable")
        assertTrue("Enable action must be ready", ui.find("auto_enable", true)?.isEnabled == true)
        ui.capture("$checkpoint-trigger")
        ui.tapId("auto_enable")
        try {
            ui.await(
                {
                    ui.find("calltrack_dialog_message", true)?.text?.contains(CALENDAR_LABEL) ==
                        true
                },
                "Routing review did not display the selected calendar",
            )
        } catch (missing: AssertionError) {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val feedback = ui.find("auto_feedback", true)?.text?.toString()
            val previewRequired = feedback == context.getString(R.string.rules_preview_required)
            val previewVisible = ui.find("rules_preview_summary", true) != null
            val enable = ui.find("auto_enable", true)
            throw AssertionError(
                "${missing.message}; preview-required-visible=$previewRequired; " +
                    "preview-visible=$previewVisible; enable-visible=${enable != null}; " +
                    "enable-enabled=${enable?.isEnabled}; " +
                    "activation-enabled=${control.current()?.enabled == true}",
                missing,
            )
        }
        ui.capture(checkpoint)
    }

    private companion object {
        const val CALENDAR_LABEL = "Reviewed rules fixture"
    }
}
