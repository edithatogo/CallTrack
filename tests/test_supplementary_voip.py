# SPDX-License-Identifier: Apache-2.0
"""Track 34 has no Android dependency and no path into the app."""
from pathlib import Path
import runpy
import unittest


class IsolatedDiscovery(unittest.TestCase):
    def test_misleading_and_withheld_notifications_never_authorise(self):
        study = runpy.run_path(str(Path(__file__).resolve().parents[1] / 'qualification/research/voip_fixture.py'))
        result = study['measure'](study['FIXTURES'])
        self.assertEqual({'true_positive': 2, 'false_positive': 1, 'false_negative': 2,
                          'true_negative': 1, 'caller_correct': 1, 'visible_caller_fields': 3,
                          'enterprise_withheld': 1, 'absolute_timing_errors_s': [3, 8],
                          'write_authorisations': 0}, result)
