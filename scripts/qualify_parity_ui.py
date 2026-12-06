#!/usr/bin/env -S uv run python
"""Dedicated-emulator real CallLog/CalendarContract and rendered UI acceptance.

Requires selected device, matching build receipt and absent test packages. On native
failure attempts scoped fixture recovery BEFORE uninstalling its cleanup code.
"""
from parity_targets import is_dedicated_ui_avd
from parity_health import require_healthy_boot
import argparse
from contextlib import contextmanager
import hashlib
import json
import os
import re
import stat
import time
from parity_environment import EmulatorDisplayEnvironment as EmulatorEnvironment
from pathlib import Path
import subprocess
import uuid
from run_slice_build import inputs

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = 'org.calltrack.community.dev'
TEST_PACKAGE = PACKAGE + '.test'
PROBE_JOB_QUERY = (
    r"""dump=$(dumpsys jobscheduler) || exit 1; printf '%s\n' "$dump" | grep -E """
    r"""'org\.calltrack\.community\.dev/.*#CallHistoryTriggerProbe#|"""
    r"""#CallHistoryTriggerProbe#.*org\.calltrack\.community\.dev/'; code=$?; [ "$code" -le 1 ]"""
)
NATIVE_PROBE_TAG = 'NativeCallHistoryTriggerProbe'
NATIVE_PROBE_JOB_QUERY = PROBE_JOB_QUERY.replace('#CallHistoryTriggerProbe#', NATIVE_PROBE_TAG)
DIAGNOSTIC_SUITES = ('trigger-workmanager', 'trigger-native')
TEST_CLASS = 'com.markobl.calllogsync.slice.PositiveUiTest'
RECEIPT_NAMES = {
    'settings': 'parity-ui-receipt.json',
    'imports': 'parity-ui-imports-receipt.json',
    'recovery': 'parity-ui-recovery-receipt.json',
    'accessibility': 'parity-ui-accessibility-receipt.json',
    'trigger-workmanager': 'trigger-workmanager-receipt.json',
    'trigger-native': 'trigger-native-receipt.json',
}


@contextmanager
def resizable_display(command):
    # Resize the dedicated display itself so ATF measures the same device pixels
    # as Compose. A virtual Compose density can shrink a 48 dp target in Android.
    original = command('shell', 'wm', 'size')
    size = re.fullmatch(r'Physical size: \d+x\d+(?:\nOverride size: (\d+x\d+))?', original)
    density = re.fullmatch(
        r'Physical density: (\d+)(?:\nOverride density: (\d+))?', command('shell', 'wm', 'density'))
    if not size or not density:
        raise RuntimeError('Unqualified emulator dimensions')
    scale = int(density[2] or density[1]) / 160

    def resize(width, height):
        pixels = f'{round(width * scale)}x{round(height * scale)}'
        command('shell', 'wm', 'size', pixels)
        if f'Override size: {pixels}' not in command('shell', 'wm', 'size').splitlines():
            raise RuntimeError('Emulator dimensions not confirmed')

    try:
        yield resize
    finally:
        command('shell', 'wm', 'size', size[1] or 'reset')
        if command('shell', 'wm', 'size') != original:
            raise RuntimeError('Emulator dimensions were not restored')


def check_adaptive_windows(command, check):
    with resizable_display(command) as resize:
        for profile, width, height in (('compact', 360, 720), ('medium', 720, 900),
                                       ('expanded', 1200, 1260)):
            resize(width, height)
            check(f'{profile}WindowKeepsPrimaryActionAccessible',
                  'com.markobl.calllogsync.slice.AdaptiveCallTrackScreenTest')
            if profile == 'expanded':
                check('expandedSettingsShowsOneActiveDetailWithAccessibleNavigation',
                      'com.markobl.calllogsync.slice.AdaptiveCallTrackNavigationTest')


def check_call_history_process_recovery(command, check, token, native=False):
    """Drive a synthetic change while no instrumentation process is running."""
    if not re.fullmatch(r'[a-f0-9]{32}', token):
        raise ValueError('Invalid synthetic fixture token')
    test_class = 'com.markobl.calllogsync.slice.CallHistoryTriggerTest'
    account = PACKAGE + '.parity.' + token
    prepare, verify, cleanup = (
        ('prepareNativeTriggerForProcessDeath', 'verifyNativeTriggerAfterProcessDeath',
         'cleanupNativeProcessDeathProbe') if native else
        ('prepareCallLogTriggerForProcessDeath', 'verifyCallLogTriggerAfterProcessDeath',
         'cleanupCallLogProcessDeathProbe')
    )
    query = NATIVE_PROBE_JOB_QUERY if native else PROBE_JOB_QUERY
    tag = NATIVE_PROBE_TAG if native else '#CallHistoryTriggerProbe#'

    def pid():
        value = command('shell', 'pidof ' + PACKAGE + ' || true')
        if value and not re.fullmatch(r'[1-9][0-9]{0,8}', value):
            raise RuntimeError('Unexpected app process identity')
        return value

    def pending_probe():
        # A failed scheduler read is not evidence that the job is absent.
        # Only retain lines for the fixed synthetic worker, not the system job dump.
        lines = command('shell', query)
        return any(line.strip().startswith('JOB ') and PACKAGE in line and
                   tag in line for line in lines.splitlines())

    def query_fixture():
        return command('shell', 'content query --uri content://call_log/calls '
                       '--projection _id --where "subscription_id=\'' + account + '\'"')

    def await_condition(predicate, message, seconds):
        deadline = time.monotonic() + seconds
        while not predicate():
            if time.monotonic() >= deadline:
                raise RuntimeError(message)
            time.sleep(0.5)

    try:
        check(prepare, test_class)
        work_id = command('shell', 'run-as', PACKAGE, 'cat', 'cache/trigger-probe-' + token)
        try:
            if str(uuid.UUID(work_id)) != work_id:
                raise ValueError('Noncanonical UUID')
        except ValueError as error:
            raise RuntimeError('Unexpected probe work identity') from error
        started = command('shell', 'am', 'start', '-W', '-n',
                          PACKAGE + '/com.markobl.calllogsync.slice.CalendarSliceActivity')
        if 'Status: ok' not in started:
            raise RuntimeError('App did not start before the process-death probe')
        # Match the qualified idle-process scenario before moving it to the background.
        time.sleep(5)
        original = pid()
        if not original:
            raise RuntimeError('App process was not present before the probe')
        command('shell', 'input', 'keyevent', 'KEYCODE_HOME')
        def cached():
            importance = command('shell', 'cmd', 'activity', 'package-importance', PACKAGE)
            if not re.fullmatch(r'[0-9]{1,4}', importance):
                raise RuntimeError('Unexpected app process importance')
            return pid() == original and 400 <= int(importance) < 1000

        await_condition(cached, 'App process did not become cached', 15)
        if not pending_probe():
            raise RuntimeError('App process or registered trigger changed before the signal')
        command('shell', 'run-as', PACKAGE, 'kill', '-9', original)
        await_condition(lambda: not pid(), 'App process survived the signal', 15)
        if not pending_probe() or query_fixture() != 'No result found.' or pid():
            raise RuntimeError('Synthetic trigger was not ready with the app absent')
        if native:
            command('shell', 'run-as', PACKAGE, 'test', '!', '-e',
                    'cache/native-trigger-result-' + token)
            if pid():
                raise RuntimeError('App restarted before the synthetic provider change')
        date = int(time.time() * 1000)
        result = command('shell', 'content insert --uri content://call_log/calls '
                         '--bind subscription_id:s:' + account + ' --bind number:s:5550100 '
                         '--bind date:l:' + str(date) + ' --bind type:i:2 '
                         '--bind duration:l:2 --bind presentation:i:1')
        if 'Exception' in result or 'Error' in result:
            raise RuntimeError('Synthetic call fixture insert failed')
        if not re.fullmatch(r'Row: 0 _id=[0-9]+', query_fixture()):
            raise RuntimeError('Synthetic call fixture was not inserted exactly once')
        restarted = False

        def settled():
            nonlocal restarted
            current = pid()
            restarted = restarted or bool(current and current != original)
            return restarted and not pending_probe()

        await_condition(settled, 'Triggered job did not settle after process death', 40)
        check(verify, test_class)
    finally:
        check(cleanup, test_class)


