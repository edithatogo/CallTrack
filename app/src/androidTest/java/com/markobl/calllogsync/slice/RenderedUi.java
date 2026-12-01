package com.markobl.calllogsync.slice;

import static org.junit.Assert.*;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.activity.ComponentActivity;
import androidx.compose.ui.platform.ComposeView;
import androidx.lifecycle.Lifecycle;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.function.BooleanSupplier;

/**
 * Visible accessibility selectors plus actual touch injection; never invokes app click handlers.
 */
final class RenderedUi {
    final UiAutomation automation;
    private final Context context;
    private final String instrumentationPackage;
    private String lastApplyTouch = "not-recorded";

    RenderedUi(Instrumentation instrumentation) {
        context = instrumentation.getTargetContext();
        instrumentationPackage = instrumentation.getContext().getPackageName();
        automation = instrumentation.getUiAutomation();
        AccessibilityServiceInfo info = automation.getServiceInfo();
        info.flags |=
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                        | AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
        automation.setServiceInfo(info);
    }

    static void assertComposeRoot(Instrumentation instrumentation, Activity activity) {
        instrumentation.runOnMainSync(() -> {
            ViewGroup content = activity.findViewById(android.R.id.content);
            assertEquals("Activity must have one screen root", 1, content.getChildCount());
            assertTrue(
                    "Screen root must be a ComposeView",
                    content.getChildAt(0) instanceof ComposeView);
        });
    }

    static boolean isResumed(Instrumentation instrumentation, ComponentActivity activity) {
        boolean[] resumed = new boolean[1];
        instrumentation.runOnMainSync(() ->
                resumed[0] = activity.getLifecycle().getCurrentState() == Lifecycle.State.RESUMED);
        return resumed[0];
    }

    void openFromLauncher(String destination) {
        startActivity(CalendarSliceActivity.class);
        tapId("open_automatic");
        tapId(destination);
    }

    void await(BooleanSupplier condition, String message) {
        await(condition, message, 20000);
    }

    void await(BooleanSupplier condition, String message, long timeoutMillis) {
        long end = SystemClock.elapsedRealtime() + timeoutMillis;
        do {
            if (condition.getAsBoolean()) return;
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < end);
        fail(message);
    }

