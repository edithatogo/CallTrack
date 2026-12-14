# SPDX-License-Identifier: Apache-2.0
"""Run successive 10,000-row previews without restarting or accumulating activities."""

import argparse
import hashlib
import itertools
import json
import math
import os
import re
import shutil
import tempfile
from pathlib import Path
from statistics import median

from scripts.profile_single_phone import (
    BUILDS,
    CUMULATIVE,
    DIRECTORY,
    FIELDS,
    STAGES,
    parse_report,
    run_builds,
    save,
    verified_guest,
)
from scripts.qualify_single_phone import APP, Device, inspect_apk, require
from scripts.report_preview_profile import MIB, html_report, trace_events

ROOT = DIRECTORY / "retention"
ROUNDS = 12
REHEARSAL = 2


def check_next(previous, current, pid, actual):
    require(re.fullmatch(r"[1-9]\d*", pid) and pid == actual, "Benchmark process changed")
    if previous is None:
        return
    last = previous["points"][-1]
    first = current["points"][0]
    require(
        first["ns"] > last["ns"] and all(first[k] >= last[k] for k in CUMULATIVE),
        "Discontinuous clock or process counters",
    )


def analyse(trials, count):
    require(len(trials) == count and count in (REHEARSAL, ROUNDS), "Incomplete sustained run")
    require(
        all(
            t.get("mode") == "counters" and tuple(p["stage"] for p in t["points"]) == STAGES
            for t in trials
        ),
        "Wrong workload or incomplete checkpoints",
    )
    points = [p for row in trials for p in row["points"]]
    require(
        all(
            all(type(p.get(k)) is int and p[k] >= 0 for k in FIELDS) and p["rss"] > 0
            for p in points
        ),
        "Invalid runtime metric",
    )
    require(
        all(
            a["ns"] < b["ns"] and all(a[k] <= b[k] for k in CUMULATIVE)
            for a, b in itertools.pairwise(points)
        ),
        "Non-monotonic counters",
    )
    collections = points[-1]["gc"] - points[0]["gc"]
    require(collections >= 2, "Too few observed collections")
    windows = []
    span = 4 if count == ROUNDS else REHEARSAL
    for start in range(0, count, span):
        first = start * len(STAGES)
        stop = first + span * len(STAGES)
        after = [
            points[i] for i in range(max(first, 1), stop) if points[i]["gc"] > points[i - 1]["gc"]
        ]
        require(after, "No collection observed in this window")
        windows.append(
            {
                "first": start * 3 + 1,
                "last": (start + span) * 3,
                "observed": len(after),
                "managed_min": min(p["managed"] for p in after),
                "native_min": min(p["native"] for p in after),
                "rss_min_kb": min(p["rss"] for p in after),
                "rss_median_kb": median(p["rss"] for p in after),
            }
        )
    return {
        "previews": 3 * count,
        "collections": collections,
        "windows": windows,
        "sampled_max_rss_kb": max(p["rss"] for p in points),
        "allocated": points[-1]["allocated"] - points[0]["allocated"],
        "freed": points[-1]["freed"] - points[0]["freed"],
        "elapsed_s": (points[-1]["ns"] - points[0]["ns"]) / 1e9,
    }


def collect(device, name, result, receipt):
    count = REHEARSAL if device.rehearse else ROUNDS
    trials = result[name] = []
    device.cold_launch()
    pid = device.shell("pidof", APP)
    for index in range(count):
        device.ready()
        require(device.shell("pidof", APP) == pid, "Process gone before preview")
        token, sample = device.capture_preview("counters", replace=index > 0)
        row = parse_report(device.fixture("--ez", "report", "true"), token, "counters")
        row["trial"] = sample
        check_next(trials[-1] if trials else None, row, pid, device.shell("pidof", APP))
        trials.append(row)
        result["stage"] = f"{name} round {index + 1}/{count}"
        save(receipt, result)
        print(result["stage"], "collections", row["points"][-1]["gc"], flush=True)
    result[name + "_analysis"] = analyse(trials, count)
    result[name + "_continuous"] = True


