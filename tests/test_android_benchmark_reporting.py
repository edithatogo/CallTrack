# SPDX-License-Identifier: Apache-2.0
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / 'scripts' / 'report_android_benchmarks.py'


class BenchmarkReportingTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        root = Path(temporary.name)
        self.private = root / 'private'
        self.public = root / 'public'
        self.output = root / 'output'
        self.device_output = self.output / 'local-device'
        self.device_output.mkdir(parents=True)
        self.measurements = self.device_output / 'runner-benchmarkData.json'
        results = []
        for profile in ('false', 'true'):
            case = {'className': 'org.calltrack.benchmark.CallTrackBenchmark',
                    'params': {'withBaselineProfile': profile}, 'repeatIterations': 2}
            metrics = {'runs': [10, 12], 'median': 11, 'P95': 12}
            results.append(dict(case, name='coldStart', metrics={'timeToInitialDisplayMs': metrics}))
            results.append(dict(case, name='importHistoryScroll',
                                sampledMetrics={'frameOverrunMs': metrics}))
        self.measurements.write_text(json.dumps({
            'context': {'build': {'version': {'sdk': 37}, 'model': 'Local test model',
                                  'fingerprint': 'Private test fingerprint'}},
            'benchmarks': results,
        }), encoding='utf-8')

    def run_report(self):
        return subprocess.run(
            [sys.executable, str(SCRIPT), str(self.output), '--retain-to', str(self.private),
             '--receipt-dir', str(self.public)], capture_output=True, text=True,
        )

    def test_preserves_raw_bytes_and_publishes_only_results_and_hashes(self):
        trace = self.device_output / 'measured.perfetto-trace'
        trace.write_bytes(b'private trace fixture')
        result = self.run_report()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.private.stat().st_mode & 0o077, 0)
        for raw in (self.measurements, trace):
            self.assertEqual((self.private / raw.relative_to(self.output)).read_bytes(),
                             raw.read_bytes())
        self.assertEqual({path.name for path in self.public.iterdir()},
                         {'benchmark-results.md', 'perfetto-sha256.json'})
        public_results = (self.public / 'benchmark-results.md').read_text(encoding='utf-8')
        self.assertEqual(result.stdout, public_results)
        self.assertIn('Cold start, median', public_results)
        self.assertNotIn('Private test fingerprint', public_results)
        self.assertNotIn('Local test model', public_results)
        self.assertEqual(json.loads((self.public / 'perfetto-sha256.json').read_text()),
                         [hashlib.sha256(trace.read_bytes()).hexdigest()])

    def test_missing_traces_prevent_a_public_receipt(self):
        result = self.run_report()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn('No Perfetto traces found', result.stderr)
        self.assertFalse(self.public.exists())