def check_journal_date_pickers(command, check):
    # The dialog is an Android window, so qualify its native resources and font scale.
    locales = ('shell', 'cmd', 'locale', 'get-app-locales', PACKAGE)
    set_locales = ('shell', 'cmd', 'locale', 'set-app-locales', PACKAGE)
    original_locales = command(*locales)
    if not original_locales.endswith('are []'):
        raise RuntimeError('Expected no app locale on the fresh Journal fixture')
    font_scale = ('shell', 'settings', 'get', 'system', 'font_scale')
    original_scale = command(*font_scale)
    if not re.fullmatch(r'null|\d+(?:\.\d+)?', original_scale):
        raise RuntimeError('Unrecognised emulator font scale')

    def check_profile(language, scale, method):
        command(*set_locales, '--locales', language)
        command('shell', 'settings', 'put', 'system', 'font_scale', scale)
        check(method, 'com.markobl.calllogsync.slice.CallJournalPanelTest')

    try:
        check_profile('en-US', '1.0', 'calendarPickerRequiresConfirmationAndLeavesOtherDateBoundaryUnchanged')
        with resizable_display(command) as resize:
            resize(360, 720)
            check_profile('de-DE', '2.0', 'calendarPickerGermanRtlAtLargeTextKeepsBothBoundsAccessible')
    finally:
        try:
            command(*set_locales)
        finally:
            if original_scale == 'null':
                command('shell', 'settings', 'delete', 'system', 'font_scale')
            else:
                command('shell', 'settings', 'put', 'system', 'font_scale', original_scale)
        if command(*locales) != original_locales or command(*font_scale) != original_scale:
            raise RuntimeError('Journal locale and font scale were not restored')


def write_receipt(directory, expected, suite, receipt, replace):
    """Write only a regular receipt in the directory selected for this run."""
    filename = RECEIPT_NAMES[suite]
    directory_fd = os.open(directory, os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW)
    try:
        def require_same_directory():
            try:
                current = directory.stat(follow_symlinks=False)
            except OSError as error:
                raise RuntimeError('Receipt directory changed during the run') from error
            opened = os.fstat(directory_fd)
            identity = (expected.st_dev, expected.st_ino)
            if ((current.st_dev, current.st_ino) != identity or
                    (opened.st_dev, opened.st_ino) != identity):
                raise RuntimeError('Receipt directory changed during the run')

        require_same_directory()
        flags = os.O_WRONLY | os.O_CREAT | os.O_NOFOLLOW | os.O_NONBLOCK
        if not replace:
            flags |= os.O_EXCL
        descriptor = os.open(filename, flags, 0o600, dir_fd=directory_fd)
        with os.fdopen(descriptor, 'w') as stream:
            info = os.fstat(stream.fileno())
            if not stat.S_ISREG(info.st_mode) or info.st_nlink != 1:
                raise RuntimeError('Unsafe receipt file')
            os.fchmod(stream.fileno(), 0o600)
            stream.truncate(0)
            stream.write(json.dumps(receipt, indent=2) + '\n')
        require_same_directory()
    finally:
        os.close(directory_fd)


