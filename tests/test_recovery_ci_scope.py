"""Regression tests for recovery CI selection and fail-closed aggregation."""
import sys
from pathlib import Path
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scripts'))
import recovery_ci_scope as scope


class RecoveryScopeTest(unittest.TestCase):
    def test_legacy_specific_paths_select_at_least_the_original_suite(self):
        self.assertEqual((True, False), scope.select(['app/src/main/kotlin/com/markobl/calllogsync/slice/AutomaticWorker.kt']))
        self.assertEqual((False, True), scope.select(['app/src/androidTest/kotlin/com/markobl/calllogsync/slice/CallbackRecoveryTest.kt']))
        self.assertEqual((True, True), scope.select(['app/schemas/db/2.json']))
        self.assertEqual((True, True), scope.select(['gradle/libs.versions.toml']))
        self.assertEqual((True, True), scope.select(['scripts/run_slice_build.py']))

    def test_only_known_editorial_changes_omit_both_optional_suites(self):
        self.assertEqual((False, False), scope.select(['README.md', 'conductor/tracks.md']))
        self.assertEqual((True, True), scope.select(['conductor/active-scope.json']))
        self.assertEqual((True, True), scope.select(['new-build-input.txt']))
        self.assertEqual((True, True), scope.select([]))

    def test_mixed_changes_are_not_misclassified_as_documentation(self):
        self.assertEqual((True, False), scope.select(['README.md', 'scripts/lifecycle_status.py']))
        self.assertEqual((True, True), scope.select(['README.md', 'scripts/shared_slice_bundle.py']))
        self.assertEqual((True, True), scope.select(['scripts/lifecycle_status.py', 'scripts/qualify_callback_crash_windows.py']))

    def test_uncertain_event_or_parent_fails_closed(self):
        parent = 'a' * 40
        with patch.object(scope, 'git', return_value=parent.encode() + b'\n'):
            self.assertEqual((True, True, 'unverified-parent'), scope.plan('push', 'b' * 40))
            self.assertEqual((True, True, 'explicit-run'), scope.plan('workflow_dispatch', parent))
        with patch.object(scope, 'git', side_effect=OSError('unavailable')):
            self.assertEqual((True, True, 'unverified-diff'), scope.plan('pull_request', parent))

    def test_exact_parent_and_nul_separated_diff_select_correctly(self):
        parent = 'a' * 40
        with patch.object(scope, 'git', side_effect=[parent.encode() + b'\n', b'README.md\0conductor/tracks.md\0']):
            self.assertEqual((False, False, 'verified-diff'), scope.plan('pull_request', parent))
        with patch.object(scope, 'git', side_effect=[parent.encode() + b'\n', b'README.md']):
            self.assertEqual((True, True, 'unverified-diff'), scope.plan('push', parent))

    def test_required_gate_only_passes_selected_success_and_unselected_skip(self):
        self.assertTrue(scope.accept('success', 'true', 'success', 'false', 'skipped'))
        self.assertTrue(scope.accept('success', 'false', 'skipped', 'false', 'skipped'))
        for case in [('failure', 'false', 'skipped', 'false', 'skipped'),
                     ('cancelled', 'true', 'success', 'true', 'success'),
                     ('success', 'true', 'skipped', 'false', 'skipped'),
                     ('success', 'true', 'failure', 'true', 'success'),
                     ('success', 'false', 'failure', 'false', 'skipped'),
                     ('success', '', 'skipped', 'false', 'skipped')]:
            self.assertFalse(scope.accept(*case), case)


if __name__ == '__main__':
    unittest.main()
