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
                    'params': {'withBaselineProfile': profile}, 'repeatIterations': 8}
            metrics = {'runs': [10, 12] * 4, 'median': 11, 'P95': 12}
            memory = {'memoryRssAnonMaxKb': {'runs': [100, 120] * 4, 'maximum': 120}}
            results.append(dict(case, name='coldStart', metrics={'timeToInitialDisplayMs': metrics, **memory}))
            results.append(dict(case, name='importHistoryScroll', metrics=memory,
                                sampledMetrics={'frameOverrunMs': metrics}))
            results.append(dict(case, name='historicalPreview',
                                metrics={'CallTrack.importHistorySumMs': metrics, **memory}))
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
        self.assertIn('10,000-row preview, median | 11.00 | 11.00', public_results)
        self.assertIn('Preview peak anonymous RSS | 120.00 | 120.00', public_results)
        self.assertNotIn('Private test fingerprint', public_results)
        self.assertNotIn('Local test model', public_results)
        self.assertEqual(json.loads((self.public / 'perfetto-sha256.json').read_text()),
                         [hashlib.sha256(trace.read_bytes()).hexdigest()])

    def test_missing_memory_or_import_prevents_receipt(self):
        (self.device_output / 'trace.perfetto-trace').write_bytes(b'fixture')
        original = self.measurements.read_text()
        for field in ('memoryRssAnonMaxKb', 'CallTrack.importHistorySumMs'):
            with self.subTest(field=field):
                data = json.loads(original)
                del data['benchmarks'][-1]['metrics'][field]
                self.measurements.write_text(json.dumps(data))
                self.assertNotEqual(self.run_report().returncode, 0)
                self.assertFalse(self.public.exists())

    def test_missing_traces_prevent_a_public_receipt(self):
        result = self.run_report()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn('No Perfetto traces found', result.stderr)
        self.assertFalse(self.public.exists())

    def test_compare_qualified_pairs_without_disclosing_device(self):
        baseline = self.output.parent / 'baseline'
        baseline.mkdir()
        (baseline / self.measurements.name).write_bytes(self.measurements.read_bytes())
        data = json.loads(self.measurements.read_text())
        cold = data['benchmarks'][0]['metrics']
        cold['timeToInitialDisplayMs'].update(median=9, runs=[8, 10] * 4)
        cold['memoryRssAnonMaxKb'].update(maximum=124, runs=[108, 124] * 4)
        self.measurements.write_text(json.dumps(data))

        def compare():
            return subprocess.run(
                [sys.executable, str(SCRIPT), str(self.output), '--baseline-output', str(baseline)],
                capture_output=True, text=True,
            )

        result = compare()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn('Cold start, median (ms) | No AOT | 11.00 | 9.00 | -2.00', result.stdout)
        self.assertIn('Startup peak anonymous RSS (KiB) | No AOT | 120.00 | 124.00 | +4.00', result.stdout)
        self.assertIn('History frame overrun, P95 (ms) | Packaged profile', result.stdout)
        self.assertNotIn('Local test model', result.stdout)
        self.assertNotIn('Private test fingerprint', result.stdout)
        data['context']['build']['fingerprint'] = 'Different firmware'
        self.measurements.write_text(json.dumps(data))
        self.assertIn('different device builds', compare().stderr)
        data['context']['build']['fingerprint'] = 'Private test fingerprint'
        data['benchmarks'][0]['repeatIterations'] = 1
        self.measurements.write_text(json.dumps(data))
        self.assertIn('incomplete measurements', compare().stderr)
        self.measurements.write_bytes((baseline / self.measurements.name).read_bytes())
        self.assertIn('distinct measurement files', compare().stderr)
