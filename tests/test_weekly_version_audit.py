"""Guard the strict dependency audit's trigger and evidence retention."""
from pathlib import Path
import unittest


WORKFLOW = Path(__file__).resolve().parents[1] / '.github/workflows/weekly-version-audit.yml'


class WeeklyVersionAuditTest(unittest.TestCase):
    def test_workflow_change_triggers_main_audit(self):
        content = WORKFLOW.read_text()
        push = content.split('  push:\n', 1)[1].split('  schedule:\n', 1)[0]
        self.assertIn('    branches: [main]\n', push)
        self.assertIn("      - '.github/workflows/weekly-version-audit.yml'\n", push)
        self.assertIn("      - 'gradle/verification-metadata.xml'\n", push)

    def test_compiler_changes_receive_strict_audit_before_merge(self):
        content = WORKFLOW.read_text()
        pull = content.split('  pull_request:\n', 1)[1].split('  push:\n', 1)[0]
        self.assertIn('    branches: [main]\n', pull)
        self.assertIn("      - 'gradle/libs.versions.toml'\n", pull)
        self.assertIn("      - 'settings.gradle'\n", pull)

    def test_strict_audit_retains_reports_after_failure(self):
        content = WORKFLOW.read_text()
        audit = content.split('  audit:\n', 1)[1].split('  execution-issues:\n', 1)[0]
        self.assertIn('run: ./gradlew lintDebug -PstrictVersions=true --stacktrace', audit)
        self.assertNotIn('continue-on-error:', audit)
        retention = audit.split('      - name: Retain complete dependency freshness findings\n', 1)[1]
        self.assertIn('if: always()', retention)
        self.assertIn('app/build/reports/lint-results-debug.*', retention)
        self.assertIn('lint-results-debug.txt', retention)


if __name__ == '__main__':
    unittest.main()
