# SPDX-License-Identifier: Apache-2.0
"""Exercise the self-contained history peer on the isolated CallTrack AVD only."""

import argparse
import hashlib
import json
import os
import re
import secrets
import tempfile
from pathlib import Path

from scripts.qualify_single_phone import CERT, EXISTING, ROOT, Device, require, run
from scripts.verify_pilot_apk import check_signer

PEER = "org.calltrack.qualification.voip"
TARGET = EXISTING[0]
RUNNER = TARGET + ".test"
SELECTOR = "com.markobl.calllogsync.slice.TelecomExclusionNativeTest#"
TOOLS = "build-tools/37.0.0"
LABELS = ("first", "excluded", "last")


def inspect(package, apk):
    tools = Path(os.environ["ANDROID_HOME"]) / TOOLS
    before = hashlib.sha256(apk.read_bytes()).hexdigest()
    check_signer(run(tools / "apksigner", "verify", "--verbose", "--print-certs", apk), CERT)
    text = run(tools / "aapt", "dump", "badging", apk)
    require(re.findall(r"^package: name='([^']+)'", text, re.MULTILINE) == [package], "Wrong APK")
    if package == PEER:
        permitted = ["uses-permission: name='android.permission.MANAGE_OWN_CALLS'"]
        require(
            [s for s in text.splitlines() if s.startswith("uses-permission")] == permitted,
            "Unexpected peer permission",
        )
        require(
            {"sdkVersion:'37'", "targetSdkVersion:'37'"} <= set(text.splitlines()), "Wrong peer SDK"
        )
    return before


def parse_ids(output):
    require(re.search(r"(?m)^INSTRUMENTATION_CODE: -1$", output), "Synthetic calls did not finish")
    ids = []
    for name in LABELS:
        values = re.findall(rf"(?m)^INSTRUMENTATION_RESULT: {name}=([0-9a-f]{{64}})$", output)
        require(len(values) == 1, "Missing or ambiguous call result")
        ids.append(values[0])
    require(len(set(ids)) == 3, "Expected three independent calls")
    return ids


def exercise(device, result):
    token = secrets.token_hex(16)
    args = ["-e", "fixtureToken", token]

    def test(name):
        text = device.shell(
            "am",
            "instrument",
            "-w",
            *args,
            "-e",
            "class",
            SELECTOR + name,
            RUNNER + "/androidx.test.runner.AndroidJUnitRunner",
        )
        if "OK (1 test)" not in text:
            lines = re.findall(r"TelecomExclusionNativeTest\.kt:(\d+)", text)
            raise ValueError(f"{name} failed at lines {lines[:3]}")
        result[name] = True
        print(name, "passed", flush=True)

    for permission in ("READ_CALL_LOG", "READ_CALENDAR", "WRITE_CALENDAR"):
        device.shell("pm", "grant", "--user", "0", TARGET, "android.permission." + permission)
    test("callbackRegistrationAloneDoesNotProveHistory")
    output = device.shell("am", "instrument", "-w", *args, PEER + "/.Fixture")
    problem = re.search(r"(?m)^INSTRUMENTATION_RESULT: failure=([a-z]+ [a-zA-Z]+)$", output)
    if problem:
        raise ValueError("Synthetic peer stopped at " + problem[1])
    ids = parse_ids(output)
    for label, value in zip(LABELS, ids, strict=True):
        args.extend(["-e", label, value])
    result["local_calls"] = len(ids)
    try:
        test("onlyIncludedCallsCanBeReviewedAndDelivered")
    finally:
        test("cleanupPeerHistory")


def qualify(device, peer, receipt):
    base = ROOT / "app/build/outputs/apk"
    files = {
        TARGET: base / "debug/app-debug.apk",
        RUNNER: base / "androidTest/debug/app-debug-androidTest.apk",
        PEER: peer,
    }
    require(
        device.rehearse
        and device.shell("getprop", "ro.boot.qemu") == "1"
        and device.shell("getprop", "ro.boot.qemu.avd_name") == "calltrack-17-peer-a"
        and device.shell("getprop", "ro.hardware") == "ranchu",
        "Isolated AVD required",
    )
    require(
        not device.snapshot() and not device.present(RUNNER) and not device.present(PEER),
        "Guest not empty",
    )
    hashes = {pkg: inspect(pkg, apk) for pkg, apk in files.items()}
    result = {"hashes": hashes, "clean": False, "complete": False}
    owned = []
    try:
        for pkg, apk in files.items():
            device.ready()
            require(
                not device.present(pkg)
                and hashlib.sha256(apk.read_bytes()).hexdigest() == hashes[pkg],
                "Install precondition changed",
            )
            output = run(*device.adb, "install", "--streaming", "-t", "-R", "--user", "0", apk)
            require(
                device.present(pkg) and device.hashes(pkg) == [hashes[pkg]],
                "Unconfirmed installation",
            )
            owned.append(pkg)
            require("Success" in output.splitlines(), "Fresh install failed")
        exercise(device, result)
        result["complete"] = True
    finally:
        try:
            for pkg in reversed(owned):
                require(
                    device.shell("getprop", "ro.boot.qemu") == "1"
                    and device.hashes(pkg) == [hashes[pkg]],
                    "Cleanup ownership changed",
                )
                require(
                    run(*device.adb, "uninstall", "--user", "0", pkg) == "Success"
                    and not device.present(pkg),
                    "Failed uninstall",
                )
            require(
                not device.snapshot() and not device.present(RUNNER) and not device.present(PEER),
                "Incomplete cleanup",
            )
            result["clean"] = True
            print("Guest packages absent")
        finally:
            receipt.write_text(json.dumps(result, indent=2) + "\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("peer", type=Path)
    args = parser.parse_args()
    os.umask(0o077)
    device = Device(True)
    folder = Path(tempfile.mkdtemp(dir=ROOT / ".local", prefix="exclusion-"))
    print("Private receipt", folder.name, flush=True)
    qualify(device, args.peer, folder / "receipt.json")


if __name__ == "__main__":
    main()