def native_failure_summary(method, output, declared_permissions=None):
    """Return source locations and allowlisted numeric/platform diagnostics."""
    source_frame = re.compile(
        r'at com\.markobl\.calllogsync\.slice\.[A-Za-z0-9_.$<>-]+\('
        r'(?:(?:PositiveUiTest|ImportUiTest|RecoveryUiTest|ParityProviderTest|RenderedUi)\.java|'
        r'(?:ManualCalendarScreenTest|AdaptiveCallTrack(?:Screen|Navigation)Test|'
        r'HistoricalImport(?:Destination|Filters)PanelTest)\.kt):\d+\)'
    )
    frames = []
    for line in output.splitlines():
        if match := source_frame.match(line.strip()):
            frames.append(match.group())
    detail = '; '.join(frames[:6])
    if not output.strip():
        detail = (detail + '; ' if detail else '') + 'instrumentation-output-empty'
    elif 'INSTRUMENTATION_FAILED' in output or 'shortMsg=Process crashed' in output:
        detail = (detail + '; ' if detail else '') + 'instrumentation-process-failed'
    elif 'FAILURES!!!' in output or 'INSTRUMENTATION_STATUS_CODE: -1' in output:
        detail = (detail + '; ' if detail else '') + 'instrumentation-test-failed'
    elif 'OK (1 test)' in output:
        detail = (detail + '; ' if detail else '') + 'instrumentation-success-marker-without-clean-result'
    elif 'INSTRUMENTATION_RESULT:' in output:
        detail = (detail + '; ' if detail else '') + 'instrumentation-result-without-success-marker'
    else:
        detail = (detail + '; ' if detail else '') + 'instrumentation-result-marker-missing'
    protocol_markers = {
        'status': any(line.startswith('INSTRUMENTATION_STATUS:') for line in output.splitlines()),
        'result': any(line.startswith('INSTRUMENTATION_RESULT:') for line in output.splitlines()),
        'code': any(line.startswith('INSTRUMENTATION_CODE:') for line in output.splitlines()),
    }
    protocol = ','.join(name for name, present in protocol_markers.items() if present) or 'none'
    detail = (detail + '; ' if detail else '') + 'instrumentation-protocol=' + protocol
    status_keys = sorted(set(re.findall(
        r'^INSTRUMENTATION_STATUS: ([A-Za-z_]+)=', output, re.MULTILINE
    )) & {'id', 'test', 'class', 'numtests', 'current', 'stream', 'stack', 'Error'})
    if status_keys:
        detail += '; instrumentation-status-keys=' + ','.join(status_keys)
    status_codes = re.findall(
        r'^INSTRUMENTATION_STATUS_CODE: (-?\d+)$', output, re.MULTILINE
    )
    if status_codes:
        detail += '; instrumentation-status-codes=' + ','.join(status_codes[:12])
    exception = re.search(
        r'^INSTRUMENTATION_STATUS: stack=((?:java|android|androidx)\.[A-Za-z0-9_.$]+'
        r'(?:Exception|Error))(?::|$)', output, re.MULTILINE
    )
    if exception:
        detail += '; instrumentation-exception=' + exception.group(1)
    for diagnostic in (
        'runtime-fatal-exception', 'runtime-anr', 'runtime-test-process-died',
        'runtime-app-process-died', 'runtime-permission-denial',
        'runtime-permission-controller', 'runtime-shell-pipe-failure',
        'runtime-background-start-blocked',
    ):
        if diagnostic + '=true' in output:
            detail += '; ' + diagnostic
    runtime_exception = re.search(
        r'runtime-exception=(java\.[A-Za-z0-9_.$]+|android\.[A-Za-z0-9_.$]+|'
        r'androidx\.[A-Za-z0-9_.$]+)', output
    )
    if runtime_exception:
        detail += '; runtime-exception=' + runtime_exception.group(1)
    for name, allowed in (
        ('runtime-fatal-process', 'app|driver|test|permission-controller|input-method|platform|other'),
        ('runtime-fatal-source', 'app|test|project|permission-controller|input-method|platform'),
    ):
        category = re.search(r'\b' + name + r'=(' + allowed + r')(?![a-z-])', output)
        if category:
            detail += '; ' + category.group(0)
    project_frame = re.search(
        r'\bruntime-project-frame=((?:HistoricalImportActivity|ReceiptRecoveryActivity|'
        r'ImportUiTest|RecoveryUiTest|RenderedUi)(?:\$[A-Za-z0-9_$]+)?\.[A-Za-z0-9_$]+)', output)
    if project_frame:
        detail += '; ' + project_frame.group(0)
    # The rendered accessibility gate may fail on an unlabeled control. Retain
    # only its resource ID and widget class; suppress its visible text/label.
    control = re.search(
        r'Unlabelled interactive control id=([^\s]*) class=([^\s]*)', output)
    if control:
        detail = (detail + '; ' if detail else '') + (
            'unlabelled control id=' + control.group(1) +
            ' class=' + control.group(2))
    anchor = re.search(
        r'Enabled anchor must expose keyboard focus ([a-z0-9_]+) enabled=(true|false)',
        output)
    if anchor:
        detail = (detail + '; ' if detail else '') + (
            'non-focusable anchor id=' + anchor.group(1) +
            ' enabled=' + anchor.group(2))
    initial_focus = re.search(
        r'(?:The initial keyboard target must accept focus|Initial keyboard focus was not applied) ([a-z0-9_]+)',
        output)
    if initial_focus:
        detail += '; keyboard-initial-focus-missing anchor id=' + initial_focus.group(1)
    window_focus = re.search(
        r'Screen window did not receive keyboard input focus ([a-z0-9_]+)', output)
    if window_focus:
        detail += '; keyboard-window-focus-missing anchor id=' + window_focus.group(1)
    rejected_tab = re.search(r'Android did not accept the Tab key (down|up)', output)
    if rejected_tab:
        detail += '; keyboard-tab-injection-rejected phase=' + rejected_tab.group(1)
    keyboard_anchor = re.search(
        r'Keyboard Tab did not expose visible application focus ([a-z0-9_]+)',
        output)
    if keyboard_anchor:
        detail = (detail + '; ' if detail else '') + (
            'keyboard-focus-missing anchor id=' + keyboard_anchor.group(1))
        focus_state = re.search(
            r'focus-state=(no-root|none|stale|initial|not-focused|not-focusable|not-visible|foreign|not-in-tree)(?![a-z-])',
            output)
        if focus_state:
            detail += '; keyboard-focus-state=' + focus_state.group(1)
        focus_node = re.search(
            r'focus-node=(none|view|group|scroll|text|button|other):'
            r'(none|app|foreign):(true|false):(true|false):(true|false) '
            r'focus-tree-moved=(true|false)(?![a-z])', output)
        if focus_node:
            detail += '; ' + focus_node.group(0)
    # Keep only numeric geometry from the system-bars assertion; screenshot or
    # arbitrary rendered strings remain private in the ignored local receipt.
    geometry = re.search(
        r'(settings|manual|imports|recovery) visible content begins at (-?\d+) beneath system area (\d+)',
        output)
    if geometry:
        detail = (detail + '; ' if detail else '') + (
            'system-inset screen=' + geometry.group(1) +
            ' content_top=' + geometry.group(2) +
            ' required_top=' + geometry.group(3))
    # Permission-controller UI text varies by Android release. Surface only
    # known assertion categories and allowlisted control IDs, never dialog text.
    if 'Permission choice did not advance the actual dialog' in output:
        detail = (detail + '; ' if detail else '') + 'permission-dialog-choice-did-not-advance'
    elif 'Permission dialog sequence did not complete' in output:
        detail = (detail + '; ' if detail else '') + 'permission-dialog-sequence-incomplete'
    if 'Refusing nonempty call provider' in output:
        detail = (detail + '; ' if detail else '') + 'synthetic-calllog-provider-not-empty'
    if 'java.lang.AssertionError: expected non-null' in output:
        detail = (detail + '; ' if detail else '') + 'expected-provider-result-was-null'
    if 'Visible enabled dialog action missing: calltrack_dialog_confirm' in output:
        detail = (detail + '; ' if detail else '') + 'import-confirmation-dialog-action-missing'
    if 'Refusing a control in an unexpected package:' in output:
        detail = (detail + '; ' if detail else '') + 'dialog-action-owned-by-unexpected-window'
    dialog_active = re.search(
        r'dialog-active=(app|permission|system-ui|launcher|input-method|other|unavailable)', output)
    if dialog_active:
        detail = (detail + '; ' if detail else '') + 'dialog-active=' + dialog_active.group(1)
    dialog_windows = re.findall(
        r'(app|permission|system-ui|launcher|input-method|other|unavailable):'
        r'(application|input-method|other):', output)
    if dialog_windows:
        detail = (detail + '; ' if detail else '') + 'dialog-windows=' + ','.join(
            owner + ':' + kind for owner, kind in dialog_windows[:8])
    dialog_controls = re.findall(
        r'(button[1-3]|calltrack_dialog_(?:confirm|cancel)|'
        r'permission_(?:allow|allow_one_time|allow_foreground_only|deny|deny_and_dont_ask_again)_button|other):'
        r'(android\.widget\.Button|other):enabled=(true|false):'
        r'clickable=true', output)
    if dialog_controls:
        detail = (detail + '; ' if detail else '') + 'dialog-controls=' + ','.join(
            ':'.join(control) for control in dialog_controls[:12])
    app_permissions = re.findall(
        r'(calendar-read|calendar-write|call-log-read|phone-state-read)=(granted|denied)',
        output)
    if app_permissions:
        detail = (detail + '; ' if detail else '') + 'app-permissions=' + ','.join(
            ':'.join(permission) for permission in app_permissions[:4])
    declared_runtime_permissions = re.search(
        r'declared-runtime-permissions=\{app=\[([A-Z_,]*)\],'
        r'instrumentation=\[([A-Z_,]*)\]\}', output)
    if declared_runtime_permissions:
        allowed_permissions = {
            'READ_CONTACTS',
            'READ_CALL_LOG',
            'READ_PHONE_STATE',
            'READ_CALENDAR',
            'WRITE_CALENDAR',
        }
        app_names = declared_runtime_permissions.group(1)
        test_names = declared_runtime_permissions.group(2)
        app_declared = app_names.split(',') if app_names else []
        test_declared = test_names.split(',') if test_names else []
        if set(app_declared + test_declared) <= allowed_permissions:
            detail = (detail + '; ' if detail else '') + (
                'declared-runtime-permissions=app:' + ','.join(app_declared)
                + '|instrumentation:' + ','.join(test_declared))
    if declared_permissions is not None:
        detail = (detail + '; ' if detail else '') + (
            'apk-runtime-permissions=' + declared_permissions)
    permission_purpose = re.search(
        r'permission-purpose=(call-log|calendar|phone-state|contacts|location|camera|'
        r'microphone|notifications|other|unavailable)', output)
    if permission_purpose:
        detail = (detail + '; ' if detail else '') + (
            'permission-purpose=' + permission_purpose.group(1))
    permission_app_label = re.search(
        r'permission-app-label=(visible|not-visible|unavailable)', output)
    if permission_app_label:
        detail = (detail + '; ' if detail else '') + (
            'permission-app-label=' + permission_app_label.group(1))
    missing_permission = re.search(
        r'Visible enabled control missing: (permission_(?:deny|allow)_button)', output)
    if missing_permission:
        detail = (detail + '; ' if detail else '') + (
            'missing-permission-control=' + missing_permission.group(1))
    permission_root = re.search(
        r'permission-root=(com\.android\.permissioncontroller|com\.google\.android\.permissioncontroller|com\.android\.packageinstaller|com\.google\.android\.packageinstaller|unavailable|diagnostic-unavailable)',
        output)
    if permission_root:
        detail = (detail + '; ' if detail else '') + 'permission-root=' + permission_root.group(1)
    permission_launcher = re.search(
        r'permission-launcher=([A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z][A-Za-z0-9_]*){1,15})',
        output,
    )
    if permission_launcher:
        detail = (detail + '; ' if detail else '') + (
            'permission-launcher=' + permission_launcher.group(1))
    activity_top = re.search(
        r'activity-top=(app|test|permission-controller|input-method|system-ui|launcher|other|unavailable)',
        output,
    )
    if activity_top:
        detail = (detail + '; ' if detail else '') + activity_top.group(0)
    activity_records = re.search(
        r'activity-records=(none|import|recovery|import,recovery|unavailable)(?![a-z,-])', output)
    if activity_records:
        detail = (detail + '; ' if detail else '') + activity_records.group(0)
    system_controls = re.findall(
        r':id/([a-z0-9_]+):(android\.[A-Za-z0-9_.$]+):enabled=(true|false)', output)
    if system_controls:
        safe_controls = [
            item for item in system_controls[:16]
            if item[0].startswith('permission_') or item[0] in ('button1', 'button2', 'button3')
        ]
        if safe_controls:
            detail = (detail + '; ' if detail else '') + (
                'permission-controls=' + ','.join(
                    control + ':' + widget + ':enabled=' + enabled
                    for control, widget, enabled in safe_controls))
    suffix = ' (' + detail + ')' if detail else ''
    return 'Native acceptance failed: ' + method + suffix


