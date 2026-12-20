# SPDX-License-Identifier: Apache-2.0
import unittest
from unittest.mock import Mock

from scripts import qualify_single_phone as phone


class SinglePhoneTest(unittest.TestCase):
    def test_manifest_rejects_permission_creep_and_wrong_packages(self):
        good = (
            f"package: name='{phone.APP}' versionCode='14'\nsdkVersion:'37'\n"
            "targetSdkVersion:'37'\nuses-permission: name='android.permission.WAKE_LOCK'\n"
        )
        phone.validate_badging(good)
        for damaged in [
            good.replace(phone.APP, name) for name in (*phone.EXISTING, phone.PILOT)
        ] + [
            good + "application-debuggable\n",
            good.replace("targetSdkVersion:'37'", "targetSdkVersion:'36'"),
            good + "uses-permission: name='android.permission.INTERNET'\n",
            good + "uses-permission-sdk-23: name='android.permission.READ_CALL_LOG'\n",
            good + "uses-permission: name='android.permission.WRITE_CALENDAR'\n",
        ]:
            with self.assertRaises(ValueError):
                phone.validate_badging(damaged)

    def test_only_one_live_usb_device_for_phone(self):
        row = "unit device usb:2-1 product:unit model:unit transport_id:4"
        self.assertEqual("4", phone.transport(row, False))
        for inventory in (
            "",
            row + "\n" + row,
            row.replace("device", "unauthorized"),
            row.replace("unit device", "emulator-5586 device"),
            row.replace("usb:2-1 ", ""),
        ):
            with self.assertRaises(ValueError):
                phone.transport(inventory, False)

    def test_only_a_verified_owned_install_can_be_removed(self):
        for dirty in (None, "changed"):
            device = Mock()
            device.present.return_value = True
            device.digest.return_value = dirty
            with self.assertRaises(ValueError):
                phone.remove_owned(device, "approved")
            device.remove.assert_not_called()

    def test_no_replacement_or_cleanup_of_existing_package(self):
        device = Mock()
        device.present.return_value = True
        with self.assertRaises(ValueError):
            phone.install_new(device, "apk", "approved")
        device.install.assert_not_called()
        device.remove.assert_not_called()

    def test_uncertain_install_does_not_trigger_automatic_uninstall(self):
        device = Mock()
        device.present.return_value = False
        device.install.side_effect = TimeoutError()
        with self.assertRaises(TimeoutError):
            phone.install_new(device, "apk", "approved")
        device.remove.assert_not_called()
        device.install.assert_called_once()

    def test_results_must_belong_to_this_iteration(self):
        token = "0" * 32
        row = f'Broadcast completed: result=-1, data="{token}:12,18,0,0.5,18400"'
        self.assertEqual(18, phone.parse_sample(row, token)["frames"])
        for bad in (
            row.replace(token, "x"),
            row.replace("-1", "0"),
            row.replace("18,0", "0,0"),
            row.replace("0.5", "nan"),
            row.replace("18400", "0"),
            row.replace("12,", "0,"),
        ):
            with self.assertRaises(ValueError):
                phone.parse_sample(bad, token)

    def test_rehearsal_or_incomplete_run_cannot_become_phone_evidence(self):
        sample = {
            "cold_ms": 120,
            "preview_ms": 41,
            "frames": 18,
            "dropped": 0,
            "p95_ms": 1,
            "rss_kb": 12100,
        }
        data = {name: [sample.copy() for _ in range(8)] for name in phone.CASES}
        self.assertEqual(4, len(phone.summary(data, 8)))
        data[phone.CASES[0]].pop()
        with self.assertRaises(ValueError):
            phone.summary(data, 8)

    def test_phone_refuses_different_or_partial_rehearsal(self):
        hashes = {"baseline": "a", "optimised": "b"}
        proof = {
            "kind": "emulator-rehearsal",
            "completed": True,
            "clean": True,
            "baseline_paused_restart": True,
            "optimised_paused_restart": True,
            "apks": hashes,
            "samples": {case: [1] for case in phone.CASES},
        }
        self.assertTrue(phone.rehearsed(proof, hashes))
        for changes in (
            {"kind": "usb-app-only"},
            {"completed": False},
            {"clean": False},
            {"optimised_paused_restart": False},
            {"apks": {}},
            {"samples": {}},
        ):
            self.assertFalse(phone.rehearsed(proof | changes, hashes))

    def test_cleanup_on_measurement_failure_is_scoped_to_verified_app(self):
        import hashlib
        import json
        from pathlib import Path
        from tempfile import TemporaryDirectory

        device = Mock(rehearse=True)
        device.fixture.return_value = "Broadcast completed: result=-1"
        device.present.side_effect = [False, True, True, False]
        device.snapshot.return_value = {"original": "unchanged"}
        device.trial.side_effect = ValueError("No result")
        with TemporaryDirectory() as directory:
            path = Path(directory) / "test.apk"
            path.write_bytes(b"apk")
            digest = hashlib.sha256(path.read_bytes()).hexdigest()
            device.digest.return_value = digest
            proof = path.with_suffix(".json")
            with self.assertRaisesRegex(ValueError, "No result"):
                phone.qualify(device, {"baseline": path}, {"baseline": digest}, proof)
            device.remove.assert_called_once_with()
            self.assertEqual(2, device.snapshot.call_count)
            self.assertFalse(json.loads(proof.read_text())["completed"])

    def test_changed_installation_stops_the_next_build(self):
        import hashlib
        from pathlib import Path
        from tempfile import TemporaryDirectory

        device = Mock(rehearse=True)
        device.fixture.return_value = "Broadcast completed: result=-1"
        device.present.side_effect = [False, True, True, False]
        device.snapshot.side_effect = [{"original": "before"}, {"original": "changed"}]
        with TemporaryDirectory() as directory:
            path = Path(directory) / "test.apk"
            path.write_bytes(b"apk")
            digest = hashlib.sha256(path.read_bytes()).hexdigest()
            device.digest.return_value = digest
            device.trial.return_value = {}
            with self.assertRaisesRegex(ValueError, "Existing installation changed"):
                phone.qualify(
                    device,
                    {"baseline": path, "optimised": path},
                    {"baseline": digest},
                    path.with_suffix(".json"),
                )
            device.install.assert_called_once_with(path)

    def test_commands_are_restricted_to_a_fresh_owner_only_install(self):
        from unittest.mock import patch

        device = object.__new__(phone.Device)
        device.adb = ("adb", "-t", "1")
        with (
            patch.object(device, "ready"),
            patch.object(phone, "run", return_value="Success") as run,
        ):
            device.install("fresh.apk")
            run.assert_called_once_with(
                "adb", "-t", "1", "install", "-R", "--user", "0", "fresh.apk"
            )
            run.reset_mock()
            device.remove()
            run.assert_called_once_with("adb", "-t", "1", "uninstall", "--user", "0", phone.APP)

    def test_owner_snapshot_checks_both_original_packages_and_every_split(self):
        device = object.__new__(phone.Device)
        device.rehearse = False
        device.present = Mock(side_effect=lambda name=phone.APP: name in phone.EXISTING)
        dump = "versionCode=14 minSdk=37\nversionName=synthetic\nandroid.permission.READ_CALENDAR: granted=false"
        paths = "package:/data/app/fake/base.apk\npackage:/data/app/fake/split.apk"
        replies = [dump, paths, "a" * 64, "b" * 64]
        device.shell = Mock(side_effect=replies * 2)
        before = device.snapshot()
        self.assertEqual(set(phone.EXISTING), set(before))
        for package in phone.EXISTING:
            self.assertEqual(["a" * 64, "b" * 64], before[package]["sha256"])
            self.assertEqual(
                [("android.permission.READ_CALENDAR", "false")], before[package]["grants"]
            )
        device.present = Mock(return_value=True)
        with self.assertRaisesRegex(ValueError, "already present"):
            device.snapshot()
        device.present = Mock(return_value=False)
        with self.assertRaisesRegex(ValueError, "installation missing"):
            device.snapshot()

    def test_retired_development_data_requires_the_qualified_release(self):
        device = object.__new__(phone.Device)
        device.rehearse = False
        old, signed = phone.EXISTING
        device.present = Mock(side_effect=lambda name=phone.APP: name in phone.EXISTING)
        retained = (
            "pkg=null\nversionCode=14 targetSdk=37\n"
            "User 0: ceDataInode=111 deDataInode=222 installed=false\n"
            "User 10: ceDataInode=0 deDataInode=0 installed=false"
        )
        candidate = (
            "versionCode=1\nversionName=0.1.0\nandroid.permission.READ_CALENDAR: granted=true"
        )
        replies = {
            ("dumpsys", "package", old): retained,
            ("dumpsys", "package", signed): candidate,
            ("pm", "list", "packages", "--user", "all", old): "",
            (
                "pm",
                "list",
                "packages",
                "-u",
                "--user",
                "0",
                "--show-versioncode",
                old,
            ): f"package:{old} versionCode:14",
        }
        device.shell = Mock(side_effect=lambda *args: replies[args])
        device.hashes = Mock(return_value=[phone.QUALIFIED_RELEASE])
        before = device.snapshot()
        self.assertEqual("retained", before[old]["state"])
        self.assertEqual([phone.QUALIFIED_RELEASE], before[signed]["sha256"])
        device.hashes.assert_called_once_with(signed)
        replies["dumpsys", "package", old] = retained.replace("111", "112")
        self.assertNotEqual(before, device.snapshot())
        replies["dumpsys", "package", old] = retained
        for key, bad in [
            (("dumpsys", "package", old), retained.replace("111", "0")),
            (("dumpsys", "package", old), retained.replace("14", "15")),
            (("dumpsys", "package", old), retained.replace("installed=false", "installed=true")),
            (("dumpsys", "package", old), retained.split("User 0")[0]),
            (("pm", "list", "packages", "--user", "all", old), f"package:{old}"),
            (("pm", "list", "packages", "-u", "--user", "0", "--show-versioncode", old), ""),
            (("dumpsys", "package", signed), candidate.replace("0.1.0", "0.2.0")),
        ]:
            original = replies[key]
            replies[key] = bad
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                device.snapshot()
            replies[key] = original
        device.hashes.return_value = ["b" * 64]
        with self.assertRaisesRegex(ValueError, "release"):
            device.snapshot()

    def test_no_progress_with_granted_or_unconfirmed_notification_permission(self):
        device = object.__new__(phone.Device)
        for output in ("", "android.permission.POST_NOTIFICATIONS: granted=true"):
            device.shell = Mock(return_value=output)
            with self.assertRaisesRegex(ValueError, "permission must remain denied"):
                device.check_permissions()

    def test_process_high_water_and_anonymous_memory_are_distinct(self):
        token = "c" * 32
        row = f'Broadcast completed: result=-1, data="{token}:12,18,0,0.5,18400,33000,45000"'
        parsed = phone.parse_sample(row, token)
        self.assertEqual(
            (18400, 33000, 45000),
            tuple(parsed[k] for k in ("rss_kb", "total_rss_kb", "peak_rss_kb")),
        )
        for bad in ("0,45000", "10000,45000", "31000,12000", "33000,0", "33000"):
            with self.assertRaises(ValueError):
                phone.parse_sample(row.replace("33000,45000", bad), token)
        sample = parsed | {"cold_ms": 120}
        results = {case: [sample, sample | {"peak_rss_kb": 51000}] for case in phone.CASES}
        metrics = phone.summary(results, 2)[phone.CASES[0]]
        self.assertEqual(48000, metrics["peak_rss_kb"])
        self.assertEqual(33000, metrics["total_rss_kb"])
        del results[phone.CASES[0]][-1]["peak_rss_kb"]
        with self.assertRaises(ValueError):
            phone.summary(results, 2)

    def test_focus_requires_the_same_resumed_benchmark_window(self):
        header = "  ACTIVITY " + phone.COMPONENT + "CalendarSliceActivity 318 pid=120"
        ready = header + "\n    mResumed=true mStopped=false\n    mHasWindowFocus=true"
        self.assertTrue(phone.focused_launcher(ready))
        for invalid in (
            ready.replace("mResumed=true", "mResumed=false"),
            ready.replace("mHasWindowFocus=true", "mHasWindowFocus=false"),
            ready.replace("CalendarSliceActivity", "SinglePhoneActivity"),
            ready.replace(phone.APP, phone.EXISTING[0]),
            ready.replace("mHasWindowFocus", "\n  ACTIVITY other/.Window mHasWindowFocus"),
            "",
        ):
            with self.subTest(dump=invalid):
                self.assertFalse(phone.focused_launcher(invalid))

    def test_focus_preflight_runs_only_in_the_temporary_app_and_stops_before_sampling(self):
        from unittest.mock import patch

        device = object.__new__(phone.Device)
        component = phone.COMPONENT + "CalendarSliceActivity"
        device.ready = Mock()
        device.check_permissions = Mock()
        device.stop = Mock()
        header = "ACTIVITY " + component + " 318 pid=120\n mResumed=true mHasWindowFocus="
        device.shell = Mock(
            side_effect=[
                "Status: ok\nActivity: " + component,
                header + "false",
                header + "true",
            ]
        )
        with patch.object(phone.time, "sleep") as wait:
            device.wait_for_focus()
        wait.assert_called_once()
        self.assertEqual(device.shell.call_args_list[1].args, ("dumpsys", "activity", phone.APP))
        device.check_permissions.assert_called_once()
        device.stop.assert_called_once()

    def test_focus_timeout_prevents_starting_the_workload(self):
        from unittest.mock import patch

        device = object.__new__(phone.Device)
        device.ready = Mock()
        device.shell = Mock(
            return_value="Status: ok\nActivity: " + phone.COMPONENT + "CalendarSliceActivity"
        )
        with (
            patch.object(phone.time, "monotonic", side_effect=[0, 200]),
            self.assertRaisesRegex(ValueError, "focus"),
        ):
            device.wait_for_focus()
        device.shell.assert_called_once()

    def test_focus_timeout_removes_only_the_test_package_without_seeding(self):
        import hashlib
        import json
        from pathlib import Path
        from tempfile import TemporaryDirectory

        device = Mock(rehearse=True)
        device.present.side_effect = [False, True, True, False]
        device.snapshot.return_value = {"original": "unchanged"}
        device.wait_for_focus.side_effect = ValueError("No focus")
        with TemporaryDirectory() as directory:
            apk = Path(directory) / "test.apk"
            apk.write_bytes(b"apk")
            digest = hashlib.sha256(apk.read_bytes()).hexdigest()
            device.digest.return_value = digest
            proof = apk.with_suffix(".json")
            with self.assertRaisesRegex(ValueError, "No focus"):
                phone.qualify(
                    device, {"baseline": apk}, {"baseline": digest}, proof, wait_for_focus=True
                )
            device.fixture.assert_not_called()
            device.trial.assert_not_called()
            device.remove.assert_called_once_with()
            receipt = json.loads(proof.read_text())
            self.assertTrue(receipt["focus_preflight"])
            self.assertFalse(receipt["completed"])
            self.assertEqual(receipt["baseline_after"], receipt["before"])
