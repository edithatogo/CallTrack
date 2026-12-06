"""Keep both offline security events active for every branch and PR."""
from pathlib import Path
import re
import unittest


WORKFLOW = Path(__file__).resolve().parents[1] / '.github/workflows/offline-ai-security.yml'


def event_sections(text):
    lines = text.splitlines()
    start = lines.index('on:') + 1
    sections = {}
    current = None
    for line in lines[start:]:
        if line and not line[0].isspace() and not line.startswith('#'):
            break
        if not line.strip() or line.lstrip().startswith('#'):
            continue
        match = re.fullmatch(r'  ([a-z_]+):[ \t]*', line)
        if match:
            current = match.group(1)
            if current in sections:
                raise ValueError(f'duplicate event: {current}')
            sections[current] = []
        elif current is None:
            raise ValueError(f'unrecognized event configuration: {line}')
        else:
            sections[current].append(line.strip())
    return sections


class OfflineWorkflowEvents(unittest.TestCase):
    def test_push_and_pull_request_are_unfiltered(self):
        events = event_sections(WORKFLOW.read_text())
        self.assertEqual(events.get('push'), [], 'offline push scans must cover all branches')
        self.assertEqual(events.get('pull_request'), [], 'offline PR scans must remain unfiltered')

    def test_filtered_push_is_detected(self):
        events = event_sections('on:\n  push:\n    branches: [main]\n  pull_request:\n')
        self.assertNotEqual(events['push'], [])


if __name__ == '__main__':
    unittest.main()