def apk_runtime_permission_summary(app_apk, test_apk, aapt):
    """Read only fixed permission names from the already-validated APK manifests."""
    allowed = {
        'READ_CONTACTS',
        'READ_CALL_LOG',
        'READ_PHONE_STATE',
        'READ_CALENDAR',
        'WRITE_CALENDAR',
    }

    def names(apk):
        output = subprocess.check_output(
            [str(aapt), 'dump', 'permissions', str(apk)],
            text=True,
            stderr=subprocess.DEVNULL,
        )
        declared = set(re.findall(
            r"uses-permission: name='android\.permission\.([A-Z_]+)'", output))
        return ','.join(sorted(declared & allowed))

    return names(app_apk) + '|instrumentation:' + names(test_apk)


def permission_activity_launcher_summary(activity_dump):
    """Retain only the launcher package from a GrantPermissionsActivity record."""
    in_permission_record = False
    for line in activity_dump.splitlines():
        if 'GrantPermissionsActivity' in line:
            in_permission_record = True
        elif line.lstrip().startswith('* Hist #'):
            in_permission_record = False
        if not in_permission_record:
            continue
        launcher = re.search(
            r'launchedFromPackage=([A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z][A-Za-z0-9_]*){1,15})',
            line,
        )
        if launcher:
            return 'permission-launcher=' + launcher.group(1)
    return 'permission-launcher=unavailable'


def activity_top_summary(activity_dump):
    """Classify the resumed/focused activity owner without exposing its class."""
    for line in activity_dump.splitlines():
        if not re.search(r'(?:mResumedActivity|topResumedActivity|mFocusedActivity)', line):
            continue
        component = re.search(
            r'(?:u\d+\s+)?([A-Za-z][A-Za-z0-9_.]+)/[A-Za-z0-9_.$]+', line
        )
        if not component:
            continue
        package = component.group(1)
        if package == PACKAGE:
            category = 'app'
        elif package == TEST_PACKAGE:
            category = 'test'
        elif package in ('com.android.permissioncontroller',
                         'com.google.android.permissioncontroller',
                         'com.android.packageinstaller',
                         'com.google.android.packageinstaller'):
            category = 'permission-controller'
        elif package.startswith(('com.android.inputmethod',
                                 'com.google.android.inputmethod')):
            category = 'input-method'
        elif package == 'com.android.systemui':
            category = 'system-ui'
        elif package in ('com.android.launcher3', 'com.google.android.apps.nexuslauncher'):
            category = 'launcher'
        else:
            category = 'other'
        return 'activity-top=' + category
    return 'activity-top=unavailable'


def activity_record_summary(activity_dump):
    """Report only whether either of the two fixed test activities has a record."""
    if not activity_dump.strip():
        return 'activity-records=unavailable'
    records = []
    for name, activity in (('import', 'HistoricalImportActivity'),
                           ('recovery', 'ReceiptRecoveryActivity')):
        if any('* Hist #' in line and PACKAGE + '/com.markobl.calllogsync.slice.' + activity in line
               for line in activity_dump.splitlines()):
            records.append(name)
    return 'activity-records=' + (','.join(records) or 'none')


def runtime_failure_summary(logcat):
    """Summarize known runtime failures without retaining log text or app data."""
    categories = []
    lowered = logcat.lower()
    if 'fatal exception' in lowered:
        categories.append('runtime-fatal-exception=true')
    if 'anr in ' in lowered or 'application not responding' in lowered:
        categories.append('runtime-anr=true')
    if 'permission denial' in lowered:
        categories.append('runtime-permission-denial=true')
    if 'grantpermissionsactivity' in lowered:
        categories.append('runtime-permission-controller=true')
    if re.search(r'Background activity start \[callingPackage: '
                 + re.escape(PACKAGE) + r'(?:;|\])', logcat):
        categories.append('runtime-background-start-blocked=true')
    if re.search(r'Process:\s*' + re.escape(TEST_PACKAGE) + r'(?:\s|,)', logcat):
        categories.append('runtime-test-process-died=true')
    if re.search(r'Process:\s*' + re.escape(PACKAGE) + r'(?:\s|,)', logcat):
        categories.append('runtime-app-process-died=true')
    fatal = re.search(
        r'FATAL EXCEPTION(?P<system> IN SYSTEM PROCESS)?:[^\n]*\n(?P<body>.*?)(?:\n\s*\n|\Z)',
        logcat,
        re.DOTALL,
    )
    exception = re.search(
        r'\b((?:java|android|androidx)\.[A-Za-z0-9_.$]+(?:Exception|Error))\b',
        fatal.group('body'),
    ) if fatal else None
    if exception:
        categories.append('runtime-exception=' + exception.group(1))
    if fatal:
        body = fatal.group('body')
        if fatal.group('system'):
            categories.append('runtime-fatal-process=platform')
        if 'UiAutomationConnection' in body and re.search(r'\bEPIPE\b|broken pipe', body, re.I):
            categories.append('runtime-shell-pipe-failure=true')
        process = re.search(
            r'^[^\n]*\bProcess:\s*([A-Za-z0-9_.:]+)(?:,|\s|$)', body, re.MULTILINE
        )
        if process and not fatal.group('system'):
            package = process.group(1)
            if package == TEST_PACKAGE:
                categories.append('runtime-fatal-process=test')
            elif package == PACKAGE:
                categories.append('runtime-fatal-process=app')
            elif package == PACKAGE + ':recovery_driver':
                categories.append('runtime-fatal-process=driver')
            elif package in ('com.android.permissioncontroller',
                             'com.google.android.permissioncontroller'):
                categories.append('runtime-fatal-process=permission-controller')
            elif package.startswith(('com.android.inputmethod',
                                     'com.google.android.inputmethod')):
                categories.append('runtime-fatal-process=input-method')
            elif package.startswith(('android.', 'com.android.')):
                categories.append('runtime-fatal-process=platform')
            else:
                categories.append('runtime-fatal-process=other')
        frame = re.search(r'^[^\n]*\bat\s+([A-Za-z0-9_.$]+)\(', body, re.MULTILINE)
        if frame:
            owner = frame.group(1)
            if owner.startswith(TEST_PACKAGE + '.'):
                categories.append('runtime-fatal-source=test')
            elif owner.startswith(PACKAGE + '.'):
                categories.append('runtime-fatal-source=app')
            elif owner.startswith('com.markobl.calllogsync.slice.'):
                categories.append('runtime-fatal-source=project')
            elif owner.startswith(('com.android.permissioncontroller.',
                                   'com.google.android.permissioncontroller.')):
                categories.append('runtime-fatal-source=permission-controller')
            elif owner.startswith(('com.android.inputmethod.',
                                   'com.google.android.inputmethod.')):
                categories.append('runtime-fatal-source=input-method')
            elif owner.startswith(('android.', 'com.android.')):
                categories.append('runtime-fatal-source=platform')
        project_frame = re.search(
            r'\bat\s+com\.markobl\.calllogsync\.slice\.'
            r'((?:HistoricalImportActivity|ReceiptRecoveryActivity|ImportUiTest|RecoveryUiTest|'
            r'RenderedUi)(?:\$[A-Za-z0-9_$]+)?\.[A-Za-z0-9_$]+)\(', body)
        if project_frame:
            categories.append('runtime-project-frame=' + project_frame.group(1))
    return ' '.join(categories)


