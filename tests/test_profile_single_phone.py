# SPDX-License-Identifier: Apache-2.0
import base64
import json
import unittest

from scripts import profile_single_phone as profile


class ProfileTest(unittest.TestCase):
    token = "b" * 32

    def payload(self, mode="counters"):
        points = []
        for i, name in enumerate(profile.STAGES):
            point = {k: i + 10 for k in profile.FIELDS}
            point.update(stage=name, managed=1234, allocated=100 * i, freed=i * 10)
            points.append(point)
        return {"mode": mode, "points": points, "stacks": []}

    def encode(self, data):
        value = base64.urlsafe_b64encode(json.dumps(data).encode()).decode()
        return f'Broadcast completed: result=-1, data="{self.token}:{value}"'

    def test_requires_complete_ordered_token_bound_results(self):
        good = self.encode(self.payload())
        self.assertEqual("counters", profile.parse_report(good, self.token, "counters")["mode"])
        for row in [
            good.replace(self.token, "a" * 32),
            good.replace("result=-1", "result=0"),
            good[:-4],
            self.encode(self.payload("stacks")),
        ]:
            with self.assertRaises(ValueError):
                profile.parse_report(row, self.token, "counters")
        for key, value in [("stage", "x"), ("allocated", 0), ("rss", 0), ("cpu", -2), ("gc", None)]:
            data = self.payload()
            data["points"][2][key] = value
            with self.assertRaises(ValueError):
                profile.parse_report(self.encode(data), self.token, "counters")

    def test_stack_capture_requires_frames_and_is_kept_apart(self):
        data = self.payload("stacks")
        with self.assertRaises(ValueError):
            profile.parse_report(self.encode(data), self.token, "stacks")
        data["stacks"] = [["com.example.Foo.run(Foo.kt:42)"]]
        report = profile.parse_report(self.encode(data), self.token, "stacks")
        self.assertEqual(1, len(report["stacks"]))
        data["mode"] = "counters"
        with self.assertRaises(ValueError):
            profile.parse_report(self.encode(data), self.token, "counters")

    def test_repeated_preview_is_not_proof_of_collection(self):
        data = self.payload()
        data["points"][-1]["gc"] = data["points"][-4]["gc"]
        self.assertFalse(profile.collection_observed(data))
        data["points"][-1]["gc"] += 1
        self.assertTrue(profile.collection_observed(data))

    def test_profile_needs_matching_rehearsal_and_cleanup_for_each_build(self):
        hashes = {"baseline": "a", "optimised": "b", "mapping": "c"}
        record = {"guest": True, "complete": True, "apks": hashes, "before": {}}
        for name in profile.BUILDS:
            record[name] = [{"mode": "counters"}, {"mode": "stacks"}]
            record[name + "_recovery"] = True
            record[name + "_after"] = {}
        self.assertTrue(profile.verified_guest(record, hashes))
        for key in ("guest", "complete", "before", "optimised_recovery", "baseline_after"):
            self.assertFalse(
                profile.verified_guest({k: v for k, v in record.items() if k != key}, hashes)
            )
        self.assertFalse(profile.verified_guest(record, hashes | {"mapping": "different"}))
        record["baseline"].pop()
        self.assertFalse(profile.verified_guest(record, hashes))
