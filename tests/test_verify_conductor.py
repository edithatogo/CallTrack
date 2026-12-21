"""Fault-injection checks for the documentation verifier, not app conformance."""
import contextlib
import importlib.util
import io
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

MODULE = Path(__file__).resolve().parents[1] / 'scripts/verify_conductor.py'
SPEC = importlib.util.spec_from_file_location('verify_conductor', MODULE)
VERIFY = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(VERIFY)


class OptimizationGuardTests(unittest.TestCase):
    def test_optimized_execution_and_import_fail_closed(self):
        commands = (
            [sys.executable, '-O', str(MODULE)],
            [sys.executable, '-O', '-c',
             'import runpy, sys; runpy.run_path(sys.argv[1], run_name="conductor_import")',
             str(MODULE)],
        )
        for command in commands:
            with self.subTest(command=command):
                result = subprocess.run(command, capture_output=True, text=True, timeout=30)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn('Conductor verification requires assertions', result.stderr)
                self.assertNotIn('PASS:', result.stdout)


class VerificationFailures(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        shutil.copytree(MODULE.parent.parent / 'conductor', self.root / 'conductor')
        shutil.copytree(MODULE.parent.parent / '.github', self.root / '.github')
        shutil.copytree(MODULE.parent.parent / 'docs/mockups', self.root / 'docs/mockups')
        expiry = Path('gradle/codeql-compatibility-expiry.txt')
        (self.root / expiry.parent).mkdir()
        shutil.copy2(MODULE.parent.parent / expiry, self.root / expiry)
        if (MODULE.parent.parent / 'qualification').exists():
            shutil.copytree(MODULE.parent.parent / 'qualification', self.root / 'qualification')
        vector = Path('app/src/test/resources/synthetic-jwe-v1.json')
        (self.root / vector.parent).mkdir(parents=True)
        shutil.copy2(MODULE.parent.parent / vector, self.root / vector)
        hybrid_script = Path('scripts/qualify_frontier_hybrid_signing.py')
        (self.root / hybrid_script.parent).mkdir(parents=True)
        shutil.copy2(MODULE.parent.parent / hybrid_script, self.root / hybrid_script)
        for source in [*MODULE.parent.parent.glob('*.md'), MODULE.parent.parent / 'LICENSE']:
            if source.exists():
                shutil.copy2(source, self.root / source.name)
        if (MODULE.parent.parent / 'prototypes').exists():
            shutil.copytree(MODULE.parent.parent / 'prototypes', self.root / 'prototypes',
                            ignore=shutil.ignore_patterns('build', '.gradle', '.kotlin'))
        self.baseline = next((self.root / 'conductor').glob('*/baseline_20261020'))

    def run_verifier(self):
        with patch.object(VERIFY, 'ROOT', self.root), patch.object(
            VERIFY.subprocess, 'check_output', return_value=''
        ), contextlib.redirect_stdout(io.StringIO()):
            VERIFY.verify()

    def reset_track19_gate(self):
        path = self.root / 'conductor/archive/cross_platform_20261021/metadata.json'
        data = json.loads(path.read_text())
        data['status'] = 'new'
        data.pop('prerequisite_deferral_document', None)
        path.write_text(json.dumps(data))

    def reset_track20_gate(self):
        path = self.root / 'conductor/archive/ios_companion_20261021/metadata.json'
        data = json.loads(path.read_text())
        data['status'] = 'new'
        data.pop('prerequisite_deferral_document', None)
        path.write_text(json.dumps(data))

    def test_current_documents_pass(self):
        self.run_verifier()

    def test_broken_document_link_fails(self):
        (self.root / 'conductor/broken.md').write_text('[missing](missing.md)')
        with self.assertRaisesRegex(AssertionError, 'Broken link'):
            self.run_verifier()

    def test_prerequisite_cycle_fails(self):
        path = self.baseline / 'metadata.json'
        data = json.loads(path.read_text())
        data['depends_on'] = [data['track_id']]
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'Prerequisite cycle'):
            self.run_verifier()

    def test_ios_cannot_start_before_earlier_stages(self):
        self.reset_track20_gate()
        path = self.root / 'conductor/archive/ios_companion_20261021/metadata.json'
        data = json.loads(path.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'iOS must remain last'):
            self.run_verifier()

    def test_ios_reordering_is_rejected(self):
        path = self.root / 'conductor/future-sequence.json'
        data = json.loads(path.read_text())
        data['stages'][7], data['stages'][8] = data['stages'][8], data['stages'][7]
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'execution sequence'):
            self.run_verifier()

    def test_deferral_without_record_is_not_acceptance(self):
        path = self.root / 'conductor/tracks/kotlin_20261020/metadata.json'
        data = json.loads(path.read_text())
        data['implementation_status'] = 'deferred'
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'Deferral decision missing'):
            self.run_verifier()

    def test_compose_cannot_start_before_kotlin_and_release_dispositions(self):
        path = self.root / 'conductor/tracks/compose_app_20261021/metadata.json'
        data = json.loads(path.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        data.pop('prerequisite_deferral_document', None)
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'Unresolved earlier execution sequence'):
            self.run_verifier()

    def test_scoped_compose_deferral_does_not_unlock_shared_core(self):
        compose = self.root / 'conductor/tracks/compose_app_20261021/metadata.json'
        data = json.loads(compose.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        data['prerequisite_deferral_document'] = 'prerequisite-deferral.md'
        compose.write_text(json.dumps(data))
        self.run_verifier()

        shared_core = self.root / 'conductor/archive/shared_core_20261021/metadata.json'
        data = json.loads(shared_core.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        data.pop('prerequisite_deferral_document', None)
        shared_core.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'Unresolved earlier execution sequence'):
            self.run_verifier()

    def test_scoped_compose_deferral_cannot_complete_track(self):
        path = self.root / 'conductor/tracks/compose_app_20261021/metadata.json'
        data = json.loads(path.read_text())
        data['status'] = 'completed'
        data['prerequisite_deferral_document'] = 'prerequisite-deferral.md'
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'cannot complete the track'):
            self.run_verifier()

    def test_scoped_track15_deferral_does_not_unlock_track16(self):
        shared_core = self.root / 'conductor/archive/shared_core_20261021'
        path = shared_core / 'metadata.json'
        data = json.loads(path.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        data['prerequisite_deferral_document'] = 'prerequisite-deferral.md'
        path.write_text(json.dumps(data))
        (shared_core / 'prerequisite-deferral.md').write_text(
            'Synthetic bounded Track15 scope; no later stage is resolved.'
        )
        self.run_verifier()

        data['status'] = 'completed'
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'cannot complete the track'):
            self.run_verifier()

        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        path.write_text(json.dumps(data))

        macos = self.root / 'conductor/archive/macos_companion_20261021/metadata.json'
        data = json.loads(macos.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        data.pop('prerequisite_deferral_document', None)
        macos.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'Unresolved earlier execution sequence'):
            self.run_verifier()

    def test_scoped_track16_deferral_allows_only_bounded_stage5_work(self):
        macos = self.root / 'conductor/archive/macos_companion_20261021'
        path = macos / 'metadata.json'
        data = json.loads(path.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        data['prerequisite_deferral_document'] = 'prerequisite-deferral.md'
        path.write_text(json.dumps(data))
        (macos / 'prerequisite-deferral.md').write_text(
            'Synthetic bounded stage5 scope; no previous stage is resolved.'
        )
        self.run_verifier()

        shared_ui = self.root / 'conductor/archive/shared_ui_20261021/metadata.json'
        data = json.loads(shared_ui.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        data.pop('prerequisite_deferral_document', None)
        shared_ui.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'Unresolved earlier execution sequence'):
            self.run_verifier()

        data = json.loads(path.read_text())
        data['status'] = 'completed'
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'cannot complete the track'):
            self.run_verifier()

    def test_scoped_track17_deferral_allows_only_bounded_stage6_work(self):
        shared_ui = self.root / 'conductor/archive/shared_ui_20261021'
        path = shared_ui / 'metadata.json'
        data = json.loads(path.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        data['prerequisite_deferral_document'] = 'prerequisite-deferral.md'
        path.write_text(json.dumps(data))
        (shared_ui / 'prerequisite-deferral.md').write_text(
            'Synthetic bounded stage6 work; no earlier stage is resolved.'
        )
        rust = self.root / 'conductor/archive/rust_component_20261021/metadata.json'
        rust_data = json.loads(rust.read_text())
        rust_data['status'] = 'new'
        rust_data['implementation_status'] = 'pending'
        rust_data.pop('prerequisite_deferral_document', None)
        rust.write_text(json.dumps(rust_data))
        self.run_verifier()

        data = json.loads(rust.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        rust.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'Unresolved earlier execution sequence'):
            self.run_verifier()

        data = json.loads(path.read_text())
        data['status'] = 'completed'
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'cannot complete the track'):
            self.run_verifier()

    def test_track18_rust_deferral_does_not_unlock_track19(self):
        self.reset_track19_gate()
        rust = self.root / 'conductor/archive/rust_component_20261021'
        path = rust / 'metadata.json'
        data = json.loads(path.read_text())
        data.pop('prerequisite_deferral_document', None)
        data.update({
            'status': 'completed',
            'implementation_status': 'deferred',
            'deferral': {
                'reason': 'Synthetic no-consumer decision',
                'consequences': 'No Rust capability accepted',
                'reconsideration_trigger': 'Reopen after a real supported consumer exists',
            },
        })
        path.write_text(json.dumps(data))
        (rust / 'deferral.md').write_text('Synthetic Rust adoption deferral.')
        self.run_verifier()

        cross_platform = self.root / 'conductor/archive/cross_platform_20261021/metadata.json'
        data = json.loads(cross_platform.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        cross_platform.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'Unresolved earlier execution sequence'):
            self.run_verifier()

    def test_scoped_track18_work_does_not_complete_or_unlock_track19(self):
        self.reset_track19_gate()
        rust = self.root / 'conductor/archive/rust_component_20261021'
        path = rust / 'metadata.json'
        data = json.loads(path.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        data['implementation_status'] = 'scoped-evaluation-only'
        data['prerequisite_deferral_document'] = 'prerequisite-deferral.md'
        path.write_text(json.dumps(data))
        (rust / 'prerequisite-deferral.md').write_text(
            'Synthetic bounded stage7 evaluation; later stages stay blocked.'
        )
        self.run_verifier()

        cross_platform = self.root / 'conductor/archive/cross_platform_20261021/metadata.json'
        data = json.loads(cross_platform.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        cross_platform.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'Unresolved earlier execution sequence'):
            self.run_verifier()

        data = json.loads(path.read_text())
        data['status'] = 'completed'
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'cannot complete the track'):
            self.run_verifier()

    def test_scoped_track19_evidence_reconciliation_does_not_unlock_ios(self):
        self.reset_track20_gate()
        cross_platform = self.root / 'conductor/archive/cross_platform_20261021'
        path = cross_platform / 'metadata.json'
        data = json.loads(path.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        data['prerequisite_deferral_document'] = 'prerequisite-deferral.md'
        path.write_text(json.dumps(data))
        (cross_platform / 'prerequisite-deferral.md').write_text(
            'Synthetic bounded stage8 evidence reconciliation; native acceptance remains blocked.'
        )
        self.run_verifier()

        ios = self.root / 'conductor/archive/ios_companion_20261021/metadata.json'
        data = json.loads(ios.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        ios.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'iOS must remain last'):
            self.run_verifier()

        data = json.loads(path.read_text())
        data['status'] = 'completed'
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'cannot complete the track'):
            self.run_verifier()

    def test_ios_can_start_after_explicit_documented_earlier_deferrals(self):
        self.reset_track20_gate()
        sequence = json.loads((self.root / 'conductor/future-sequence.json').read_text())
        for entry in sequence['stages'][:-1]:
            folder = next((self.root / 'conductor').glob(f"*/{entry['track_id']}"))
            path = folder / 'metadata.json'
            data = json.loads(path.read_text())
            data['implementation_status'] = 'deferred'
            data['deferral'] = {'reason': 'Synthetic policy fixture',
                                'consequences': 'No capability accepted',
                                'reconsideration_trigger': 'Reopen before support claim'}
            path.write_text(json.dumps(data))
            (folder / 'deferral.md').write_text('Synthetic justified deferral; no capability accepted.')
        path = self.root / 'conductor/archive/ios_companion_20261021/metadata.json'
        data = json.loads(path.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        path.write_text(json.dumps(data))
        self.run_verifier()

    def test_scoped_ios_research_does_not_resolve_earlier_stages_or_complete_track(self):
        ios = self.root / 'conductor/archive/ios_companion_20261021'
        path = ios / 'metadata.json'
        data = json.loads(path.read_text())
        data['status'] = 'in_progress'
        data['implementation_status'] = 'in-progress'
        data['prerequisite_deferral_document'] = 'prerequisite-deferral.md'
        path.write_text(json.dumps(data))
        (ios / 'prerequisite-deferral.md').write_text(
            'Synthetic research-only iOS readiness scope; no app implementation.'
        )
        self.run_verifier()

        data.pop('prerequisite_deferral_document')
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'iOS must remain last'):
            self.run_verifier()

        data['prerequisite_deferral_document'] = 'prerequisite-deferral.md'
        data['status'] = 'completed'
        path.write_text(json.dumps(data))
        with self.assertRaisesRegex(AssertionError, 'cannot complete the track'):
            self.run_verifier()

    def test_duplicate_scenario_id_fails(self):
        path = self.baseline / 'fixtures.json'
        data = json.loads(path.read_text())
        data['cases'].append(data['cases'][0])
        path.write_text(json.dumps(data))
        with self.assertRaises(AssertionError):
            self.run_verifier()

    def test_unmapped_requirement_fails(self):
        path = self.baseline / 'fixtures.json'
        data = json.loads(path.read_text())
        data['cases'][0]['requirement'] = 'R999999'
        path.write_text(json.dumps(data))
        with self.assertRaises(AssertionError):
            self.run_verifier()


if __name__ == '__main__':
    unittest.main()
