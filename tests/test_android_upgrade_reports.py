# SPDX-License-Identifier: Apache-2.0
import unittest

from scripts import report_android_benchmarks as performance
from scripts import report_android_upgrade as upgrade


class AndroidUpgradeReportTest(unittest.TestCase):
    def test_transitive_material_change_and_added_and_removed_libraries(self):
        bom = 'androidx.compose:compose-bom'
        material = 'androidx.compose.material3:material3-android'
        base = {bom: '2026.10.00', material: '1.5.0', 'androidx.lifecycle:old': '2.10.0'}
        candidate = {bom: '2026.10.00', material: '1.5.1', 'androidx.room3:room3': '3.0.3'}
        table = upgrade.report(base, candidate)
        self.assertIn(f'`{material}` | 1.5.0 | 1.5.1', table)
        self.assertIn('/releases/compose-material3)', table)
        self.assertIn('`androidx.lifecycle:old` | 2.10.0 | —', table)
        self.assertIn('`androidx.room3:room3` | — | 3.0.3', table)
        self.assertNotIn(bom, table)
        self.assertIn('unchanged', upgrade.report(base, base))

    def test_kotlin_formatter_release_notes(self):
        table = upgrade.report({'org.jetbrains.kotlinx:ktfmt': '0.65'},
                               {'org.jetbrains.kotlinx:ktfmt': '0.65.1'})
        self.assertIn('https://github.com/Kotlin/ktfmt/releases', table)

    def test_wrapper_links_to_the_selected_distribution(self):
        table = upgrade.report({'org.gradle:gradle': '9.9.2'}, {'org.gradle:gradle': '9.9.3'})
        self.assertIn('https://docs.gradle.org/9.9.3/release-notes.html', table)


class AndroidBenchmarkReportTest(unittest.TestCase):
    def sample(self):
        cases = []
        for method, (group, metric, statistic, _) in performance.MEASURES.items():
            for profile in ('true', 'false'):
                runs = [[1, 2], [3, 4]] if group == 'sampledMetrics' else [1, 2]
                runs *= 4
                memory = {'memoryRssAnonMaxKb': {'runs': [1, 2] * 4, 'maximum': 2}}
                cases.append({'name': f'{method}[withBaselineProfile={profile}]',
                              'params': {'withBaselineProfile': profile},
                              'className': 'org.calltrack.benchmark.CallTrackBenchmark',
                              'repeatIterations': 8, group: {metric: {statistic: 1.5, 'runs': runs}}})
                cases[-1].setdefault('metrics', {}).update(memory)
        return {'context': {'build': {'model': 'Fixture', 'fingerprint': 'fixture',
                                      'version': {'sdk': 37}}}, 'benchmarks': cases}

    def test_both_measures_and_profiles_present(self):
        summary = performance.report(self.sample())
        self.assertIn('Cold start, median | 1.50 | 1.50', summary)
        self.assertIn('History frame overrun, P95 | 1.50 | 1.50', summary)

    def test_incomplete_and_dry_runs_cannot_be_reported_as_measurements(self):
        data = self.sample()
        data['benchmarks'].pop()
        with self.assertRaisesRegex(ValueError, 'Missing profile comparison'):
            performance.report(data)
        data = self.sample()
        data['benchmarks'][0]['repeatIterations'] = 1
        with self.assertRaisesRegex(ValueError, 'incomplete measurements'):
            performance.report(data)
