"""Preserve the read-only observer's PR wakeup and trust boundary."""

from pathlib import Path
import re
import unittest


WORKFLOW = Path(__file__).resolve().parents[1] / '.github/workflows/merge-conflict-reconcile.yml'


class MergeConflictObserverWorkflowTest(unittest.TestCase):
    def test_pr_wakeup_is_unprivileged_and_preserves_activity_types(self):
        text = WORKFLOW.read_text()
        events = text.split('\non:\n', 1)[1].split('\npermissions:\n', 1)[0]
        self.assertNotRegex(events, r'(?m)^  pull_request_target:')
        self.assertRegex(events, r'(?m)^  pull_request:\s*$')
        activity = re.search(r'(?m)^    types: \[([^\]]+)\]', events)
        self.assertIsNotNone(activity)
        self.assertEqual(
            {item.strip() for item in activity.group(1).split(',')},
            {'opened', 'reopened', 'synchronize', 'edited', 'closed',
             'ready_for_review', 'converted_to_draft', 'labeled', 'unlabeled'},
        )
        for event in ('push', 'workflow_run', 'workflow_dispatch', 'schedule'):
            self.assertRegex(events, rf'(?m)^  {event}:')

    def test_caller_uses_read_only_permissions_and_pinned_central_workflow(self):
        text = WORKFLOW.read_text()
        permissions = text.split('\npermissions:\n', 1)[1].split('\n\n', 1)[0]
        self.assertEqual(
            {line.strip() for line in permissions.splitlines() if line.strip()},
            {'contents: read', 'pull-requests: read'},
        )
        self.assertNotRegex(text, r'(?m)^\s*secrets:\s*inherit\s*$')
        pinned_workflow = re.search(
            r'uses: edithatogo/repository-standards/\.github/workflows/'
            r'reusable-merge-conflict-reconcile\.yml@([0-9a-f]{40})',
            text,
        )
        revision = re.search(r'(?m)^\s+standards_revision: ([0-9a-f]{40})\s*$', text)
        self.assertIsNotNone(pinned_workflow)
        self.assertIsNotNone(revision)
        self.assertEqual(pinned_workflow.group(1), revision.group(1))


if __name__ == '__main__':
    unittest.main()
