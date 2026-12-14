# SPDX-License-Identifier: Apache-2.0
import hashlib
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import Mock

from scripts import qualify_preview_retention as retention
from scripts.profile_single_phone import FIELDS, STAGES


def session(offset=0):
    points = []
    for i, stage in enumerate(STAGES):
        n = offset + i + 1
        point = dict.fromkeys(FIELDS, n)
        point.update(stage=stage, gc=n // 5, managed=(n % 5 + 1) * 1024, rss=50 + n % 5)
        points.append(point)
    return {"mode": "counters", "points": points}


class RetentionTest(unittest.TestCase):
    def test_continuity_checks_process_and_all_cumulative_values(self):
        a, b = session(), session(11)
        retention.check_next(a, b, "23", "23")
        for old, new in [("", ""), ("23", "24"), ("2 3", "2 3")]:
            with self.assertRaises(ValueError):
                retention.check_next(a, b, old, new)
        for key in retention.CUMULATIVE:
            broken = session(11)
            broken["points"][0][key] = 0
            with self.assertRaises(ValueError):
                retention.check_next(a, broken, "23", "23")
        with self.assertRaises(ValueError):
            retention.check_next(a, a, "23", "23")

    def test_reject_incomplete_or_no_collection(self):
        trials = [session(11 * i) for i in range(12)]
        for n in (2, 11, 13):
            with self.assertRaises(ValueError):
                retention.analyse(trials, n)
        for row in trials:
            for p in row["points"]:
                p["gc"] = 0
        with self.assertRaises(ValueError):
            retention.analyse(trials, 12)

    def test_observed_floors_include_collections_between_trials(self):
        trials = [session(11 * i) for i in range(12)]
        report = retention.analyse(trials, 12)
        self.assertEqual(36, report["previews"])
        self.assertEqual(26, report["collections"])
        self.assertEqual(54, report["sampled_max_rss_kb"])
        self.assertEqual(3, len(report["windows"]))
        self.assertEqual([1024] * 3, [w["managed_min"] for w in report["windows"]])
        self.assertEqual(26, sum(w["observed"] for w in report["windows"]))

    def test_no_collection_in_last_block_cannot_pass(self):
        trials = [session(len(STAGES) * i) for i in range(retention.ROUNDS)]
        for row in trials[8:]:
            for point in row["points"]:
                point["gc"] = trials[7]["points"][-1]["gc"]
        with self.assertRaisesRegex(ValueError, "No collection"):
            retention.analyse(trials, retention.ROUNDS)

    def guest(self):
        result = {"complete": True, "guest": True, "before": {}, "apks": {"mapping": "a" * 64}}
        for name in retention.BUILDS:
            result["apks"][name] = hashlib.sha256(name.encode()).hexdigest()
            result[name] = [session(), session(len(STAGES))]
            result[name + "_continuous"] = result[name + "_recovery"] = True
            result[name + "_after"] = {}
            result[name + "_analysis"] = retention.analyse(result[name], retention.REHEARSAL)
        return result

    def test_rehearsal_requires_build_identity_continuity_recovery_and_cleanup(self):
        result = self.guest()
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "retention.json"
            retention.save(path, result)
            self.assertTrue(retention.matches_guest(path, result["apks"]))
            self.assertFalse(retention.matches_guest(path, result["apks"] | {"baseline": "b" * 64}))
            for field in (
                "complete",
                "guest",
                "baseline_recovery",
                "optimised_continuous",
                "baseline_after",
                "optimised_analysis",
            ):
                retention.save(path, result | {field: None})
                self.assertFalse(retention.matches_guest(path, result["apks"]))

    def test_cold_capture_still_wraps_single_preview(self):
        device = Mock(spec=retention.Device)
        device.cold_launch.return_value = 37
        device.capture_preview.return_value = ("token", {"frames": 22})
        result = retention.Device.capture_trial(device, "counters")
        self.assertEqual(("token", {"cold_ms": 37, "frames": 22}), result)
        device.cold_launch.assert_called_once_with()
        device.capture_preview.assert_called_once_with("counters")

    def test_private_report_contains_all_checkpoints_and_excludes_inventory(self):
        result = self.guest()
        result["before"]["private.fixture"] = {"code": "secret"}
        for name in retention.BUILDS:
            result[name + "_after"] = result["before"]
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            retention.save(folder / "retention.json", result)
            for name in retention.BUILDS:
                (folder / (name + ".apk")).write_bytes(name.encode())
            retention.render(folder)
            html = (folder / "report.html").read_text()
            self.assertIn("Emulator rehearsal", html)
            self.assertEqual(3, html.count("<table>"))
            self.assertEqual(2, html.count("<polyline"))
            self.assertEqual(8, html.count("<circle "))
            self.assertIn("| Median | 0.05 | 0.05 |", (folder / "report.md").read_text())
            self.assertNotIn("private.fixture", html)
            self.assertNotIn("secret", html)
            self.assertNotIn("<script", html)
            for name in retention.BUILDS:
                trace = json.loads((folder / (name + ".trace.json")).read_text())["traceEvents"]
                self.assertEqual(2 * len(STAGES), sum(e["ph"] == "C" for e in trace))
                self.assertEqual(0, trace[0]["ts"])
                self.assertGreater(trace[-1]["ts"], trace[-2]["ts"])
            (folder / "optimised.apk").write_bytes(b"other")
            with self.assertRaises(ValueError):
                retention.render(folder)
