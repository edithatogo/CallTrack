"""Structural pilot guarantees independent of signed-device acceptance."""
from pathlib import Path
import unittest
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
NS = '{http://schemas.android.com/apk/res/android}'


class PilotPackage(unittest.TestCase):
    def test_private_optimised_build(self):
        gradle = (ROOT / 'app/build.gradle.kts').read_text()
        for setting in ['create("pilot")', 'applicationIdSuffix = ".pilot"', 'isDebuggable = false',
                        'isMinifyEnabled = true', 'isShrinkResources = true']:
            self.assertIn(setting, gradle)
        for name in ['baseline-prof.txt', 'startup-prof.txt']:
            self.assertIn('Lcom/markobl/calllogsync/slice/CalendarSliceActivity;',
                          (ROOT / 'app/src/main' / name).read_text())

    def test_system_only_tile_and_offline_core(self):
        manifest = ElementTree.parse(ROOT / 'app/src/main/AndroidManifest.xml')
        for node in manifest.findall('uses-permission'):
            self.assertNotIn(node.get(NS+'name'), ['android.permission.INTERNET',
                                                   'android.permission.BIND_NOTIFICATION_LISTENER_SERVICE'])
        services = manifest.findall('application/service')
        self.assertEqual(['android.permission.BIND_QUICK_SETTINGS_TILE'],
                         [s.get(NS+'permission') for s in services])

    def test_pilot_advances_independently_of_release_and_benchmark(self):
        gradle = (ROOT / 'app/build.gradle.kts').read_text()
        pilot = gradle.split('onVariants(selector().withBuildType("pilot"))', 1)
        self.assertEqual(len(pilot), 2)
        override = pilot[1].split('onVariants(', 1)[0]
        self.assertIn('output.versionCode.set(16)', override)
        self.assertIn('output.versionName.set("0.1.0-pilot.16")', override)
        self.assertNotIn('applicationId.set(', override)

    def test_memory_and_import_fixture(self):
        source = next((ROOT / 'macrobenchmark/src').rglob('CallTrackBenchmark.kt')).read_text()
        self.assertIn('MemoryUsageMetric(', source)
        self.assertIn('TraceSectionMetric(', source)
        self.assertIn('CallTrack.importHistory', source)


class PilotReadback(unittest.TestCase):
    def test_badging_rejects_wrong_target_debug_or_network(self):
        from scripts.verify_pilot_apk import check_badging
        badge = ("package: name='org.calltrack.community.dev.pilot' versionCode='14'\n"
                 "minSdkVersion:'37'\ntargetSdkVersion:'37'\napplication-label:'CallTrack Pilot'\n")
        check_badging(badge)
        for drift in (badge.replace('.pilot', ''), badge.replace('37', '36'),
                      badge + 'application-debuggable\n',
                      badge + "uses-permission: name='android.permission.INTERNET'\n",
                      badge + "uses-permission: name='android.permission.BIND_NOTIFICATION_LISTENER_SERVICE'\n"):
            with self.subTest(drift=drift), self.assertRaises(ValueError):
                check_badging(drift)

    def test_signer_and_installed_bytes_are_independent(self):
        from scripts.verify_pilot_apk import check_signer, check_installed
        pin = 'a' * 64
        proof = f'Number of signers: 1\nV2 Signer: certificate SHA-256 digest: {pin}\n'
        check_signer(proof, pin)
        for bad in (proof.replace(pin, 'b' * 64), proof.replace('signers: 1', 'signers: 2'), ''):
            with self.assertRaises(ValueError):
                check_signer(bad, pin)
        check_installed('package:/data/app/test/base.apk', b'fixture', b'fixture')
        with self.assertRaises(ValueError):
            check_installed('package:/data/app/test/base.apk', b'fixture', b'changed')

    def test_tool_inputs_are_a_single_private_copy_of_the_checked_bytes(self):
        from tempfile import TemporaryDirectory
        from unittest.mock import patch
        from scripts import verify_pilot_apk as verifier
        with TemporaryDirectory() as directory:
            source = Path(directory) / 'arbitrary name.apk'
            source.write_bytes(b'original')
            paths = []

            def check_command(command, **kwargs):
                self.assertEqual(Path(command[0]).parent, ROOT / '.local/android-sdk/build-tools/37.0.0')
                self.assertIn(Path(command[0]).name, ('aapt2', 'apksigner'))
                snapshot = Path(command[-1])
                self.assertNotEqual(snapshot, source)
                self.assertEqual(snapshot.read_bytes(), b'original')
                self.assertEqual(snapshot.parent.stat().st_mode & 0o077, 0)
                paths.append(snapshot)
                source.write_bytes(b'replacement')
                return 'stub'

            with (patch('sys.argv', ['check', str(source), '--certificate-sha256', 'a' * 64]),
                  patch.dict('os.environ', ANDROID_HOME=directory),
                  patch.object(verifier.subprocess, 'check_output', side_effect=check_command),
                  patch.object(verifier, 'check_payload') as payload,
                  patch.object(verifier, 'check_badging'),
                  patch.object(verifier, 'check_signer'),
                  self.assertRaisesRegex(ValueError, 'Pilot changed')):
                verifier.main()
            payload.assert_called_once_with(b'original')
            self.assertEqual(len(paths), 2)
            self.assertEqual(paths[0], paths[1])
            self.assertFalse(paths[0].exists())
