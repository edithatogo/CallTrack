"""Keep the protected recovery aggregate on the verified repository runtime."""
from pathlib import Path
import re
import unittest


WORKFLOW = Path(__file__).resolve().parents[1] / '.github/workflows/strict-compose-ci.yml'


class RecoveryGateRuntimeTest(unittest.TestCase):
    def test_lifecycle_guests_use_the_qualified_ui_memory_budget(self):
        for workflow in (WORKFLOW, WORKFLOW.with_name('lifecycle-qualification.yml'),
                         WORKFLOW.with_name('shared-android-build-canary.yml')):
            with self.subTest(workflow=workflow.name):
                text = workflow.read_text()
                launch = text.index('emulator" -avd calltrack-qualification-api37 ')
                verify = text.index('scripts/qualify_parity_lifecycle.py', launch)
                boot = text[launch:verify]
                self.assertRegex(boot.split(' > ', 1)[0], r'\s-memory 6144\s')
                self.assertIn('free -m', boot)
                self.assertIn('shell cat /proc/meminfo', boot)

    def test_required_aggregate_uses_qualified_local_python(self):
        job = WORKFLOW.read_text().split('  slice:\n', 1)[1]
        job = re.split(r'^  [\w-]+:\s*$', job, maxsplit=1, flags=re.MULTILINE)[0]
        self.assertIn('if: always()', job)
        self.assertIn('needs: [compose-build, lifecycle-recovery, callback-crash-windows]', job)
        setup = job.index('python-version-file: .python-version')
        create = job.index('python -m venv .venv', setup)
        verify = job.index('.venv/bin/python scripts/verify_python_runtime.py', create)
        gate = job.index('.venv/bin/python scripts/recovery_ci_scope.py gate', verify)
        self.assertLess(verify, gate)
        self.assertIn('set -euo pipefail', job[setup:verify])
        self.assertNotRegex(job, r'^\s+python3? scripts/recovery_ci_scope\.py gate', )


if __name__ == '__main__':
    unittest.main()