    private ActivityManager.RunningAppProcessInfo mainProcess() {
        ActivityManager manager =
                (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        java.util.List<ActivityManager.RunningAppProcessInfo> processes =
                manager.getRunningAppProcesses();
        if (processes == null) return null;
        for (ActivityManager.RunningAppProcessInfo process : processes)
            if (context.getPackageName().equals(process.processName)) return process;
        return null;
    }

    void startActivity(Class<? extends Activity> activity) {
        withSystemTaskStart(() ->
                context.startActivity(
                        new Intent(context, activity)
                                .addFlags(
                                        Intent.FLAG_ACTIVITY_NEW_TASK
                                                | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)));
        if (android.os.Build.VERSION.SDK_INT == 33) {
            await(() -> activityTask(activity) != null, "Initial activity task was not retained");
            if (!waitForAppWindow(10000)) returnFromRecents();
        }
    }

    private void withSystemTaskStart(Runnable action) {
        // Emulate an explicit system task selection while the test driver is backgrounded.
        if (android.os.Build.VERSION.SDK_INT >= 29)
            automation.adoptShellPermissionIdentity(
                    "android.permission.START_ACTIVITIES_FROM_BACKGROUND");
        try {
            action.run();
        } finally {
            if (android.os.Build.VERSION.SDK_INT >= 29) automation.dropShellPermissionIdentity();
        }
    }

    private ActivityManager.AppTask activityTask(Class<? extends Activity> activity) {
        ActivityManager manager =
                (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        for (ActivityManager.AppTask task : manager.getAppTasks()) {
            ActivityManager.RecentTaskInfo info = task.getTaskInfo();
            if (info.baseIntent.getComponent() != null
                    && activity.getName().equals(info.baseIntent.getComponent().getClassName()))
                return task;
        }
        return null;
    }

    private boolean stoppedWithSavedState(Class<? extends Activity> activity) {
        boolean target = false;
        boolean saved = false;
        boolean stopped = false;
        boolean found = false;
        try (ParcelFileDescriptor descriptor =
                        automation.executeShellCommand("dumpsys activity activities");
                BufferedReader reader =
                        new BufferedReader(
                                new InputStreamReader(
                                        new FileInputStream(descriptor.getFileDescriptor()),
                                        StandardCharsets.UTF_8))) {
            String line;
            // Drain the pipe even after finding the record: Android 8's writer can crash on EPIPE.
            while ((line = reader.readLine()) != null) {
                if (line.trim().matches("\\* Hist\\s+#.*")) {
                    target = line.contains(context.getPackageName() + "/" + activity.getName());
                    saved = false;
                    stopped = false;
                } else if (target) {
                    if (line.contains("mHaveState=true") || line.contains("haveState=true"))
                        saved = true;
                    if (line.contains("state=STOPPED")) stopped = true;
                    if (saved && stopped) found = true;
                }
            }
        } catch (java.io.IOException failure) {
            throw new AssertionError("Could not inspect stopped activity state", failure);
        }
        return found;
    }

    void killStoppedProcessAndReturn(Class<? extends Activity> activity) {
        ActivityManager.RunningAppProcessInfo before = mainProcess();
        assertNotNull("App main process was not running", before);
        int pid = before.pid;
        assertNotEquals(
                "The driver must run in a separate process", android.os.Process.myPid(), pid);
        ActivityManager.AppTask savedTask = activityTask(activity);
        assertNotNull("The original activity task was not retained", savedTask);
        int taskId = savedTask.getTaskInfo().taskId;
        assertTrue(
                automation.performGlobalAction(
                        android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME));
        await(
                () -> {
                    ActivityManager.RunningAppProcessInfo process = mainProcess();
                    return process != null
                            && process.pid == pid
                            && process.importance
                                    >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED;
                },
                "App process did not become stopped and eligible for background death");
        await(
                () -> stoppedWithSavedState(activity),
                "Android did not retain the stopped activity state");
        android.os.Process.killProcess(pid);
        await(() -> mainProcess() == null, "App process survived the background kill");
        ActivityManager.AppTask task = savedTask;
        if (android.os.Build.VERSION.SDK_INT == 33) returnFromRecents();
        else withSystemTaskStart(task::moveToFront);
        await(
                () -> mainProcess() != null && mainProcess().pid != pid,
                "App did not restart in a new process");
        assertEquals(
                "Returning must keep the original task", taskId, savedTask.getTaskInfo().taskId);
    }

    private void returnFromRecents() {
        if (appWindowFocused()) return;
        assertTrue(
                automation.performGlobalAction(
                        android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS));
        settle();
        final AccessibilityNodeInfo[] card = new AccessibilityNodeInfo[1];
        await(
                () -> {
                    if (appWindowFocused()) return true;
                    card[0] = centeredRecentsCard();
                    return card[0] != null;
                },
                "Could not identify the centered Recents task");
        if (!appWindowFocused()) {
            assertNotNull("Recents task disappeared before touch", card[0]);
            injectTouch(card[0]);
        }
        await(this::appWindowFocused, "Recents selection did not foreground the app");
        settle();
        assertTrue("App lost focus after leaving Recents", appWindowFocused());
    }

    private boolean waitForAppWindow(long timeoutMillis) {
        long end = SystemClock.elapsedRealtime() + timeoutMillis;
        do {
            if (appWindowFocused()) return true;
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < end);
        return false;
    }

    private boolean appWindowFocused() {
        for (android.view.accessibility.AccessibilityWindowInfo window : automation.getWindows()) {
            AccessibilityNodeInfo root = window.getRoot();
            if (window.isActive()
                    && window.isFocused()
                    && root != null
                    && root.getPackageName() != null
                    && context.getPackageName().contentEquals(root.getPackageName())) return true;
        }
        return false;
    }

    private AccessibilityNodeInfo centeredRecentsCard() {
        CharSequence label = context.getApplicationInfo().loadLabel(context.getPackageManager());
        if (label == null || label.length() == 0) return null;
        for (android.view.accessibility.AccessibilityWindowInfo window : automation.getWindows()) {
            AccessibilityNodeInfo root = window.getRoot();
            CharSequence owner = root == null ? null : root.getPackageName();
            if (owner == null
                    || !("com.android.launcher3".contentEquals(owner)
                            || "com.google.android.apps.nexuslauncher".contentEquals(owner)))
                continue;
            Rect viewport = new Rect();
            root.getBoundsInScreen(viewport);
            java.util.List<AccessibilityNodeInfo> cards = new java.util.ArrayList<>();
            collectCenteredRecentsCards(root, owner, label, viewport, cards);
            if (cards.size() == 1) return cards.get(0);
        }
        return null;
    }

    private void collectCenteredRecentsCards(
            AccessibilityNodeInfo node,
            CharSequence owner,
            CharSequence label,
            Rect viewport,
            java.util.List<AccessibilityNodeInfo> cards) {
        if (node == null) return;
        CharSequence description = node.getContentDescription();
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (node.isVisibleToUser()
                && node.isClickable()
                && node.getPackageName() != null
                && owner.toString().contentEquals(node.getPackageName())
                && description != null
                && description.toString().contains(label)
                && bounds.contains(viewport.centerX(), viewport.centerY())) cards.add(node);
        for (int i = 0; i < node.getChildCount(); i++)
            collectCenteredRecentsCards(node.getChild(i), owner, label, viewport, cards);
    }

    AccessibilityNodeInfo find(String value, boolean id) {
        return find(automation.getRootInActiveWindow(), value, id);
    }

    private AccessibilityNodeInfo find(AccessibilityNodeInfo node, String value, boolean id) {
        if (node == null || !node.refresh()) return null;
        String actual =
                id
                        ? node.getViewIdResourceName()
                        : node.getText() == null ? null : node.getText().toString();
        if (node.isVisibleToUser()
                && actual != null
                && (id
                        ? actual.equals(value) || actual.endsWith(":id/" + value)
                        : value.equalsIgnoreCase(actual))) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo found = find(node.getChild(i), value, id);
            if (found != null) return found;
        }
        return null;
    }

    private AccessibilityNodeInfo scrollable(AccessibilityNodeInfo node) {
        if (node == null) return null;
        if (node.isVisibleToUser() && node.isScrollable()) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo found = scrollable(node.getChild(i));
            if (found != null) return found;
        }
        return null;
    }

