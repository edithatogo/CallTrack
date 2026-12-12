"""Independent analysis must establish successful execution and compiler identity."""
import unittest

from scripts.codeql_sarif_summary import summarize


def fixture():
    return {'version': '2.1.0', 'runs': [{
        'tool': {'driver': {'name': 'CodeQL', 'semanticVersion': '2.27.6'}},
        'results': [],
        'invocations': [{'executionSuccessful': True, 'toolExecutionNotifications': [
            {'level': 'none'}, {'level': 'note'}]}],
        'properties': {'metricResults': [{
            'ruleId': 'java/telemetry/extraction-information',
            'message': {'text': 'Kotlin Compiler Version: 2.4.21'}, 'value': 1}]},
    }]}


class CodeqlSarifSummaryTest(unittest.TestCase):
    def run_case(self, payload):
        report = summarize(payload, codeql='2.27.6', compiler='2.4.21')
        return int(bool(report['validation_errors'])), report

    def test_clean_report_records_actual_compiler_and_tool(self):
        code, report = self.run_case(fixture())
        self.assertEqual(0, code)
        self.assertEqual(['2.4.21'], report['observed_compilers'])
        self.assertEqual(['2.27.6'], report['observed_codeql_versions'])
        self.assertEqual(0, report['findings'])
        self.assertEqual(0, report['warning_or_error_notifications'])
        self.assertEqual([], report['validation_errors'])

    def test_failed_or_missing_invocation_cannot_be_clean(self):
        for invocations in ([], [{}], [{'executionSuccessful': False}]):
            with self.subTest(invocations=invocations):
                payload = fixture()
                payload['runs'][0]['invocations'] = invocations
                code, report = self.run_case(payload)
                self.assertNotEqual(0, code)
                self.assertTrue(report['validation_errors'])

    def test_configuration_and_execution_warnings_fail(self):
        for key in ('toolExecutionNotifications', 'toolConfigurationNotifications'):
            for notification in ({'level': 'warning'}, {'level': 'error'}, {}):
                with self.subTest(key=key, notification=notification):
                    payload = fixture()
                    payload['runs'][0]['invocations'][0][key] = [notification]
                    code, report = self.run_case(payload)
                    self.assertNotEqual(0, code)
                    self.assertEqual(1, report['warning_or_error_notifications'])

    def test_no_findings_does_not_prove_compiler_identity(self):
        for metrics in ([], [{'ruleId': 'java/telemetry/extraction-information',
                              'message': {'text': 'Kotlin Compiler Version: 2.5.0'}, 'value': 1}]):
            with self.subTest(metrics=metrics):
                payload = fixture()
                payload['runs'][0]['properties']['metricResults'] = metrics
                code, report = self.run_case(payload)
                self.assertNotEqual(0, code)
                self.assertTrue(report['validation_errors'])

    def test_wrong_tool_version_fails(self):
        payload = fixture()
        payload['runs'][0]['tool']['driver']['semanticVersion'] = '2.27.5'
        code, report = self.run_case(payload)
        self.assertNotEqual(0, code)
        self.assertTrue(report['validation_errors'])

    def test_findings_still_fail(self):
        payload = fixture()
        payload['runs'][0]['results'] = [{'ruleId': 'java/example'}]
        code, report = self.run_case(payload)
        self.assertNotEqual(0, code)
        self.assertEqual(1, report['findings'])

    def test_missing_results_or_runs_is_not_clean(self):
        for payload in ({'version': '2.1.0', 'runs': []}, fixture()):
            if payload['runs']:
                del payload['runs'][0]['results']
            code, report = self.run_case(payload)
            self.assertNotEqual(0, code)
            self.assertTrue(report['validation_errors'])


if __name__ == '__main__':
    unittest.main()
