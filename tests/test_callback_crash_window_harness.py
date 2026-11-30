"""Fail closed at native crash-window boundaries without accessing any device."""
import contextlib
import hashlib
import io
import json
from pathlib import Path
import subprocess
import sys
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scripts'))
import qualify_callback_crash_windows as device


class SyntheticEmulator:
    """Model only the owned packages and protocol needed by the host safety gates."""
    def __init__(self, root):
        # The production ROOT is resolved; macOS temporary paths may include /var -> /private/var.
        root = root.resolve()
        self.root = root
        self.sdk = root / 'sdk'
        self.sources = {'synthetic-source': 'source-digest'}
        self.installed = set()
        self.commands = []
        self.files = {}
        self.pid = None
        self.next_pid = 100
        self.before_pid = None
        self.qemu, self.api, self.avd = '1', '37', device.ANDROID17_LOCAL_AVD
        self.checkpoint_overrides = {}
        self.result_overrides = {}
        self.missing_checkpoint = False
        self.crash_failure = False
        self.crash_exit = 0
        self.instrument_timeout = False
        self.install_timeout = False
        self.cleanup_failure = False
        self.permission = ''
        for relative in device.APKS:
            path = root / relative
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(relative.encode())
        self.build = {'exit_code': 0, 'inputs_unchanged': True, 'inputs': self.sources,
                      'artifacts': {path: hashlib.sha256((root / path).read_bytes()).hexdigest()
                                    for path in device.APKS}}
        self.write_build()

    def write_build(self):
        path = self.root / '.local/slice-evidence/build-receipt.json'
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(self.build))

    def apk_identity(self, command, **kwargs):
        package = device.TEST_PACKAGE if 'androidTest' in command[-1] else device.PACKAGE
        return f"package: name='{package}' versionCode='1'\n" + self.permission

    def run(self, command, **kwargs):
        assert command[1:3] == ['-s', 'emulator-5554']
        args = command[3:]
        self.commands.append(args)
        result = SimpleNamespace(returncode=0, stdout='', stderr='')
        if args[:2] == ['shell', 'getprop']:
            result.stdout = {'ro.kernel.qemu': self.qemu, 'ro.build.version.sdk': self.api,
                             'ro.build.fingerprint': 'synthetic/emulator/build',
                             'sys.boot_completed': '1'}[args[2]]
        elif args == ['emu', 'avd', 'name']:
            result.stdout = self.avd + '\nOK'
        elif args == ['shell', 'service', 'check', 'phone']:
            result.stdout = 'Service phone: found'
        elif args[:4] == ['shell', 'pm', 'list', 'packages']:
            result.stdout = 'package:' + args[4] if args[4] in self.installed else ''
        elif args[0] == 'install':
            self.installed.add(device.TEST_PACKAGE if 'androidTest' in args[1] else device.PACKAGE)
            if self.install_timeout:
                raise subprocess.TimeoutExpired(command, 60)
            result.stdout = 'Performing Streamed Install\nSuccess\n'
        elif args[0] == 'uninstall':
            if self.cleanup_failure:
                result.returncode = 1
            else:
                self.installed.discard(args[1])
                result.stdout = 'Success'
        elif args[:3] == ['shell', 'pm', 'grant']:
            assert args[3:] == [device.PACKAGE, 'android.permission.POST_NOTIFICATIONS']
        elif args[:3] == ['shell', 'am', 'start']:
            assert args[3:] == ['-W', '-n', device.ACTIVITY]
            if self.pid is None:
                self.next_pid += 1
                self.pid = self.next_pid
            result.stdout = 'Status: ok'
        elif args[:2] == ['shell', 'pidof']:
            result.stdout = str(self.pid)
        elif args[:2] == ['shell', 'test']:
            present = int(args[-1].removeprefix('/proc/')) == self.pid
            result.returncode = int(present if args[2] == '!' else not present)
        elif args[:3] == ['shell', 'am', 'instrument']:
            assert '--no-restart' in args
            if self.instrument_timeout:
                raise subprocess.TimeoutExpired(command, 120)
            values = {args[index + 1]: args[index + 2]
                      for index, value in enumerate(args) if value == '-e'}
            assert values['callbackCrashWindow'] == 'true'
            token, boundary = values['fixtureToken'], values['callbackCrashBoundary']
            method = values['class'].split('#')[1]
            result.stdout = (f'INSTRUMENTATION_STATUS: class={device.TEST_CLASS}\n'
                             f'INSTRUMENTATION_STATUS: test={method}\n')
            identity = device.callback_id(token)
            common = {'format_version': 1, 'fixture_token': token, 'boundary': boundary,
                      'callback_id': identity, 'pid': self.pid}
            if method == 'crashAtReminderBoundary':
                result.returncode = self.crash_exit
                if self.crash_failure:
                    result.stdout += 'INSTRUMENTATION_STATUS_CODE: -2\nFAILURES!!!'
                    return result
                self.before_pid, self.pid = self.pid, None
                data = dict(common, kind='callback-reminder-crash-checkpoint',
                            checkpoint='before_process_kill', process=device.PACKAGE,
                            generation=1, notified_generation=0, revision=1,
                            reminder_state='RETRY' if boundary == 'saved' else 'WAITING',
                            due_at_milliseconds=2_000_000_000_000, unfinished_recovery=1,
                            unfinished_work=0 if boundary == 'saved' else 1,
                            active_notification={'tag': 'calltrack.callback.' + identity, 'id': 1,
                                                 'post_time': 1_999_999_000_000}
                            if boundary == 'submitted' else None)
                data.update(self.checkpoint_overrides)
                if not self.missing_checkpoint:
                    self.files['no_backup/callback-crash-' + token + '.json'] = json.dumps(data)
                result.stdout += 'INSTRUMENTATION_RESULT: shortMsg=Process crashed.\nINSTRUMENTATION_CODE: 0'
            else:
                data = dict(common, kind='callback-reminder-crash-result', previous_pid=self.before_pid,
                            recovered=True, cleanup_verified=True, provider_permissions_denied=True,
                            notification_permission_granted=True, one_unfinished_work_after_reconcile=True,
                            marker_advanced_after_replay=True, repeat_delivery_ignored=True,
                            reconcile_preserved_active_notification=True if boundary == 'submitted' else None,
                            automatic_delivery_qualified=False, physical_notification_qualified=False)
                data.update(self.result_overrides)
                self.files['no_backup/callback-crash-' + token + '-result.json'] = json.dumps(data)
                result.stdout += 'OK (1 test)\nINSTRUMENTATION_CODE: -1'
        elif args[:3] == ['exec-out', 'run-as', device.PACKAGE]:
            result.stdout = self.files.get(args[-1], '')
            result.returncode = 0 if args[-1] in self.files else 1
        else:
            raise AssertionError('Unexpected command: ' + repr(args))
        return result

    def qualify(self):
        with patch.object(device, 'ROOT', self.root), patch.object(device, 'inputs', return_value=self.sources), \
                patch.object(device, 'verify_runtime', return_value={'version': '3.15.2', 'repository_local': True}), \
                patch.object(device.subprocess, 'check_output', side_effect=self.apk_identity), \
                patch.object(device.subprocess, 'run', side_effect=self.run), contextlib.redirect_stdout(io.StringIO()):
            return device.qualify('emulator-5554', self.sdk)

    def receipt(self):
        path = next((self.root / '.local/callback-crash-evidence').glob('*/receipt.json'))
        return json.loads(path.read_text())


