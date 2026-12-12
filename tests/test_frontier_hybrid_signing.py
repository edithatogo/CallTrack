"""Safety and verification contracts for the isolated hybrid signing fixture."""
import importlib.util
import hashlib
from pathlib import Path
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
import sys
sys.path.insert(0, str(ROOT / 'scripts'))
spec = importlib.util.spec_from_file_location('hybrid', ROOT / 'scripts/qualify_frontier_hybrid_signing.py')
hybrid = importlib.util.module_from_spec(spec)
spec.loader.exec_module(hybrid)


def result(text='', code=0):
    return SimpleNamespace(stdout=text, stderr='', returncode=code)


class HybridSigningSafetyTest(unittest.TestCase):
    def test_unsupported_signer_is_rejected(self):
        with self.assertRaisesRegex(RuntimeError, 'lacks required'):
            hybrid.require_hybrid_support('--hybrid-signer-role --signer-lineage')
        hybrid.require_hybrid_support('--hybrid-signer-role --hybrid-min-sdk-version --signer-lineage')

    def test_tool_must_match_the_pinned_bytes(self):
        with tempfile.TemporaryDirectory() as directory:
            tool = Path(directory) / 'tool'
            tool.write_bytes(b'qualified fixture')
            expected = hashlib.sha256(b'qualified fixture').hexdigest()
            hybrid.require_tool_hash(tool, expected)
            tool.write_bytes(b'different fixture')
            with self.assertRaisesRegex(RuntimeError, 'missing or changed'):
                hybrid.require_tool_hash(tool, expected)

    def test_emulator_port_uses_only_qualified_values(self):
        self.assertEqual('emulator-5554', hybrid.emulator_serial(5554))
        self.assertEqual('emulator-5564', hybrid.emulator_serial(5564))
        for port in (5553, 5555, 5682):
            with self.subTest(port=port), self.assertRaisesRegex(RuntimeError, 'qualified'):
                hybrid.emulator_serial(port)

    def test_only_the_exact_dedicated_emulator_is_accepted(self):
        calls = []
        def adb(*args):
            calls.append(args)
            return result('unrelated-avd\nOK\n')
        with self.assertRaisesRegex(RuntimeError, 'Unexpected emulator'):
            hybrid.require_device(adb, 'emulator-5564')
        self.assertEqual([('emu', 'avd', 'name')], calls)
        with self.assertRaisesRegex(RuntimeError, 'Only the dedicated'):
            hybrid.require_device(adb, 'physical-serial')

    def test_existing_fixture_is_not_replaced_or_removed(self):
        replies = iter([result(hybrid.ANDROID17_LOCAL_AVD + '\nOK\n'), result('37\n'),
                        result('1\n'), result('package:' + hybrid.PACKAGE + '\n')])
        calls = []
        def adb(*args):
            calls.append(args)
            return next(replies)
        with self.assertRaisesRegex(RuntimeError, 'already installed'):
            hybrid.require_device(adb, 'emulator-5564')
        self.assertFalse(any(args[0] in ('install', 'uninstall') for args in calls))
        self.assertTrue(hybrid.cleanup_fixture(adb, False))
        self.assertEqual(4, len(calls))

    def test_cleanup_requires_absence_after_attempt(self):
        calls = []
        def adb(*args):
            calls.append(args)
            if args[0] == 'uninstall':
                raise RuntimeError('device disconnected')
            return result('package:' + hybrid.PACKAGE + '\n')
        self.assertFalse(hybrid.cleanup_fixture(adb, True))
        self.assertEqual(('uninstall', hybrid.PACKAGE), calls[-1])

    def test_tool_failure_does_not_report_fixture_password(self):
        failure = SimpleNamespace(stdout='', stderr='rejected temporary-secret', returncode=1)
        with patch.object(hybrid.subprocess, 'run', return_value=failure):
            with self.assertRaisesRegex(RuntimeError, '<redacted>') as raised:
                hybrid.run(['keytool'], env={'CT_FIXTURE_PASSWORD': 'temporary-secret'})
        self.assertNotIn('temporary-secret', str(raised.exception))

    def test_rejection_and_both_hybrid_signers_are_required(self):
        with self.assertRaisesRegex(RuntimeError, 'Expected fixture rejection'):
            hybrid.require_rejection(result('Success'), 'INSTALL_FAILED_UPDATE_INCOMPATIBLE')
        hybrid.require_rejection(result('INSTALL_FAILED_UPDATE_INCOMPATIBLE', 1), 'INSTALL_FAILED_UPDATE_INCOMPATIBLE')
        base = ('Verified using v3 scheme (APK Signature Scheme v3): true\n'
                'Verified using v3.2 scheme (APK Signature Scheme v3.2): true\n')
        classical = 'V3.2 Hybrid Classical Signer: (test) certificate SHA-256 digest: ' + 'a' * 64 + '\n'
        pqc = 'V3.2 Hybrid PQC Signer: (test) certificate SHA-256 digest: ' + 'b' * 64 + '\n'
        with self.assertRaisesRegex(RuntimeError, 'two hybrid signer'):
            hybrid.verify_hybrid(base + classical)
        self.assertEqual({'Classical': 'a' * 64, 'PQC': 'b' * 64}, hybrid.verify_hybrid(base + classical + pqc))
        with self.assertRaisesRegex(RuntimeError, 'v3 and v3.2'):
            hybrid.verify_hybrid(base.replace('v3.2 scheme (APK Signature Scheme v3.2): true',
                                               'v3.2 scheme (APK Signature Scheme v3.2): false') + classical + pqc)

    def test_same_signer_version_downgrade_requires_rejection_and_unchanged_version(self):
        calls = []
        def adb(*args, expected=0):
            calls.append((args, expected))
            if args[0] == 'install':
                return result('INSTALL_FAILED_VERSION_DOWNGRADE', 1)
            return result('    versionCode=3 minSdk=37 targetSdk=37')
        hybrid.require_same_signer_downgrade(adb, Path('fixture.apk'))
        self.assertEqual((('install', '--streaming', '-r', 'fixture.apk'), None), calls[0])
        self.assertEqual(('shell', 'dumpsys', 'package', hybrid.PACKAGE), calls[1][0])
        for rejection in (result('Success'), result('INSTALL_FAILED_UPDATE_INCOMPATIBLE', 1)):
            with self.assertRaisesRegex(RuntimeError, 'VERSION_DOWNGRADE'):
                hybrid.require_same_signer_downgrade(lambda *a, **k: rejection, Path('fixture.apk'))
        def changed(*args, expected=0):
            return result('INSTALL_FAILED_VERSION_DOWNGRADE', 1) if args[0] == 'install' else result('versionCode=30 ')
        with self.assertRaisesRegex(RuntimeError, 'version 3'):
            hybrid.require_same_signer_downgrade(changed, Path('fixture.apk'))

    def test_incremental_signature_and_install_are_fail_closed(self):
        with tempfile.TemporaryDirectory() as directory:
            apk = Path(directory) / 'fixture.apk'
            apk.write_bytes(b'fixture')
            idsig = Path(str(apk) + '.idsig')
            with self.assertRaisesRegex(RuntimeError, 'v4 sidecar'):
                hybrid.require_v4_sidecar(apk)
            idsig.touch()
            with self.assertRaisesRegex(RuntimeError, 'v4 sidecar'):
                hybrid.require_v4_sidecar(apk)
            idsig.write_bytes(b'synthetic v4 sidecar')
            self.assertEqual(idsig, hybrid.require_v4_sidecar(apk))
            with self.assertRaisesRegex(RuntimeError, 'v4 signature'):
                hybrid.require_v4_verified('Verified using v4 scheme (APK Signature Scheme v4): false')
            hybrid.require_v4_verified('Verified using v4 scheme (APK Signature Scheme v4): true')
            calls = []
            def adb(*args):
                calls.append(args)
                return result('versionCode=4 ' if args[0] == 'shell' else 'Success')
            hybrid.require_incremental_install(adb, apk)
            self.assertEqual(('install', '--incremental', '--wait', '-r', str(apk)), calls[0])
            self.assertEqual(2, len(calls))
            with self.assertRaisesRegex(RuntimeError, 'version 4'):
                hybrid.require_incremental_install(lambda *a: result('versionCode=40 '), apk)

    def test_fixture_is_fixed_and_contains_no_permissions(self):
        text = hybrid.manifest(2)
        self.assertIn('package="' + hybrid.PACKAGE + '"', text)
        self.assertIn('android:allowBackup="false"', text)
        self.assertNotIn('uses-permission', text)


if __name__ == '__main__':
    unittest.main()
