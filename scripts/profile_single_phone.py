# SPDX-License-Identifier: Apache-2.0
"""Profile only the test-signed synthetic Android preview and retain private reports."""

import argparse
import base64
import hashlib
import json
import os
import re
import shutil
import tempfile
from pathlib import Path

from scripts.qualify_single_phone import (
    ROOT,
    Device,
    inspect_apk,
    install_new,
    remove_owned,
    require,
)

STAGES = (
    "entry",
    "ready",
    "page5",
    "page10",
    "page15",
    "page20",
    "cancel",
    "scroll",
    "repeat1",
    "repeat2",
    "idle",
)
FIELDS = ("ns", "cpu", "managed", "capacity", "native", "allocated", "freed", "gc", "gc_ms", "rss")
CUMULATIVE = ("ns", "cpu", "allocated", "freed", "gc", "gc_ms")
BUILDS = {"optimised": "true", "baseline": "false"}
DIRECTORY = ROOT / ".local/single-phone/profiles"


def private_run(parent, requested):
    """Select a generated run by exact path, never using the CLI path for I/O."""
    require(parent.resolve(strict=True) == parent, "Unexpected private directory link")
    for candidate in parent.iterdir():
        if candidate != requested.absolute() or not candidate.name.startswith(("guest-", "phone-")):
            continue
        require(not candidate.is_symlink() and candidate.is_dir(), "Invalid run directory")
        for entry in candidate.iterdir():
            require(
                not entry.is_symlink() and entry.is_file() and entry.stat().st_nlink == 1,
                "Unexpected link or non-file in run directory",
            )
        return candidate
    raise ValueError("Select an existing private profile or retention run")


def parse_report(raw, token, mode):
    match = re.search(
        r'(?m)^Broadcast completed: result=-1, data="([a-f0-9]{32}):([a-zA-Z0-9_=-]+)"$', raw
    )
    require(match and match[1] == token, "Profile did not match this trial")
    data = json.loads(base64.b64decode(match[2], altchars=b"-_", validate=True))
    require(mode in ("counters", "stacks") and data.get("mode") == mode, "Wrong profiling mode")
    points = data["points"]
    require(tuple(p.get("stage") for p in points) == STAGES, "Missing or reordered checkpoints")
    for i, point in enumerate(points):
        require(
            all(type(point.get(k)) is int and point[k] >= 0 for k in FIELDS) and point["rss"] > 0,
            "Invalid or missing runtime metric",
        )
        if i:
            require(
                all(point[k] >= points[i - 1][k] for k in CUMULATIVE),
                "Runtime counter moved backwards",
            )
    stacks = data["stacks"]
    require(
        isinstance(stacks, list)
        and len(stacks) <= 64
        and bool(stacks) == (mode == "stacks")
        and all(
            isinstance(stack, list)
            and 0 < len(stack) <= 16
            and all(isinstance(f, str) and f.isprintable() for f in stack)
            for stack in stacks
        ),
        "Invalid stack samples",
    )
    return data


def collection_observed(data):
    scroll, after = data["points"][-4], data["points"][-1]
    return after["gc"] > scroll["gc"]


def save(path, data):
    tmp = path.with_suffix(".tmp")
    tmp.write_text(json.dumps(data, indent=2) + "\n")
    tmp.replace(path)


def profile(device, mode):
    token, sample = device.capture_trial(mode)
    data = parse_report(device.fixture("--ez", "report", "true"), token, mode)
    data["trial"] = sample
    return data


def profile_builds(device, folder, hashes):
    run_builds(device, folder, hashes, folder / "profile.json", collect_profile)


def collect_profile(device, name, result, receipt):
    if device.rehearse:
        # The same binary must still support the ordinary, unsampled trial.
        device.trial()
    trials = result[name] = []
    for mode in ["counters"] * (1 if device.rehearse else 3) + ["stacks"]:
        trial = profile(device, mode)
        trials.append(trial)
        result["stage"] = f"{name} {mode} {len(trials)}"
        save(receipt, result)
        print(result["stage"], "collection observed", collection_observed(trial), flush=True)


def run_builds(device, folder, hashes, receipt, collect):
    before = device.snapshot()
    result = {"apks": hashes, "guest": device.rehearse, "before": before, "complete": False}
    for name in BUILDS:
        file = folder / (name + ".apk")
        digest = hashes[name]
        require(hashlib.sha256(file.read_bytes()).hexdigest() == digest, "Profiler APK changed")
        result["stage"] = name + " installing"
        save(receipt, result)
        install_new(device, file, digest)
        try:
            device.check_permissions()
            device.fixture()
            device.compile("speed-profile")
            collect(device, name, result, receipt)
            device.check_paused()
            result[name + "_recovery"] = True
        finally:
            remove_owned(device, digest)
            after = result[name + "_after"] = device.snapshot()
            require(after == before, "Existing application snapshot changed")
            result["stage"] = name + " removed"
            save(receipt, result)
            print(result["stage"], "and originals verified", flush=True)
    result["complete"] = True
    save(receipt, result)


def verified_guest(record, hashes):
    return (
        record.get("complete") is True
        and record.get("guest") is True
        and record.get("apks") == hashes
        and all(
            record.get(name + "_recovery") is True
            and record.get(name + "_after") == record.get("before")
            and [row["mode"] for row in record.get(name, [])] == ["counters", "stacks"]
            for name in BUILDS
        )
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--rehearse", action="store_true")
    mode.add_argument("--phone", action="store_true")
    parser.add_argument("--build", type=Path, default=DIRECTORY / "build")
    args = parser.parse_args()
    os.umask(0o077)
    device = Device(args.rehearse)
    DIRECTORY.mkdir(parents=True, exist_ok=True)
    folder = Path(tempfile.mkdtemp(dir=DIRECTORY, prefix="guest-" if args.rehearse else "phone-"))
    print("Private profile folder", folder.name, flush=True)
    hashes = {}
    for name, flag in BUILDS.items():
        file = folder / (name + ".apk")
        shutil.copyfile(args.build / flag / "app-benchmark.apk", file)
        hashes[name] = inspect_apk(file)
    mapping = folder / "mapping.txt"
    shutil.copyfile(args.build / "true" / "mapping.txt", mapping)
    hashes["mapping"] = hashlib.sha256(mapping.read_bytes()).hexdigest()
    require(hashes["baseline"] != hashes["optimised"], "Need two distinct builds")
    if args.phone:
        require(
            any(
                verified_guest(json.loads(p.read_text()), hashes)
                for p in DIRECTORY.glob("guest-*/profile.json")
            ),
            "Rehearse these exact APKs and mapping first",
        )
    profile_builds(device, folder, hashes)


if __name__ == "__main__":
    main()
