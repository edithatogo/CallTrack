# SPDX-License-Identifier: Apache-2.0
"""Verify the private qualification boundary without SDK tools or devices."""

import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from scripts import profile_single_phone as profiler
from scripts import qualify_single_phone as phone
from scripts import qualify_telecom_exclusion as telecom
from scripts import report_preview_profile as report


class PrivateQualificationTest(unittest.TestCase):
    def test_select_an_existing_direct_run_only(self):
        with tempfile.TemporaryDirectory() as temp:
            parent = Path(temp).resolve()
            trial = parent / "guest-01"
            trial.mkdir()
            for prefix in ("phone-", "guest-"):
                item = parent / (prefix + "test")
                item.mkdir()
                self.assertEqual(profiler.private_run(parent, item), item)
            alias = parent / "phone-link"
            alias.symlink_to(trial, target_is_directory=True)
            for value in (parent, parent / "guest-missing", trial / ".." / trial.name, alias):
                with self.subTest(value=value), self.assertRaises(ValueError):
                    profiler.private_run(parent, value)

    def test_reject_file_links_before_reading_or_overwriting(self):
        with tempfile.TemporaryDirectory() as temp:
            parent = Path(temp).resolve()
            trial = parent / "phone-123"
            trial.mkdir()
            outside = parent / "private"
            outside.write_text("unchanged")
            out = trial / "report.md"
            for link in (out.symlink_to, out.hardlink_to):
                link(outside)
                with self.assertRaises(ValueError):
                    profiler.private_run(parent, trial)
                out.unlink()
            self.assertEqual(outside.read_text(), "unchanged")

    def test_executes_qualified_sdk_tools_only(self):
        sdk = phone.ROOT / ".local/android-sdk"
        with patch.dict(os.environ, ANDROID_HOME="/unexpected"):
            self.assertEqual(phone.ADB, sdk / "platform-tools/adb")
            with patch.object(report.subprocess, "run") as launch:
                launch.return_value.stdout = ""
                report.retrace([], Path("mapping.txt"))
                self.assertEqual(
                    launch.call_args.args[0][0], sdk / "cmdline-tools/latest/bin/retrace"
                )
            for module in (phone, telecom):
                with (
                    self.subTest(module=module),
                    patch.object(module, "run", side_effect=RuntimeError("before SDK")) as run,
                    patch.object(phone, "check_payload"),
                ):
                    with self.assertRaisesRegex(RuntimeError, "before SDK"):
                        if module is phone:
                            phone.inspect_apk(Path(__file__))
                        else:
                            telecom.inspect(telecom.PEER, Path(__file__))
                    self.assertEqual(run.call_args.args[0], sdk / "build-tools/37.0.0/apksigner")
