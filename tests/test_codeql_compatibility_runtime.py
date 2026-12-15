"""Guard the independent diagnostic runtime and its shared Gradle expiry."""
from datetime import date
from pathlib import Path
import re
import unittest


WORKFLOW = (Path(__file__).resolve().parents[1] / '.github/workflows'
            / 'kotlin-codeql-compatibility.yml')


class CodeqlCompatibilityRuntimeTest(unittest.TestCase):
    def test_gradle_and_diagnostic_use_the_same_inclusive_utc_deadline(self):
        root = WORKFLOW.parents[2]
        path = 'gradle/codeql-compatibility-expiry.txt'
        settings = (root / 'settings.gradle').read_text()
        diagnostic = WORKFLOW.read_text()
        self.assertIn(f"def expiry = java.time.LocalDate.parse(file('{path}')", settings)
        self.assertIn('java.time.LocalDate.now(java.time.ZoneOffset.UTC).isAfter(expiry)', settings)
        self.assertIn('expires ${expiry} UTC', settings)
        self.assertIn(f'expiry_file = Path("{path}")', diagnostic)
        self.assertIn('expiry = datetime.date.fromisoformat(expiry_file.read_text', diagnostic)
        self.assertIn('datetime.datetime.now(datetime.timezone.utc).date() > expiry:', diagnostic)
        self.assertIn('"expires_utc": expiry.isoformat()', diagnostic)
        self.assertIn('for p in (str(expiry_file),', diagnostic)
        deadline = (root / path).read_text(encoding='ascii')
        self.assertEqual(date.fromisoformat(deadline.strip()).isoformat() + '\n', deadline)

    def test_selected_environment_is_verified_before_diagnostic(self):
        content = WORKFLOW.read_text()
        setup = content.index('uses: actions/setup-python@')
        selected = content.index('python-version-file: .python-version', setup)
        create = content.index('python -m venv .venv', selected)
        guard = content.index('.venv/bin/python scripts/verify_python_runtime.py', create)
        first = content.index('      - name: Verify ordinary and analysis compiler selections')
        self.assertLess(guard, first)
        self.assertIn('python-runtime.json', content[guard:first])
        self.assertIn('set -euo pipefail', content[selected:first])

    def test_both_acceptance_scripts_use_the_repository_environment(self):
        content = WORKFLOW.read_text()
        calls = re.findall(r'^\s+(\S*python3?) - <<\x27PY\x27$', content, re.MULTILINE)
        self.assertEqual(['.venv/bin/python', '.venv/bin/python'], calls)


if __name__ == '__main__':
    unittest.main()