    AccessibilityNodeInfo shown(String value, boolean id) {
        for (int direction :
                new int[] {
                    AccessibilityNodeInfo.ACTION_SCROLL_FORWARD,
                    AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                }) {
            for (int i = 0; i < 8; i++) {
                AccessibilityNodeInfo node = find(value, id);
                if (node != null && touchPointIsVisible(node)) return node;
                AccessibilityNodeInfo scroll = scrollable(automation.getRootInActiveWindow());
                if (scroll == null || !scroll.performAction(direction)) break;
                SystemClock.sleep(150);
            }
        }
        return null;
    }

    private boolean touchPointIsVisible(AccessibilityNodeInfo node) {
        if (!node.isClickable()) return true;
        AccessibilityNodeInfo viewport = find("calltrack_screen", true);
        if (viewport == null) return true;
        Rect visible = new Rect();
        Rect target = new Rect();
        viewport.getBoundsInScreen(visible);
        node.getBoundsInScreen(target);
        return visible.contains(target.centerX(), target.centerY());
    }

    void setTextId(String id, String value) {
        tapId(id);
        AccessibilityNodeInfo node = shown(id, true);
        assertNotNull(node);
        android.os.Bundle text = new android.os.Bundle();
        text.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value);
        assertTrue(node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, text));
        await(
                () -> find(id, true) != null && value.contentEquals(find(id, true).getText()),
                "Edited text did not persist: " + id);
    }

    /** Deny only Gboard's own contacts prompt on the isolated emulator test. */
    private void dismissKeyboardContactsPromptIfVisible() {
        if (denyKeyboardContactsPrompt()) return;
        if (!keyboardVisible()) return;
        long deadline = SystemClock.elapsedRealtime() + 5000;
        do {
            if (denyKeyboardContactsPrompt()) return;
            if (!keyboardVisible()) return;
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < deadline);
    }

    private boolean denyKeyboardContactsPrompt() {
        if (!" permission-purpose=contacts".equals(permissionPurposeSummary())) return false;
        String launcher = permissionActivityLauncherSummary().trim();
        if (!launcher.equals("permission-launcher=com.google.android.inputmethod.latin"))
            throw new AssertionError(
                    "Contacts permission prompt is not owned by the expected input method; "
                            + permissionControlSummary());
        String denyId =
                findPermissionControl("permission_deny_button") != null
                        ? "permission_deny_button"
                        : "permission_deny_and_dont_ask_again_button";
        tapPermissionId(denyId);
        await(
                () -> permissionMessage() == null,
                "Gboard contacts permission prompt did not dismiss");
        return true;
    }

    private Rect keyboardBounds() {
        for (android.view.accessibility.AccessibilityWindowInfo window : automation.getWindows()) {
            if (window.getType()
                    == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                Rect bounds = new Rect();
                window.getBoundsInScreen(bounds);
                return bounds;
            }
        }
        return null;
    }

    boolean keyboardVisible() {
        return keyboardBounds() != null;
    }

    void tapAboveKeyboard(String id) {
        final AccessibilityNodeInfo[] reachable = new AccessibilityNodeInfo[1];
        await(
                () -> {
                    if (!keyboardVisible()) return false;
                    if (controlAboveKeyboard(id) != null) {
                        settle();
                        reachable[0] = controlAboveKeyboard(id);
                        if (reachable[0] != null) return true;
                    }
                    AccessibilityNodeInfo scroll = scrollable(automation.getRootInActiveWindow());
                    if (scroll != null
                            && scroll.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
                        settle();
                    }
                    return false;
                },
                "Control not reachable above the visible keyboard: " + id);
        touch(reachable[0], id);
    }

    private AccessibilityNodeInfo controlAboveKeyboard(String id) {
        Rect keyboard = keyboardBounds();
        if (keyboard == null) return null;
        AccessibilityNodeInfo node = find(id, true);
        if (node == null || !node.isEnabled() || !touchPointIsVisible(node)) return null;
        Rect control = new Rect();
        node.getBoundsInScreen(control);
        return !control.isEmpty() && !Rect.intersects(control, keyboard) ? node : null;
    }

    void dismissKeyboard() {
        if (!keyboardVisible()) return;
        assertTrue(
                automation.performGlobalAction(
                        android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK));
        await(() -> !keyboardVisible(), "Keyboard did not dismiss");
    }

    void revealId(String id) {
        await(() -> shown(id, true) != null, "Visible field missing: " + id);
        AccessibilityNodeInfo node = shown(id, true);
        node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.getId());
        settle();
    }

    /** Require a settled, fully visible target before the one physical Apply touch. */
    void revealStableTouchTarget(String id) {
        revealStableTouchTarget(id, "calltrack_screen");
    }

    /** Use the actual scroll viewport when a standalone screen is under test. */
    void revealStableTouchTarget(String id, String viewportId) {
        revealId(id);
        Rect target = new Rect();
        Rect viewport = new Rect();
        Rect previousTarget = new Rect();
        Rect previousViewport = new Rect();
        boolean[] observed = {false};
        try {
            await(
                    () -> {
                        AccessibilityNodeInfo node = find(id, true);
                        AccessibilityNodeInfo screen = find(viewportId, true);
                        if (node == null
                                || screen == null
                                || !node.refresh()
                                || !screen.refresh()
                                || !node.isEnabled()) {
                            observed[0] = false;
                            return false;
                        }
                        node.getBoundsInScreen(target);
                        screen.getBoundsInScreen(viewport);
                        boolean visible = !target.isEmpty() && viewport.contains(target);
                        boolean stable =
                                visible
                                        && observed[0]
                                        && target.equals(previousTarget)
                                        && viewport.equals(previousViewport);
                        previousTarget.set(target);
                        previousViewport.set(viewport);
                        observed[0] = visible;
                        return stable;
                    },
                    "Apply target did not become fully visible and stable");
        } catch (AssertionError failure) {
            throw new AssertionError(
                    failure.getMessage() + "; target=" + target + " viewport=" + viewport, failure);
        }
    }

    /** Inject one touch only when a fresh target is contained by the requested viewport. */
    void tapIdWithinViewport(String id, String viewportId) {
        AccessibilityNodeInfo viewport = find(viewportId, true);
        assertNotNull("Viewport missing: " + viewportId, viewport);
        AccessibilityNodeInfo target = find(id, true);
        assertNotNull("Touch target missing: " + id, target);
        assertTrue("App window is not active and focused", appWindowFocused());
        assertTrue("Touch viewport disappeared", viewport.refresh());
        assertTrue("Touch target disappeared", target.refresh());
        assertTrue("Touch viewport is no longer visible", viewport.isVisibleToUser());
        assertTrue("Touch target is no longer visible", target.isVisibleToUser());
        assertTrue(
                "Touch target is not enabled and clickable",
                target.isEnabled() && target.isClickable());
        Rect viewportBounds = new Rect();
        Rect targetBounds = new Rect();
        viewport.getBoundsInScreen(viewportBounds);
        target.getBoundsInScreen(targetBounds);
        assertTrue(
                "Touch target is not fully inside the viewport; target="
                        + targetBounds
                        + " viewport="
                        + viewportBounds,
                !targetBounds.isEmpty() && viewportBounds.contains(targetBounds));
        touch(target, id);
    }

    /** Fixed-category diagnostics only: no labels, text, or account identifiers. */
    String touchTargetSummary(String id, String viewportId) {
        AccessibilityNodeInfo root = automation.getRootInActiveWindow();
        CharSequence owner = root == null ? null : root.getPackageName();
        String active =
                root == null
                        ? "none"
                        : owner != null && context.getPackageName().contentEquals(owner)
                                ? "app"
                                : "other";
        AccessibilityNodeInfo target = find(id, true);
        AccessibilityNodeInfo viewport = find(viewportId, true);
        Rect targetBounds = new Rect();
        Rect viewportBounds = new Rect();
        if (target != null) target.getBoundsInScreen(targetBounds);
        if (viewport != null) viewport.getBoundsInScreen(viewportBounds);
        return "active="
                + active
                + " focused="
                + appWindowFocused()
                + " target="
                + (target == null ? "missing" : targetBounds)
                + " enabled="
                + (target != null && target.isEnabled())
                + " clickable="
                + (target != null && target.isClickable())
                + " viewport="
                + (viewport == null ? "missing" : viewportBounds);
    }

    String lastApplyTouch() {
        return lastApplyTouch;
    }

    void tapId(String id) {
        if (id.equals("calltrack_dialog_confirm") || id.equals("calltrack_dialog_cancel")) {
            tapDialogAction(id);
            return;
        }
        tap(id, true);
    }

    void tapText(String text) {
        tap(text, false);
    }

    /** Tap the app-owned positive dialog action across interactive windows. */
    void tapDialogPositive() {
        tapDialogAction("calltrack_dialog_confirm");
    }

    private void tapDialogAction(String tag) {
        dismissKeyboardContactsPromptIfVisible();
        final AccessibilityNodeInfo[] found = new AccessibilityNodeInfo[1];
        try {
            await(
                    () -> {
                        found[0] = findDialogAction(automation.getWindows(), tag);
                        return found[0] != null;
                    },
                    "Visible enabled dialog action missing: " + tag);
        } catch (AssertionError missing) {
            throw new AssertionError(
                    missing.getMessage()
                            + "; "
                            + permissionControlSummary()
                            + "; "
                            + dialogActionSummary(),
                    missing);
        }
        settle();
        found[0] = findDialogAction(automation.getWindows(), tag);
        if (found[0] == null)
            throw new AssertionError(
                    "Dialog action disappeared before touch; "
                            + permissionControlSummary()
                            + "; "
                            + dialogActionSummary());
        touch(found[0], tag);
    }

    /** Select a visible permission-controller action using only known resource IDs. */
    String tapAnyId(String... ids) {
        for (String id : ids) {
            AccessibilityNodeInfo node = findPermissionControl(id);
            if (node != null) {
                tapPermissionId(id);
                return id;
            }
        }
        tapPermissionId(ids[0]); // Preserve the bounded diagnostic when no known ID is present.
        return ids[0];
    }

    private AccessibilityNodeInfo findPermissionControl(String id) {
        for (android.view.accessibility.AccessibilityWindowInfo window : automation.getWindows()) {
            AccessibilityNodeInfo root = window.getRoot();
            CharSequence owner = root == null ? null : root.getPackageName();
            if (owner == null || !permissionPackage(owner.toString())) continue;
            AccessibilityNodeInfo node = find(root, id, true);
            if (node != null && node.isEnabled()) return node;
        }
        return null;
    }

    private void tapPermissionId(String id) {
        final AccessibilityNodeInfo[] found = new AccessibilityNodeInfo[1];
        try {
            await(
                    () -> {
                        found[0] = findPermissionControl(id);
                        return found[0] != null;
                    },
                    "Visible enabled control missing: " + id);
        } catch (AssertionError missing) {
            throw new AssertionError(
                    missing.getMessage()
                            + "; "
                            + permissionControlSummary()
                            + "; "
                            + dialogActionSummary(),
                    missing);
        }
        settle();
        found[0] = findPermissionControl(id);
        if (found[0] == null)
            throw new AssertionError(
                    "Permission control disappeared before touch: "
                            + id
                            + "; "
                            + permissionControlSummary()
                            + "; "
                            + dialogActionSummary());
        touch(found[0], id);
    }

    void tapIdWhileBusy(String id) {
        tap(id, true, false);
    }

    void tapVisibleId(String id) {
        tap(id, true);
    }

    void tapVisibleText(String text) {
        tap(text, false);
    }

    private void tap(String value, boolean id) {
        tap(value, id, true);
    }

    private void tap(String value, boolean id, boolean waitForIdle) {
        if (id && value.equals("import_confirm")) {
            dismissKeyboardContactsPromptIfVisible();
            dismissKeyboard();
        }
        final AccessibilityNodeInfo[] found = new AccessibilityNodeInfo[1];
        try {
            await(
                    () -> {
                        AccessibilityNodeInfo candidate =
                                waitForIdle ? shown(value, id) : find(value, id);
                        if (candidate == null || !candidate.isEnabled()) return false;
                        // Revealing can start a scroll animation. Resolve the touch after it
                        // settles.
                        if (waitForIdle) settle();
                        else SystemClock.sleep(50);
                        found[0] = find(value, id);
                        return found[0] != null
                                && found[0].isEnabled()
                                && (!waitForIdle || touchPointIsVisible(found[0]));
                    },
                    "Visible enabled control missing: " + value);
        } catch (AssertionError missing) {
            if (!value.startsWith("permission_")) throw missing;
            throw new AssertionError(missing.getMessage() + "; " + permissionControlSummary());
        }
        touch(found[0], value);
        if (id && (value.equals("import_from") || value.equals("import_to")))
            dismissKeyboardContactsPromptIfVisible();
    }

    private AccessibilityNodeInfo findDialogAction(
            java.util.List<android.view.accessibility.AccessibilityWindowInfo> windows,
            String tag) {
        for (android.view.accessibility.AccessibilityWindowInfo window : windows) {
            AccessibilityNodeInfo found = findDialogAction(window.getRoot(), tag);
            if (found != null) return found;
        }
        return null;
    }

    private AccessibilityNodeInfo findDialogAction(AccessibilityNodeInfo node, String tag) {
        if (node == null || !node.refresh() || !node.isVisibleToUser()) return null;
        CharSequence owner = node.getPackageName();
        CharSequence resourceId = node.getViewIdResourceName();
        if (owner != null
                && context.getPackageName().contentEquals(owner)
                && resourceId != null
                && tag.contentEquals(resourceId)
                && node.isClickable()
                && node.isEnabled()) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo found = findDialogAction(node.getChild(i), tag);
            if (found != null) return found;
        }
        return null;
    }

    String dialogActionSummary() {
        AccessibilityNodeInfo root = automation.getRootInActiveWindow();
        String activeOwner = packageCategory(root == null ? null : root.getPackageName());
        java.util.List<String> windows = new java.util.ArrayList<>();
        for (android.view.accessibility.AccessibilityWindowInfo window : automation.getWindows()) {
            AccessibilityNodeInfo windowRoot = window.getRoot();
            String owner = packageCategory(windowRoot == null ? null : windowRoot.getPackageName());
            String type =
                    window.getType()
                                    == android.view.accessibility.AccessibilityWindowInfo
                                            .TYPE_APPLICATION
                            ? "application"
                            : window.getType()
                                            == android.view.accessibility.AccessibilityWindowInfo
                                                    .TYPE_INPUT_METHOD
                                    ? "input-method"
                                    : "other";
            java.util.List<String> controls = new java.util.ArrayList<>();
            collectDialogControls(windowRoot, controls);
            windows.add(owner + ":" + type + ":" + controls);
            if (windows.size() >= 8) break;
        }
        return "dialog-active="
                + activeOwner
                + " dialog-windows="
                + windows
                + " app-permissions="
                + appPermissionState()
                + " declared-runtime-permissions="
                + declaredRuntimePermissionSummary()
                + permissionRequesterLabelSummary()
                + permissionPurposeSummary();
    }

    /** Report only whether the permission prompt exposes this app's label; never emit its text. */
    private String permissionRequesterLabelSummary() {
        AccessibilityNodeInfo root = automation.getRootInActiveWindow();
        if (root == null || root.getPackageName() == null)
            return " permission-app-label=unavailable";
        if (!permissionPackage(root.getPackageName().toString())) return "";
        CharSequence label = context.getApplicationInfo().loadLabel(context.getPackageManager());
        if (label == null || label.length() == 0) return " permission-app-label=unavailable";
        return " permission-app-label="
                + (containsVisibleLabel(root, label.toString()) ? "visible" : "not-visible");
    }

    private boolean containsVisibleLabel(AccessibilityNodeInfo node, String label) {
        if (node == null || !node.isVisibleToUser()) return false;
        String normalizedLabel = label.trim().toLowerCase(java.util.Locale.ROOT);
        CharSequence text = node.getText();
        CharSequence description = node.getContentDescription();
        if (containsLabel(text, normalizedLabel) || containsLabel(description, normalizedLabel))
            return true;
        for (int i = 0; i < node.getChildCount(); i++)
            if (containsVisibleLabel(node.getChild(i), label)) return true;
        return false;
    }

    private boolean containsLabel(CharSequence value, String normalizedLabel) {
        return value != null
                && value.toString().toLowerCase(java.util.Locale.ROOT).contains(normalizedLabel);
    }

    @SuppressWarnings("deprecation")
    private String declaredRuntimePermissionSummary() {
        String[] permissions = {
            android.Manifest.permission.READ_CONTACTS,
            android.Manifest.permission.READ_CALL_LOG,
            android.Manifest.permission.READ_PHONE_STATE,
            android.Manifest.permission.READ_CALENDAR,
            android.Manifest.permission.WRITE_CALENDAR
        };
        return "{app="
                + declaredRuntimePermissions(context.getPackageName(), permissions)
                + ",instrumentation="
                + declaredRuntimePermissions(instrumentationPackage, permissions)
                + "}";
    }

    @SuppressWarnings("deprecation")
    private String declaredRuntimePermissions(String packageName, String[] permissions) {
        try {
            PackageInfo info =
                    context.getPackageManager()
                            .getPackageInfo(packageName, PackageManager.GET_PERMISSIONS);
            java.util.Set<String> declared = new java.util.HashSet<>();
            if (info.requestedPermissions != null)
                java.util.Collections.addAll(declared, info.requestedPermissions);
            java.util.List<String> matches = new java.util.ArrayList<>();
            for (String permission : permissions)
                if (declared.contains(permission))
                    matches.add(permission.substring(permission.lastIndexOf('.') + 1));
            return matches.toString();
        } catch (PackageManager.NameNotFoundException missing) {
            return "unavailable";
        }
    }

    private String permissionPurposeSummary() {
        AccessibilityNodeInfo root = permissionRoot();
        if (root == null || root.getPackageName() == null) return "";
        AccessibilityNodeInfo message = find(root, "permission_message", true);
        CharSequence value = message == null ? null : message.getText();
        if (value == null) return " permission-purpose=unavailable";
        String text = value.toString().toLowerCase(java.util.Locale.ROOT);
        String purpose =
                text.contains("call log")
                        ? "call-log"
                        : text.contains("calendar")
                                ? "calendar"
                                : text.contains("phone")
                                        ? "phone-state"
                                        : text.contains("contacts")
                                                ? "contacts"
                                                : text.contains("location")
                                                        ? "location"
                                                        : text.contains("camera")
                                                                ? "camera"
                                                                : text.contains("microphone")
                                                                        ? "microphone"
                                                                        : text.contains(
                                                                                        "notification")
                                                                                ? "notifications"
                                                                                : "other";
        return " permission-purpose=" + purpose;
    }

    private String appPermissionState() {
        String[] names = {"calendar-read", "calendar-write", "call-log-read", "phone-state-read"};
        String[] permissions = {
            android.Manifest.permission.READ_CALENDAR,
            android.Manifest.permission.WRITE_CALENDAR,
            android.Manifest.permission.READ_CALL_LOG,
            android.Manifest.permission.READ_PHONE_STATE
        };
        java.util.List<String> states = new java.util.ArrayList<>();
        for (int i = 0; i < permissions.length; i++)
            states.add(
                    names[i]
                            + "="
                            + (context.checkSelfPermission(permissions[i])
                                            == android.content.pm.PackageManager.PERMISSION_GRANTED
                                    ? "granted"
                                    : "denied"));
        return states.toString();
    }

    private String packageCategory(CharSequence owner) {
        if (owner == null) return "unavailable";
        if (context.getPackageName().contentEquals(owner)) return "app";
        if (permissionPackage(owner.toString())) return "permission";
        if ("com.android.systemui".contentEquals(owner)) return "system-ui";
        if ("com.android.launcher3".contentEquals(owner)
                || "com.google.android.apps.nexuslauncher".contentEquals(owner)) return "launcher";
        if (owner.toString().contains("inputmethod")) return "input-method";
        return "other";
    }

    private void collectDialogControls(
            AccessibilityNodeInfo node, java.util.List<String> controls) {
        if (node == null || controls.size() >= 12) return;
        CharSequence packageName = node.getPackageName();
        CharSequence resourceId = node.getViewIdResourceName();
        String id = resourceId == null ? "" : resourceId.toString();
        String control =
                id.equals("calltrack_dialog_confirm") || id.equals("calltrack_dialog_cancel")
                        ? id
                        : id.endsWith(":id/button1")
                                ? "button1"
                                : id.endsWith(":id/button2")
                                        ? "button2"
                                        : id.endsWith(":id/button3")
                                                ? "button3"
                                                : knownPermissionControl(id);
        boolean appOwner =
                packageName != null && context.getPackageName().contentEquals(packageName);
        boolean permissionOwner = packageName != null && permissionPackage(packageName.toString());
        if ((appOwner || permissionOwner)
                && node.isVisibleToUser()
                && node.isClickable()
                && !control.equals("other")) {
            String widget =
                    "android.widget.Button".contentEquals(node.getClassName())
                            ? "android.widget.Button"
                            : "other";
            controls.add(
                    control + ":" + widget + ":enabled=" + node.isEnabled() + ":clickable=true");
        }
        for (int i = 0; i < node.getChildCount() && controls.size() < 12; i++)
            collectDialogControls(node.getChild(i), controls);
    }

    private String knownPermissionControl(String id) {
        for (String value :
                new String[] {
                    "permission_allow_button",
                    "permission_allow_one_time_button",
                    "permission_allow_foreground_only_button",
                    "permission_deny_button",
                    "permission_deny_and_dont_ask_again_button"
                }) if (id.endsWith(":id/" + value)) return value;
        return "other";
    }

    private void touch(AccessibilityNodeInfo node, String selector) {
        String packageName = String.valueOf(node.getPackageName());
        assertTrue(
                "Refusing a control in an unexpected package: " + packageName,
                packageName.equals(context.getPackageName())
                        || selector.startsWith("permission_") && permissionPackage(packageName));
        injectTouch(node);
    }

    private void injectTouch(AccessibilityNodeInfo node) {
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        assertFalse(bounds.isEmpty());
        String id = node.getViewIdResourceName();
        if ("auto_enable".equals(id) || id != null && id.endsWith(":id/auto_enable")) {
            lastApplyTouch = bounds + " x=" + bounds.centerX() + " y=" + bounds.centerY();
        }
        MotionEvent.PointerProperties finger = new MotionEvent.PointerProperties();
        finger.id = 0;
        finger.toolType = MotionEvent.TOOL_TYPE_FINGER;
        MotionEvent.PointerCoords point = new MotionEvent.PointerCoords();
        point.x = bounds.centerX();
        point.y = bounds.centerY();
        point.size = 1;
        MotionEvent.PointerProperties[] properties = {finger};
        MotionEvent.PointerCoords[] coordinates = {point};
        long at = SystemClock.uptimeMillis();
        for (int action : new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            point.pressure = action == MotionEvent.ACTION_DOWN ? 1 : 0;
            MotionEvent event =
                    MotionEvent.obtain(
                            at,
                            SystemClock.uptimeMillis(),
                            action,
                            1,
                            properties,
                            coordinates,
                            0,
                            0,
                            1,
                            1,
                            0,
                            0,
                            InputDevice.SOURCE_TOUCHSCREEN,
                            0);
            try {
                assertTrue(automation.injectInputEvent(event, true));
            } finally {
                event.recycle();
            }
            if (action == MotionEvent.ACTION_DOWN) SystemClock.sleep(40);
        }
        SystemClock.sleep(250);
    }

    private String permissionControlSummary() {
        java.util.List<String> owners = new java.util.ArrayList<>();
        java.util.List<String> controls = new java.util.ArrayList<>();
        for (android.view.accessibility.AccessibilityWindowInfo window : automation.getWindows()) {
            AccessibilityNodeInfo root = window.getRoot();
            CharSequence owner = root == null ? null : root.getPackageName();
            if (owner != null && permissionPackage(owner.toString())) owners.add(owner.toString());
            collectPermissionControls(root, controls);
        }
        return "permission-root="
                + (owners.isEmpty() ? "unavailable" : owners.get(0))
                + " permission-controls="
                + controls
                + permissionActivityLauncherSummary();
    }

    /** Read only the launcher package of the visible legacy permission activity. */
    private String permissionActivityLauncherSummary() {
        boolean permissionActivity = false;
        int activityLines = 0;
        try (ParcelFileDescriptor descriptor =
                        automation.executeShellCommand("dumpsys activity activities");
                BufferedReader reader =
                        new BufferedReader(
                                new InputStreamReader(
                                        new FileInputStream(descriptor.getFileDescriptor()),
                                        StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.contains("GrantPermissionsActivity")) {
                    permissionActivity = true;
                    activityLines = 0;
                } else if (line.trim().startsWith("* Hist #")) {
                    permissionActivity = false;
                    activityLines = 0;
                }
                if (!permissionActivity) continue;
                activityLines++;
                java.util.regex.Matcher launcher =
                        java.util.regex.Pattern.compile(
                                        "launchedFromPackage=([A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*){1,15})")
                                .matcher(line);
                if (launcher.find()) return " permission-launcher=" + launcher.group(1);
                if (activityLines >= 20) permissionActivity = false;
            }
        } catch (Exception ignored) {
            return " permission-launcher=diagnostic-unavailable";
        }
        return " permission-launcher=unavailable";
    }

    private void collectPermissionControls(
            AccessibilityNodeInfo node, java.util.List<String> controls) {
        if (node == null || controls.size() >= 16) return;
        CharSequence owner = node.getPackageName();
        CharSequence resourceId = node.getViewIdResourceName();
        if (owner != null
                && permissionPackage(owner.toString())
                && node.isVisibleToUser()
                && node.isClickable()
                && resourceId != null) {
            controls.add(resourceId + ":" + node.getClassName() + ":enabled=" + node.isEnabled());
        }
        for (int i = 0; i < node.getChildCount() && controls.size() < 16; i++)
            collectPermissionControls(node.getChild(i), controls);
    }

    private boolean permissionPackage(String owner) {
        return owner.equals("com.google.android.permissioncontroller")
                || owner.equals("com.android.permissioncontroller")
                || android.os.Build.VERSION.SDK_INT < 29
                        && (owner.equals("com.google.android.packageinstaller")
                                || owner.equals("com.android.packageinstaller"));
    }

    private String permissionMessage() {
        AccessibilityNodeInfo root = permissionRoot();
        if (root == null
                || root.getPackageName() == null
                || !permissionPackage(root.getPackageName().toString())) return null;
        AccessibilityNodeInfo message = find(root, "permission_message", true);
        return message == null || message.getText() == null ? "" : message.getText().toString();
    }

    private AccessibilityNodeInfo permissionRoot() {
        AccessibilityNodeInfo active = automation.getRootInActiveWindow();
        if (active != null
                && active.getPackageName() != null
                && permissionPackage(active.getPackageName().toString())) return active;
        for (android.view.accessibility.AccessibilityWindowInfo window : automation.getWindows()) {
            AccessibilityNodeInfo root = window.getRoot();
            if (root != null
                    && root.getPackageName() != null
                    && permissionPackage(root.getPackageName().toString())) return root;
        }
        return null;
    }

    boolean permissionDialogs(boolean denyFirst, BooleanSupplier complete) {
        long deadline = SystemClock.elapsedRealtime() + 45000;
        int handled = 0;
        boolean requiresSettingsGrant = false;
        while (SystemClock.elapsedRealtime() < deadline) {
            String before = permissionMessage();
            if (before != null) {
                boolean changed = false;
                for (int attempt = 0; attempt < 3 && !changed; attempt++) {
                    capture("permission-" + (denyFirst ? "deny" : "allow") + "-" + handled);
                    if (!denyFirst && permissionMessage() == null && complete.getAsBoolean()) {
                        capture("permission-restored-without-dialog");
                        return false;
                    }
                    if (denyFirst && handled == 0) {
                        String selected =
                                tapAnyId(
                                        "permission_deny_button",
                                        "permission_deny_and_dont_ask_again_button");
                        requiresSettingsGrant = selected.contains("and_dont_ask_again");
                    } else {
                        tapPermissionId("permission_allow_button");
                    }
                    long transition = SystemClock.elapsedRealtime() + 3000;
                    do {
                        if (!java.util.Objects.equals(before, permissionMessage())) {
                            changed = true;
                            break;
                        }
                        SystemClock.sleep(100);
                    } while (SystemClock.elapsedRealtime() < transition);
                }
                assertTrue(
                        "Permission choice did not advance the actual dialog; "
                                + dialogActionSummary(),
                        changed);
                handled++;
            } else if (handled > 0 || !denyFirst && complete.getAsBoolean()) {
                settle();
                AccessibilityNodeInfo root = automation.getRootInActiveWindow();
                if (root != null
                        && root.getPackageName() != null
                        && context.getPackageName().contentEquals(root.getPackageName())
                        && permissionMessage() == null) return requiresSettingsGrant;
            } else SystemClock.sleep(100);
        }
        throw new AssertionError(
                "Permission dialog sequence did not complete; " + dialogActionSummary());
    }

    private void settle() {
        try {
            automation.waitForIdle(700, 5000);
        } catch (java.util.concurrent.TimeoutException busy) {
            throw new AssertionError("UI did not settle before touch/capture", busy);
        }
        SystemClock.sleep(200);
    }

    void capture(String name) {
        settle();
        try {
            File directory = new File(context.getFilesDir(), "ui-evidence");
            assertTrue(directory.isDirectory() || directory.mkdirs());
            String unique = name;
            for (int suffix = 1; new File(directory, unique + ".png").exists(); suffix++)
                unique = name + "-" + suffix;
            Bitmap image = automation.takeScreenshot();
            assertNotNull("Rendered screenshot unavailable", image);
            try (FileOutputStream stream =
                    new FileOutputStream(new File(directory, unique + ".png"))) {
                assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, stream));
            } finally {
                image.recycle();
            }
            StringBuilder tree = new StringBuilder();
            describe(automation.getRootInActiveWindow(), tree, 0);
            try (FileOutputStream stream =
                    new FileOutputStream(new File(directory, unique + ".txt"))) {
                stream.write(tree.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception error) {
            throw new AssertionError("UI evidence failed", error);
        }
    }

    private void describe(AccessibilityNodeInfo node, StringBuilder out, int depth) {
        if (node == null) return;
        if (!node.refresh()) {
            out.append(depth).append(" obsolete=true\n");
            return;
        }
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        out.append(depth)
                .append(' ')
                .append(node.getPackageName())
                .append(' ')
                .append(node.getViewIdResourceName())
                .append(" visible=")
                .append(node.isVisibleToUser())
                .append(" enabled=")
                .append(node.isEnabled())
                .append(" clickable=")
                .append(node.isClickable())
                .append(" focusable=")
                .append(node.isFocusable())
                .append(" focused=")
                .append(node.isFocused())
                .append(" checked=")
                .append(node.getChecked())
                .append(' ')
                .append(bounds)
                .append(' ')
                .append(node.getText())
                .append(" description=")
                .append(node.getContentDescription())
                .append('\n');
        for (int i = 0; i < node.getChildCount(); i++) describe(node.getChild(i), out, depth + 1);
    }
}
