"""Lifecycle target/cleanup gates; fixture ADB responses are not native acceptance."""
import importlib.util
import itertools
import json
from datetime import datetime
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

SCRIPTS = Path(__file__).resolve().parents[1] / 'scripts'
sys.path.insert(0, str(SCRIPTS))
spec = importlib.util.spec_from_file_location('lifecycle', SCRIPTS / 'qualify_parity_lifecycle.py')
DEVICE = importlib.util.module_from_spec(spec)
spec.loader.exec_module(DEVICE)
ORIGINAL_BOOT = 'a1111111-1111-4111-8111-111111111111'
NEXT_BOOT = 'b2222222-2222-4222-8222-222222222222'
ORIGINAL_BOOT_UUID = DEVICE.uuid.UUID(ORIGINAL_BOOT)


class LifecycleSafety(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.receipt = self.root / '.local/slice-evidence/build-receipt.json'
        self.receipt.parent.mkdir(parents=True)
        artifacts = {}
        for name in ['app/build/outputs/apk/debug/app-debug.apk',
                     'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk']:
            path = self.root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(b'fixture')
            artifacts[name] = DEVICE.hashlib.sha256(b'fixture').hexdigest()
        self.build = dict(exit_code=0, inputs_unchanged=True, inputs={}, artifacts=artifacts)
        self.receipt.write_text(json.dumps(self.build))
        self.calls = []
        self.cleanup_fails = False
        self.phone_available = True
        self.avd = 'calltrack-parity-api36-20261020'
        self.compile_result = 'Success'

    def fake_run(self, command, **kwargs):
        args = command[3:]
        self.calls.append(args)
        exact = {
            ('shell', 'getprop', 'ro.kernel.qemu'): '1',
            ('emu', 'avd', 'name'): self.avd + '\nOK',
            ('shell', 'getprop', 'sys.boot_completed'): '1',
            ('shell', 'getprop', 'ro.build.version.sdk'): '37' if self.avd == 'calltrack-qualification-api37' else '36',
            ('shell', 'service', 'check', 'phone'): 'Service phone: found' if self.phone_available else 'Service phone: not found',
            ('shell', 'cmd', 'connectivity', 'airplane-mode'): 'disabled',
            ('shell', 'cmd', 'wifi', 'status'): 'Wifi is enabled',
            ('shell', 'settings', 'get', 'global', 'mobile_data'): '1',
            ('shell', 'settings', 'get', 'global', 'stay_on_while_plugged_in'): '1',
            ('shell', 'dumpsys', 'power'): 'mWakefulness=Awake',
            ('shell', 'dumpsys', 'deviceidle', 'get', 'deep'): 'ACTIVE',
            ('shell', 'dumpsys', 'battery'): 'AC powered: true\nUSB powered: false\nWireless powered: false\nDock powered: false',
        }
        output = exact.get(tuple(args), '')
        if args[0] in ('install', 'uninstall'): output = 'Success'
        if args[:4] == ['shell', 'cmd', 'package', 'compile']:
            output = self.compile_result
        if args[:3] == ['shell', 'am', 'instrument']:
            # Fail before power/network mutations to exercise cleanup regardless of test outcome.
            output = 'OK (1 test)' if 'cleanupFixture' in ' '.join(args) and not self.cleanup_fails else 'FAILURES'
        return subprocess.CompletedProcess(command, 0, output, '')

    def qualify(self):
        identities = ["package: name='" + p + "'" for p in (DEVICE.PACKAGE, DEVICE.TEST_PACKAGE)]
        with patch.object(DEVICE, 'ROOT', self.root), patch.object(DEVICE, 'inputs', return_value={}), patch.object(
            DEVICE.subprocess, 'check_output', side_effect=identities
        ), patch.object(DEVICE.subprocess, 'run', side_effect=self.fake_run):
            return DEVICE.qualify('emulator-5580')

    def test_physical_serial_refused_before_tools_or_files(self):
        with patch.object(DEVICE.subprocess, 'run') as run:
            with self.assertRaisesRegex(RuntimeError, 'physical-device'): DEVICE.qualify('physical')
            run.assert_not_called()

    def test_failed_build_never_contacts_adb(self):
        self.build['exit_code'] = 1
        self.receipt.write_text(json.dumps(self.build))
        with patch.object(DEVICE, 'ROOT', self.root), patch.object(DEVICE.subprocess, 'run') as run:
            with self.assertRaisesRegex(RuntimeError, 'Successful build'): DEVICE.qualify('emulator-5580')
            run.assert_not_called()

    def test_wrong_avd_never_installs_or_changes_environment(self):
        self.avd = 'unrelated'
        with self.assertRaisesRegex(RuntimeError, 'dedicated'): self.qualify()
        self.assertFalse(any(args[0] == 'install' or args[:3] == ['shell', 'settings', 'put'] for args in self.calls))

    def test_native_failure_requires_scoped_cleanup_before_uninstall(self):
        self.assertEqual(1, self.qualify())
        cleanup = next(i for i, args in enumerate(self.calls) if 'cleanupFixture' in ' '.join(args))
        uninstall = next(i for i, args in enumerate(self.calls) if args[0] == 'uninstall')
        self.assertLess(cleanup, uninstall)
        receipt = json.loads((self.root / '.local/slice-evidence/parity-lifecycle-receipt.json').read_text())
        self.assertTrue(receipt['fixture_cleanup_verified'])
        self.assertTrue(receipt['emulator_restored']['verified'])

    def test_unverified_cleanup_preserves_instrumentation(self):
        self.cleanup_fails = True
        self.assertEqual(1, self.qualify())
        self.assertFalse(any(args[0] == 'uninstall' for args in self.calls))

    def test_api37_precompiles_both_packages_before_grants_or_tests(self):
        self.avd = 'calltrack-qualification-api37'
        self.assertEqual(1, self.qualify())  # First synthetic test deliberately fails.
        compile_cmd = ['shell', 'cmd', 'package', 'compile', '-m', 'speed']
        steps = [i for i, args in enumerate(self.calls) if args[:4] == compile_cmd[:4]]
        self.assertEqual([compile_cmd + [p] for p in (DEVICE.PACKAGE, DEVICE.TEST_PACKAGE)],
                         [self.calls[i] for i in steps])
        self.assertLess(max(i for i, a in enumerate(self.calls) if a[0] == 'install'), steps[0])
        self.assertLess(steps[-1], min(i for i, a in enumerate(self.calls)
                                      if a[:3] in (['shell', 'pm', 'grant'], ['shell', 'am', 'instrument'])))

    def test_compile_failure_stops_before_permissions_and_removes_both_packages(self):
        self.avd = 'calltrack-qualification-api37'
        self.compile_result = 'Failure'
        self.assertEqual(1, self.qualify())
        self.assertFalse(any(a[:3] in (['shell', 'pm', 'grant'], ['shell', 'am', 'instrument'])
                             for a in self.calls))
        self.assertEqual([DEVICE.TEST_PACKAGE, DEVICE.PACKAGE],
                         [a[1] for a in self.calls if a[0] == 'uninstall'])
        result = json.loads(self.receipt.with_name('parity-lifecycle-receipt.json').read_text())
        self.assertTrue(result['packages_removed'])
        self.assertIn('compilation', result['error'])

    def test_restore_failure_is_retained_as_a_failed_result(self):
        with patch.object(DEVICE.EmulatorEnvironment, 'restore', return_value={'verified': False}) as restore:
            self.assertEqual(1, self.qualify())
            restore.assert_called_once()
        receipt = json.loads((self.root / '.local/slice-evidence/parity-lifecycle-receipt.json').read_text())
        self.assertFalse(receipt['emulator_restored']['verified'])
        self.assertEqual('failed', receipt['result'])

    def test_missing_phone_service_refuses_fixture_installation(self):
        self.phone_available = False
        with self.assertRaisesRegex(RuntimeError, 'phone service'):
            self.qualify()
        self.assertFalse(any(args[0] == 'install' for args in self.calls))

    def test_only_exact_post_boot_provider_absence_can_wait(self):
        missing = ('Error while accessing provider:com.android.calendar\n'
                   'java.lang.IllegalStateException: Could not find provider: com.android.calendar\n'
                   '    at android.content.ContentResolver.query(ContentResolver.java:1)')
        with self.assertRaisesRegex(RuntimeError, 'Scoped calendar read failed'):
            DEVICE.calendar_row_count(missing)
        self.assertIsNone(DEVICE.calendar_row_count(missing, allow_boot_delay=True))
        self.assertIsNone(DEVICE.calendar_row_count('', missing, allow_boot_delay=True))
        with self.assertRaisesRegex(RuntimeError, 'Scoped calendar read failed'):
            DEVICE.calendar_row_count('Error while accessing provider: other', allow_boot_delay=True)
        with self.assertRaisesRegex(RuntimeError, 'Scoped calendar read failed'):
            DEVICE.calendar_row_count('Row: 0 _id=1', 'unexpected stderr', allow_boot_delay=True)
        with self.assertRaisesRegex(RuntimeError, 'Scoped calendar read failed'):
            DEVICE.calendar_row_count('', 'Row: 0 _id=1', allow_boot_delay=True)
        with self.assertRaisesRegex(RuntimeError, 'Scoped calendar read failed'):
            DEVICE.calendar_row_count('Row: 0 _id=1\nError while accessing provider:com.android.calendar',
                                      allow_boot_delay=True)
        self.assertEqual(0, DEVICE.calendar_row_count('No result found.', allow_boot_delay=True))
        self.assertEqual(2, DEVICE.calendar_row_count('Row: 0 _id=1\nRow: 1 _id=2', allow_boot_delay=True))

    def test_post_boot_stderr_waits_then_observes_source_bound_completion(self):
        missing = ('Error while accessing provider:com.android.calendar\n'
                   'java.lang.IllegalStateException: Could not find provider: com.android.calendar\n')
        responses = iter([('', missing), ('Row: 0 _id=1\n', '')])
        requests = []

        def read_count(allow_boot_delay):
            requests.append(allow_boot_delay)
            stdout, stderr = next(responses)
            return DEVICE.calendar_row_count(stdout, stderr, allow_boot_delay)

        status = {'automaticEnabled': True, 'automaticGeneration': 1,
                  'automaticStatusGeneration': 1, 'automaticStatusCode': 'COMPLETE',
                  'automaticStatusAt': 1000}
        with patch.object(DEVICE.time, 'monotonic', side_effect=itertools.count()), patch.object(DEVICE.time, 'sleep'):
            DEVICE.observe_completion(read_count, lambda: status, 1, 1000, 10, allow_boot_delay=True)
        self.assertEqual([True, True], requests)

    def test_post_boot_provider_wait_expires_and_never_accepts_late_status(self):
        with patch.object(DEVICE.time, 'monotonic', side_effect=itertools.count()), patch.object(DEVICE.time, 'sleep'):
            with self.assertRaisesRegex(RuntimeError, 'observation window'):
                DEVICE.observe_completion(lambda allow: None, lambda: self.fail('status read'),
                                          1, 1000, 3, allow_boot_delay=True)
        status = {'automaticEnabled': True, 'automaticGeneration': 1,
                  'automaticStatusGeneration': 1, 'automaticStatusCode': 'COMPLETE',
                  'automaticStatusAt': 1000}
        with patch.object(DEVICE.time, 'monotonic', side_effect=[0, 1, 2, 11, 12]), patch.object(DEVICE.time, 'sleep'):
            with self.assertRaisesRegex(RuntimeError, 'observation window'):
                DEVICE.observe_completion(lambda allow: 1, lambda: status, 1, 1000, 10)

    def test_provider_disappearance_after_a_valid_post_boot_read_is_an_error(self):
        responses = iter([None, 0, None])
        with patch.object(DEVICE.time, 'monotonic', side_effect=itertools.count()), patch.object(DEVICE.time, 'sleep'):
            with self.assertRaisesRegex(RuntimeError, 'Scoped calendar read failed'):
                DEVICE.observe_completion(lambda allow: next(responses), lambda: self.fail('status read'),
                                          1, 1000, 20, allow_boot_delay=True)

    def test_reboot_read_timeouts_are_counted_and_recover_within_budget(self):
        now = [0.0]
        receipt, limits = {'fixture_token': 'fixture-a'}, []
        responses = iter(['timeout', '1', 'timeout', '1', NEXT_BOOT])

        def command(*args, timeout):
            limits.append((args, timeout))
            result = next(responses)
            if result == 'timeout':
                now[0] += 4
                raise subprocess.TimeoutExpired(args, timeout, output='fixture-private-output')
            return result

        def sleep(seconds): now[0] += seconds

        with patch.object(DEVICE.time, 'monotonic', side_effect=lambda: now[0]), patch.object(
            DEVICE.time, 'sleep', side_effect=sleep
        ):
            DEVICE.observe_reboot(command, ORIGINAL_BOOT_UUID, receipt, timeout=20)
        self.assertEqual([20, 14, 14, 8, 8], [limit for _, limit in limits])
        self.assertEqual({'boot_completed': 1, 'boot_id': 1}, receipt['reboot_observation_timeouts'])
        self.assertNotIn('fixture-private-output', json.dumps(receipt))
        self.assertEqual(12, now[0])

    def test_reboot_poll_deadline_rejects_timeout_and_late_success(self):
        for late_success in (False, True):
            with self.subTest(late_success=late_success):
                now, receipt, calls, sleeps = [0.0], {}, [], []

                def command(*args, timeout):
                    calls.append((args, timeout))
                    if late_success and args[-1] == 'sys.boot_completed':
                        return '1'
                    now[0] += timeout
                    if late_success:
                        return NEXT_BOOT
                    raise subprocess.TimeoutExpired(args, timeout, output='fixture-private-output')

                with patch.object(DEVICE.time, 'monotonic', side_effect=lambda: now[0]), patch.object(
                    DEVICE.time, 'sleep', side_effect=sleeps.append
                ):
                    with self.assertRaisesRegex(RuntimeError, 'Reboot completion not verified'):
                        DEVICE.observe_reboot(command, ORIGINAL_BOOT_UUID, receipt, timeout=5)
                self.assertEqual(5, now[0])
                self.assertEqual([], sleeps)
                self.assertTrue(all(limit == 5 for _, limit in calls))
                self.assertEqual(0 if late_success else 1, receipt['reboot_observation_timeouts']['boot_completed'])
                self.assertNotIn('fixture-private-output', json.dumps(receipt))

    def test_reboot_poll_caps_each_read_and_sleep_to_remaining_budget(self):
        now, receipt, limits, sleeps = [0.0], {}, [], []

        def command(*args, timeout):
            limits.append(timeout)
            if len(limits) == 1:
                now[0] += 44
            return '0'

        def sleep(seconds):
            sleeps.append(seconds)
            now[0] += seconds

        with patch.object(DEVICE.time, 'monotonic', side_effect=lambda: now[0]), patch.object(
            DEVICE.time, 'sleep', side_effect=sleep
        ):
            with self.assertRaisesRegex(RuntimeError, 'Reboot completion not verified'):
                DEVICE.observe_reboot(command, ORIGINAL_BOOT_UUID, receipt, timeout=46.5)
        self.assertEqual([45, 0.5], limits)
        self.assertEqual([2, 0.5], sleeps)
        self.assertEqual(46.5, now[0])

    def test_reboot_poll_rejects_empty_unchanged_or_malformed_boot_id(self):
        now, receipt, seen = [0.0], {}, []
        boot_ids = iter(['', ORIGINAL_BOOT, 'fixture-private-invalid-boot-id'])

        def command(*args, timeout):
            if args[-1] == 'sys.boot_completed':
                return '1'
            value = next(boot_ids)
            seen.append(value)
            return value

        def sleep(seconds): now[0] += seconds

        with patch.object(DEVICE.time, 'monotonic', side_effect=lambda: now[0]), patch.object(
            DEVICE.time, 'sleep', side_effect=sleep
        ):
            with self.assertRaisesRegex(RuntimeError, 'Reboot completion not verified'):
                DEVICE.observe_reboot(command, ORIGINAL_BOOT_UUID, receipt, timeout=6)
        self.assertEqual(['', ORIGINAL_BOOT, 'fixture-private-invalid-boot-id'], seen)
        self.assertEqual({'boot_completed': 0, 'boot_id': 0}, receipt['reboot_observation_timeouts'])
        self.assertNotIn('fixture-private-invalid-boot-id', json.dumps(receipt))

    def test_canonical_boot_id_requires_canonical_uuid_text(self):
        self.assertEqual(ORIGINAL_BOOT_UUID, DEVICE.canonical_boot_id(ORIGINAL_BOOT))
        for invalid in ('', None, 'not-a-uuid', ' ' + ORIGINAL_BOOT + ' ', ORIGINAL_BOOT.replace('-', ''),
                        '{' + ORIGINAL_BOOT + '}', ORIGINAL_BOOT.upper()):
            with self.subTest(invalid=invalid):
                self.assertIsNone(DEVICE.canonical_boot_id(invalid))

    def test_boot_identity_fingerprint_is_fixture_scoped(self):
        first = DEVICE.boot_id_fingerprint('fixture-a', ORIGINAL_BOOT_UUID)
        self.assertNotEqual(first, DEVICE.boot_id_fingerprint('fixture-b', ORIGINAL_BOOT_UUID))
        self.assertNotEqual(first, DEVICE.boot_id_fingerprint('fixture-a', DEVICE.uuid.UUID(NEXT_BOOT)))

    def fake_adb_reboot(self, original_boot=ORIGINAL_BOOT, original_error=False, unavailable=False,
                        held_exit=None):
        self.avd = 'calltrack-qualification-api37'
        state = {'booted': False, 'running': False, 'held': False, 'terminated': False,
                 'pre_queries': 0, 'post_queries': 0, 'boot_timeout': False, 'id_timeout': False,
                 'boot_error': False, 'id_error': False, 'invalid_id': False, 'restore_attempts': 0}
        original = self.fake_run
        status_bytes = (b'\x1a\x04\x08\x01\x10\x01'
                        b'\x22\x0f\x08\x01\x10\xd0\x0f\x22\x08COMPLETE')
        missing = ('Error while accessing provider:com.android.calendar\n'
                   'java.lang.IllegalStateException: Could not find provider: com.android.calendar\n')

        class Environment:
            def __init__(self, command, sdk): self.command = command
            def snapshot(self): return {}
            def reboot(self): self.command('reboot')
            def restore(self):
                state['restore_attempts'] += 1
                if unavailable and state['booted']:
                    try:
                        self.command('shell', 'dumpsys', 'deviceidle', 'unforce')
                    except (RuntimeError, subprocess.TimeoutExpired):
                        return {'verified': False}
                return {'verified': True}

        class Held:
            returncode = -9
            polls = 0

            def poll(self):
                self.polls += 1
                if held_exit == 'early' or (held_exit == 'before-stop' and self.polls >= 2):
                    self.returncode = 1
                    state['running'] = False
                    return 1
                return -9 if state['terminated'] else None

            def communicate(self, timeout):
                if held_exit:
                    return ('INSTRUMENTATION_RESULT: shortMsg=Process crashed.\n', None)
                return ('INSTRUMENTATION_STATUS: expectedEvents=2\n', None)

        def popen(*args, **kwargs):
            state['held'] = True
            return Held()

        def run(command, **kwargs):
            args = command[3:]
            output, stderr = '', ''
            if state['booted']:
                if unavailable:
                    self.calls.append(args)
                    raise subprocess.TimeoutExpired(command, kwargs['timeout'], output='fixture-private-output')
                for target, prefix in ((list(DEVICE.BOOT_COMPLETED_READ), 'boot'),
                                       (list(DEVICE.BOOT_ID_READ), 'id')):
                    if args == target:
                        if not state[prefix + '_error']:
                            state[prefix + '_error'] = True
                            self.calls.append(args)
                            return subprocess.CompletedProcess(command, 1, 'fixture-private-stdout',
                                                               'device offline fixture-private-stderr')
                        if not state[prefix + '_timeout']:
                            state[prefix + '_timeout'] = True
                            self.calls.append(args)
                            raise subprocess.TimeoutExpired(command, kwargs['timeout'], output='fixture-private-output')
                if args == list(DEVICE.BOOT_ID_READ) and not state['invalid_id']:
                    state['invalid_id'] = True
                    self.calls.append(args)
                    return subprocess.CompletedProcess(command, 0, 'fixture-private-invalid-boot-id', '')
            elif args == list(DEVICE.BOOT_ID_READ) and original_error:
                self.calls.append(args)
                return subprocess.CompletedProcess(command, 1, 'fixture-private-stdout', 'fixture-private-stderr')
            if args == list(DEVICE.SETTINGS_READ):
                self.calls.append(args)
                return subprocess.CompletedProcess(command, 0, status_bytes, b'')
            if args[:3] == ['shell', 'am', 'instrument']:
                method = ' '.join(args)
                if 'prepareReopenFixtureWithoutScheduledWork' in method:
                    output = ('INSTRUMENTATION_STATUS: fixtureCalendar=17\n'
                              'INSTRUMENTATION_STATUS: expectedEvents=1\n'
                              'INSTRUMENTATION_STATUS: fixtureSourceAt=1000\nOK (1 test)')
                elif 'prepareNextCallWithoutWake' in method:
                    output = 'INSTRUMENTATION_STATUS: expectedEvents=3\nOK (1 test)'
                elif state['booted'] and 'verifyExpectedDeliveryAndReceipt' in method:
                    output = 'FAILURES'  # Stop immediately after passive post-boot observation.
                else:
                    output = 'OK (1 test)'
            elif args[:3] == ['shell', 'content', 'query']:
                if state['booted']:
                    state['post_queries'] += 1
                    if state['post_queries'] == 1:
                        stderr = missing
                    else:
                        output = '\n'.join(f'Row: {i} _id={i + 1}' for i in range(3))
                else:
                    state['pre_queries'] += 1
                    count = 1 if state['pre_queries'] == 1 else 2
                    output = '\n'.join(f'Row: {i} _id={i + 1}' for i in range(count))
            elif args[:3] == ['shell', 'am', 'start']:
                state['running'] = True
                output = 'Status: ok'
            elif args[:3] == ['shell', 'am', 'force-stop']:
                state['running'] = False
                if state['held']: state['terminated'] = True
            elif args[:2] == ['shell', 'ps']:
                output = DEVICE.PACKAGE if state['running'] else ''
            elif args == ['reboot']:
                state['booted'] = True
                state['running'] = False
            elif args == list(DEVICE.BOOT_COMPLETED_READ):
                output, stderr = '1', 'fixture-private-success-stderr'
            elif args == list(DEVICE.BOOT_ID_READ):
                output, stderr = (NEXT_BOOT if state['booted'] else original_boot) + '\r\n', 'fixture-private-success-stderr'
            elif args == ['shell', 'getprop', 'ro.build.version.sdk']:
                output = '37'
            elif args == ['shell', 'getprop', 'ro.build.version.release']:
                output = '17'
            else:
                return original(command, **kwargs)
            self.calls.append(args)
            return subprocess.CompletedProcess(command, 0, output, stderr)

        with patch.object(self, 'fake_run', side_effect=run), patch.object(
            DEVICE, 'EmulatorEnvironment', Environment
        ), patch.object(DEVICE.subprocess, 'Popen', side_effect=popen), patch.object(
            DEVICE.time, 'monotonic', side_effect=itertools.count()
        ), patch.object(DEVICE.time, 'sleep'):
            self.assertEqual(1, self.qualify())
        receipt = json.loads((self.root / '.local/slice-evidence/parity-lifecycle-receipt.json').read_text())
        return receipt, state

    def test_early_held_instrumentation_exit_retains_failed_output_and_cleanup(self):
        for held_exit in ('early', 'before-stop'):
            with self.subTest(held_exit=held_exit):
                self.calls.clear()
                receipt, state = self.fake_adb_reboot(held_exit=held_exit)
                self.assertFalse(state['terminated'])
                self.assertFalse(state['booted'])
                self.assertEqual('failed', receipt['result'])
                self.assertEqual('Held insertion exited before host termination', receipt['error'])
                self.assertNotIn('held_process_termination_verified', receipt)
                held_steps = [step for step in receipt['steps']
                              if 'insertAndWaitBeforeReturningProviderId' in ' '.join(step['args'])]
                self.assertEqual(1, len(held_steps))
                self.assertFalse(held_steps[0]['expected_process_termination'])
                self.assertEqual(1, held_steps[0]['exit_code'])
                self.assertIn('Process crashed', held_steps[0]['output'])
                self.assertTrue(receipt['fixture_cleanup_verified'])
                self.assertTrue(receipt['packages_removed'])

    def test_fake_adb_reboot_waits_for_stderr_provider_error_without_new_mutation(self):
        receipt, state = self.fake_adb_reboot()
        self.assertTrue(receipt['held_process_termination_verified'])
        self.assertTrue(receipt['reboot_verified'])
        before_hash = DEVICE.hashlib.sha256((receipt['fixture_token'] + ':' + ORIGINAL_BOOT).encode('ascii')).hexdigest()
        after_hash = DEVICE.hashlib.sha256((receipt['fixture_token'] + ':' + NEXT_BOOT).encode('ascii')).hexdigest()
        self.assertEqual(before_hash, receipt['boot_id_before_sha256'])
        self.assertEqual(after_hash, receipt['boot_id_after_sha256'])
        self.assertNotEqual(before_hash, after_hash)
        self.assertNotIn(ORIGINAL_BOOT, json.dumps(receipt))
        self.assertNotIn(NEXT_BOOT, json.dumps(receipt))
        self.assertEqual({'boot_completed': 1, 'boot_id': 1}, receipt['reboot_observation_timeouts'])
        self.assertNotIn('fixture-private-', json.dumps(receipt))
        self.assertTrue(all(state[key] for key in ('boot_error', 'id_error', 'boot_timeout', 'id_timeout', 'invalid_id')))
        boot_steps = [s for s in receipt['steps'] if s['args'] in
                      (list(DEVICE.BOOT_COMPLETED_READ), list(DEVICE.BOOT_ID_READ))]
        self.assertEqual(2, sum(s['output'] == 'device-offline' for s in boot_steps))
        self.assertIn('boot-complete', [s['output'] for s in boot_steps])
        self.assertIn('boot-id-invalid', [s['output'] for s in boot_steps])
        self.assertIn('boot-id-valid', [s['output'] for s in boot_steps])
        self.assertEqual(1, self.calls.count(['reboot']))
        self.assertEqual(1, receipt['calendar_provider_boot_waits'])
        self.assertEqual('Native acceptance failed: verifyExpectedDeliveryAndReceipt', receipt['error'])
        reboot = self.calls.index(['reboot'])
        verify = next(i for i, args in enumerate(self.calls[reboot + 1:], reboot + 1)
                      if 'verifyExpectedDeliveryAndReceipt' in ' '.join(args))
        between = self.calls[reboot + 1:verify]
        self.assertEqual(2, sum(args[:3] == ['shell', 'content', 'query'] for args in between))
        self.assertFalse(any(args[:3] in (['shell', 'am', 'start'], ['shell', 'am', 'instrument'],
                                          ['shell', 'am', 'force-stop']) for args in between))
        self.assertTrue(receipt['fixture_cleanup_verified'])
        self.assertTrue(receipt['packages_removed'])

    def test_fake_adb_rejects_malformed_original_id_before_reboot(self):
        for original_boot, original_error in (('fixture-private-invalid-original', False),
                                               (' ' + ORIGINAL_BOOT + ' ', False), (ORIGINAL_BOOT, True)):
            with self.subTest(original_boot=original_boot, original_error=original_error):
                self.calls.clear()
                receipt, state = self.fake_adb_reboot(original_boot, original_error)
                self.assertFalse(state['booted'])
                self.assertNotIn(['reboot'], self.calls)
                self.assertEqual('failed', receipt['result'])
                self.assertNotIn('boot_id_before_sha256', receipt)
                self.assertNotIn('reboot_verified', receipt)
                self.assertNotIn('fixture-private-', json.dumps(receipt))
                self.assertNotIn(ORIGINAL_BOOT, json.dumps(receipt))
                boot_step = next(s for s in receipt['steps'] if s['args'] == list(DEVICE.BOOT_ID_READ))
                self.assertEqual('read-error' if original_error else 'boot-id-invalid', boot_step['output'])
                self.assertTrue(receipt['fixture_cleanup_verified'])
                self.assertTrue(receipt['packages_removed'])

    def test_fake_adb_reboot_deadline_keeps_cleanup_on_unavailable_guest(self):
        receipt, state = self.fake_adb_reboot(unavailable=True)
        self.assertEqual('failed', receipt['result'])
        self.assertEqual('Reboot completion not verified', receipt['error'])
        self.assertEqual(1, self.calls.count(['reboot']))
        self.assertEqual(1, state['restore_attempts'])
        self.assertIn(['shell', 'dumpsys', 'deviceidle', 'unforce'], self.calls)
        self.assertIn(['shell', 'pm', 'grant', DEVICE.PACKAGE, 'android.permission.READ_CALENDAR'], self.calls)
        self.assertGreater(receipt['reboot_observation_timeouts']['boot_completed'], 0)
        self.assertIn('boot_id_before_sha256', receipt)
        self.assertNotIn('boot_id_after_sha256', receipt)
        self.assertNotIn('reboot_verified', receipt)
        self.assertFalse(receipt['emulator_restored']['verified'])
        self.assertFalse(receipt['fixture_cleanup_verified'])
        self.assertFalse(receipt['packages_removed'])
        self.assertFalse(any(args[0] == 'uninstall' for args in self.calls))
        self.assertNotIn('fixture-private-', json.dumps(receipt))

    def test_crashed_instrumentation_records_only_categories_and_still_cleans_up(self):
        original = self.fake_run

        def run(command, **kwargs):
            args = command[3:]
            if args[:3] == ['shell', 'am', 'instrument'] and 'prepareReopenFixtureWithoutScheduledWork' in ' '.join(args):
                self.calls.append(args)
                return subprocess.CompletedProcess(command, 0,
                    'OK (1 test)\nINSTRUMENTATION_RESULT: shortMsg=Process crashed.\n'
                    'INSTRUMENTATION_CODE: 0', '')
            if args == ['logcat', '-d', '-v', 'threadtime', '-t', '1000']:
                self.calls.append(args)
                stamp = datetime(2000, 1, 1).strftime('%m-%d %H:%M:%S.%f')[:-3]
                return subprocess.CompletedProcess(command, 0,
                    'E AndroidRuntime: FATAL EXCEPTION: main\n'
                    'E AndroidRuntime: Process: org.calltrack.community.dev.test, PID: 4321\n'
                    'E AndroidRuntime: java.fixture_private_tokenError: fixture-private-token\n'
                    f"{stamp} 1 2 I lowmemorykiller: Kill 'org.calltrack.community.dev.test' (42)\n"
                    f"{stamp} 1 2 I lowmemorykiller: Kill 'org.calltrack.community.dev' (43)\n", '')
            return original(command, **kwargs)

        with patch.object(self, 'fake_run', side_effect=run):
            self.assertEqual(1, self.qualify())
        receipt = json.loads((self.root / '.local/slice-evidence/parity-lifecycle-receipt.json').read_text())
        self.assertIn('runtime-test-process-died=true', receipt['runtime_failure_summary'])
        self.assertIn('runtime-exception-present=true', receipt['runtime_failure_summary'])
        self.assertIn('runtime-low-memory-kill-test=true', receipt['runtime_failure_summary'])
        self.assertIn('runtime-low-memory-kill-app=true', receipt['runtime_failure_summary'])
        self.assertNotIn('fixture-private-token', json.dumps(receipt))
        self.assertNotIn('fixture_private_token', json.dumps(receipt))
        self.assertEqual('Native acceptance failed: prepareReopenFixtureWithoutScheduledWork', receipt['error'])
        self.assertTrue(receipt['fixture_cleanup_verified'])
        self.assertTrue(receipt['packages_removed'])
        self.assertEqual(1, sum('prepareReopenFixtureWithoutScheduledWork' in ' '.join(args)
                                for args in self.calls))

    def test_unavailable_crash_diagnostics_preserve_failure_and_cleanup(self):
        original = self.fake_run

        def run(command, **kwargs):
            args = command[3:]
            if args[:3] == ['shell', 'am', 'instrument'] and 'prepareReopenFixtureWithoutScheduledWork' in ' '.join(args):
                self.calls.append(args)
                return subprocess.CompletedProcess(command, 0,
                    'INSTRUMENTATION_RESULT: shortMsg=Process crashed.\nINSTRUMENTATION_CODE: 0', '')
            if args[:2] == ['logcat', '-d']:
                raise subprocess.TimeoutExpired(command, 45, output='fixture-private-token')
            return original(command, **kwargs)

        with patch.object(self, 'fake_run', side_effect=run):
            self.assertEqual(1, self.qualify())
        receipt = json.loads((self.root / '.local/slice-evidence/parity-lifecycle-receipt.json').read_text())
        self.assertEqual('crash-log-unavailable', receipt['runtime_failure_summary'])
        self.assertEqual('failed', receipt['result'])
        self.assertTrue(receipt['fixture_cleanup_verified'])
        self.assertTrue(receipt['packages_removed'])
        self.assertNotIn('fixture-private-token', json.dumps(receipt))

    def observe_datastore_completion(self, encoded=None, read_exit=0, read_stderr=b'', event_rows=1):
        # Current-schema bytes, including fields that must never enter the receipt.
        self.avd = 'calltrack-qualification-api37'
        namespace = b'fixture-private-namespace'
        token = b'fixture-private-token'
        def field(tag, value):
            return bytes((tag, len(value))) + value
        if encoded is None:
            encoded = (field(0x12, namespace) + b'\x1a\x04\x08\x01\x10\x01'
                       + field(0x22, b'\x08\x01\x10\xd0\x0f\x22\x08COMPLETE'
                               + field(0x1a, token)))
        settings_read = ['exec-out', 'run-as', DEVICE.PACKAGE, 'cat',
                         'files/datastore/calltrack_settings.pb']
        original = self.fake_run

        def run(command, **kwargs):
            args = command[3:]
            if args[:2] == ['shell', 'getprop'] and args[-1] in (
                'ro.build.version.sdk', 'ro.build.version.release'
            ):
                self.calls.append(args)
                return subprocess.CompletedProcess(
                    command, 0, '37' if args[-1].endswith('sdk') else '17', '')
            if args == settings_read:
                self.calls.append(args)
                self.assertFalse(kwargs['text'], 'Proto DataStore must be read as bytes')
                return subprocess.CompletedProcess(command, read_exit, encoded, read_stderr)
            if args[:3] == ['shell', 'am', 'instrument'] and 'prepareReopenFixtureWithoutScheduledWork' in ' '.join(args):
                self.calls.append(args)
                return subprocess.CompletedProcess(command, 0,
                    'INSTRUMENTATION_STATUS: fixtureCalendar=17\n'
                    'INSTRUMENTATION_STATUS: expectedEvents=1\n'
                    'INSTRUMENTATION_STATUS: fixtureSourceAt=1000\nOK (1 test)', '')
            if args[:3] == ['shell', 'am', 'start']:
                self.calls.append(args)
                return subprocess.CompletedProcess(command, 0, 'Status: ok', '')
            if args[:3] == ['shell', 'content', 'query']:
                self.calls.append(args)
                output = '\n'.join(f'Row: {i} _id={11 + i}' for i in range(event_rows))
                return subprocess.CompletedProcess(command, 0, output, '')
            # The next native verifier deliberately fails; this host test qualifies only
            # passive observation, never actual delivery or process/reboot recovery.
            return original(command, **kwargs)

        ticks = itertools.count()
        with patch.object(self, 'fake_run', side_effect=run), patch.object(
            DEVICE.time, 'monotonic', side_effect=lambda: next(ticks)
        ), patch.object(DEVICE.time, 'sleep'):
            self.assertEqual(1, self.qualify())
        receipt = json.loads((self.root / '.local/slice-evidence/parity-lifecycle-receipt.json').read_text())
        self.assertFalse(any('shared_prefs/slice.xml' in args for args in self.calls))
        published = json.dumps(receipt)
        self.assertNotIn(namespace.decode(), published)
        self.assertNotIn(token.decode(), published)
        return receipt, settings_read

    def test_datastore_completion_is_observed_before_verification_instrumentation(self):
        receipt, settings_read = self.observe_datastore_completion()
        self.assertEqual('Native acceptance failed: verifyExpectedDeliveryAndReceipt', receipt['error'])
        observed = self.calls.index(settings_read)
        verified = next(i for i, args in enumerate(self.calls)
                        if 'verifyExpectedDeliveryAndReceipt' in ' '.join(args))
        self.assertLess(observed, verified)

    def test_failed_or_malformed_reads_never_publish_bytes_or_reach_verifier(self):
        private = b'fixture-private-token'
        for read_exit in (0, 1):
            with self.subTest(read_exit=read_exit):
                self.calls.clear()
                receipt, _ = self.observe_datastore_completion(
                    encoded=b'\x00' + private, read_exit=read_exit, read_stderr=private)
                self.assertEqual('Verified event/status did not appear within the observation window',
                                 receipt['error'])
                self.assertFalse(any('verifyExpectedDeliveryAndReceipt' in ' '.join(args)
                                     for args in self.calls))
                self.assertTrue(receipt['fixture_cleanup_verified'])
                self.assertTrue(receipt['packages_removed'])
                self.assertNotIn(private.decode(), json.dumps(receipt))

    def test_duplicate_effect_still_fails_before_verification(self):
        receipt, _ = self.observe_datastore_completion(event_rows=2)
        self.assertEqual('Unexpected duplicate calendar effect', receipt['error'])
        self.assertFalse(any('verifyExpectedDeliveryAndReceipt' in ' '.join(args)
                             for args in self.calls))


class LegacyFixtureRoot(unittest.TestCase):
    def test_foreign_target_refused_before_root_request(self):
        calls = []
        def command(*args):
            calls.append(args)
            if args == ('shell', 'getprop', 'ro.kernel.qemu'): return '1'
            if args == ('emu', 'avd', 'name'): return 'unrelated-emulator'
            raise AssertionError(args)
        with self.assertRaisesRegex(RuntimeError, 'dedicated emulator'):
            DEVICE.ensure_legacy_fixture_root(command)
        self.assertNotIn(('root',), calls)

    def test_owned_guest_root_reconnect_is_read_back(self):
        state = {'uid': '2000'}
        def command(*args):
            if args == ('shell', 'getprop', 'ro.kernel.qemu'): return '1'
            if args == ('emu', 'avd', 'name'): return 'calltrack-release-api26-20261022\nOK'
            if args == ('shell', 'getprop', 'ro.build.version.sdk'): return '26'
            if args == ('shell', 'id', '-u'): return state['uid']
            if args == ('root',): state['uid'] = '0'; return 'restarting adbd as root'
            raise AssertionError(args)
        self.assertTrue(DEVICE.ensure_legacy_fixture_root(command))
        self.assertFalse(DEVICE.ensure_legacy_fixture_root(command))

    def test_modern_guest_never_requests_legacy_root(self):
        calls = []
        def command(*args):
            calls.append(args)
            if args == ('shell', 'getprop', 'ro.kernel.qemu'): return '1'
            if args == ('emu', 'avd', 'name'): return 'calltrack-release-api33-20261022\nOK'
            if args == ('shell', 'getprop', 'ro.build.version.sdk'): return '33'
            raise AssertionError(args)
        with self.assertRaisesRegex(RuntimeError, 'restricted to API26'):
            DEVICE.ensure_legacy_fixture_root(command)
        self.assertNotIn(('root',), calls)
