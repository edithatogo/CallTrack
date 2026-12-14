package com.markobl.calllogsync.slice;

import static org.junit.Assert.*;

import android.accessibilityservice.AccessibilityService;
import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.test.platform.app.InstrumentationRegistry;

import com.markobl.calllogsync.R;

import org.junit.Test;

/** Activity state contracts only; no permission dialog, provider data or automatic activation. */
public class AutomaticSettingsTest {
    @Test
    public void systemBackReturnsThroughLauncherNavigationStack() {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        CalendarSliceActivity activity =
                (CalendarSliceActivity)
                        instrumentation.startActivitySync(
                                new Intent(context, CalendarSliceActivity.class)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            RenderedUi ui = new RenderedUi(instrumentation);
            ui.tapId("open_automatic");
            ui.tapId("open_imports");
            ui.await(() -> ui.shown("import_summary_text", true) != null, "Import did not render");
            assertTrue(
                    "Import must stay in the launcher activity",
                    RenderedUi.isResumed(instrumentation, activity));
            assertTrue(ui.automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK));
            ui.await(
                    () ->
                            ui.find("import_summary_text", true) == null
                                    && ui.shown("open_imports", true) != null,
                    "System Back did not return to Automatic logging");
            assertTrue(ui.automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK));
            ui.await(
                    () ->
                            ui.find("auto_state", true) == null
                                    && ui.shown("open_automatic", true) != null,
                    "System Back did not return to Manual logging");
            assertTrue(RenderedUi.isResumed(instrumentation, activity));
        } finally {
            instrumentation.runOnMainSync(activity::finish);
        }
    }

    @Test
    public void openingSettingsDoesNotEnableOrSelectDestinationWithoutAccess() {
        android.app.Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic());
        Activity activity =
                instrumentation.startActivitySync(
                        new Intent(context, AutomaticSettingsActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            RenderedUi.assertComposeRoot(instrumentation, activity);
            RenderedUi rendered = new RenderedUi(instrumentation);
            rendered.await(
                    () -> rendered.shown("auto_state", true) != null,
                    "Automatic settings status did not render");
            assertNotNull(rendered.shown("auto_intro_text", true));
            assertNotNull(rendered.shown(context.getString(R.string.auto_intro), false));
            assertNotNull(rendered.shown("auto_access_action", true));
            rendered.await(
                    () ->
                            rendered.shown("open_imports", true) != null
                                    && rendered.shown("open_recovery", true) != null,
                    "Automatic settings navigation actions did not render");
            rendered.await(
                    () ->
                            rendered.shown("auto_enable", true) != null
                                    && rendered.shown("auto_pause", true) != null
                                    && rendered.shown("auto_refresh", true) != null,
                    "Automatic settings actions did not render");
            assertFalse(rendered.shown("auto_enable", true).isEnabled());
            assertTrue(rendered.shown("auto_pause", true).isEnabled());
            assertTrue(rendered.shown("auto_refresh", true).isEnabled());
            rendered.await(
                    () -> rendered.shown("auto_source_0", true) != null,
                    "Phone controls did not load");
            AccessibilityNodeInfo picker = rendered.shown("auto_source_0", true);
            assertEquals(
                    context.getString(
                            R.string.routes_show, context.getString(R.string.auto_source_phone)),
                    String.valueOf(picker.getText()));
            assertFalse(picker.isEnabled());
            assertEquals(
                    AccessibilityNodeInfo.CHECKED_STATE_TRUE,
                    rendered.shown("auto_incoming", true).getChecked());
            assertEquals(
                    AccessibilityNodeInfo.CHECKED_STATE_TRUE,
                    rendered.shown("auto_outgoing", true).getChecked());
            assertEquals(
                    AccessibilityNodeInfo.CHECKED_STATE_TRUE,
                    rendered.shown("auto_missed", true).getChecked());
            assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic());
        } finally {
            instrumentation.runOnMainSync(activity::finish);
        }
    }

    @Test
    public void openingImportsDoesNotCreatePreviewOrConfirmWithoutAccess() {
        android.app.Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        try (SqliteImportStore store = new SqliteImportStore(context)) {
            assertTrue(store.sessions(-1, 10).isEmpty());
        }
        Activity activity =
                instrumentation.startActivitySync(
                        new Intent(context, HistoricalImportActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            RenderedUi rendered = new RenderedUi(instrumentation);
            RenderedUi.assertComposeRoot(instrumentation, activity);
            rendered.await(
                    () -> rendered.shown("import_summary_text", true) != null,
                    "Historical import summary did not render");
            assertFalse(rendered.shown("import_create", true).isEnabled());
            AccessibilityNodeInfo startDate = rendered.shown("import_from", true);
            AccessibilityNodeInfo endDate = rendered.shown("import_to", true);
            assertNotNull(startDate);
            assertNotNull(endDate);
            assertEquals(
                    context.getString(R.string.import_from),
                    String.valueOf(startDate.getHintText()));
            assertEquals(
                    context.getString(R.string.import_to), String.valueOf(endDate.getHintText()));
            assertNull(rendered.find("import_calendar_unavailable", true));
            rendered.revealId("import_history_empty");
            assertNotNull(rendered.find(context.getString(R.string.import_empty_history), false));
            try (SqliteImportStore store = new SqliteImportStore(context)) {
                assertTrue(store.sessions(-1, 10).isEmpty());
            }
        } finally {
            instrumentation.runOnMainSync(activity::finish);
        }
    }

    @Test
    public void openingRecoveryDoesNotCreateReceiptsOrEnableLogging() {
        android.app.Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        try (SqliteLedger ledger = new SqliteLedger(context)) {
            assertTrue(ledger.recoveryPage(null, 10).isEmpty());
        }
        Activity activity =
                instrumentation.startActivitySync(
                        new Intent(context, ReceiptRecoveryActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            RenderedUi ui = new RenderedUi(instrumentation);
            ui.await(
                    () -> ui.shown("recovery_empty_message", true) != null,
                    "Recovery empty state did not render after the query");
            RenderedUi.assertComposeRoot(instrumentation, activity);
            ui.await(
                    () -> ui.shown("recovery_access_action", true) != null,
                    "Recovery access action did not render");
            assertEquals(
                    context.getString(R.string.recovery_empty),
                    ui.shown("recovery_empty_message", true).getText().toString());
            try (SqliteLedger ledger = new SqliteLedger(context)) {
                assertTrue(ledger.recoveryPage(null, 10).isEmpty());
            }
            assertFalse(SettingsTestFixture.snapshot(context).hasAutomatic());
        } finally {
            instrumentation.runOnMainSync(activity::finish);
        }
    }
}
