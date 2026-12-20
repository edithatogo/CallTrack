# SPDX-License-Identifier: Apache-2.0
import unittest

from scripts import report_preview_profile as report


class ReportTest(unittest.TestCase):
    def test_inclusive_source_line_count_is_bounded_by_samples(self):
        row = "com.markobl.calllogsync.slice.Example.run(Example.kt:64)"
        other = "android.os.Example.call(Example.java:23)"
        frames = [["java.security.Android.apply(Native Method)", row, row], [other, row]]
        counts = report.locations(frames)
        self.assertEqual(2, counts["Example.kt:64"])
        self.assertEqual(1, len(counts))

    def test_trace_uses_relative_times_and_excludes_sensitive_metadata(self):
        row = {
            "points": [
                {k: 42 for k in report.FIELDS} | {"stage": "entry", "ns": 21000},
                {k: 43 for k in report.FIELDS} | {"stage": "ready", "ns": 23000},
            ],
            "stacks": [["private-marker"]],
        }
        events = report.trace_events(row, 1)
        self.assertEqual([0, 2], [x["ts"] for x in events if x["ph"] == "C"])
        self.assertEqual([2], [x["dur"] for x in events if x["ph"] == "X"])
        self.assertNotIn("private-marker", str(events))

    def test_waiting_is_separate_from_other_native_samples(self):
        self.assertTrue(report.parked(["jdk.internal.misc.Unsafe.park(Native Method)"]))
        self.assertFalse(report.parked(["libcore.crypto.Native.transform(Native Method)"]))

    def test_private_view_renders_source_counts_without_trusting_html(self):
        html = report.html_report(
            ["# Test", "## Baseline", "| File | Hits |", "|---|---:|", "| <script> | 4 |"]
        )
        self.assertNotIn("<script>", html)
        self.assertIn("&lt;script&gt;", html)
        self.assertIn("<table>", html)
        self.assertNotIn("https://", html)

    def test_retrace_source_hints_only_resolve_unambiguous_kotlin_files(self):
        self.assertEqual("Foo.kt:17", report.source_hint("Foo.java:17", {"Foo.kt"}))
        self.assertEqual("Foo.java:17", report.source_hint("Foo.java:17", {"Foo.kt", "Foo.java"}))
        self.assertEqual("Bar.java:2", report.source_hint("Bar.java:2", {"Foo.kt"}))
