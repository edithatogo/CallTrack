"""Verify the canonical Conductor issue mapping without network or writes."""
import importlib.util
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

MODULE = Path(__file__).resolve().parents[1] / 'scripts/verify_conductor.py'
SPEC = importlib.util.spec_from_file_location('verify_conductor', MODULE)
VERIFY = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(VERIFY)


class ExecutionIssues(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.registry = self.root / 'tracks.md'
        self.registry.write_text(
            '## Execution issue reconciliation\n\n'
            '| Release | `release_acceptance` | [issue #205](https://github.com/edithatogo/CallTrack/issues/205) | Open |\n'
            '| Maintenance | `engineering_maintenance` | [issue #207](https://github.com/edithatogo/CallTrack/issues/207) · '
            '[issue #91](https://github.com/edithatogo/CallTrack/issues/91) | Open |\n'
            '\n## Historical records\n'
        )
        self.write_mapping({'release_acceptance': 205, 'engineering_maintenance': 207})

    def write_mapping(self, mapping):
        (self.root / 'active-scope.json').write_text(json.dumps({'execution_issues': mapping}))

    def test_primary_issue_links_match_scope(self):
        VERIFY.verify_execution_issues(self.root)

    def test_missing_primary_issue_is_rejected(self):
        self.write_mapping({'release_acceptance': 205})
        with self.assertRaisesRegex(AssertionError, 'issue links'):
            VERIFY.verify_execution_issues(self.root)

    def test_duplicate_issue_ids_are_rejected(self):
        self.write_mapping({'release_acceptance': 205, 'engineering_maintenance': 205})
        with self.assertRaisesRegex(AssertionError, 'Duplicate execution issue ID'):
            VERIFY.verify_execution_issues(self.root)

    def test_swapped_issue_owners_are_rejected(self):
        self.write_mapping({'release_acceptance': 207, 'engineering_maintenance': 205})
        with self.assertRaisesRegex(AssertionError, 'issue links'):
            VERIFY.verify_execution_issues(self.root)

    def test_duplicate_registry_owner_keys_are_rejected(self):
        self.registry.write_text(self.registry.read_text().replace('`engineering_maintenance`', '`release_acceptance`'))
        with self.assertRaisesRegex(AssertionError, 'issue links'):
            VERIFY.verify_execution_issues(self.root)

    def test_noninteger_or_nonpositive_issue_ids_are_rejected(self):
        for number in (True, '207', 0, -1):
            with self.subTest(number=number):
                self.write_mapping({'release_acceptance': 205, 'engineering_maintenance': number})
                with self.assertRaisesRegex(AssertionError, 'Invalid execution issue ID'):
                    VERIFY.verify_execution_issues(self.root)

    def test_supplementary_issue_requires_its_own_primary_row_if_added_to_scope(self):
        self.write_mapping({'release_acceptance': 205, 'engineering_maintenance': 207, 'dependency_dashboard': 91})
        with self.assertRaisesRegex(AssertionError, 'issue links'):
            VERIFY.verify_execution_issues(self.root)

    def test_mismatched_displayed_issue_is_rejected(self):
        self.registry.write_text(self.registry.read_text().replace('[issue #205]', '[issue #999]'))
        with self.assertRaisesRegex(AssertionError, 'issue links'):
            VERIFY.verify_execution_issues(self.root)

    def test_live_readback_requires_open_issues(self):
        responses = [json.dumps({'number': n, 'state': 'open'}) for n in (205, 207)]
        with patch.object(VERIFY.subprocess, 'check_output', side_effect=responses) as read:
            VERIFY.verify_execution_issues(self.root, live=True)
        self.assertEqual(2, read.call_count)
        self.assertEqual(['gh', 'api', '--method', 'GET', '--hostname', 'github.com',
                          'repos/edithatogo/CallTrack/issues/205'], read.call_args_list[0].args[0])

    def test_live_closed_issue_or_pull_request_is_rejected(self):
        for result in ({'number': 205, 'state': 'closed'},
                       {'number': 205, 'state': 'open', 'pull_request': {}},
                       {'number': 999, 'state': 'open'}, []):
            with self.subTest(result=result), patch.object(
                VERIFY.subprocess, 'check_output', return_value=json.dumps(result)
            ), self.assertRaisesRegex(AssertionError, 'active execution issue'):
                VERIFY.verify_execution_issues(self.root, live=True)

    def test_live_readback_failure_identifies_issue(self):
        for error in (subprocess.CalledProcessError(1, ['gh']), subprocess.TimeoutExpired(['gh'], 30),
                      FileNotFoundError('gh')):
            with (self.subTest(error=error),
                  patch.object(VERIFY.subprocess, 'check_output', side_effect=error),
                  self.assertRaisesRegex(RuntimeError, 'Could not read active execution issue #205')):
                VERIFY.verify_execution_issues(self.root, live=True)
        with (patch.object(VERIFY.subprocess, 'check_output', return_value='not JSON'),
              self.assertRaisesRegex(RuntimeError, 'Could not read active execution issue #205')):
            VERIFY.verify_execution_issues(self.root, live=True)


if __name__ == '__main__':
    unittest.main()
