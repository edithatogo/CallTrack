"""Ensure the independent canary reuses only main's exact dependency artifact cache."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1] / '.github/workflows'


def cache_step(workflow):
    marker = '      - name: Restore verified-dependency artifact cache\n'
    start = workflow.index(marker)
    stop = workflow.index('      - name:', start + len(marker))
    return workflow[start:stop]


class SharedSliceCacheTest(unittest.TestCase):
    def test_producer_restores_same_exact_key_before_build(self):
        strict = (ROOT / 'strict-compose-ci.yml').read_text()
        canary = (ROOT / 'shared-android-build-canary.yml').read_text()
        producer, consumers = canary.split('\n  handoff-lifecycle:\n', 1)
        step = cache_step(producer)
        self.assertEqual(cache_step(strict), step)
        self.assertIn('path: ~/.gradle/caches/modules-2/files-2.1', step)
        self.assertLess(producer.index(step),
                        producer.index('      - name: Build and test the exact Android slice once'))
        self.assertNotIn('actions/cache/save@', canary)
        self.assertNotIn('restore-keys:', canary)
        self.assertNotIn('actions/cache/restore@', consumers)


if __name__ == '__main__':
    unittest.main()
