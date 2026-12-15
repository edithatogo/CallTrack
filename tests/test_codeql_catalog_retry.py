"""Bounded recovery for compiler-catalog configuration, never analysis."""
from pathlib import Path
import os
import subprocess
import tempfile
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / 'scripts/codeql_catalog_check.sh'


class CatalogRetryTest(unittest.TestCase):
    def run_case(self, mode, failure, second=0):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            out = root / 'codeql-compatibility'
            out.mkdir()
            (root / 'verify-kotlin-catalog.gradle').write_text('// synthetic init fixture\n')
            # Fake only the external Gradle process. Exercise the real shell wrapper.
            (root / 'gradlew').write_text('''#!/bin/sh
set -eu
printf '%s|%s|%s\\n' "$CALLTRACK_EXPECTED_COMPILER" "${CALLTRACK_CODEQL_COMPATIBILITY_BUNDLE:-}" "$*" >> calls
count=$(wc -l < calls)
if [ "$count" -eq 1 ]; then
    central="Could not HEAD 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-serialization/2.5.0/kotlin-serialization-2.5.0.pom'."
    rate_limit='Received status code 429 from server: Too Many Requests'
    forbidden='Received status code 403 from server: Forbidden'
    case "$FIXTURE_FAILURE" in
      head) printf '%s\\n' "    > $central" "        > $rate_limit"; exit 1;;
      forbidden) printf '%s\\n' "$central" "$forbidden"; exit 1;;
      mixed) printf '%s\\n' "$central" "$rate_limit" "$central" "$forbidden"; exit 1;;
      checksum) printf '%s\\n' "$central" "$rate_limit" 'Checksum mismatch'; exit 1;;
      other_host) printf '%s\\n' "$central" "Could not HEAD 'https://example.invalid/other.pom'." "$rate_limit"; exit 1;;
      unpaired) printf '%s\\n' "$central" "Connection failed" "$rate_limit"; exit 1;;
      rate) printf '%s\\n' "Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-serialization/2.5.0/kotlin-serialization-2.5.0.pom'." 'Received status code 429 from server: Too Many Requests'; exit 1;;
      other) printf '%s\\n' 'Dependency verification failed'; exit 1;;
      unrelated) printf '%s\\n' "Could not GET 'https://example.invalid/test.pom'." 'Received status code 429 from server: Too Many Requests'; exit 1;;
    esac
else
    if [ "$FIXTURE_SECOND" != 0 ]; then exit "$FIXTURE_SECOND"; fi
fi
printf '%s\\n' "Verified Kotlin catalog compiler: $CALLTRACK_EXPECTED_COMPILER"
''')
            # Avoid a real delay in the fault-injection fixture.
            (root / 'sleep').write_text('#!/bin/sh\nexit 0\n')
            (root / 'sleep').chmod(0o700)
            env = dict(os.environ, RUNNER_TEMP=str(root), PATH=str(root) + ':' + os.environ['PATH'],
                       FIXTURE_FAILURE=failure, FIXTURE_SECOND=str(second),
                       CALLTRACK_CODEQL_COMPATIBILITY_BUNDLE='unwanted-inherited-value')
            result = subprocess.run(['bash', str(SCRIPT), mode], cwd=root, env=env,
                                    capture_output=True, text=True, timeout=10)
            calls = (root / 'calls').read_text().splitlines() if (root / 'calls').is_file() else []
            logs = {p.name: p.read_text() for p in out.iterdir()}
            return result.returncode, calls, logs

    def test_rate_limit_retries_once_and_preserves_both_logs(self):
        code, calls, logs = self.run_case('production', 'rate')
        self.assertEqual(0, code)
        self.assertEqual(2, len(calls))
        self.assertTrue(all(c.startswith('2.5.0||') and c.endswith(' help') for c in calls))
        self.assertIn('429', logs['production-catalog-attempt-1.log'])
        self.assertIn('Verified Kotlin catalog compiler: 2.5.0', logs['production-catalog.log'])

    def test_analysis_selection_is_explicit(self):
        code, calls, logs = self.run_case('analysis', '')
        self.assertEqual(0, code)
        self.assertEqual(1, len(calls))
        self.assertTrue(calls[0].startswith('2.4.21|2.27.6|'))
        self.assertIn('Verified Kotlin catalog compiler: 2.4.21', logs['analysis-catalog.log'])

    def test_central_head_rate_limit_retries_only_catalog_once(self):
        code, calls, logs = self.run_case('production', 'head')
        self.assertEqual(0, code)
        self.assertEqual(2, len(calls))
        self.assertEqual(calls[0], calls[1])
        self.assertTrue(calls[0].endswith(' help'))
        self.assertIn('Could not HEAD', logs['production-catalog-attempt-1.log'])
        self.assertIn('429', logs['production-catalog-attempt-1.log'])
        self.assertIn('Verified Kotlin catalog compiler: 2.5.0', logs['production-catalog-attempt-2.log'])

    def test_other_failures_do_not_retry(self):
        for failure in ('other', 'unrelated', 'forbidden', 'mixed', 'checksum',
                        'other_host', 'unpaired'):
            with self.subTest(failure=failure):
                code, calls, logs = self.run_case('production', failure)
                self.assertNotEqual(0, code)
                self.assertEqual(1, len(calls))
                self.assertIn('production-catalog-attempt-1.log', logs)

    def test_failed_second_attempt_is_not_accepted(self):
        code, calls, logs = self.run_case('production', 'rate', second=7)
        self.assertNotEqual(0, code)
        self.assertEqual(2, len(calls))
        self.assertIn('production-catalog-attempt-2.log', logs)

    def test_unknown_mode_never_executes_gradle(self):
        code, calls, _ = self.run_case('arbitrary', '')
        self.assertNotEqual(0, code)
        self.assertEqual([], calls)


if __name__ == '__main__':
    unittest.main()
