# SPDX-License-Identifier: Apache-2.0
"""Run only the synthetic benchmark app. Keep receipts under .local/single-phone."""

import argparse
import hashlib
import json
import math
import os
import re
import secrets
import subprocess
import tempfile
import time
from pathlib import Path
from statistics import median

from scripts.verify_pilot_apk import PACKAGE as PILOT
from scripts.verify_pilot_apk import check_payload, check_signer

ROOT = Path(__file__).resolve().parents[1]
SDK = ROOT / ".local/android-sdk"
ADB = SDK / "platform-tools/adb"
BUILD_TOOLS = SDK / "build-tools/37.0.0"
APP = "org.calltrack.community.dev.benchmark"
EXISTING = ("org.calltrack.community.dev", "io.github.edithatogo.calltrack")
# Signed c2219dd1, verified in release_20261020/verification.md.
QUALIFIED_RELEASE = "2ff002382429a1d83be8babfc3f1c46eaa5c62a4d094a1b7bda53ca0934d063c"
COMPONENT = APP + "/com.markobl.calllogsync.slice."
CERT = "1fb724b184374c597a0289eacf573bb6c2fdf32e8a303067040783885107cd8c"
CASES = ("baseline-verify", "baseline-profile", "optimised-verify", "optimised-profile")
PERMISSIONS = {
    "android.permission." + name
    for name in (
        "RECEIVE_BOOT_COMPLETED",
        "POST_NOTIFICATIONS",
        "WAKE_LOCK",
        "ACCESS_NETWORK_STATE",
        "FOREGROUND_SERVICE",
    )
} | {APP + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def run(*args, timeout=60):
    result = subprocess.run(args, check=False, text=True, capture_output=True, timeout=timeout)
    require(
        result.returncode == 0,
        "Command failed during " + str(args[3] if args[1] == "-t" else args[1]),
    )
    return result.stdout.strip()


def validate_badging(text):
    lines = set(text.splitlines())
    require(
        re.findall(r"^package: name='([^']+)'", text, re.MULTILINE) == [APP]
        and {"sdkVersion:'37'", "targetSdkVersion:'37'"} <= lines
        and "application-debuggable" not in text,
        "Unexpected APK identity or SDK",
    )
    for line in lines:
        if line.startswith("uses-permission"):
            item = re.fullmatch(r"uses-permission: name='([^']+)'", line)
            require(item and item[1] in PERMISSIONS, "Unexpected benchmark permission")


def inspect_apk(file):
    tools = BUILD_TOOLS
    data = file.read_bytes()
    check_payload(data)
    check_signer(run(tools / "apksigner", "verify", "--verbose", "--print-certs", file), CERT)
    validate_badging(run(tools / "aapt", "dump", "badging", file))
    manifest = run(tools / "aapt", "dump", "xmltree", file, "AndroidManifest.xml")
    require(
        "android:sharedUserId" not in manifest and "android:debuggable" not in manifest,
        "Unsafe benchmark manifest",
    )
    for name in ("SinglePhoneActivity", "BenchmarkHistoryFixture"):
        blocks = [
            block
            for block in re.split(r"(?m)^\s*E: ", manifest)
            if f'"com.markobl.calllogsync.slice.{name}"' in block
        ]
        require(
            len(blocks) == 1
            and re.search(r'android:permission\([^)]+\)="android.permission.DUMP"', blocks[0]),
            "Missing protected benchmark component",
        )
    return hashlib.sha256(data).hexdigest()


def transport(text, rehearse):
    rows = [
        line.split()
        for line in text.splitlines()
        if line.strip() and not line.startswith("List of devices attached")
    ]
    if rehearse:
        rows = [row for row in rows if row[0] == "emulator-5586"]
    require(len(rows) == 1 and rows[0][1:2] == ["device"], "Need one authorised device")
    row = rows[0]
    if not rehearse:
        require(
            not row[0].startswith("emulator-") and any(v.startswith("usb:") for v in row),
            "Physical USB connection required",
        )
    ids = [v.partition(":")[2] for v in row if v.startswith("transport_id:")]
    require(len(ids) == 1 and ids[0].isdecimal(), "Missing unique ADB transport")
    return ids[0]


def install_new(device, file, digest):
    require(not device.present(), "Benchmark package already exists")
    device.install(file)
    require(device.present() and device.digest() == digest, "Install identity uncertain")


def remove_owned(device, digest):
    require(device.present() and digest and device.digest() == digest, "Cleanup identity uncertain")
    device.remove()
    require(not device.present(), "Cleanup unconfirmed")


def parse_sample(text, token):
    match = re.search(
        r'(?m)^Broadcast completed: result=-1, data="([a-f0-9]{32}):'
        r'([0-9.eE+-]+),(\d+),(\d+),([0-9.eE+-]+),(\d+)(?:,(\d+),(\d+))?"$',
        text,
    )
    require(match and match[1] == token, "Missing or stale app sample")
    preview, frames, dropped, overrun, rss = (
        float(match[2]),
        int(match[3]),
        int(match[4]),
        float(match[5]),
        int(match[6]),
    )
    require(
        math.isfinite(preview)
        and preview > 0
        and frames >= 10
        and math.isfinite(overrun)
        and rss > 0,
        "Incomplete in-app measurement",
    )
    memory = {}
    if match[7] is not None:
        total, peak = int(match[7]), int(match[8])
        require(rss <= total <= peak, "Invalid resident memory counters")
        memory = {"total_rss_kb": total, "peak_rss_kb": peak}
    return {
        **memory,
        "preview_ms": preview,
        "frames": frames,
        "dropped": dropped,
        "p95_ms": overrun,
        "rss_kb": rss,
    }


def summary(data, count):
    require(
        set(data) == set(CASES) and all(len(rows) == count for rows in data.values()),
        "Incomplete case matrix",
    )
    metrics = ("cold_ms", "preview_ms", "p95_ms", "rss_kb")
    # Keep existing five-field receipts readable. Never aggregate mixed formats.
    rows = [row for trials in data.values() for row in trials]
    if any("peak_rss_kb" in r or "total_rss_kb" in r for r in rows):
        require(
            all(
                0 < r["rss_kb"] <= r.get("total_rss_kb", 0) <= r.get("peak_rss_kb", 0) for r in rows
            ),
            "Incomplete peak memory matrix",
        )
        metrics += ("total_rss_kb", "peak_rss_kb")
    return {
        case: {
            **{key: median(row[key] for row in rows) for key in metrics},
            "frames": sum(row["frames"] for row in rows),
            "dropped_callbacks": sum(row["dropped"] for row in rows),
        }
        for case, rows in data.items()
    }


def focused_launcher(dump):
    """Only accept focus reported by the resumed synthetic launcher itself."""
    target = COMPONENT + "CalendarSliceActivity"
    for activity in re.split(r"(?m)^[ \t]*ACTIVITY[ \t]+", dump)[1:]:
        if (
            activity.split(maxsplit=1)[:1] == [target]
            and re.search(r"\bmResumed=true\b", activity)
            and re.search(r"\bmHasWindowFocus=true\b", activity)
        ):
            return True
    return False


class Device:
    def __init__(self, rehearse):
        self.rehearse = rehearse
        self.adb = (ADB, "-t", transport(run(ADB, "devices", "-l"), rehearse))
        require(self.shell("getprop", "ro.build.version.sdk") == "37", "Android 17 required")
        virtual = self.shell("getprop", "ro.boot.qemu")
        if rehearse:
            require(
                virtual == "1"
                and self.shell("getprop", "ro.boot.qemu.avd_name") == "calltrack-17-peer-a",
                "Unexpected rehearsal emulator",
            )
        else:
            require(
                virtual in ("", "0") and self.shell("getprop", "ro.kernel.qemu") in ("", "0"),
                "Emulators cannot supply phone evidence",
            )
        self.ready()

    def shell(self, *args):
        return run(*self.adb, "shell", *args)

    def ready(self):
        require(self.shell("am", "get-current-user") == "0", "Owner session required")
        policy = self.shell("dumpsys", "window", "policy")
        require(
            re.search(r"(?m)^\s*showing=false$", policy)
            and re.search(r"(?m)^\s*inputRestricted=false$", policy),
            "Unlock device first",
        )

    def present(self, package=APP):
        lines = self.shell("pm", "list", "packages", "-u", "--user", "all", package).splitlines()
        require(
            all(line.startswith("package:" + package) for line in lines),
            "Uncertain package inventory",
        )
        return "package:" + package in lines

    def hashes(self, package):
        paths = self.shell("pm", "path", "--user", "0", package).splitlines()
        require(
            paths
            and all(
                re.fullmatch(r"package:/data/app/[a-zA-Z0-9._~+=/-]+\.apk", p)
                and ".." not in p.split("/")
                for p in paths
            ),
            "Invalid install path",
        )
        digests = []
        for path in paths:
            sha = self.shell("sha256sum", path.removeprefix("package:")).partition(" ")[0]
            require(re.fullmatch("[a-f0-9]{64}", sha), "Invalid installed APK digest")
            digests.append(sha)
        return sorted(digests)

    def digest(self):
        values = self.hashes(APP)
        require(len(values) == 1, "Unexpected split APK")
        return values[0]

    def retained_development_data(self, dump):
        """Recognise only the retired build's data record. Never open its files."""
        old = EXISTING[0]
        owner = re.findall(
            r"(?m)^\s*User 0: ceDataInode=([1-9]\d*) deDataInode=([1-9]\d*) [^\n]*?installed=false\b",
            dump,
        )
        require(
            len(owner) == 1
            and re.findall(r"\bversionCode=(\d+)", dump) == ["14"]
            and not re.search(r"\binstalled=true\b", dump)
            and self.shell("pm", "list", "packages", "--user", "all", old) == ""
            and self.shell("pm", "list", "packages", "-u", "--user", "0", "--show-versioncode", old)
            == f"package:{old} versionCode:14",
            "Cannot confirm retired development data",
        )
        marker = hashlib.sha256("/".join(owner[0]).encode()).hexdigest()
        return {"state": "retained", "code": "14", "directory_marker": marker}

    def snapshot(self):
        require(
            not self.present(PILOT)
            and not self.present("org.calltrack.benchmark")
            and not self.present(),
            "Pilot or test package already present",
        )
        snapshot = {}
        for package in EXISTING:
            if self.rehearse and not self.present(package):
                continue
            require(self.present(package), "Expected installation missing")
            dump = self.shell("dumpsys", "package", package)
            if (
                not self.rehearse
                and package == EXISTING[0]
                and re.search(r"(?m)^\s*pkg=null\s*$", dump)
            ):
                snapshot[package] = self.retained_development_data(dump)
                continue
            code = re.search(r"\bversionCode=(\d+)", dump)
            name = re.search(r"\bversionName=(\S+)", dump)
            grants = sorted(re.findall(r"([\w.]+): granted=(true|false)", dump))
            require(code and name and grants, "Incomplete existing app readback")
            snapshot[package] = {
                "sha256": self.hashes(package),
                "code": code[1],
                "name": name[1],
                "grants": grants,
            }
        if snapshot.get(EXISTING[0], {}).get("state") == "retained":
            signed = snapshot[EXISTING[1]]
            require(
                signed["sha256"] == [QUALIFIED_RELEASE]
                and signed["code"] == "1"
                and signed["name"] == "0.1.0",
                "Expected qualified release after development app retirement",
            )
        return snapshot

    def check_permissions(self):
        dump = self.shell("dumpsys", "package", APP)
        require(
            "android.permission.POST_NOTIFICATIONS: granted=false" in dump,
            "Notification permission must remain denied",
        )

    def install(self, file):
        self.ready()
        require(
            run(*self.adb, "install", "-R", "--user", "0", file).endswith("Success"),
            "Fresh install failed",
        )

    def remove(self):
        require(run(*self.adb, "uninstall", "--user", "0", APP) == "Success", "Uninstall failed")

    def fixture(self, *args):
        text = self.shell(
            "am",
            "broadcast",
            "--user",
            "0",
            "--include-stopped-packages",
            "-n",
            COMPONENT + "BenchmarkHistoryFixture",
            *args,
        )
        require(
            re.search(r"(?m)^Broadcast completed: result=-1(?:,|$)", text),
            "Benchmark fixture did not finish successfully",
        )
        return text

    def stop(self):
        self.shell("am", "force-stop", "--user", "0", APP)
        require(self.shell("pidof", APP, ";", "echo", "$?") == "1", "App exit unconfirmed")

    def check_paused(self):
        for step in ("seed", "verify", "reopen"):
            self.stop()
            result = self.fixture("--es", "checkpoint", step)
            require(result.endswith(f'data="{step}"'), "Paused route check failed")

    def compile(self, mode):
        self.stop()
        if mode == "speed-profile":
            result = self.shell(
                "am",
                "broadcast",
                "--user",
                "0",
                "--include-stopped-packages",
                "-a",
                "androidx.profileinstaller.action.INSTALL_PROFILE",
                "-n",
                APP + "/androidx.profileinstaller.ProfileInstallReceiver",
            )
            require(result.endswith("result=1"), "Profile installation failed")
            self.stop()
        require(
            self.shell("cmd", "package", "compile", "-m", mode, "-f", APP) == "Success",
            "Package compilation failed",
        )
        art = self.shell("pm", "art", "dump", APP)
        require(f"[status={mode}]" in art, "Unexpected compilation mode")

    def trial(self):
        return self.capture_trial()[1]

    def capture_trial(self, profile=None):
        require(profile in (None, "counters", "stacks"), "Unknown profiling mode")
        elapsed = self.cold_launch()
        token, sample = self.capture_preview(profile)
        return token, {"cold_ms": elapsed, **sample}

    def wait_for_focus(self):
        # This optional preflight precedes seeding and compilation. Never send input
        # or discard the in-app focus checks around the measured scroll.
        self.ready()
        launcher = COMPONENT + "CalendarSliceActivity"
        info = self.shell("am", "start", "-W", "--user", "0", "-n", launcher)
        require("Status: ok" in info and launcher in info, "Benchmark preflight failed")
        print("Waiting for benchmark window focus before compilation", flush=True)
        deadline = time.monotonic() + 150
        while time.monotonic() < deadline:
            if focused_launcher(self.shell("dumpsys", "activity", APP)):
                self.ready()
                self.check_permissions()
                self.stop()
                return
            time.sleep(2)
        raise ValueError("Benchmark window did not receive focus before sampling")

    def cold_launch(self):
        self.ready()
        self.stop()
        args = ("am", "start", "-W", "--user", "0", "-n")
        cold = self.shell(*args, COMPONENT + "CalendarSliceActivity")
        elapsed = re.search(r"(?m)^TotalTime: (\d+)$", cold)
        require(
            "Status: ok" in cold
            and "LaunchState: COLD" in cold
            and COMPONENT + "CalendarSliceActivity" in cold
            and elapsed
            and int(elapsed[1]) > 0,
            "Missing cold startup measurement",
        )
        return int(elapsed[1])

    def capture_preview(self, profile, *, replace=False):
        require(profile in (None, "counters", "stacks"), "Unknown profiling mode")
        flags = ("--activity-clear-top",) if replace else ()
        args = ("am", "start", "-W", "--user", "0", *flags, "-n")
        token = secrets.token_hex(16)
        extra = ("--es", "profile", profile) if profile else ()
        result = self.shell(
            *args, COMPONENT + "SinglePhoneActivity", "--es", "trial", token, *extra
        )
        require(
            "Status: ok" in result and COMPONENT + "SinglePhoneActivity" in result,
            "Synthetic history activity failed",
        )
        deadline = time.monotonic() + 18
        time.sleep(3.5)
        while time.monotonic() < deadline:
            result = self.fixture("--ez", "sample", "true")
            if token in result:
                return token, parse_sample(result, token)
            time.sleep(0.5)
        raise ValueError("App did not return a current trial")


def qualify(device, files, hashes, receipt, *, wait_for_focus=False):
    count = 1 if device.rehearse else 8
    data = {}
    record = {
        "kind": "emulator-rehearsal" if device.rehearse else "usb-app-only",
        "apks": hashes,
        "samples": data,
        "clean": False,
        "completed": False,
        "focus_preflight": wait_for_focus,
    }
    before = record["before"] = device.snapshot()

    def save(event):
        record["stage"] = event
        record.setdefault("timeline", []).append((time.time_ns(), event))
        temp = receipt.with_suffix(".tmp")
        temp.write_text(json.dumps(record, indent=2) + "\n")
        temp.replace(receipt)
        print(event, flush=True)

    for build, file in files.items():
        device.ready()
        require(hashlib.sha256(file.read_bytes()).hexdigest() == hashes[build], "APK changed")
        save(build + " installing")
        install_new(device, file, hashes[build])
        try:
            device.check_permissions()
            save(build + " installed and verified")
            if wait_for_focus:
                save(build + " waiting for focus")
                device.wait_for_focus()
                save(build + " preflight stopped")
            require(device.fixture().endswith("result=-1"), "Unexpected history seed result")
            for suffix, mode in [("verify", "verify"), ("profile", "speed-profile")]:
                case = f"{build}-{suffix}"
                device.compile(mode)
                rows = data[case] = []
                for i in range(count):
                    rows.append(device.trial())
                    save(f"{case} {i + 1}/{count}")
            device.check_paused()
            record[build + "_paused_restart"] = True
        finally:
            remove_owned(device, hashes[build])
            record[build + "_after"] = device.snapshot()
            require(record[build + "_after"] == before, "Existing installation changed")
            save(build + " removed and original packages verified")
    record["clean"] = True
    record["medians"] = summary(data, count)
    record["completed"] = True
    save(record["kind"] + " complete")


def rehearsed(proof, hashes):
    samples = proof.get("samples", {})
    return (
        proof.get("kind") == "emulator-rehearsal"
        and proof.get("completed") is True
        and proof.get("clean") is True
        and proof.get("apks") == hashes
        and proof.get("baseline_paused_restart") is True
        and proof.get("optimised_paused_restart") is True
        and set(samples) == set(CASES)
        and all(len(rows) == 1 for rows in samples.values())
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--rehearse", action="store_true")
    mode.add_argument("--phone", action="store_true")
    parser.add_argument(
        "--build", type=Path, help="Private directory containing false/ and true/ APKs"
    )
    parser.add_argument(
        "--wait-for-focus",
        action="store_true",
        help="Wait for the test app to receive focus before seeding each build",
    )
    args = parser.parse_args()
    os.umask(0o077)
    root = ROOT / ".local/single-phone"
    build_root = (args.build or root).resolve()
    require(build_root.is_relative_to(root.resolve()), "Use private benchmark builds")
    device = Device(args.rehearse)
    folder = Path(tempfile.mkdtemp(dir=root, prefix="rehearsal-" if args.rehearse else "usb-"))
    files = {}
    for build, flag in [("baseline", "false"), ("optimised", "true")]:
        files[build] = folder / (build + ".apk")
        files[build].write_bytes((build_root / flag / "app-benchmark.apk").read_bytes())
    hashes = {build: inspect_apk(file) for build, file in files.items()}
    require(len(set(hashes.values())) == 2, "Expected distinct builds")
    if args.phone:
        require(
            any(
                rehearsed(json.loads(path.read_text()), hashes)
                for path in sorted(root.glob("rehearsal-*/receipt.json"), reverse=True)
            ),
            "Rehearse these exact APKs with successful cleanup first",
        )
    print("Private receipt directory", folder.name)
    qualify(device, files, hashes, folder / "receipt.json", wait_for_focus=args.wait_for_focus)


if __name__ == "__main__":
    main()
