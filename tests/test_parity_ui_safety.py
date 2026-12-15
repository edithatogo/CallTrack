"""Rendered acceptance needs retained screenshots and cleanup, not just an OK fixture result."""
import json
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch, Mock
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scripts'))
import qualify_parity_ui as device
from parity_targets import RECOVERY_AVD, TRACK14_UI_AVD


class UiSafety(unittest.TestCase):
    def test_probe_job_query_distinguishes_failed_read_from_absence(self):
        cases = (
            ('dumpsys() { return 7; }; ', False, ''),
            ('dumpsys() { printf "%s\\n" "JOB #2 unrelated.example/worker"; }; ', True, ''),
            ('dumpsys() { printf "%s\\n" '
             '"JOB #1 org.calltrack.community.dev/worker #CallHistoryTriggerProbe#" '
             '"JOB #2 unrelated.example/worker #CallHistoryTriggerProbe#" '
             '"unrelated synthetic fixture"; }; ',
             True, 'JOB #1 org.calltrack.community.dev/worker #CallHistoryTriggerProbe#\n'),
            ('dumpsys() { printf "%s\\n" "JOB #1 #CallHistoryTriggerProbe# '
             'org.calltrack.community.dev/worker"; }; ',
             True, 'JOB #1 #CallHistoryTriggerProbe# org.calltrack.community.dev/worker\n'),
            ('dumpsys() { return 0; }; grep() { return 2; }; ', False, ''),
            ('dumpsys() { printf "%s\\n" "JOB #1 org.calltrack.community.dev/worker #CallHistoryTriggerProbe#"; '
             'return 7; }; ', False, None),
            ("enable -n printf; dumpsys() { awk 'BEGIN {for(i=0;i<12000;i++) "
             'print "unrelated synthetic scheduler entry"; '
             'print "JOB #1 org.calltrack.community.dev/worker #CallHistoryTriggerProbe#"'
             "}'; }; ",
             True, 'JOB #1 org.calltrack.community.dev/worker #CallHistoryTriggerProbe#\n'),
        )
        for prelude, succeeded, output in cases:
            with self.subTest(prelude=prelude):
                result = subprocess.run(
                    ['bash', '-c', prelude + device.PROBE_JOB_QUERY],
                    capture_output=True, text=True, timeout=10,
                )
                self.assertEqual(succeeded, result.returncode == 0)
                if output is not None:
                    self.assertEqual(output, result.stdout)

    def test_call_history_process_probe_cleans_up_after_start_failure(self):
        command = Mock(side_effect=[
            '00000000-0000-0000-0000-000000000001', 'Error: activity not started'])
        check = Mock()
        with self.assertRaisesRegex(RuntimeError, 'App did not start'):
            device.check_call_history_process_recovery(command, check, 'a' * 32)
        self.assertEqual(
            [call.args[0] for call in check.call_args_list],
            ['prepareCallLogTriggerForProcessDeath', 'cleanupCallLogProcessDeathProbe'],
        )

    def test_call_history_process_probe_rejects_invalid_token_before_mutation(self):
        command, check = Mock(), Mock()
        with self.assertRaisesRegex(ValueError, 'fixture token'):
            device.check_call_history_process_recovery(command, check, 'invalid')
        command.assert_not_called()
        check.assert_not_called()

    def test_call_history_process_probe_never_signals_an_ambiguous_pid(self):
        command = Mock(side_effect=[
            '00000000-0000-0000-0000-000000000001', 'Status: ok', '12 34'])
        check = Mock()
        with self.assertRaisesRegex(RuntimeError, 'process identity'):
            device.check_call_history_process_recovery(command, check, 'a' * 32)
        self.assertFalse(any('kill' in call.args for call in command.call_args_list))
        self.assertEqual(check.call_args.args[0], 'cleanupCallLogProcessDeathProbe')

    def test_call_history_process_probe_never_signals_a_foreground_app(self):
        def command(*args):
            if args[:4] == ('shell', 'run-as', device.PACKAGE, 'cat'):
                return '00000000-0000-0000-0000-000000000001'
            if args[:4] == ('shell', 'am', 'start', '-W'):
                return 'Status: ok'
            if args == ('shell', 'pidof ' + device.PACKAGE + ' || true'):
                return '123'
            if args == ('shell', 'cmd', 'activity', 'package-importance', device.PACKAGE):
                return '100'
            self.assertNotIn('kill', args)
            return ''

        check = Mock()
        with patch.object(device.time, 'sleep'), patch.object(device.time, 'monotonic', side_effect=[0, 16]):
            with self.assertRaisesRegex(RuntimeError, 'did not become cached'):
                device.check_call_history_process_recovery(command, check, 'a' * 32)
        self.assertEqual(check.call_args.args[0], 'cleanupCallLogProcessDeathProbe')

    def test_call_history_process_probe_requires_absent_process_and_exact_work_result(self):
        token = 'a' * 32
        pids = iter(['123', '123', '', '', '456'])
        jobs = iter([
            'JOB #1 org.calltrack.community.dev #CallHistoryTriggerProbe#',
            'JOB #1 org.calltrack.community.dev #CallHistoryTriggerProbe#',
            '',
        ])
        rows = iter(['No result found.', 'Row: 0 _id=42'])
        events = []

        def command(*args):
            events.append(args)
            if args[:4] == ('shell', 'run-as', device.PACKAGE, 'cat'):
                return '00000000-0000-0000-0000-000000000001'
            if args[:4] == ('shell', 'am', 'start', '-W'):
                return 'Status: ok'
            if args == ('shell', 'pidof ' + device.PACKAGE + ' || true'):
                return next(pids)
            if args == ('shell', 'cmd', 'activity', 'package-importance', device.PACKAGE):
                return '400'
            if len(args) == 2 and args[1] == device.PROBE_JOB_QUERY:
                return next(jobs)
            if len(args) == 2 and args[1].startswith('content query'):
                return next(rows)
            return ''

        def check(method, _test_class):
            events.append((method,))

        with patch.object(device.time, 'sleep'):
            device.check_call_history_process_recovery(command, check, token)
        kill = ('shell', 'run-as', device.PACKAGE, 'kill', '-9', '123')
        self.assertIn(kill, events)
        insert = next(index for index, event in enumerate(events)
                      if len(event) == 2 and event[1].startswith('content insert'))
        self.assertLess(events.index(kill), insert)
        self.assertLess(insert, events.index(('verifyCallLogTriggerAfterProcessDeath',)))
        self.assertEqual(events[-1], ('cleanupCallLogProcessDeathProbe',))

    def test_adaptive_windows_restore_original_override_after_failed_accessibility_check(self):
        physical = 'Physical size: 1080x2400'
        original = physical + '\nOverride size: 1200x2500'
        command = Mock(side_effect=[
            original, 'Physical density: 420',
            '', physical + '\nOverride size: 945x1890',
            '', physical + '\nOverride size: 1890x2362',
            '', original,
        ])
        check = Mock(side_effect=[None, None, None, RuntimeError('Accessibility check failed')])
        with self.assertRaisesRegex(RuntimeError, 'Accessibility check failed'):
            device.check_adaptive_windows(command, check)
        self.assertEqual(check.call_count, 4)
        self.assertEqual(command.call_args_list[-2].args, ('shell', 'wm', 'size', '1200x2500'))
        self.assertEqual(command.call_args.args, ('shell', 'wm', 'size'))

    def test_adaptive_interactions_run_in_compact_and_expanded_windows(self):
        size = 'Physical size: 1080x2400'
        current = size
        calls = []

        def command(*args):
            nonlocal current
            if args == ('shell', 'wm', 'size'):
                return current
            if args == ('shell', 'wm', 'density'):
                return 'Physical density: 420'
            if args[:3] == ('shell', 'wm', 'size'):
                current = size if args[3] == 'reset' else size + '\nOverride size: ' + args[3]
                return ''
            self.fail(f'Unexpected command: {args}')

        def check(method, class_name):
            calls.append((current, method, class_name))

        device.check_adaptive_windows(command, check)
        interaction_calls = [call for call in calls if call[2].endswith('AdaptiveAnnotationInteractionTest')]
        self.assertEqual(len(interaction_calls), 4)
        self.assertEqual({call[0] for call in interaction_calls},
                         {size + '\nOverride size: 945x1890',
                          size + '\nOverride size: 3150x3308'})
        self.assertEqual(current, size)

    def test_instrumentation_failures_keep_only_protocol_state_categories(self):
        cases = (
            ('', 'instrumentation-output-empty', 'instrumentation-protocol=none'),
            ('INSTRUMENTATION_FAILED: Process crashed.', 'instrumentation-process-failed',
             'instrumentation-protocol=none'),
            ('FAILURES!!!\nINSTRUMENTATION_STATUS_CODE: -1', 'instrumentation-test-failed',
             'instrumentation-protocol=none'),
            ('INSTRUMENTATION_RESULT: shortMsg=Other failure',
             'instrumentation-result-without-success-marker', 'instrumentation-protocol=result'),
            ('INSTRUMENTATION_STATUS: stream=private text',
             'instrumentation-result-marker-missing', 'instrumentation-protocol=status'),
            ('arbitrary private text', 'instrumentation-result-marker-missing',
             'instrumentation-protocol=none'),
        )
        for output, expected, protocol in cases:
            with self.subTest(expected=expected):
                summary = device.native_failure_summary('renderedRangePreviewCancelConfirmAndRepeat', output)
                self.assertIn(expected, summary)
                self.assertIn(protocol, summary)
                self.assertNotIn('arbitrary private text', summary)

    def test_instrumentation_status_summary_keeps_only_keys_and_numeric_codes(self):
        output = (
            'INSTRUMENTATION_STATUS: id=AndroidJUnitRunner\n'
            'INSTRUMENTATION_STATUS: stream=private assertion text\n'
            'INSTRUMENTATION_STATUS: Error=private exception detail\n'
            'INSTRUMENTATION_STATUS_CODE: 1\n'
            'INSTRUMENTATION_STATUS_CODE: -1\n'
        )
        summary = device.native_failure_summary(
            'renderedRangePreviewCancelConfirmAndRepeat', output)
        self.assertIn('instrumentation-status-keys=Error,id,stream', summary)
        self.assertIn('instrumentation-status-codes=1,-1', summary)
        self.assertNotIn('private assertion text', summary)
        self.assertNotIn('private exception detail', summary)

    def test_apk_permission_summary_reports_only_allowlisted_manifest_names(self):
        outputs = [
            "package: org.calltrack.community.dev\n"
            "uses-permission: name='android.permission.READ_CALL_LOG'\n"
            "uses-permission: name='android.permission.READ_PHONE_STATE'\n"
            "uses-permission: name='android.permission.READ_SMS'\n",
            "package: org.calltrack.community.dev.test\n"
            "uses-permission: name='android.permission.READ_CONTACTS'\n",
        ]
        with patch.object(device.subprocess, 'check_output', side_effect=outputs):
            summary = device.apk_runtime_permission_summary(
                Path('app.apk'), Path('test.apk'), Path('aapt'))
        self.assertEqual(
            summary,
            'READ_CALL_LOG,READ_PHONE_STATE|instrumentation:READ_CONTACTS',
        )

    def test_apk_permission_summary_suppresses_other_permission_names(self):
        with patch.object(
                device.subprocess, 'check_output',
                side_effect=[
                    "uses-permission: name='android.permission.READ_SMS'\n",
                    "uses-permission: name='android.permission.ACCESS_NETWORK_STATE'\n",
                ]):
            summary = device.apk_runtime_permission_summary(
                Path('app.apk'), Path('test.apk'), Path('aapt'))
        self.assertEqual(summary, '|instrumentation:')

    def test_permission_activity_diagnostic_retains_only_its_launcher_package(self):
        dump = (
            '* Hist #0: ActivityRecord{launcher com.example.unrelated/.MainActivity}\n'
            'launchedFromPackage=com.example.unrelated userId=0\n'
            '* Hist #1: ActivityRecord{prompt '
            'com.android.packageinstaller/.permission.ui.GrantPermissionsActivity}\n'
            'packageName=com.android.packageinstaller\n'
            'launchedFromUid=10123 launchedFromPackage=com.markobl.calllogsync userId=0\n'
            '* Hist #2: ActivityRecord{other com.example.other/.MainActivity}\n'
            'launchedFromPackage=com.example.other userId=0\n'
        )
        summary = device.permission_activity_launcher_summary(dump)
        self.assertEqual(summary, 'permission-launcher=com.markobl.calllogsync')
        self.assertNotIn('com.example.unrelated', summary)
        self.assertNotIn('com.example.other', summary)

    def test_permission_activity_diagnostic_does_not_retain_arbitrary_text(self):
        dump = (
            '* Hist #0: ActivityRecord{prompt '
            'com.android.packageinstaller/.permission.ui.GrantPermissionsActivity}\n'
            'launchedFromPackage=+15551234567 account@example.test\n'
        )
        self.assertEqual(
            device.permission_activity_launcher_summary(dump),
            'permission-launcher=unavailable',
        )

    def test_activity_top_summary_retains_only_owner_category(self):
        dump = (
            'mResumedActivity: ActivityRecord{abc u0 '
            'com.google.android.inputmethod.latin/.LatinIME t42}\n'
            'mFocusedActivity: ActivityRecord{def u0 com.example.private/.Screen t43}\n'
        )
        self.assertEqual(device.activity_top_summary(dump), 'activity-top=input-method')
        self.assertNotIn('com.example.private', device.activity_top_summary(dump))

    def test_activity_diagnostics_classify_launcher_and_known_records_only(self):
        dump = (
            '* Hist #0: ActivityRecord{abc u0 org.calltrack.community.dev/'
            'com.markobl.calllogsync.slice.ReceiptRecoveryActivity t42}\n'
            'mResumedActivity: ActivityRecord{def u0 '
            'com.google.android.apps.nexuslauncher/.Launcher t1}\n'
            'private account and call details\n'
        )
        summary = device.instrumentation_failure_summary('restore', '', activity_dump=dump)
        self.assertIn('activity-top=launcher', summary)
        self.assertIn('activity-records=recovery', summary)
        self.assertNotIn('private', summary)
        windows = device.native_failure_summary(
            'restore', 'dialog-active=launcher dialog-windows=[launcher:application:[]] private')
        self.assertIn('dialog-active=launcher', windows)
        self.assertIn('dialog-windows=launcher:application', windows)
        self.assertNotIn('private', windows)
        self.assertEqual('activity-records=unavailable', device.activity_record_summary(''))

    def test_unrelated_nonfatal_exception_is_not_reported(self):
        summary = device.runtime_failure_summary(
            'java.lang.ArrayIndexOutOfBoundsException: unrelated private detail\n')
        self.assertNotIn('runtime-exception', summary)
        self.assertNotIn('private', summary)

    def test_runtime_diagnostic_keeps_only_failure_categories_and_exception_class(self):
        logcat = (
            'E AndroidRuntime: FATAL EXCEPTION: main\n'
            'E AndroidRuntime: Process: org.calltrack.community.dev.test, PID: 4321\n'
            'E AndroidRuntime: java.lang.SecurityException: private number 0000000000\n'
            'E AndroidRuntime: \tat org.calltrack.community.dev.test.slice.ImportUiTest.run(ImportUiTest.java:120)\n'
            'ANR in org.calltrack.community.dev\n'
            'Permission Denial: private account details\n'
            'GrantPermissionsActivity visible\n'
        )
        diagnostic = device.runtime_failure_summary(logcat)
        self.assertIn('runtime-fatal-exception=true', diagnostic)
        self.assertIn('runtime-anr=true', diagnostic)
        self.assertIn('runtime-test-process-died=true', diagnostic)
        self.assertIn('runtime-permission-denial=true', diagnostic)
        self.assertIn('runtime-permission-controller=true', diagnostic)
        self.assertIn('runtime-exception=java.lang.SecurityException', diagnostic)
        self.assertIn('runtime-fatal-process=test', diagnostic)
        self.assertIn('runtime-fatal-source=test', diagnostic)
        self.assertNotIn('0000000000', diagnostic)
        self.assertNotIn('private account details', diagnostic)

    def test_runtime_diagnostic_classifies_input_method_without_retaining_stack_text(self):
        diagnostic = device.runtime_failure_summary(
            'E AndroidRuntime: FATAL EXCEPTION: main\n'
            'E AndroidRuntime: Process: com.google.android.inputmethod.latin, PID: 4321\n'
            'E AndroidRuntime: java.lang.IllegalStateException: private text\n'
            'E AndroidRuntime: \tat com.google.android.inputmethod.latin.SomeClass.run(SomeClass.java:12)\n'
        )
        self.assertIn('runtime-fatal-process=input-method', diagnostic)
        self.assertIn('runtime-fatal-source=input-method', diagnostic)
        self.assertNotIn('SomeClass', diagnostic)
        self.assertNotIn('private text', diagnostic)

    def test_runtime_diagnostic_keeps_driver_and_known_frame_without_private_text(self):
        logcat = (
            'E AndroidRuntime: FATAL EXCEPTION: main\n'
            'E AndroidRuntime: Process: org.calltrack.community.dev:recovery_driver, PID: 4321\n'
            'E AndroidRuntime: java.lang.IllegalStateException: private call details\n'
            'E AndroidRuntime: \tat com.markobl.calllogsync.slice.RenderedUi.killStoppedProcessAndReturn(RenderedUi.java:141)\n'
        )
        summary = device.instrumentation_failure_summary('restore', '', logcat=logcat)
        self.assertIn('runtime-fatal-process=driver', summary)
        self.assertIn('runtime-fatal-source=project', summary)
        self.assertIn('runtime-project-frame=RenderedUi.killStoppedProcessAndReturn', summary)
        self.assertNotIn('private call details', summary)
        self.assertNotIn('4321', summary)

    def test_runtime_diagnostic_identifies_system_shell_pipe_failure(self):
        logcat = (
            'android.apps.gsa.shared.exception.GsaIOException: unrelated private detail\n'
            'FATAL EXCEPTION IN SYSTEM PROCESS: Thread-1\n'
            'java.lang.RuntimeException: private shell output\n'
            '\tat android.app.UiAutomationConnection$1.run(UiAutomationConnection.java:300)\n'
            'Caused by: java.io.IOException: write failed: EPIPE (Broken pipe)\n'
        )
        summary = device.instrumentation_failure_summary('restore', '', logcat=logcat)
        self.assertIn('runtime-exception=java.lang.RuntimeException', summary)
        self.assertIn('runtime-fatal-process=platform', summary)
        self.assertIn('runtime-shell-pipe-failure', summary)
        self.assertNotIn('GsaIOException', summary)
        self.assertNotIn('private', summary)

    def test_runtime_diagnostic_classifies_only_our_blocked_background_start(self):
        logcat = ('Background activity start [callingPackage: org.calltrack.community.dev; '
                  'private account and call details]\n')
        summary = device.instrumentation_failure_summary('restore', '', logcat=logcat)
        self.assertIn('runtime-background-start-blocked', summary)
        self.assertNotIn('private', summary)
        other = device.runtime_failure_summary(
            'Background activity start [callingPackage: com.example.other; private]\n')
        self.assertNotIn('runtime-background-start-blocked', other)

    def test_nonzero_instrumentation_failure_uses_bounded_host_diagnostics(self):
        activity_dump = (
            '* Hist #0: ActivityRecord{prompt '
            'com.android.packageinstaller/.permission.ui.GrantPermissionsActivity}\n'
            'launchedFromUid=10123 launchedFromPackage=com.markobl.calllogsync userId=0\n'
            'mResumedActivity: ActivityRecord{abc u0 '
            'org.calltrack.community.dev/.MainActivity t4}\n'
        )
        logcat = (
            'FATAL EXCEPTION: main\n'
            'Process: org.calltrack.community.dev.test, PID: 4321\n'
            'java.lang.SecurityException: private test detail\n'
        )
        summary = device.instrumentation_failure_summary(
            'renderedRangePreviewCancelConfirmAndRepeat',
            'INSTRUMENTATION_STATUS: stream=private runner output\n',
            activity_dump,
            logcat,
            'READ_CALL_LOG|instrumentation:',
        )
        self.assertIn('permission-launcher=com.markobl.calllogsync', summary)
        self.assertIn('activity-top=app', summary)
        self.assertIn('runtime-fatal-exception', summary)
        self.assertIn('runtime-test-process-died', summary)
        self.assertIn('runtime-exception=java.lang.SecurityException', summary)
        self.assertIn('instrumentation-protocol=status', summary)
        self.assertNotIn('private runner output', summary)
        self.assertNotIn('private test detail', summary)

    def test_failure_summary_exposes_source_location_not_rendered_content(self):
        summary = device.native_failure_summary(
            'renderedAccessibilityLabelsTargetsAndKeyboardFocus',
            'INSTRUMENTATION_STATUS: stream=private UI label\n'
            'java.lang.AssertionError: Unlabelled interactive control id=private_id class=android.widget.ImageButton text=private UI label description=private UI label\n'
            '    at com.markobl.calllogsync.slice.PositiveUiTest.assertRenderedAccessibilityControls(PositiveUiTest.java:201)\n'
            '    at com.markobl.calllogsync.slice.PositiveUiTest.renderedAccessibilityLabelsTargetsAndKeyboardFocus(PositiveUiTest.java:145)\n'
            '    at org.junit.runner.Runner.run(Runner.java:10)\n',
        )
        self.assertIn('PositiveUiTest.java:201', summary)
        self.assertIn('PositiveUiTest.java:145', summary)
        self.assertIn('unlabelled control id=private_id class=android.widget.ImageButton', summary)
        self.assertNotIn('private UI label', summary)

        anchor_summary = device.native_failure_summary(
            'renderedAccessibilityLabelsTargetsAndKeyboardFocus',
            'java.lang.AssertionError: Enabled anchor must expose keyboard focus auto_access_action enabled=true\n'
            '    at com.markobl.calllogsync.slice.PositiveUiTest.renderedAccessibilityLabelsTargetsAndKeyboardFocus(PositiveUiTest.java:160)\n',
        )
        self.assertIn('non-focusable anchor id=auto_access_action enabled=true', anchor_summary)

        for message in (
            'The initial keyboard target must accept focus',
            'Initial keyboard focus was not applied',
        ):
            initial_summary = device.native_failure_summary(
                'renderedAccessibilityLabelsTargetsAndKeyboardFocus',
                f'java.lang.AssertionError: {message} auto_access_action\n'
                'private visible label must remain hidden\n',
            )
            self.assertIn('keyboard-initial-focus-missing anchor id=auto_access_action', initial_summary)
            self.assertNotIn('private visible label', initial_summary)

        keyboard_summary = device.native_failure_summary(
            'renderedAccessibilityLabelsTargetsAndKeyboardFocus',
            'java.lang.AssertionError: Keyboard Tab did not expose visible application focus slice_calendar_picker focus-state=initial\n'
            '    at com.markobl.calllogsync.slice.PositiveUiTest.renderedAccessibilityLabelsTargetsAndKeyboardFocus(PositiveUiTest.java:306)\n'
            'private visible label must remain hidden\n',
        )
        self.assertIn('keyboard-focus-missing anchor id=slice_calendar_picker', keyboard_summary)
        self.assertIn('keyboard-focus-state=initial', keyboard_summary)
        self.assertNotIn('private visible label', keyboard_summary)

        tree_summary = device.native_failure_summary(
            'renderedAccessibilityLabelsTargetsAndKeyboardFocus',
            'Keyboard Tab did not expose visible application focus auto_access_action '
            'focus-state=not-focusable focus-node=view:app:true:false:true '
            'focus-tree-moved=true private visible label must remain hidden\n',
        )
        self.assertIn('keyboard-focus-state=not-focusable', tree_summary)
        self.assertIn('focus-node=view:app:true:false:true focus-tree-moved=true', tree_summary)
        self.assertNotIn('private visible label', tree_summary)

        injection_summary = device.native_failure_summary(
            'renderedAccessibilityLabelsTargetsAndKeyboardFocus',
            'java.lang.AssertionError: Android did not accept the Tab key down\n'
            'private visible label must remain hidden\n',
        )
        self.assertIn('keyboard-tab-injection-rejected phase=down', injection_summary)
        self.assertNotIn('private visible label', injection_summary)

        window_summary = device.native_failure_summary(
            'renderedAccessibilityLabelsTargetsAndKeyboardFocus',
            'Screen window did not receive keyboard input focus recovery_refresh_action\n'
            'private visible label must remain hidden\n',
        )
        self.assertIn('keyboard-window-focus-missing anchor id=recovery_refresh_action', window_summary)
        self.assertNotIn('private visible label', window_summary)

    def test_failure_summary_retains_safe_system_inset_measurements(self):
        summary = device.native_failure_summary(
            'renderedActivitiesRespectSystemBars',
            'java.lang.AssertionError: manual visible content begins at 17 beneath system area 24\n'
            '    at com.markobl.calllogsync.slice.PositiveUiTest.renderedActivitiesRespectSystemBars(PositiveUiTest.java:114)\n'
            'private rendered label must remain hidden\n',
        )
        self.assertIn('system-inset screen=manual content_top=17 required_top=24', summary)
        self.assertNotIn('private rendered label', summary)

    def test_failure_summary_reports_instrumentation_exception_class_only(self):
        summary = device.native_failure_summary(
            'renderedExplicitRetentionClearsOnlyExpiredPayload',
            'INSTRUMENTATION_STATUS: stack=java.lang.IllegalStateException: private fixture\n'
            'INSTRUMENTATION_STATUS_CODE: -2\n',
        )
        self.assertIn('instrumentation-exception=java.lang.IllegalStateException', summary)
        self.assertNotIn('private fixture', summary)

    def test_failure_summary_exposes_fixture_source_frame_without_call_details(self):
        summary = device.native_failure_summary(
            'prepareCalendarAndTaggedHistory',
            'java.lang.AssertionError: private fixture detail\n'
            '    at com.markobl.calllogsync.slice.ImportUiTest.prepareCalendarAndTaggedHistory(ImportUiTest.java:124)\n'
            '    at com.markobl.calllogsync.slice.ParityProviderTest.createCalendar(ParityProviderTest.java:109)\n',
        )
        self.assertIn('ImportUiTest.java:124', summary)
        self.assertIn('ParityProviderTest.java:109', summary)
        self.assertNotIn('private fixture detail', summary)

    def test_adaptive_navigation_failure_reports_only_the_source_frame(self):
        summary = device.native_failure_summary(
            'expandedSettingsShowsOneActiveDetailWithAccessibleNavigation',
            'INSTRUMENTATION_STATUS: stack=java.lang.AssertionError: private fixture content\n'
            '    at com.markobl.calllogsync.slice.AdaptiveCallTrackNavigationTest.'
            'expandedSettingsShowsOneActiveDetailWithAccessibleNavigation('
            'AdaptiveCallTrackNavigationTest.kt:46) private fixture content\n'
            '    at com.markobl.calllogsync.slice.OtherTest.other(OtherTest.kt:1)\n',
        )
        self.assertIn('AdaptiveCallTrackNavigationTest.kt:46', summary)
        self.assertNotIn('private fixture content', summary)
        self.assertNotIn('OtherTest.kt', summary)

    def test_failure_summary_uses_fixed_import_dialog_category(self):
        summary = device.native_failure_summary(
            'renderedRangePreviewCancelConfirmAndRepeat',
            'java.lang.AssertionError: Visible enabled dialog action missing: calltrack_dialog_confirm\n'
            '    at com.markobl.calllogsync.slice.RenderedUi.tap(RenderedUi.java:154)\n'
            '    at com.markobl.calllogsync.slice.ImportUiTest.confirm(ImportUiTest.java:104)\n',
        )
        self.assertIn('import-confirmation-dialog-action-missing', summary)
        self.assertIn('ImportUiTest.java:104', summary)

    def test_failure_summary_retains_only_allowlisted_dialog_action_metadata(self):
        summary = device.native_failure_summary(
            'renderedRangePreviewCancelConfirmAndRepeat',
            'Visible enabled dialog action missing: calltrack_dialog_confirm; dialog-active=input-method '
            'dialog-windows=[app:application:[calltrack_dialog_confirm:android.widget.Button:'
            'enabled=false:clickable=true], permission:application:'
            '[permission_allow_button:android.widget.Button:enabled=true:clickable=true], '
            'input-method:input-method:[]] app-permissions=[calendar-read=granted,'
            'calendar-write=granted,call-log-read=denied,phone-state-read=denied] '
            'declared-runtime-permissions={app=[READ_CALL_LOG,READ_CALENDAR],'
            'instrumentation=[READ_CONTACTS]} '
            'permission-purpose=calendar\n'
            'private dialog title and message must remain hidden\n'
            'android.permission.READ_SMS must remain hidden\n'
            '    at com.markobl.calllogsync.slice.ImportUiTest.confirm(ImportUiTest.java:104)\n',
        )
        self.assertIn('dialog-active=input-method', summary)
        self.assertIn(
            'dialog-windows=app:application,permission:application,input-method:input-method',
            summary,
        )
        self.assertIn('dialog-controls=calltrack_dialog_confirm:android.widget.Button:false', summary)
        self.assertIn(
            'permission_allow_button:android.widget.Button:true', summary)
        self.assertIn('app-permissions=calendar-read:granted,calendar-write:granted,'
                      'call-log-read:denied,phone-state-read:denied', summary)
        self.assertIn('permission-purpose=calendar', summary)
        self.assertIn(
            'declared-runtime-permissions=app:READ_CALL_LOG,READ_CALENDAR'
            '|instrumentation:READ_CONTACTS',
            summary,
        )
        self.assertNotIn('READ_SMS', summary)
        self.assertNotIn('private dialog title', summary)

    def test_failure_summary_retains_only_allowlisted_permission_diagnostic(self):
        summary = device.native_failure_summary(
            'renderedPermissionsFiltersConfirmPauseAndReopen',
            'java.lang.AssertionError: Visible enabled control missing: permission_deny_button; '
            'permission-root=com.android.permissioncontroller controls='
            '[com.android.permissioncontroller:id/permission_deny_and_dont_ask_again_button:'
            'android.widget.Button:enabled=true]\n'
            '    at com.markobl.calllogsync.slice.PositiveUiTest.renderedPermissionsFiltersConfirmPauseAndReopen(PositiveUiTest.java:233)\n',
        )
        self.assertIn('missing-permission-control=permission_deny_button', summary)
        self.assertIn('permission-root=com.android.permissioncontroller', summary)
        self.assertIn('permission_deny_and_dont_ask_again_button:android.widget.Button:enabled=true', summary)
        self.assertNotIn('private label', summary)

    def test_failure_summary_reports_safe_controls_from_all_permission_windows(self):
        summary = device.native_failure_summary(
            'renderedPermissionsFiltersConfirmPauseAndReopen',
            'Visible enabled control missing: permission_allow_button; '
            'permission-root=com.android.permissioncontroller '
            'permission-controls=[com.android.permissioncontroller:id/'
            'permission_allow_foreground_only_button:android.widget.Button:enabled=true]\n',
        )
        self.assertIn('permission-root=com.android.permissioncontroller', summary)
        self.assertIn(
            'permission_allow_foreground_only_button:android.widget.Button:enabled=true',
            summary,
        )

    def test_failure_summary_reports_only_permission_requester_label_visibility(self):
        summary = device.native_failure_summary(
            'renderedRangePreviewCancelConfirmAndRepeat',
            'Visible enabled positive dialog action missing; permission-purpose=contacts '
            'permission-app-label=visible permission-launcher=com.android.shell '
            'app label and private permission message\n',
        )
        self.assertIn('permission-app-label=visible', summary)
        self.assertIn('permission-launcher=com.android.shell', summary)
        self.assertNotIn('app label', summary)
        self.assertNotIn('private permission message', summary)

    def test_failure_summary_rejects_unbounded_permission_launcher_text(self):
        summary = device.native_failure_summary(
            'renderedRangePreviewCancelConfirmAndRepeat',
            'Visible enabled positive dialog action missing; '
            'permission-launcher=+15551234567 private content\n',
        )
        self.assertNotIn('permission-launcher=', summary)
        self.assertNotIn('15551234567', summary)

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve()
        evidence = self.root / '.local/slice-evidence'
        evidence.mkdir(parents=True)
        artifacts = {}
        for relative in ('app/build/outputs/apk/debug/app-debug.apk', 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'):
            path = self.root / relative
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(b'fixture')
            artifacts[relative] = device.hashlib.sha256(b'fixture').hexdigest()
        (evidence / 'build-receipt.json').write_text(json.dumps({'exit_code': 0, 'inputs_unchanged': True, 'inputs': {}, 'artifacts': artifacts}))
        self.calls = []
        self.phone_available = True
        self.systemui_anr = False
        self.files = 'screen.png\nscreen.txt'
        self.fail_cleanup = False
        self.fail_ui = False
        self.fail_journal_picker = False
        self.install_timeout = False
        self.app_permission = ''
        self.avd = RECOVERY_AVD
        self.display_override = None
        self.app_locales = ''
        self.font_scale = '1.0'
        self.probe_pids = iter(['123', '123', '', '', '456'])
        self.probe_jobs = iter([
            'JOB #1 org.calltrack.community.dev #CallHistoryTriggerProbe#',
            'JOB #1 org.calltrack.community.dev #CallHistoryTriggerProbe#',
            '',
        ])
        self.probe_rows = iter(['No result found.', 'Row: 0 _id=42'])

    def command(self, command, **kwargs):
        args = command[3:]
        self.calls.append(args)
        output = ''
        if args == ['shell', 'getprop', 'ro.kernel.qemu'] or args == ['shell', 'getprop', 'sys.boot_completed']:
            output = '1'
        elif args == ['shell', 'service', 'check', 'phone']:
            output = 'Service phone: found' if self.phone_available else 'Service phone: not found'
        elif args == ['emu', 'avd', 'name']:
            output = self.avd + '\nOK'
        elif args == ['shell', 'wm', 'size']:
            output = 'Physical size: 1080x2400'
            if self.display_override:
                output += '\nOverride size: ' + self.display_override
        elif args[:3] == ['shell', 'wm', 'size']:
            self.display_override = None if args[3] == 'reset' else args[3]
        elif args == ['shell', 'wm', 'density']:
            output = 'Physical density: 420'
        elif args == ['shell', 'cmd', 'locale', 'get-app-locales', device.PACKAGE]:
            output = f'Locales for {device.PACKAGE} for user 0 are [{self.app_locales}]'
        elif args[:5] == ['shell', 'cmd', 'locale', 'set-app-locales', device.PACKAGE]:
            self.app_locales = args[6] if len(args) == 7 else ''
        elif args == ['shell', 'settings', 'get', 'system', 'font_scale']:
            output = self.font_scale
        elif args[:5] == ['shell', 'settings', 'put', 'system', 'font_scale']:
            self.font_scale = args[5]
        elif args == ['shell', 'settings', 'delete', 'system', 'font_scale']:
            self.font_scale = 'null'
        elif args == ['shell', 'dumpsys', 'window']:
            output = 'mCurrentFocus=Window{Application Not Responding: com.android.systemui}' if self.systemui_anr else 'mCurrentFocus=Window{Launcher}'
        elif args[0] == 'install' and self.install_timeout:
            raise subprocess.TimeoutExpired(command, kwargs['timeout'])
        elif args[0] in ('install', 'uninstall'):
            output = 'Success'
        elif args[:4] == ['shell', 'cmd', 'package', 'compile']:
            output = 'Success'
        elif len(args) > 4 and args[:4] == ['shell', 'run-as', device.PACKAGE, 'cat'] and args[4].startswith('cache/trigger-probe-'):
            output = '00000000-0000-0000-0000-000000000001'
        elif args[:4] == ['shell', 'am', 'start', '-W']:
            output = 'Status: ok'
        elif args == ['shell', 'pidof ' + device.PACKAGE + ' || true']:
            output = next(self.probe_pids)
        elif args == ['shell', 'cmd', 'activity', 'package-importance', device.PACKAGE]:
            output = '400'
        elif len(args) == 2 and args[1] == device.PROBE_JOB_QUERY:
            output = next(self.probe_jobs)
        elif len(args) == 2 and args[1].startswith('content query'):
            output = next(self.probe_rows)
        elif args[:3] == ['shell', 'am', 'instrument']:
            if ((self.fail_ui and 'renderedAccessibilityLabelsTargetsAndKeyboardFocus' in ' '.join(args))
                    or (self.fail_journal_picker and 'calendarPickerGermanRtlAtLargeText' in ' '.join(args))):
                output = 'FAILURES!!!\nINSTRUMENTATION_STATUS_CODE: -1\nprivate display text'
            else:
                output = 'FAILURES' if self.fail_cleanup and ('renderedPermissions' in ' '.join(args) or 'cleanupFixture' in ' '.join(args)) else 'OK (1 test)'
        elif args == ['shell', 'dumpsys', 'activity', 'activities']:
            output = 'mResumedActivity: ActivityRecord{abc u0 com.example.launcher/.Home t4}'
        elif args == ['logcat', '-d', '-t', '800']:
            output = ('FATAL EXCEPTION: main\n'
                      'Process: org.calltrack.community.dev:recovery_driver, PID: 4321\n'
                      'java.lang.IllegalStateException: private call details\n')
        elif args[:3] == ['shell', 'run-as', device.PACKAGE]:
            output = self.files
        elif args[0] == 'exec-out':
            output = b'\x89PNG\r\n\x1a\n' + b'0' * 100 if args[-1].endswith('.png') else b'visible fixture controls'
        return subprocess.CompletedProcess(command, 0, output, b'' if isinstance(output, bytes) else '')

    def run_fixture(self, suite="settings", receipt_dir=None):
        identities = ["package: name='" + p + "'" for p in (device.PACKAGE, device.TEST_PACKAGE)]
        if self.app_permission:
            identities[0] += "\nuses-permission: name='android.permission." + self.app_permission + "'"
        environment = Mock()
        environment.snapshot.return_value = {'awake': 'Awake'}
        environment.restore.return_value = {'verified': True}
        with patch.object(device, 'ROOT', self.root), patch.object(device, 'inputs', return_value={}), patch.object(device.subprocess, 'check_output', side_effect=identities + [''] * 20), patch.object(device.subprocess, 'run', side_effect=self.command), patch.object(device, 'EmulatorEnvironment', return_value=environment), patch.object(device.time, 'sleep'):
            return device.qualify('emulator-5582', suite, receipt_dir)

    def test_guest_anr_refuses_ui_acceptance_before_install(self):
        self.systemui_anr = True
        self.assertEqual(1, self.run_fixture())
        self.assertFalse(any(args[0] == 'install' for args in self.calls))
        receipt = json.loads((self.root / '.local/slice-evidence/parity-ui-receipt.json').read_text())
        self.assertIn('emulator has an ANR', receipt['error'])
        self.assertTrue(receipt['packages_removed'])

    def test_matrix_receipt_isolated_and_cannot_overwrite_a_prior_run(self):
        output = self.root / '.local/matrix/first'
        self.assertEqual(0, self.run_fixture('accessibility', output))
        receipt = output / 'parity-ui-accessibility-receipt.json'
        original = receipt.read_bytes()
        self.assertFalse((self.root / '.local/slice-evidence/parity-ui-accessibility-receipt.json').exists())
        self.calls.clear()
        with self.assertRaises(FileExistsError):
            self.run_fixture('accessibility', output)
        self.assertFalse(self.calls)
        self.assertEqual(original, receipt.read_bytes())

    def test_accessibility_suite_retains_screenshots_and_cleanup(self):
        self.assertEqual(0, self.run_fixture('accessibility'))
        calls = ' '.join(' '.join(args) for args in self.calls)
        self.assertIn('renderedAccessibilityLabelsTargetsAndKeyboardFocus', calls)
        self.assertIn('cleanupFixture', calls)
        receipt = json.loads((self.root / '.local/slice-evidence/parity-ui-accessibility-receipt.json').read_text())
        self.assertTrue(receipt['packages_removed'])
        self.assertTrue(receipt['fixture_cleanup_verified'])

    def test_failed_instrumentation_collects_only_bounded_diagnostics(self):
        self.fail_ui = True
        self.assertEqual(1, self.run_fixture('accessibility'))
        receipt = json.loads((self.root / '.local/slice-evidence/parity-ui-accessibility-receipt.json').read_text())
        self.assertIn('activity-top=other', receipt['error'])
        self.assertIn('runtime-fatal-process=driver', receipt['error'])
        self.assertNotIn('private', receipt['error'])
        self.assertTrue(receipt['fixture_cleanup_verified'])
        self.assertTrue(receipt['packages_removed'])

    def test_default_receipt_does_not_follow_a_link(self):
        sentinel = self.root / 'retain.txt'
        sentinel.write_text('keep')
        output = self.root / '.local/slice-evidence/parity-ui-receipt.json'
        output.symlink_to(sentinel)
        with self.assertRaises(OSError):
            self.run_fixture()
        self.assertEqual('keep', sentinel.read_text())
        self.assertTrue(any(c[0] == 'uninstall' for c in self.calls))

    def test_default_receipt_does_not_modify_a_hard_link(self):
        sentinel = self.root / 'retain.txt'
        sentinel.write_text('keep')
        output = self.root / '.local/slice-evidence/parity-ui-receipt.json'
        output.hardlink_to(sentinel)
        with self.assertRaisesRegex(RuntimeError, 'Unsafe receipt file'):
            self.run_fixture()
        self.assertEqual('keep', sentinel.read_text())
        self.assertTrue(any(c[0] == 'uninstall' for c in self.calls))

    def test_default_regular_receipt_remains_replaceable(self):
        output = self.root / '.local/slice-evidence/parity-ui-receipt.json'
        output.write_text('previous receipt')
        self.assertEqual(0, self.run_fixture())
        self.assertEqual('passed', json.loads(output.read_text())['result'])
        self.assertEqual(0o600, output.stat().st_mode & 0o777)

    def test_matrix_receipt_refuses_outside_and_linked_directories(self):
        sibling = self.root / '.local-other'
        sibling.mkdir()
        link = self.root / '.local/link'
        link.symlink_to(sibling, target_is_directory=True)
        for output in (sibling / 'receipt', link / 'receipt',
                       self.root / '.local/../.local-other/receipt'):
            with self.subTest(output=output), self.assertRaisesRegex(ValueError, 'under the repository'):
                self.run_fixture('accessibility', output)
        self.assertEqual([], self.calls)
        self.assertEqual([], list(sibling.iterdir()))

    def test_new_matrix_receipt_rejects_a_link_created_during_the_run(self):
        output = self.root / '.local/selected output'
        sentinel = self.root / 'retain.txt'
        sentinel.write_text('keep')
        original = self.command

        def command(args, **kwargs):
            if any('cleanupFixture' in str(arg) for arg in args):
                (output / 'parity-ui-accessibility-receipt.json').symlink_to(sentinel)
            return original(args, **kwargs)

        self.command = command
        with self.assertRaises(FileExistsError):
            self.run_fixture('accessibility', output)
        self.assertEqual('keep', sentinel.read_text())
        self.assertTrue(any(c[0] == 'uninstall' for c in self.calls))

    def test_changed_matrix_receipt_directory_is_refused(self):
        output = self.root / '.local/selected output'
        moved = self.root / 'moved'
        replacement = self.root / 'replacement'
        replacement.mkdir()
        original = self.command

        def command(args, **kwargs):
            if any('cleanupFixture' in str(arg) for arg in args):
                output.rename(moved)
                output.symlink_to(replacement, target_is_directory=True)
            return original(args, **kwargs)

        self.command = command
        with self.assertRaises(OSError):
            self.run_fixture('accessibility', output)
        self.assertEqual([], list(replacement.iterdir()))
        self.assertTrue(any(c[0] == 'uninstall' for c in self.calls))

    def test_new_matrix_directory_replaced_before_use_is_refused(self):
        output = self.root / '.local/selected output'
        replacement = self.root / 'replacement'
        replacement.mkdir()
        original_mkdir = Path.mkdir

        def mkdir(path, *args, **kwargs):
            result = original_mkdir(path, *args, **kwargs)
            if path == output:
                output.rmdir()
                output.symlink_to(replacement, target_is_directory=True)
            return result

        with patch.object(Path, 'mkdir', new=mkdir):
            with self.assertRaisesRegex(RuntimeError, 'Receipt directory changed'):
                self.run_fixture('accessibility', output)
        self.assertFalse(self.calls)
        self.assertEqual([], list(replacement.iterdir()))

    def test_default_receipt_directory_replaced_after_build_read_is_refused(self):
        evidence = self.root / '.local/slice-evidence'
        moved = self.root / '.local/moved-evidence'
        replacement = self.root / '.local/replacement'
        replacement.mkdir()
        identities = iter("package: name='" + p + "'" for p in (device.PACKAGE, device.TEST_PACKAGE))

        def identity(_args, **_kwargs):
            if not evidence.is_symlink():
                evidence.rename(moved)
                evidence.symlink_to(replacement, target_is_directory=True)
            return next(identities)

        with patch.object(device, 'ROOT', self.root), patch.object(device, 'inputs', return_value={}), \
             patch.object(device.subprocess, 'check_output', side_effect=identity), \
             patch.object(device.subprocess, 'run') as run:
            with self.assertRaisesRegex(RuntimeError, 'Receipt directory changed'):
                device.qualify('emulator-5582')
            run.assert_not_called()
        self.assertEqual([], list(replacement.iterdir()))

    def test_physical_target_refused_before_tools(self):
        with patch.object(device.subprocess, 'run') as run:
            with self.assertRaisesRegex(RuntimeError, 'physical-device'):
                device.qualify('physical-phone')
            run.assert_not_called()

    def test_wrong_guest_never_installs(self):
        self.avd = 'unrelated'
        with self.assertRaisesRegex(RuntimeError, 'dedicated'):
            self.run_fixture()
        self.assertFalse(any(c[0] == 'install' for c in self.calls))

    def test_stale_build_inputs_refuse_device_access(self):
        with patch.object(device, 'ROOT', self.root), patch.object(
            device, 'inputs', return_value={'app/src/changed.kt': 'different'}
        ), patch.object(device.subprocess, 'run') as run:
            with self.assertRaisesRegex(RuntimeError, 'build receipt does not match current source'):
                device.qualify('emulator-5582')
            run.assert_not_called()

    def test_sensitive_permission_refuses_device_access(self):
        self.app_permission = 'INTERNET'
        with self.assertRaisesRegex(RuntimeError, 'outside the UI fixture scope'):
            self.run_fixture()
        self.assertFalse(self.calls)

    def test_uncertain_install_uninstalls_and_checks_absence(self):
        self.install_timeout = True
        self.assertEqual(1, self.run_fixture())
        self.assertIn(['uninstall', device.PACKAGE], self.calls)
        self.assertIn(['shell', 'pm', 'list', 'packages', device.PACKAGE], self.calls)
        receipt = json.loads((self.root / '.local/slice-evidence/parity-ui-receipt.json').read_text())
        self.assertTrue(receipt['packages_removed'])

    def test_no_screenshot_preserves_installed_evidence_and_cleanup_code(self):
        self.files = ''
        self.assertEqual(1, self.run_fixture())
        self.assertFalse(any(c[0] == 'uninstall' for c in self.calls))

    def test_fixture_cleanup_failure_preserves_code(self):
        self.fail_cleanup = True
        self.assertEqual(1, self.run_fixture())
        self.assertFalse(any(c[0] == 'uninstall' for c in self.calls))

    def test_artifact_traversal_is_refused(self):
        self.files = '../escape.png'
        self.assertEqual(1, self.run_fixture())
        self.assertFalse((self.root / '.local/slice-evidence/escape.png').exists())
        self.assertFalse(any(c[0] == 'uninstall' for c in self.calls))

    def test_import_suite_uses_its_own_class_and_receipt(self):
        self.assertEqual(0, self.run_fixture('imports'))
        methods = [' '.join(c) for c in self.calls if c[:3] == ['shell', 'am', 'instrument']]
        selectors = [c[c.index('class') + 1] for c in self.calls
                     if c[:3] == ['shell', 'am', 'instrument']]
        self.assertEqual([
            'com.markobl.calllogsync.slice.HistoricalImportActionsPanelTest'
            '#runActionsRequireEnabledStateAndExplicitTaps',
            'com.markobl.calllogsync.slice.HistoricalImportDestinationPanelTest'
            '#destinationListIsPresentedAndOnlyExplicitSelectionReturnsOpaqueToken',
            'com.markobl.calllogsync.slice.HistoricalImportDestinationPanelTest'
            '#keyboardSelectionRestoresPickerFocusWhenSaveFinishes',
            'com.markobl.calllogsync.slice.HistoricalImportFiltersPanelTest'
            '#dateAndCallTypeFiltersEmitOnlyExplicitUserChanges',
            'com.markobl.calllogsync.slice.HistoricalImportFiltersPanelTest'
            '#controlsRemainAccessibleWithLargeFontAndRightToLeftLayout',
        ], selectors[:5])
        self.assertTrue(all(method.startswith('com.markobl.calllogsync.slice.ImportUiTest#')
                            for method in selectors[5:-2]))
        self.assertEqual([
            'com.markobl.calllogsync.slice.CallRoutingProviderTest'
            '#renderedHistoricalAppImportPersistsItsSourceAndWritesOnlyTheSelectedCall',
            'com.markobl.calllogsync.slice.ImportUiTest#cleanupFixture',
        ], selectors[-2:])
        self.assertTrue(any('latestCallUsesNewestDateAndHighestIdOnTies' in method for method in methods))
        self.assertTrue(any('renderedDestinationAndFiltersSurviveProcessDeathWithoutPreview' in method
                            and 'ProcessRecoveryRunner' in method for method in methods))
        self.assertTrue(any('renderedDestinationAndFiltersSurviveRecreationBeforePreview' in method for method in methods))
        receipt = json.loads((self.root / '.local/slice-evidence/parity-ui-imports-receipt.json').read_text())
        self.assertEqual('imports', receipt['suite'])
        self.assertTrue(receipt['fixture_cleanup_verified'])

    def test_launcher_shortcuts_run_on_fresh_install_before_provider_grants(self):
        self.assertEqual(0, self.run_fixture())
        selectors = (
            'LauncherShortcutNavigationTest#packagedShortcutOpensWithoutAccessOrAutomaticWorkAndSurvivesRecreation',
            'LauncherShortcutNavigationTest#repeatedShortcutResumesTheSameJournalTaskWithoutOtherWorkflowEntryPoints',
            'JournalHandoffTest#handoffDefaultsOffEmitsEmptyPayloadWhenEnabledAndStripsInjectedIntents',
        )
        indexes = []
        for selector in selectors:
            selected = [index for index, call in enumerate(self.calls)
                        if call[:3] == ['shell', 'am', 'instrument']
                        and any(arg.endswith('.' + selector) for arg in call)]
            self.assertEqual(1, len(selected))
            indexes.append(selected[0])
        self.assertLess(indexes[0], indexes[1])
        self.assertLess(indexes[1], indexes[2])
        for index in indexes:
            before = self.calls[:index]
            self.assertFalse(any(call[:3] == ['shell', 'pm', 'grant'] for call in before))
            self.assertFalse(any('prepareCalendarWithoutCallAccess' in ' '.join(call) for call in before))
            actions = {call[-1]: call[2] for call in before
                       if call[:2] == ['shell', 'pm'] and call[2] in ('grant', 'revoke')
                       and call[3] == device.PACKAGE}
            for permission in ('READ_CALL_LOG', 'READ_CALENDAR', 'WRITE_CALENDAR', 'POST_NOTIFICATIONS'):
                self.assertEqual('revoke', actions['android.permission.' + permission])

    def test_shortcut_suite_is_distinct_and_never_grants_provider_permissions(self):
        self.assertEqual(0, self.run_fixture('shortcuts'))
        evidence = self.root / '.local/slice-evidence'
        self.assertFalse((evidence / 'parity-ui-receipt.json').exists())
        receipt = json.loads((evidence / 'parity-ui-shortcuts-receipt.json').read_text())
        self.assertEqual('shortcuts', receipt['suite'])
        self.assertTrue(receipt['ui_files'])
        self.assertTrue(receipt['packages_removed'])
        self.assertFalse(any(call[:3] == ['shell', 'pm', 'grant'] for call in self.calls))
        selectors = [call[call.index('class') + 1].split('#')[0].split('.')[-1]
                     for call in self.calls if call[:3] == ['shell', 'am', 'instrument']]
        self.assertEqual(['ManualCalendarScreenTest', 'LauncherShortcutNavigationTest',
                          'LauncherShortcutNavigationTest', 'JournalHandoffTest'], selectors)

    def test_callback_process_recovery_uses_separate_driver_without_permissions(self):
        self.assertEqual(0, self.run_fixture())
        selector = ('com.markobl.calllogsync.slice.CallbackProcessRecoveryTest'
                    '#savedCallbackSurvivesProcessDeathWithoutRestoringDeleteApproval')
        selected = [(index, call) for index, call in enumerate(self.calls)
                    if call[:3] == ['shell', 'am', 'instrument'] and selector in call]
        self.assertEqual(1, len(selected))
        index, call = selected[0]
        self.assertEqual(device.TEST_PACKAGE + '/com.markobl.calllogsync.slice.ProcessRecoveryRunner',
                         call[-1])
        permission_state = {call[-1]: call[2] for call in self.calls[:index]
                            if call[:2] == ['shell', 'pm'] and call[2] in ('grant', 'revoke')
                            and call[3] == device.PACKAGE}
        for permission in ('READ_CALL_LOG', 'READ_CALENDAR', 'WRITE_CALENDAR', 'POST_NOTIFICATIONS'):
            self.assertEqual('revoke', permission_state['android.permission.' + permission])
        self.assertIn(['shell', 'pm', 'grant', device.PACKAGE, 'android.permission.POST_NOTIFICATIONS'],
                      self.calls[index + 1:])

    def test_journal_picker_restores_native_profile_after_failed_compact_case(self):
        self.display_override = '1200x2500'
        self.font_scale = 'null'
        self.fail_journal_picker = True
        self.assertEqual(1, self.run_fixture())
        german = next(index for index, args in enumerate(self.calls)
                      if any('CallJournalPanelTest#calendarPickerGermanRtlAtLargeText' in arg for arg in args))
        self.assertIn(['shell', 'cmd', 'locale', 'set-app-locales', device.PACKAGE,
                       '--locales', 'de-DE'], self.calls[:german])
        self.assertIn(['shell', 'settings', 'put', 'system', 'font_scale', '2.0'], self.calls[:german])
        self.assertIn(['shell', 'wm', 'size', '945x1890'], self.calls[:german])
        self.assertEqual('1200x2500', self.display_override)
        self.assertEqual('null', self.font_scale)
        self.assertEqual('', self.app_locales)

    def test_saved_filter_transfer_runs_each_native_case_without_provider_access(self):
        self.assertEqual(0, self.run_fixture())
        source = (Path(__file__).resolve().parents[1] / 'app/src/androidTest/kotlin'
                  / 'com/markobl/calllogsync/slice')
        expected = ['AnnotationPortabilityPickerTest#savedFilterPickerCancelAndRecreationPreserveSettings']
        for name in ('PortableSettingsRepositoryTest', 'PortableSettingsDocumentTest', 'PortableSettingsUiTest'):
            methods = re.findall(r'@Test\s+fun (\w+)\(', (source / (name + '.kt')).read_text())
            self.assertTrue(methods, name)
            expected.extend(name + '#' + method for method in methods)
        checked = []
        permissions = {}
        for call in self.calls:
            if call[:2] == ['shell', 'pm'] and call[2] in ('grant', 'revoke') and call[3] == device.PACKAGE:
                permissions[call[-1]] = call[2]
            if call[:3] != ['shell', 'am', 'instrument']:
                continue
            selector = call[call.index('class') + 1].removeprefix('com.markobl.calllogsync.slice.')
            if selector in expected:
                checked.append(selector)
                for name in ('READ_CALL_LOG', 'READ_CALENDAR', 'WRITE_CALENDAR', 'POST_NOTIFICATIONS'):
                    self.assertEqual('revoke', permissions.get('android.permission.' + name), selector)
        self.assertCountEqual(expected, checked)

    def test_picker_back_regression_runs_before_native_picker_without_provider_access(self):
        self.assertEqual(0, self.run_fixture())
        selectors = (
            'PickerBackCoordinatorTest#waitsForTheCapturedFocusedPickerOrReturnedRoute',
            'AnnotationPortabilityPickerTest#nativeImportAndExportPickerCancellationNeedsNoProviderPermissions',
        )
        indexes = []
        for selector in selectors:
            selected = [index for index, call in enumerate(self.calls)
                        if call[:3] == ['shell', 'am', 'instrument'] and selector in ' '.join(call)]
            self.assertEqual(1, len(selected))
            indexes.append(selected[0])
        self.assertLess(*indexes)
        for index in indexes:
            permissions = {call[-1]: call[2] for call in self.calls[:index]
                           if call[:2] == ['shell', 'pm'] and call[2] in ('grant', 'revoke')
                           and call[3] == device.PACKAGE}
            for name in ('READ_CALL_LOG', 'READ_CALENDAR', 'WRITE_CALENDAR'):
                self.assertEqual('revoke', permissions['android.permission.' + name])

    def test_recovery_suite_keeps_read_only_permission_boundary(self):
        self.assertEqual(0, self.run_fixture('recovery'))
        methods = [' '.join(c) for c in self.calls if c[:3] == ['shell', 'am', 'instrument']]
        self.assertIn('RecoveryCardsPanelTest#busyManagementAndPaginationActionsAreDisabled', methods[0])
        self.assertTrue(all('RecoveryUiTest#' in method for method in methods[1:]))
        self.assertTrue(any('renderedPendingRecoverySurvivesProcessDeathWithoutApproval' in method
                            and 'ProcessRecoveryRunner' in method for method in methods))
        self.assertTrue(any('renderedPendingRecoverySurvivesRecreationWithoutApproval' in method for method in methods))
        check_index = next(i for i,c in enumerate(self.calls) if 'renderedExistingCheckWithoutWriteAccess' in ' '.join(c))
        self.assertEqual(['shell', 'pm', 'revoke', device.PACKAGE, 'android.permission.WRITE_CALENDAR'], self.calls[check_index-1])
        self.assertEqual(['shell', 'pm', 'grant', device.PACKAGE, 'android.permission.WRITE_CALENDAR'], self.calls[check_index+1])
        receipt = json.loads((self.root / '.local/slice-evidence/parity-ui-recovery-receipt.json').read_text())
        self.assertEqual('recovery', receipt['suite'])
        self.assertTrue(receipt['fixture_cleanup_verified'])

    def test_timed_out_instrumentation_retains_partial_diagnostics(self):
        original = self.command
        def timeout(command, **kwargs):
            if 'renderedExplicitHistoryResumeCompletesPartialWork' in ' '.join(command):
                self.assertEqual(300, kwargs['timeout'])
                raise subprocess.TimeoutExpired(command, 300, output=b'partial native progress', stderr=b'diagnostic')
            return original(command, **kwargs)
        self.command = timeout
        self.assertEqual(1, self.run_fixture('imports'))
        receipt = json.loads((self.root / '.local/slice-evidence/parity-ui-imports-receipt.json').read_text())
        timed = [step for step in receipt['steps'] if step.get('timed_out')]
        self.assertEqual(1, len(timed))
        self.assertIn('partial native progress', timed[0]['output'])
        self.assertIn('diagnostic', timed[0]['output'])
        self.assertTrue(receipt['fixture_cleanup_verified'])
        self.assertTrue(receipt['packages_removed'])

    def test_unknown_suite_refused_before_tools(self):
        with patch.object(device.subprocess, 'run') as run:
            with self.assertRaisesRegex(ValueError, 'Unknown UI suite'):
                device.qualify('emulator-5582', 'arbitrary')
            run.assert_not_called()

    def test_success_retains_binary_screenshot_hash_before_uninstall(self):
        self.assertEqual(0, self.run_fixture())
        receipt = json.loads((self.root / '.local/slice-evidence/parity-ui-receipt.json').read_text())
        self.assertEqual(2, len(receipt['ui_files']))
        self.assertTrue(receipt['packages_removed'])
        pull = next(i for i, c in enumerate(self.calls) if c[0] == 'exec-out')
        uninstall = next(i for i, c in enumerate(self.calls) if c[0] == 'uninstall')
        self.assertLess(pull, uninstall)

    def test_missing_phone_service_refuses_fixture_installation(self):
        self.phone_available = False
        with self.assertRaisesRegex(RuntimeError, 'phone service'):
            self.run_fixture()
        self.assertFalse(any(args[0] == 'install' for args in self.calls))

    def test_track14_ui_guest_is_accepted_without_widening_other_harnesses(self):
        self.avd = TRACK14_UI_AVD
        self.assertEqual(0, self.run_fixture('imports'))
        self.assertTrue(any(c[0] == 'install' for c in self.calls))

    def test_installed_packages_are_compiled_before_instrumentation(self):
        self.assertEqual(0, self.run_fixture('imports'))
        compile_positions = [i for i, c in enumerate(self.calls) if c[:4] == ['shell', 'cmd', 'package', 'compile']]
        instrument_position = next(i for i, c in enumerate(self.calls) if c[:3] == ['shell', 'am', 'instrument'])
        self.assertEqual(2, len(compile_positions))
        self.assertLess(max(compile_positions), instrument_position)
