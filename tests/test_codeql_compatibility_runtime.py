"""The independent compatibility diagnostic must use the qualified interpreter."""
from pathlib import Path
import re
import unittest


WORKFLOW = (Path(__file__).resolve().parents[1] / '.github/workflows'
            / 'kotlin-codeql-compatibility.yml')


class CodeqlCompatibilityRuntimeTest(unittest.TestCase):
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
