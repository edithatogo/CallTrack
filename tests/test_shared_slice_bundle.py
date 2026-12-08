"""Fault injection for same-run, source-bound debug APK handoff."""
import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scripts'))
import shared_slice_bundle as bundle


def digest(raw):
    return hashlib.sha256(raw).hexdigest()


class SharedSliceBundleTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        root = Path(self.temp.name)
        self.source = root / 'source'
        self.target = root / 'target'
        self.source.mkdir()
        self.target.mkdir()
        self.stage = root / 'stage'
        self.identity = {'revision': 'a' * 40, 'tree': 'b' * 40, 'run_id': '123', 'attempt': '1'}
        self.inputs = {'app/src/main/example.kt': 'c' * 64}
        artifacts = {}
        for name, relative in bundle.APKS.items():
            path = self.source / relative
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(name.encode())
            artifacts[relative] = digest(name.encode())
        receipt = self.source / bundle.RECEIPT
        receipt.parent.mkdir(parents=True)
        receipt.write_text(json.dumps({'exit_code': 0, 'inputs_unchanged': True,
                                       'inputs': self.inputs, 'artifacts': artifacts,
                                       'command': bundle.COMMAND}))

    def publish(self):
        bundle.export_bundle(self.source, self.stage, self.identity, self.inputs)

    def test_ci_stage_ignores_runner_temp_and_rejects_workspace_mismatch(self):
        with patch.dict('os.environ', {'GITHUB_WORKSPACE': str(self.source),
                                       'RUNNER_TEMP': str(self.target)}):
            self.assertEqual(self.source / '.local/shared-slice-transfer',
                             bundle.ci_stage(self.source))
        with patch.dict('os.environ', {'GITHUB_WORKSPACE': str(self.target)}):
            with self.assertRaisesRegex(ValueError, 'workspace'):
                bundle.ci_stage(self.source)

    def test_ci_stage_refuses_symlinked_parent_and_absolute_or_parent_paths(self):
        (self.target / '.local').symlink_to(self.source, target_is_directory=True)
        with patch.dict('os.environ', {'GITHUB_WORKSPACE': str(self.target)}):
            with self.assertRaisesRegex(ValueError, 'symlink'):
                bundle.ci_stage(self.target)
        for relative in ('../escape', '/escape'):
            with self.subTest(relative=relative), self.assertRaises(ValueError):
                bundle.checked_path(self.source, relative)

    def test_roundtrip_preserves_receipt_and_exact_two_apks(self):
        self.publish()
        bundle.restore_bundle(self.target, self.stage, self.identity, self.inputs)
        for relative in [bundle.RECEIPT, *bundle.APKS.values()]:
            self.assertEqual((self.source / relative).read_bytes(), (self.target / relative).read_bytes())

    def test_rejects_wrong_source_or_run_attempt_without_installable_outputs(self):
        self.publish()
        for identity, inputs in [({**self.identity, 'attempt': '2'}, self.inputs),
                                 ({**self.identity, 'revision': 'd' * 40}, self.inputs),
                                 (self.identity, {'app/src/main/example.kt': 'd' * 64})]:
            with self.assertRaises(ValueError):
                bundle.restore_bundle(self.target, self.stage, identity, inputs)
            self.assertFalse((self.target / bundle.RECEIPT).exists())

    def test_rejects_mutated_artifact_and_unexpected_file(self):
        self.publish()
        apk = self.stage / next(iter(bundle.APKS))
        original = apk.read_bytes()
        apk.write_bytes(b'altered')
        with self.assertRaises(ValueError):
            bundle.restore_bundle(self.target, self.stage, self.identity, self.inputs)
        apk.write_bytes(original)
        (self.stage / 'unexpected.apk').touch()
        with self.assertRaises(ValueError):
            bundle.restore_bundle(self.target, self.stage, self.identity, self.inputs)
        self.assertFalse((self.target / bundle.RECEIPT).exists())

    def test_rejects_failed_or_extra_artifact_receipt(self):
        receipt = self.source / bundle.RECEIPT
        original = json.loads(receipt.read_text())
        for changed in ({**original, 'exit_code': 1},
                        {**original, 'inputs_unchanged': False},
                        {**original, 'artifacts': {**original['artifacts'], 'release.apk': '0' * 64}},
                        {**original, 'command': []}):
            receipt.write_text(json.dumps(changed))
            with self.assertRaises(ValueError):
                self.publish()
            self.assertFalse(self.stage.exists())

    def test_refuses_existing_destination_and_symlink(self):
        self.publish()
        path = self.target / next(iter(bundle.APKS.values()))
        path.parent.mkdir(parents=True)
        path.write_bytes(b'existing')
        with self.assertRaises(ValueError):
            bundle.restore_bundle(self.target, self.stage, self.identity, self.inputs)
        self.assertEqual(b'existing', path.read_bytes())
        path.unlink()
        path.symlink_to(self.source / next(iter(bundle.APKS.values())))
        with self.assertRaises(ValueError):
            bundle.restore_bundle(self.target, self.stage, self.identity, self.inputs)
        self.assertFalse((self.target / bundle.RECEIPT).exists())

    def test_rejects_duplicate_keys_and_symlinked_artifact(self):
        self.publish()
        manifest = self.stage / 'manifest.json'
        old = manifest.read_text()
        manifest.write_text(old.replace('"schema": 1', '"schema": 1, "schema": 1'))
        with self.assertRaises(ValueError):
            bundle.restore_bundle(self.target, self.stage, self.identity, self.inputs)
        manifest.write_text(old)
        apk = self.stage / next(iter(bundle.APKS))
        apk.unlink()
        apk.symlink_to(self.source / next(iter(bundle.APKS.values())))
        with self.assertRaises(ValueError):
            bundle.restore_bundle(self.target, self.stage, self.identity, self.inputs)


if __name__ == '__main__':
    unittest.main()