def instrumentation_failure_summary(method, output, activity_dump='', logcat='',
                                    declared_permissions=None):
    """Combine raw local output with only bounded platform diagnostics."""
    augmented = (output + '\n' + permission_activity_launcher_summary(activity_dump)
                 + '\n' + activity_top_summary(activity_dump)
                 + '\n' + activity_record_summary(activity_dump)
                 + '\n' + runtime_failure_summary(logcat))
    return native_failure_summary(method, augmented, declared_permissions)


def qualify(serial, suite="settings", receipt_dir=None):
    if suite not in RECEIPT_NAMES:
        raise ValueError("Unknown UI suite")
    diagnostic = suite in DIAGNOSTIC_SUITES
    native = suite == 'trigger-native'
    test_class = {"settings": TEST_CLASS, "imports": "com.markobl.calllogsync.slice.ImportUiTest",
                  "recovery": "com.markobl.calllogsync.slice.RecoveryUiTest", "accessibility": TEST_CLASS}.get(
                      suite, 'com.markobl.calllogsync.slice.CallHistoryTriggerTest')
    diagnostic_cleanup = ('cleanupNativeProcessDeathProbe' if native else 'cleanupCallLogProcessDeathProbe')
    if not re.fullmatch(r'emulator-\d+', serial):
        raise RuntimeError('Provider harness refuses a physical-device serial')
    evidence = ROOT / '.local/slice-evidence'
    evidence_stat = evidence.stat(follow_symlinks=False)
    if not stat.S_ISDIR(evidence_stat.st_mode):
        raise RuntimeError('Receipt directory changed during the run')
    build = json.loads((evidence / 'build-receipt.json').read_text())
    if build['exit_code'] != 0 or not build['inputs_unchanged'] or build['inputs'] != inputs():
        raise RuntimeError('Successful build receipt does not match current source')
    apks = [ROOT / 'app/build/outputs/apk/debug/app-debug.apk',
            ROOT / 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk']
    aapt = ROOT / '.local/android-sdk/build-tools/35.0.0/aapt'
    for package, apk in zip((PACKAGE, TEST_PACKAGE), apks):
        if build['artifacts'].get(str(apk.relative_to(ROOT))) != hashlib.sha256(apk.read_bytes()).hexdigest():
            raise RuntimeError('Artifact differs from successful build')
        identity = subprocess.check_output([str(aapt), 'dump', 'badging', str(apk)], text=True)
        if "package: name='" + package + "'" not in identity:
            raise RuntimeError('Unexpected APK identity')
        declared = set(re.findall(
            r"uses-permission(?:-sdk-23)?: name='android\.permission\.([A-Z_]+)'", identity))
        if declared & {'WRITE_CALL_LOG', 'READ_CONTACTS', 'RECORD_AUDIO', 'INTERNET'}:
            raise RuntimeError('APK requests a permission outside the UI fixture scope')
    if receipt_dir is not None:
        location = os.path.realpath(receipt_dir)
        if not location.startswith(str(ROOT / '.local') + os.sep):
            raise ValueError('Receipt directory must be under the repository .local directory')
        receipt_directory = Path(location)
        receipt_directory.mkdir(mode=0o700, parents=True, exist_ok=False)
        receipt_directory_stat = receipt_directory.stat(follow_symlinks=False)
        if not stat.S_ISDIR(receipt_directory_stat.st_mode):
            raise RuntimeError('Receipt directory changed during the run')
    else:
        receipt_directory = evidence
        receipt_directory_stat = evidence.stat(follow_symlinks=False)
        if ((receipt_directory_stat.st_dev, receipt_directory_stat.st_ino)
                != (evidence_stat.st_dev, evidence_stat.st_ino)):
            raise RuntimeError('Receipt directory changed during the run')
    receipt = {'suite': suite, 'fixture_token': uuid.uuid4().hex, 'steps': [], 'artifacts': build['artifacts'], 'inputs': build['inputs']}
    installed = []
    fixture_possible = False
    fixture_clean = False
    ui_attempted = False
    ui_captured = False
    environment = None

    def command(*args):
        # A rendered resume includes setup, stop/reopen and a bounded 150-second
        # completion wait. Leave time for its own failure/capture/cleanup to report.
        timeout = 300 if 'instrument' in args else 180
        try:
            result = subprocess.run([str(ROOT / '.local/android-sdk/platform-tools/adb'), '-s', serial, *args],
                                    capture_output=True, text=True, timeout=timeout)
        except subprocess.TimeoutExpired as error:
            def decoded(value):
                return value.decode(errors='replace') if isinstance(value, bytes) else (value or '')
            receipt['steps'].append({'args': list(args), 'timed_out': True,
                                     'timeout_seconds': timeout,
                                     'output': decoded(error.stdout) + decoded(error.stderr)})
            raise
        receipt['steps'].append({'args': list(args), 'exit_code': result.returncode,
                                 'output': result.stdout + result.stderr})
        if result.returncode:
            raise RuntimeError('ADB command failed: ' + ' '.join(args))
        return result.stdout.strip()

    def failure_summary(method, output):
        try:
            activity_dump = command('shell', 'dumpsys', 'activity', 'activities')
        except Exception:
            activity_dump = ''
        try:
            logcat = command('logcat', '-d', '-t', '800')
        except Exception:
            logcat = ''
        try:
            logcat += '\n' + command('logcat', '-d', '-s', 'ActivityTaskManager:I', 'AndroidRuntime:E')
        except Exception:
            pass
        apk_permissions = apk_runtime_permission_summary(apks[0], apks[1], aapt)
        return instrumentation_failure_summary(
            method, output, activity_dump, logcat, apk_permissions)

    def check(method, class_name=None, runner='androidx.test.runner.AndroidJUnitRunner'):
        selected_class = class_name or test_class
        instrument_args = (
            'shell', 'am', 'instrument', '-w', '-r', '-e', 'fixtureToken',
            receipt['fixture_token'], '-e', 'class', selected_class + '#' + method,
            TEST_PACKAGE + '/' + runner,
        )
        try:
            output = command(*instrument_args)
        except RuntimeError as failure:
            step = receipt['steps'][-1] if receipt['steps'] else {}
            if (not str(failure).startswith('ADB command failed: shell am instrument')
                    or step.get('args') != list(instrument_args)):
                raise
            # Nonzero instrumentation exits can still contain a useful JUnit
            # failure. Keep raw output in the ignored receipt; only emit the
            # same allowlisted summary used for normal assertion failures.
            raise RuntimeError(failure_summary(method, step.get('output', ''))) from failure
        if 'OK (1 test)' not in output or 'FAILURES' in output or 'INSTRUMENTATION_FAILED' in output:
            # The full output stays in the ignored receipt; public CI only gets
            # source locations, never rendered labels or fixture values.
            raise RuntimeError(failure_summary(method, output))

    def capture_ui():
        directory = evidence / ('ui-' + receipt['fixture_token'])
        directory.mkdir(exist_ok=True)
        names = command('shell', 'run-as', PACKAGE, 'ls', 'files/ui-evidence').splitlines()
        files = {}
        for name in names:
            if not re.fullmatch(r'[a-z0-9-]+\.(png|txt)', name):
                raise RuntimeError('Unexpected UI artifact name')
            args = ['exec-out', 'run-as', PACKAGE, 'cat', 'files/ui-evidence/' + name]
            result = subprocess.run([str(ROOT / '.local/android-sdk/platform-tools/adb'), '-s', serial, *args],
                                    capture_output=True, timeout=60)
            if result.returncode or not result.stdout:
                raise RuntimeError('UI artifact readback failed')
            if name.endswith('.png') and (len(result.stdout) < 32 or not result.stdout.startswith(b'\x89PNG\r\n\x1a\n')):
                raise RuntimeError('Invalid screenshot readback')
            path = directory / name
            path.write_bytes(result.stdout)
            files[str(path.relative_to(ROOT))] = {'sha256': hashlib.sha256(result.stdout).hexdigest(), 'bytes': len(result.stdout)}
        receipt['ui_files'] = files
        if not any(name.endswith('.png') for name in names):
            raise RuntimeError('No rendered screenshot retained')

    if command('shell', 'getprop', 'ro.kernel.qemu') != '1':
        raise RuntimeError('Not an emulator')
    avd = command('emu', 'avd', 'name')
    if not is_dedicated_ui_avd(avd):
        raise RuntimeError('Not the dedicated CallTrack AVD')
    if diagnostic and (avd.splitlines()[0] != 'calltrack-track14-api37'
                       or command('shell', 'getprop', 'ro.build.version.sdk') != '37'):
        raise RuntimeError('Trigger comparison requires the dedicated API 37 hosted AVD')
    require_healthy_boot(command)
    for package in (PACKAGE, TEST_PACKAGE):
        if 'package:' + package in command('shell', 'pm', 'list', 'packages', package).splitlines():
            raise RuntimeError('Refusing to replace existing package ' + package)
    try:
        window = command('shell', 'dumpsys', 'window')
        if re.search(r'mCurrentFocus=.*Application Not Responding:', window):
            raise RuntimeError('Dedicated emulator has an ANR; repair guest before rendered acceptance')
        environment = EmulatorEnvironment(command)
        receipt['emulator_original'] = environment.snapshot().copy()
        environment.changed = True
        command('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP')
        command('shell', 'wm', 'dismiss-keyguard')
        receipt['android'] = command('shell', 'getprop', 'ro.build.version.release')
        receipt['sdk'] = command('shell', 'getprop', 'ro.build.version.sdk')
        for package, apk in zip((PACKAGE, TEST_PACKAGE), apks):
            # A timeout is an unknown outcome, not evidence that installation did not occur.
            installed.append(package)
            if 'Success' not in command('install', str(apk)):
                raise RuntimeError('Installation not confirmed')
        # Dex-opt only these exact fresh test packages before UI instrumentation. This
        # avoids attributing first-launch ART extraction delays to application behavior.
        for package in (PACKAGE, TEST_PACKAGE):
            if 'Success' not in command('shell', 'cmd', 'package', 'compile', '-m', 'speed', package):
                raise RuntimeError('Package dex compilation not confirmed: ' + package)
        if suite == 'settings':
            # Capture a rendered fixture before qualifying shortcuts on a fresh install.
            ui_attempted = True
            check('largeTextAndRtlKeepManualActionReachable',
                  'com.markobl.calllogsync.slice.ManualCalendarScreenTest')
            for permission in ('READ_CALL_LOG', 'READ_CALENDAR', 'WRITE_CALENDAR', 'POST_NOTIFICATIONS'):
                command('shell', 'pm', 'revoke', PACKAGE, 'android.permission.' + permission)
            fixture_possible = True
            for method in ('packagedShortcutOpensWithoutAccessOrAutomaticWorkAndSurvivesRecreation',
                           'repeatedShortcutResumesTheSameJournalTaskWithoutOtherWorkflowEntryPoints'):
                check(method, 'com.markobl.calllogsync.slice.LauncherShortcutNavigationTest')
            check('recordDetailsAndEditorFollowAdaptiveNavigationAndSystemBack',
                  'com.markobl.calllogsync.slice.AdaptiveRecordReviewTest')
            check('journalWidgetIsDiscoverableAndHasNoPeriodicRefresh',
                  'com.markobl.calllogsync.slice.JournalWidgetTest')
            check('journalWidgetFitsLargeTextAtMinimumSizeInRtl',
                  'com.markobl.calllogsync.slice.JournalWidgetTest')
            check('shortcutsOpenWithoutReconcilingRemindersOrExpiringPayloads',
                  'com.markobl.calllogsync.slice.ReviewShortcutNavigationTest')
        if not diagnostic:
            for permission in ('READ_CALENDAR', 'WRITE_CALENDAR'):
                command('shell', 'pm', 'grant', PACKAGE, 'android.permission.' + permission)
        fixture_possible = True
        if diagnostic:
            command('shell', 'pm', 'grant', PACKAGE, 'android.permission.READ_CALL_LOG')
            check('callLogProviderWakesRearmedWorkForPhoneAndUnifiedChanges')
            check_call_history_process_recovery(command, check, receipt['fixture_token'], native=native)
        elif suite == 'accessibility':
            ui_attempted = True
            check('renderedAccessibilityLabelsTargetsAndKeyboardFocus')
        elif suite == 'settings':
            check('prepareCalendarWithoutCallAccess')
            ui_attempted = True
            check('screenRendersWithoutEffectsAndDispatchesOnlyExplicitActions',
                  'com.markobl.calllogsync.slice.ManualCalendarScreenTest')
            check('renderedManualCalendarChoiceRequiresAnExplicitTap')
            command('shell', 'pm', 'grant', PACKAGE, 'android.permission.READ_CALL_LOG')
            check('renderedManualDeliverySurvivesRecreationWithoutRepeating')
            command('shell', 'pm', 'revoke', PACKAGE, 'android.permission.READ_CALL_LOG')
            # The automatic-settings journey starts on an empty fixture calendar.
            check('prepareCalendarWithoutCallAccess')
            for permission in ('READ_CALENDAR', 'WRITE_CALENDAR'):
                command('shell', 'pm', 'revoke', PACKAGE, 'android.permission.' + permission)
            # Annotation documents are explicit and independent of provider permissions.
            check('nativeDocumentsPreviewCancelRestoreAndRollbackWithoutProviderPermissions',
                  'com.markobl.calllogsync.slice.AnnotationPortabilityDocumentTest')
            check('encryptedBackupUsesNativeDocumentsAndRestoresIntoEmptyRoom',
                  'com.markobl.calllogsync.slice.AnnotationPortabilityDocumentTest')
            check('waitsForTheCapturedFocusedPickerOrReturnedRoute',
                  'com.markobl.calllogsync.slice.PickerBackCoordinatorTest')
            check('nativeImportAndExportPickerCancellationNeedsNoProviderPermissions',
                  'com.markobl.calllogsync.slice.AnnotationPortabilityPickerTest')
            check('savedFilterPickerCancelAndRecreationPreserveSettings',
                  'com.markobl.calllogsync.slice.AnnotationPortabilityPickerTest')
            check('nativeDocumentsTruncateRoundTripAndEnforceBoundsWithoutProviderAuthority',
                  'com.markobl.calllogsync.slice.PortableSettingsDocumentTest')
            for method in ('importsOneAtomicBatchAndPreservesAllOtherKnownAndUnknownSettings',
                           'repeatedImportsKeepIdenticalAndConflictingSlotsWithoutRewritingThem',
                           'currentSlotCreatedAfterPreviewWinsWhenRestoreCommits',
                           'freezesTheSelectedBatchBeforeWaitingForTheDataStoreTransaction',
                           'rejectsAnInvalidBatchBeforeCallingDataStore',
                           'serializerFailuresLeaveTheWholeBatchAndOtherSettingsUnchangedAcrossReopen'):
                check(method, 'com.markobl.calllogsync.slice.PortableSettingsRepositoryTest')
            for method in ('largeTextRtlReviewRequiresExplicitSelectionAndKeepsConflictingSlotsDisabled',
                           'clearingASelectedPreviewNeverConfirmsRestoreOrExportsAFile',
                           'sourceMappingUnlocksSelectionAtLargeTextWithRtlLayout'):
                check(method, 'com.markobl.calllogsync.slice.PortableSettingsUiTest')
            # Journal browsing and export controls need no calendar permission or delivery work.
            for method in ('journalRequestsOnlyExplicitCallAccessAndHasNoCalendarControls',
                           'changedFiltersBlockExportsAndIdentityChoicesStayIndependent',
                           'visiblePageKeepsAllMatchingCountAndMovesOnlyOnExplicitNavigation',
                           'detailPanelShowsOnlyBoundedContextAndReturnsOnExplicitAction'):
                check(method, 'com.markobl.calllogsync.slice.CallJournalPanelTest')
            check_journal_date_pickers(command, check)
            check('journalLargeTextRtlAndKeyboardKeepReviewedActionsAccessible',
                  'com.markobl.calllogsync.slice.CallJournalAccessibilityTest')
            check('journalWorkingHoursRequireApplyAndStayAccessibleAtLargeText',
                  'com.markobl.calllogsync.slice.CallJournalAccessibilityTest')
            check('savedSlotsAreAccessibleAndRecallRequiresApply',
                  'com.markobl.calllogsync.slice.CallJournalSavedFiltersTest')
            check('journalNavigationNeedsNoCalendarPermissionAndStartsNoWork',
                  'com.markobl.calllogsync.slice.CallJournalNavigationTest')
            check('savedAnnotationsCreateEditCancelAndDeleteWithoutProviderPermission',
                  'com.markobl.calllogsync.slice.AnnotationNavigationTest')
            check('annotationLargeTextRtlAndKeyboardPreserveExplicitEditingActions',
                  'com.markobl.calllogsync.slice.AnnotationAccessibilityTest')
            command('shell', 'pm', 'grant', PACKAGE, 'android.permission.READ_CALL_LOG')
            check('unifiedJournalReadsPhoneAndAppCallsWithoutCalendarPermission',
                  'com.markobl.calllogsync.slice.CallJournalProviderTest')
            check('nativeDocumentExportsRoundTripAndRejectFileUris',
                  'com.markobl.calllogsync.slice.CallJournalDocumentTest')
            check('systemDocumentPickerCancellationClearsJournalWithoutSaving',
                  'com.markobl.calllogsync.slice.CallJournalPickerTest')
            check('callLogProviderWakesRearmedWorkForPhoneAndUnifiedChanges',
                  'com.markobl.calllogsync.slice.CallHistoryTriggerTest')
            check_call_history_process_recovery(command, check, receipt['fixture_token'])
            command('shell', 'pm', 'revoke', PACKAGE, 'android.permission.READ_CALL_LOG')
            # Authored callbacks remain usable without source/calendar or notification access.
            command('shell', 'pm', 'revoke', PACKAGE, 'android.permission.POST_NOTIFICATIONS')
            check('callbackQueueOpensAndRecreatesWithoutCallCalendarOrNotificationAccess',
                  'com.markobl.calllogsync.slice.CallbackNavigationTest')
            check('callbackFromSavedAnnotationKeepsOnlyAuthoredIdentityAndSurvivesNoteDeletion',
                  'com.markobl.calllogsync.slice.CallbackAnnotationNavigationTest')
            check('savedCallbackSurvivesProcessDeathWithoutRestoringDeleteApproval',
                  'com.markobl.calllogsync.slice.CallbackProcessRecoveryTest',
                  runner='com.markobl.calllogsync.slice.ProcessRecoveryRunner')
            check('callbackEditorLargeTextRtlKeepsOptInAndSaveExplicit',
                  'com.markobl.calllogsync.slice.CallbackQueueUiTest')
            check('contactPickerAndScreenSensitivityFollowTheCallbackEditor',
                  'com.markobl.calllogsync.slice.Track32DeviceTest')
            check('systemSettingsAndContactIntentsRequestOnlyTheirScopedFields',
                  'com.markobl.calllogsync.slice.Track32DeviceTest')
            check('systemPickerGrantsOnlyTheSelectedNumberFromAMultipleNumberContact',
                  'com.markobl.calllogsync.slice.AndroidContactPickerTest')
            check('schemaOneNotesSurviveMigrationAndCallbacksSurviveNoteDeletionAndReopen',
                  'com.markobl.calllogsync.slice.CallbackPersistenceTest')
            check('selectedCallbackRestoreRollsBackAndReopensWithRemindersOff',
                  'com.markobl.calllogsync.slice.CallbackPersistenceTest')
            check('ageAndBulkEraseKeepAnEditedRevisionAndTheOtherRecordKind',
                  'com.markobl.calllogsync.slice.AuthoredErasureTest')
            check('ageReviewExcludesPendingCallbacksAndBulkEraseRetainsFailedCleanup',
                  'com.markobl.calllogsync.slice.AuthoredErasureTest')
            check('erasureReviewAndConfirmationAreSeparateAtLargeTextWithRtlLayout',
                  'com.markobl.calllogsync.slice.PortabilityFollowupUiTest')
            check('callbackTransferReviewRequiresExplicitSelectionAtLargeText',
                  'com.markobl.calllogsync.slice.PortabilityFollowupUiTest')
            check('completedCleanupSurvivesReopenWithoutPermittingAnotherNotification',
                  'com.markobl.calllogsync.slice.CallbackCleanupStoreTest')
            check('deniedNotificationPermissionProducesNoReminder',
                  'com.markobl.calllogsync.slice.CallbackNotificationTest')
            command('shell', 'pm', 'grant', PACKAGE, 'android.permission.POST_NOTIFICATIONS')
            check('privateRemindersUseOneGenericNotificationAndCancelExactlyThatCallback',
                  'com.markobl.calllogsync.slice.CallbackNotificationTest')
            check('dueReminderRunsThroughWorkManagerAndCompletionCancelsIt',
                  'com.markobl.calllogsync.slice.CallbackWorkerTest')
            command('shell', 'pm', 'revoke', PACKAGE, 'android.permission.POST_NOTIFICATIONS')
            check_adaptive_windows(command, check)
            check('systemBackReturnsThroughLauncherNavigationStack',
                  'com.markobl.calllogsync.slice.AutomaticSettingsTest')
            check('renderedActivitiesRespectSystemBars')
            check('renderedPermissionsFiltersConfirmPauseAndReopen')
            command('shell', 'pm', 'revoke', PACKAGE, 'android.permission.READ_CALENDAR')
            check('revokedCalendarAndVisibleRestoreDoNotEnableLogging')
            # Synthetic Room3 preserving upgrades, no provider/calendar write authority.
            check('preservesLedgerSixAndImportTwoOnRoomUpgradeWithoutProviderEffects',
                  'com.markobl.calllogsync.slice.Room3MigrationTest')
            for method in ('authoredEditsAndIndependentDeletionSurviveReopen',
                           'concurrentEditorsCommitExactlyOneCompleteRevision',
                           'failedTagEditRollsBackContentRevisionAndTags',
                           'restoreKeepsExistingAndNeverImportsSourceReferences',
                           'failedRestoreRollsBackEveryInsertedAnnotationAndTag',
                           'literalSearchPagesWithoutDroppingOlderAnnotations',
                           'futureSchemaRefusalPreservesAuthoredRows'):
                check(method, 'com.markobl.calllogsync.slice.AnnotationStoreTest')
            check('kotlinMappingRecognisesPreservedJavaReceiptWithoutReinsert',
                  'com.markobl.calllogsync.slice.ParityStoreTest')
            check('payloadStorageAgeSurvivesTransitionsAndExpiryPreservesRecoveryMetadata',
                  'com.markobl.calllogsync.slice.ParityStoreTest')
            check('schemaOneMigrationPreservesAggregateProgressWithoutInventingOutcomes',
                  'com.markobl.calllogsync.slice.HistoricalImportStoreTest')
            # All historical ledger schema migrations, with canonical source-bound fixtures.
            for migration in ('preservesV1ReceiptsAndCreatesLegacyBindings',
                              'preservesV2PendingRowsWithoutInventingOperationOwnership',
                              'preservesV3OwnershipWithoutInferringSourceFactsFromPayload',
                              'preservesV4FactsAndCreatesEmptyCheckpointStore',
                              'preservesV5PendingPayloadAndCheckpointWithExplicitMigrationGrace'):
                check(migration, 'com.markobl.calllogsync.slice.ParityStoreTest')
            for permission in ('READ_CALENDAR', 'WRITE_CALENDAR', 'READ_CALL_LOG'):
                command('shell', 'pm', 'grant', PACKAGE, 'android.permission.' + permission)
            check('nativeSharedHistoryRoutesIndependentlyAndRetriesWithoutDuplicates',
                  'com.markobl.calllogsync.slice.CallRoutingProviderTest')
            check('movesRoutesNamespaceAndWorkerStatusTogether',
                  'com.markobl.calllogsync.slice.SettingsMigrationTest')
            check('dataStorePreservesRulesAndRejectsUnknownVersionsWithoutChangingLegacyDefaults',
                  'com.markobl.calllogsync.slice.RoutingRulesStateTest')
            check('changedRulesRequireAReadOnlyPreviewAndPauseOrRevocationDiscardsIt',
                  'com.markobl.calllogsync.slice.RoutingRulesStateTest')
            check('largeTextRtlRulesRemainExplicitAndInvalidDraftBlocksPreview',
                  'com.markobl.calllogsync.slice.RoutingRulesPanelTest')
            check('renderedRulesPreviewAndCancelWriteNothingAndConfirmationStartsANewPeriod',
                  'com.markobl.calllogsync.slice.RoutingRulesUiTest')
            check('nativeRulesFilterEachCalendarAndPreserveRedactedEventsOnRetry',
                  'com.markobl.calllogsync.slice.CallRoutingProviderTest')
        elif suite == 'imports':
            check('runActionsRequireEnabledStateAndExplicitTaps',
                  'com.markobl.calllogsync.slice.HistoricalImportActionsPanelTest')
            check('destinationListIsPresentedAndOnlyExplicitSelectionReturnsOpaqueToken',
                  'com.markobl.calllogsync.slice.HistoricalImportDestinationPanelTest')
            check('keyboardSelectionRestoresPickerFocusWhenSaveFinishes',
                  'com.markobl.calllogsync.slice.HistoricalImportDestinationPanelTest')
            check('dateAndCallTypeFiltersEmitOnlyExplicitUserChanges',
                  'com.markobl.calllogsync.slice.HistoricalImportFiltersPanelTest')
            check('controlsRemainAccessibleWithLargeFontAndRightToLeftLayout',
                  'com.markobl.calllogsync.slice.HistoricalImportFiltersPanelTest')
            check('prepareCalendarAndTaggedHistory')
            command('shell', 'pm', 'grant', PACKAGE, 'android.permission.READ_CALL_LOG')
            check('latestCallUsesNewestDateAndHighestIdOnTies')
            ui_attempted = True
            check('renderedDestinationAndFiltersSurviveProcessDeathWithoutPreview',
                  runner='com.markobl.calllogsync.slice.ProcessRecoveryRunner')
            check('renderedDestinationAndFiltersSurviveRecreationBeforePreview')
            check('renderedRangePreviewCancelConfirmAndRepeat')
            check('preparePersistedPartialImport')
            check('renderedExplicitHistoryResumeCompletesPartialWork')
            check('removedDestinationBlocksDeliveryWithoutSwitchingCalendars')
            check('renderedHistoricalAppImportPersistsItsSourceAndWritesOnlyTheSelectedCall',
                  'com.markobl.calllogsync.slice.CallRoutingProviderTest')
        else:
            check('busyManagementAndPaginationActionsAreDisabled',
                  'com.markobl.calllogsync.slice.RecoveryCardsPanelTest')
            check('preparePendingWithoutCallAccess')
            ui_attempted = True
            check('renderedPendingRecoverySurvivesProcessDeathWithoutApproval',
                  runner='com.markobl.calllogsync.slice.ProcessRecoveryRunner')
            check('renderedPendingRecoverySurvivesRecreationWithoutApproval')
            check('leavingAndReturningWithdrawsQueuedApproval')
            command('shell', 'pm', 'revoke', PACKAGE, 'android.permission.WRITE_CALENDAR')
            ui_attempted = True
            check('renderedPermissionCancelAndExplicitReapproval')
            command('shell', 'pm', 'revoke', PACKAGE, 'android.permission.WRITE_CALENDAR')
            check('renderedExistingCheckWithoutWriteAccess')
            command('shell', 'pm', 'grant', PACKAGE, 'android.permission.WRITE_CALENDAR')
            check('renderedEditDeletionAndSuppression')
            check('renderedExplicitRetentionClearsOnlyExpiredPayload')
        if diagnostic:
            check(diagnostic_cleanup)
        else:
            capture_ui()
            ui_captured = True
            check('cleanupFixture')
        fixture_clean = True
        receipt['result'] = 'passed'
    except Exception as error:
        receipt['result'] = 'failed'
        receipt['error'] = str(error)
    finally:
        if ui_attempted and not ui_captured:
            try:
                capture_ui()
                ui_captured = True
            except Exception as error:
                receipt['ui_capture_error'] = str(error)
        if environment is not None:
            receipt['emulator_restored'] = environment.restore()
        if fixture_possible and not fixture_clean:
            try:
                if diagnostic:
                    check(diagnostic_cleanup)
                else:
                    for permission in ('READ_CALENDAR', 'WRITE_CALENDAR'):
                        command('shell', 'pm', 'grant', PACKAGE, 'android.permission.' + permission)
                    check('cleanupFixture')
                fixture_clean = True
            except Exception as error:
                receipt['cleanup_error'] = str(error)
        receipt['fixture_cleanup_verified'] = fixture_clean if fixture_possible else True
        # Preserve the cleanup instrumentation if fixture removal cannot be verified.
        if receipt['fixture_cleanup_verified'] and (not ui_attempted or ui_captured):
            removal_checks = []
            for package in reversed(installed):
                try:
                    # A failed/uncertain install may have left no package; absence is the gate.
                    command('uninstall', package)
                except Exception as error:
                    receipt.setdefault('uninstall_notes', []).append(str(error))
                try:
                    absent = 'package:' + package not in command('shell', 'pm', 'list', 'packages', package).splitlines()
                    removal_checks.append(absent)
                except Exception as error:
                    removal_checks.append(False)
                    receipt['cleanup_error'] = str(error)
            receipt['packages_removed'] = all(removal_checks)
        else:
            receipt['packages_removed'] = False
        if (not receipt['fixture_cleanup_verified'] or not receipt['packages_removed']
                or not receipt.get('emulator_restored', {'verified': True})['verified']):
            receipt['result'] = 'failed'
        write_receipt(receipt_directory, receipt_directory_stat, suite, receipt, receipt_dir is None)
    print(json.dumps({k: receipt.get(k) for k in ('result', 'fixture_cleanup_verified', 'packages_removed', 'error')}))
    return 0 if receipt.get('result') == 'passed' else 1


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--suite', choices=tuple(RECEIPT_NAMES), default='settings')
    parser.add_argument('--receipt-dir', type=Path,
                        help='New per-run directory under repository .local; refuse reuse')
    args = parser.parse_args()
    raise SystemExit(qualify(args.serial, args.suite, args.receipt_dir))
