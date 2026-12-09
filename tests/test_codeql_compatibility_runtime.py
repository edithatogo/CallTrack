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

    def test_catalog_and_diagnostic_use_the_same_actual_compiler(self):
        import tomllib

        root = WORKFLOW.parents[2]
        catalog = tomllib.loads((root / 'gradle/libs.versions.toml').read_text())
        self.assertEqual('2.4.21', catalog['versions']['kotlin'])
        settings = (root / 'settings.gradle').read_text()
        self.assertNotIn('analysisCompiler', settings)
        self.assertNotIn('CALLTRACK_CODEQL_COMPATIBILITY_BUNDLE', settings)
        self.assertNotIn('CODE_SCANNING_IS_STEADY_STATE_DEFAULT_SETUP', settings)
        content = WORKFLOW.read_text()
        self.assertIn('"production_kotlin": "2.4.21", "analysis_kotlin": "2.4.21"', content)
        self.assertIn('"analysis_only_override": False', content)
        self.assertNotIn('CALLTRACK_CODEQL_COMPATIBILITY_BUNDLE:', content)
        self.assertIn('compiler="2.4.21"', content)
        prototype = (root / 'prototypes/multiplatform-ui/settings.gradle').read_text()
        self.assertIn("version('kotlin', '2.5.0')", prototype)

    def test_both_acceptance_scripts_use_the_repository_environment(self):
        content = WORKFLOW.read_text()
        calls = re.findall(r'^\s+(\S*python3?) - <<\x27PY\x27$', content, re.MULTILINE)
        self.assertEqual(['.venv/bin/python', '.venv/bin/python'], calls)


if __name__ == '__main__':
    unittest.main()
