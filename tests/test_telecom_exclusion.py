# SPDX-License-Identifier: Apache-2.0
import tempfile
import unittest
from pathlib import Path
from unittest.mock import Mock, patch

from scripts import qualify_telecom_exclusion as probe


class ExclusionTests(unittest.TestCase):
    def test_call_results_must_be_distinct_and_complete(self):
        fields = [
            f"INSTRUMENTATION_RESULT: {name}={digit * 64}"
            for name, digit in zip(probe.LABELS, "123", strict=True)
        ]
        success = "INSTRUMENTATION_CODE: -1"
        text = "\n".join([*fields, success])
        self.assertEqual(3, len(probe.parse_ids(text)))
        for broken in [
            text.replace(success, ""),
            text.replace("1" * 64, "2" * 64),
            text.replace(fields[1], ""),
            text + "\n" + fields[0],
        ]:
            with self.assertRaises(ValueError):
                probe.parse_ids(broken)

    def test_never_install_on_a_phone_or_occupied_guest(self):
        device = Mock(rehearse=False)
        with patch.object(probe, "run") as command:
            with self.assertRaises(ValueError):
                probe.qualify(device, None, None)
            device.shell.assert_not_called()
            device.rehearse = True
            device.shell.side_effect = ["1", "calltrack-17-peer-a", "ranchu"]
            device.snapshot.return_value = {"present": True}
            with self.assertRaises(ValueError):
                probe.qualify(device, None, None)
            command.assert_not_called()

    def test_only_peer_permission_is_allowed(self):
        good = f"package: name='{probe.PEER}'\nsdkVersion:'37'\ntargetSdkVersion:'37'\nuses-permission: name='android.permission.MANAGE_OWN_CALLS'"
        with (
            tempfile.TemporaryDirectory() as temp,
            patch.object(probe, "check_signer"),
            patch.object(probe, "run") as run,
            patch.dict(probe.os.environ, {"ANDROID_HOME": "/sdk"}),
        ):
            apk = Path(temp) / "fixture.apk"
            apk.write_bytes(b"fixture")
            run.side_effect = [
                "signer",
                good,
                "signer",
                good + "\nuses-permission: name='android.permission.INTERNET'",
            ]
            self.assertEqual(64, len(probe.inspect(probe.PEER, apk)))
            with self.assertRaises(ValueError):
                probe.inspect(probe.PEER, apk)

    def test_unexpected_install_response_still_cleans_verified_digest(self):
        import hashlib

        device = Mock(rehearse=True, adb=("adb", "-t", "test"))
        device.shell.side_effect = ["1", "calltrack-17-peer-a", "ranchu", "1"]
        device.snapshot.return_value = {}
        device.present.side_effect = [False, False, False, True, False, False, False]
        digest = hashlib.sha256(b"fixture").hexdigest()
        device.hashes.return_value = [digest]
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            apk = root / "app/build/outputs/apk/debug/app-debug.apk"
            apk.parent.mkdir(parents=True)
            apk.write_bytes(b"fixture")
            with (
                patch.object(probe, "ROOT", root),
                patch.object(probe, "inspect", return_value=digest),
                patch.object(probe, "run", side_effect=["uncertain", "Success"]) as call,
            ):
                with self.assertRaisesRegex(ValueError, "Fresh install failed"):
                    probe.qualify(device, None, root / "receipt.json")
                self.assertIn("-R", call.call_args_list[0].args)
                self.assertEqual(
                    ("uninstall", "--user", "0", probe.TARGET), call.call_args.args[-4:]
                )
                self.assertEqual(2, device.hashes.call_count)