def complete(record, hashes, guest):
    require(
        type(guest) is bool
        and hashes["baseline"] != hashes["optimised"]
        and record.get("complete") is True
        and record.get("guest") is guest
        and record.get("apks") == hashes
        and isinstance(record.get("before"), dict),
        "Unverified build pair or incomplete run",
    )
    for name in BUILDS:
        require(
            record.get(name + "_continuous") is True
            and record.get(name + "_recovery") is True
            and record.get(name + "_after") == record["before"],
            "Missing process or cleanup proof",
        )
        require(
            record.get(name + "_analysis")
            == analyse(record.get(name, []), REHEARSAL if guest else ROUNDS),
            "Retention analysis mismatch",
        )


def run(device, source):
    origin = json.loads((source / "profile.json").read_text())
    require(origin.get("complete") is True, "Need the verified profile pair")
    hashes = origin["apks"]
    require(
        any(
            verified_guest(json.loads(p.read_text()), hashes)
            for p in DIRECTORY.glob("guest-*/profile.json")
        ),
        "Profiler rehearsal missing",
    )
    ROOT.mkdir(parents=True, exist_ok=True)
    folder = Path(tempfile.mkdtemp(dir=ROOT, prefix="guest-" if device.rehearse else "phone-"))
    print("Private run", folder.name, flush=True)
    for name in BUILDS:
        apk = folder / (name + ".apk")
        shutil.copyfile(source / apk.name, apk)
        require(inspect_apk(apk) == hashes[name], "APK changed since profiling")
    if not device.rehearse:
        matches = [p for p in ROOT.glob("guest-*/retention.json") if p.is_file()]
        require(any(matches_guest(p, hashes) for p in matches), "Rehearse the sustained run first")
    receipt = folder / "retention.json"
    run_builds(device, folder, hashes, receipt, collect)
    complete(json.loads(receipt.read_text()), hashes, device.rehearse)
    return folder


def matches_guest(path, hashes):
    try:
        complete(json.loads(path.read_text()), hashes, True)
    except (ValueError, KeyError, TypeError):
        return False
    return True


def scroll_table(record):
    index = STAGES.index("scroll")
    lines = [
        "| Round | Optimised RSS MiB | Baseline RSS MiB | Optimised collections | Baseline collections |",
        "|---|---:|---:|---:|---:|",
    ]
    builds = ("optimised", "baseline")
    columns = [[], []]
    for i, pair in enumerate(zip(*(record[b] for b in builds), strict=True), 1):
        samples = [trial["points"] for trial in pair]
        rss = [p[index]["rss"] / 1024 for p in samples]
        gc = [p[index]["gc"] - p[index - 1]["gc"] for p in samples]
        for column, value in zip(columns, rss, strict=True):
            column.append(value)
        lines.append(f"| {i} | {rss[0]:.2f} | {rss[1]:.2f} | {gc[0]} | {gc[1]} |")
    lines.append(f"| Median | {median(columns[0]):.2f} | {median(columns[1]):.2f} | — | — |")
    return lines


def timeline(record):
    # Align by the ordered workload checkpoints, with a shared RSS scale.
    top = max(record[name + "_analysis"]["sampled_max_rss_kb"] for name in BUILDS)
    scale = math.ceil(top / (50 * 1024)) * 50
    shapes = [
        (
            '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1010 320" role="img" aria-label="Anonymous RSS across '
            'successive checkpoints with dots after observed collections" style="width:100%">'
        ),
        '<g font-family="system-ui" font-size="15" fill="#183744">',
    ]
    for y, value in [(40, scale), (150, scale / 2), (260, 0)]:
        shapes.append(
            f'<path d="M72 {y}H990" stroke="#c5d8d8"/><text x="13" y="{y + 5}">{value:g}</text>'
        )
    rounds = len(record["optimised"])
    for i in range(rounds):
        x = 72 + 918 * (i + 0.5) / rounds
        shapes.append(f'<text x="{x:.1f}" y="282" text-anchor="middle">{i + 1}</text>')
    shapes.append('<text x="500" y="313">Round</text><text x="12" y="19">MiB</text>')
    for name, color, label_x in [("baseline", "#9a4408", 358), ("optimised", "#007360", 560)]:
        points = [p for trial in record[name] for p in trial["points"]]
        coords = []
        marks = []
        for i, point in enumerate(points):
            x = 72 + 918 * (i + 0.5) / len(points)
            y = 260 - 220 * point["rss"] / 1024 / scale
            coords.append(f"{x:.1f},{y:.1f}")
            if i and point["gc"] > points[i - 1]["gc"]:
                marks.append(f'<circle cx="{x:.1f}" cy="{y:.1f}" r="4" fill="{color}"/>')
        shapes.extend(
            [
                f'<text x="{label_x}" y="19" fill="{color}" font-weight="700">{name.title()}</text>',
                f'<polyline fill="none" stroke="{color}" stroke-width="2" points="{" ".join(coords)}"/>',
                *marks,
            ]
        )
    return "".join([*shapes, "</g></svg>"])