class CrashWindowSafety(unittest.TestCase):
    def test_physical_serial_is_rejected_before_reading_build_or_running_adb(self):
        with patch.object(device, 'validated_build') as build, patch.object(device.subprocess, 'run') as run:
            with self.assertRaisesRegex(RuntimeError, 'physical-device'):
                device.qualify('real-device')
            build.assert_not_called()
            run.assert_not_called()

    def test_wrong_python_runtime_is_rejected_before_build_or_device_access(self):
        with patch.object(device, 'verify_runtime', side_effect=RuntimeError('runtime mismatch')), \
                patch.object(device, 'validated_build') as build, patch.object(device.subprocess, 'run') as run:
            with self.assertRaisesRegex(RuntimeError, 'runtime mismatch'):
                device.qualify('emulator-5554')
            build.assert_not_called()
            run.assert_not_called()

    def test_stale_failed_or_extra_artifact_build_never_reaches_device(self):
        for change in ('source', 'failed', 'extra-apk', 'changed-apk'):
            with self.subTest(change=change), tempfile.TemporaryDirectory() as directory:
                scenario = SyntheticEmulator(Path(directory))
                if change == 'source':
                    scenario.build['inputs'] = {'different-source': 'digest'}
                elif change == 'failed':
                    scenario.build['exit_code'] = 1
                elif change == 'extra-apk':
                    scenario.build['artifacts']['release.apk'] = 'unbound'
                else:
                    (scenario.root / device.APKS[0]).write_bytes(b'changed')
                scenario.write_build()
                with self.assertRaises(RuntimeError):
                    scenario.qualify()
                self.assertEqual([], scenario.commands)

    def test_unsafe_apk_permissions_never_reach_device(self):
        with tempfile.TemporaryDirectory() as directory:
            scenario = SyntheticEmulator(Path(directory))
            scenario.permission = "uses-permission: name='android.permission.CALL_PHONE'"
            with self.assertRaisesRegex(RuntimeError, 'permission outside'):
                scenario.qualify()
            self.assertEqual([], scenario.commands)

    def test_existing_packages_are_never_replaced_or_uninstalled(self):
        for package in (device.PACKAGE, device.TEST_PACKAGE):
            with self.subTest(package=package), tempfile.TemporaryDirectory() as directory:
                scenario = SyntheticEmulator(Path(directory))
                scenario.installed.add(package)
                self.assertEqual(1, scenario.qualify())
                self.assertEqual({package}, scenario.installed)
                self.assertFalse(any(args[0] in ('install', 'uninstall') for args in scenario.commands))
                self.assertIn('Refusing to replace', scenario.receipt()['error'])

    def test_wrong_avd_api_or_qemu_identity_never_mutates_device(self):
        for field, value in (('qemu', '0'), ('api', '36'), ('avd', 'someone-elses-emulator')):
            with self.subTest(field=field), tempfile.TemporaryDirectory() as directory:
                scenario = SyntheticEmulator(Path(directory))
                setattr(scenario, field, value)
                self.assertEqual(1, scenario.qualify())
                self.assertFalse(any(args[0] in ('install', 'uninstall') for args in scenario.commands))

    def test_missing_wrong_or_already_delivered_checkpoint_cannot_pass(self):
        for override in (None, {'fixture_token': 'wrong'}, {'boundary': 'submitted'}, {'pid': 999},
                         {'notified_generation': 1}, {'unfinished_work': 1}, {'pid': True},
                         {'reminder_state': 'WAITING'}, {'revision': 2}, {'generation': 2}):
            with self.subTest(override=override), tempfile.TemporaryDirectory() as directory:
                scenario = SyntheticEmulator(Path(directory))
                scenario.missing_checkpoint = override is None
                scenario.checkpoint_overrides = override or {}
                self.assertEqual(1, scenario.qualify())
                self.assertFalse(scenario.installed)
                self.assertNotIn('old_pid_gone', scenario.receipt()['cases'][0])

    def test_arbitrary_instrumentation_failure_or_timeout_is_not_intentional_death(self):
        for failure in ('crash_failure', 'instrument_timeout'):
            with self.subTest(failure=failure), tempfile.TemporaryDirectory() as directory:
                scenario = SyntheticEmulator(Path(directory))
                setattr(scenario, failure, True)
                scenario.crash_exit = 1
                self.assertEqual(1, scenario.qualify())
                self.assertFalse(scenario.installed)
                self.assertFalse(scenario.files)
                self.assertEqual('failed', scenario.receipt()['cases'][0]['result'])

    def test_nonzero_crash_requires_the_full_checkpoint_and_death_protocol(self):
        for missing in (False, True):
            with self.subTest(missing=missing), tempfile.TemporaryDirectory() as directory:
                scenario = SyntheticEmulator(Path(directory))
                scenario.crash_exit = 1
                scenario.missing_checkpoint = missing
                self.assertEqual(1 if missing else 0, scenario.qualify())
                self.assertFalse(scenario.installed)

    def test_uncertain_install_is_recorded_and_cleaned_without_touching_test_package(self):
        with tempfile.TemporaryDirectory() as directory:
            scenario = SyntheticEmulator(Path(directory))
            scenario.install_timeout = True
            self.assertEqual(1, scenario.qualify())
            receipt = scenario.receipt()
            self.assertEqual([device.PACKAGE], receipt['installed'])
            self.assertEqual({device.PACKAGE: True}, receipt['packages_removed'])
            self.assertFalse(scenario.installed)
            self.assertEqual([['uninstall', device.PACKAGE]],
                             [args for args in scenario.commands if args[0] == 'uninstall'])

    def test_wrong_result_or_unverified_uninstall_cannot_report_pass(self):
        for failure in ('provider', 'cleanup'):
            with self.subTest(failure=failure), tempfile.TemporaryDirectory() as directory:
                scenario = SyntheticEmulator(Path(directory))
                if failure == 'provider':
                    scenario.result_overrides['provider_permissions_denied'] = False
                else:
                    scenario.cleanup_failure = True
                self.assertEqual(1, scenario.qualify())
                self.assertEqual('failed', scenario.receipt()['result'])

    def test_complete_protocol_uses_three_fresh_tokens_and_both_phases_without_restart(self):
        with tempfile.TemporaryDirectory() as directory:
            scenario = SyntheticEmulator(Path(directory))
            self.assertEqual(0, scenario.qualify())
            receipt = scenario.receipt()
            self.assertEqual(list(device.BOUNDARIES), [case['boundary'] for case in receipt['cases']])
            self.assertEqual(3, len({case['fixture_token'] for case in receipt['cases']}))
            self.assertTrue(all(case['old_pid_gone'] and case['before_pid'] != case['after_pid']
                                for case in receipt['cases']))
            self.assertFalse(receipt['physical_notification_qualified'])
            self.assertFalse(receipt['automatic_delivery_qualified'])
            self.assertTrue(receipt['cleanup_verified'])
            self.assertEqual(hashlib.sha256(Path(device.__file__).read_bytes()).hexdigest(), receipt['script_sha256'])
            self.assertTrue(receipt['python_runtime']['repository_local'])
            self.assertFalse(scenario.installed)
            phases = [args for args in scenario.commands if args[:3] == ['shell', 'am', 'instrument']]
            self.assertEqual(6, len(phases))
            self.assertTrue(all('--no-restart' in args for args in phases))
            evidence = scenario.root / '.local/callback-crash-evidence' / receipt['run_token']
            for case in receipt['cases']:
                for kind in ('checkpoint', 'result'):
                    path = evidence / f"{case['boundary']}-{kind}.json"
                    self.assertEqual(hashlib.sha256(path.read_bytes()).hexdigest(), case[kind + '_sha256'])


if __name__ == '__main__':
    unittest.main()
