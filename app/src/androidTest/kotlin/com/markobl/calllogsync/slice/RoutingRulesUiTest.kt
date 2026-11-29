// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.CallLog.Calls
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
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
                reviewRules(ui, fixture, control, calendar, priorGeneration, historyAt)
            }
        } catch (failure: Throwable) {
            ui.capture("rules-ui-failure")
            throw failure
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
        ui.tapId("auto_calendar_picker")
        ui.tapText(CALENDAR_LABEL)
        ui.tapId("rules_edit")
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
        ui.tapId("auto_enable")
        ui.tapId("calltrack_dialog_cancel")
        assertEquals(priorGeneration, control.current()?.generation ?: 0)
        assertFalse(control.current()?.enabled == true)
        assertEquals(0, fixture.events(calendar))
        ui.tapId("auto_enable")
        ui.capture("rules-explicit-review")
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

    private companion object {
        const val CALENDAR_LABEL = "Reviewed rules fixture"
    }
}