def render(folder):
    record = json.loads((folder / "retention.json").read_text())
    hashes = dict(record["apks"])
    for name in BUILDS:
        hashes[name] = hashlib.sha256((folder / f"{name}.apk").read_bytes()).hexdigest()
    complete(record, hashes, record["guest"])
    label = "Emulator rehearsal" if record["guest"] else "Phone"
    lines = [
        "# CallTrack · Sustained preview memory",
        "",
        f"{label} · Android 17 · One continuous process per build · ART speed-profile",
        "",
        (
            "Each round previews and cancels three sets of 10,000 fictional rows. "
            "Android decides when to collect memory. Values cover the test process only."
        ),
        "",
        "| Build | Previews | Seconds | Collections | Allocated MiB | Reclaimed MiB | Highest sampled anonymous RSS MiB |",
        "|---|---:|---:|---:|---:|---:|---:|",
    ]
    windows = []
    for name in BUILDS:
        stats = record[name + "_analysis"]
        lines.append(
            f"| {name.title()} | {stats['previews']} | {stats['elapsed_s']:.2f} | {stats['collections']} "
            f"| {stats['allocated'] / MIB:.1f} | {stats['freed'] / MIB:.1f} | {stats['sampled_max_rss_kb'] / 1024:.2f} |"
        )
        for w in stats["windows"]:
            windows.append(
                f"| {name.title()} | {w['first']} | {w['last']} | {w['observed']} "
                f"| {w['managed_min'] / MIB:.2f} | {w['native_min'] / MIB:.2f} "
                f"| {w['rss_min_kb'] / 1024:.2f} | {w['rss_median_kb'] / 1024:.2f} |"
            )
        points = [p for row in record[name] for p in row["points"]]
        save(folder / f"{name}.trace.json", {"traceEvents": trace_events({"points": points}, 1)})
    lines.extend(
        [
            "",
            "## First measurements after collections",
            "",
            (
                "A sample qualifies when the collection counter has advanced since the previous checkpoint. "
                "More allocations can occur before the next reading. Each minimum is independent. "
                "RSS measures resident anonymous memory, including memory outside the managed heap."
            ),
            "",
            "| Build | First preview | Last preview | Samples | Managed min MiB | Native min MiB | RSS min MiB | RSS median MiB |",
            "|---|---:|---:|---:|---:|---:|---:|---:|",
            *windows,
            "",
            "## Post-scroll anonymous RSS by round",
            "",
            "Collections count the increase from cancellation of the first preview to the end of scrolling.",
            "",
            *scroll_table(record),
            "",
            "Sampling can miss peaks. These observations cannot exclude slower growth or measure the exact live heap.",
        ]
    )
    html = html_report(lines).replace("CallTrack · Preview profile", "CallTrack · Sustained memory")
    caption = (
        "<h2>All checkpoints</h2><p>Each round has eleven checkpoints. Dots mark the first reading "
        "after one or more collections. Horizontal spacing follows checkpoint order. "
        "The trace files preserve elapsed time.</p>"
    )
    (folder / "report.html").write_text(
        html.replace("</main>", caption + timeline(record) + "</main>")
    )
    (folder / "report.md").write_text("\n".join(lines) + "\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, required=True)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--rehearse", action="store_true")
    mode.add_argument("--phone", action="store_true")
    mode.add_argument("--report", action="store_true", help="Render a saved run offline")
    args = parser.parse_args()
    os.umask(0o077)
    parent = ROOT if args.report else DIRECTORY
    require(args.source.resolve().parent == parent.resolve(), "Use a private profile folder")
    folder = args.source if args.report else run(Device(args.rehearse), args.source)
    render(folder)


if __name__ == "__main__":
    main()
