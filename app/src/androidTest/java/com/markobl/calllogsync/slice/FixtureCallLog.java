package com.markobl.calllogsync.slice;

import static org.junit.Assert.*;

import android.Manifest;
import android.app.UiAutomation;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CallLog.Calls;

import androidx.test.platform.app.InstrumentationRegistry;

/** Test-only provider access with scoped shell permissions. */
final class FixtureCallLog {
    static void asShell(Runnable action) {
        UiAutomation ui = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        ui.adoptShellPermissionIdentity(
                Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG);
        try {
            action.run();
        } finally {
            ui.dropShellPermissionIdentity();
        }
    }

    static Cursor query(
            Context context, String[] columns, String selection, String[] args, String sort) {
        return context.getContentResolver()
                .query(Calls.CONTENT_URI, columns, selection, args, sort);
    }

    static Uri insert(Context context, ContentValues values) {
        return context.getContentResolver().insert(Calls.CONTENT_URI, values);
    }

    static int delete(Context context, String selection, String[] args) {
        assertNotNull("Refusing unscoped fixture deletion", selection);
        assertNotNull(args);
        assertTrue(args.length > 0);
        return context.getContentResolver().delete(Calls.CONTENT_URI, selection, args);
    }
}
