"""Safety and readback controls for the synthetic WorkManager retry probe."""
from pathlib import Path
import json
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scripts'))
import qualify_workmanager_durable_retry as probe


class DurableRetrySafety(unittest.TestCase):
    def test_serial_is_a_canonical_emulator_console_port(self):
        self.assertEqual('emulator-5558', probe.emulator_serial('emulator-5558'))
        for value in ('emulator-1', 'emulator-5555', 'emulator-9999', 'emulator-5558;echo'):
            with self.subTest(value=value), self.assertRaisesRegex(RuntimeError, 'dedicated emulator'):
                probe.emulator_serial(value)

    def test_non_emulator_is_rejected_before_device_access(self):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / 'evidence'
            args = ['probe', '--serial', 'physical-serial', '--avd', 'test', '--output', str(output)]
            with patch.object(sys, 'argv', args), patch.object(probe, 'healthy') as healthy:
                with self.assertRaisesRegex(RuntimeError, 'dedicated emulator'):
                    probe.main()
            healthy.assert_not_called()
            self.assertFalse(output.exists())

    def test_existing_package_is_never_uninstalled(self):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / 'evidence'
            args = ['probe', '--serial', 'emulator-5556', '--avd', 'test', '--output', str(output)]
            with patch.object(sys, 'argv', args), patch.dict('os.environ', {'ANDROID_HOME': '/sdk'}), \
                    patch.object(probe, 'healthy'), patch.object(probe, 'absent', return_value=False), \
                    patch.object(probe, 'uninstall') as uninstall:
                with self.assertRaisesRegex(RuntimeError, 'already installed'):
                    probe.main()
            uninstall.assert_not_called()

    def test_fresh_packages_are_precompiled_before_the_fixture_starts(self):
        with patch.object(probe, 'absent', return_value=True), \
                patch.object(probe, 'APKS', [Path('app.apk'), Path('test.apk')]), \
                patch.object(probe, 'command', return_value='Success') as command:
            probe.install()
        self.assertEqual([
            ('install', 'app.apk'),
            ('install', 'test.apk'),
            ('shell', 'cmd', 'package', 'compile', '-m', 'speed', probe.APP),
            ('shell', 'cmd', 'package', 'compile', '-m', 'speed', probe.TEST),
        ], [item.args for item in command.call_args_list])

    def test_missing_job_is_distinct_from_missing_package(self):
        missing_job = subprocess.CompletedProcess([], 24, 'unknown(u0a100/jid0)\n', '')
        missing_package = subprocess.CompletedProcess([], 24, 'unknown(org.calltrack.community.dev)\n', '')
        with patch.object(probe, 'ADB', 'adb'), patch.object(probe, 'SERIAL', 'emulator-5556'):
            with patch.object(probe.subprocess, 'run', return_value=missing_job):
                self.assertEqual('absent', probe.state())
            with patch.object(probe.subprocess, 'run', return_value=missing_package):
                with self.assertRaisesRegex(RuntimeError, 'state query failed'):
                    probe.state()

    def test_pending_job_without_component_is_not_treated_as_absent(self):
        pending = subprocess.CompletedProcess([], 0, 'no-component\n', '')
        with patch.object(probe, 'ADB', 'adb'), patch.object(probe, 'SERIAL', 'emulator-5556'), \
                patch.object(probe.subprocess, 'run', return_value=pending):
            self.assertEqual('no-component', probe.state())

    def test_automatic_retry_setup_requires_a_successful_launcher_use(self):
        result = {}
        with patch.object(probe, 'command', side_effect=['Status: ok', '', '10']) as command:
            probe.launch_test_app(result)
        self.assertEqual('10', result['standby_bucket_before_prepare'])
        self.assertIn('CalendarSliceActivity', ' '.join(command.call_args_list[0].args))
        with patch.object(probe, 'command', return_value='Status: error'):
            with self.assertRaisesRegex(RuntimeError, 'launch'):
                probe.launch_test_app({})

    def test_interrupted_scenario_cannot_write_a_passing_receipt(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            evidence = root / '.local/slice-evidence'
            evidence.mkdir(parents=True)
            (evidence / 'build-receipt.json').write_text(json.dumps({
                'exit_code': 0, 'inputs_unchanged': True, 'inputs': {}, 'artifacts': {},
            }))
            (root / 'workmanager-fork').mkdir()
            (root / 'workmanager-fork/provenance.json').write_text('{}')
            output = root / 'receipt'
            args = ['probe', '--serial', 'emulator-5556', '--avd', 'test', '--output', str(output)]
            with patch.object(sys, 'argv', args), patch.dict('os.environ', {'ANDROID_HOME': '/sdk'}), \
                    patch.object(probe, 'ROOT', root), patch.object(probe, 'APKS', []), \
                    patch.object(probe, 'healthy'), patch.object(probe, 'absent', return_value=True), \
                    patch.object(probe, 'inputs', return_value={}), patch.object(probe, 'install'), \
                    patch.object(probe, 'uninstall', return_value=True), \
                    patch.object(probe, 'process_death', side_effect=KeyboardInterrupt):
                with self.assertRaises(KeyboardInterrupt):
                    probe.main()
            receipt = json.loads((output / 'receipt.json').read_text())
            self.assertEqual('failed', receipt['result'])


if __name__ == '__main__':
    unittest.main()
