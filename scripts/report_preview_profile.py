# SPDX-License-Identifier: Apache-2.0
"""Summarise a private synthetic profile as Markdown and a Chrome trace."""

import argparse
import hashlib
import json
import os
import re
import subprocess
from collections import Counter
from html import escape
from pathlib import Path
from statistics import median

from scripts.profile_single_phone import BUILDS, DIRECTORY, FIELDS, STAGES, save
from scripts.qualify_single_phone import ROOT, require

MIB = 1024 * 1024
APP_LINE = re.compile(r"com\.markobl\.calllogsync\..*?\(([\w$]+\.(?:kt|java):[1-9]\d*)\)")


def source_hint(label, names):
    # Retrace can infer a .java suffix for an inlined Kotlin companion.
    file, number = label.split(":")
    kt = file.removesuffix(".java") + ".kt"
    if file.endswith(".java") and file not in names and kt in names:
        return f"{kt}:{number}"
    return label


def locations(stacks, *, nearest=False):
    sources = ROOT / "app/src"
    names = {
        f.name
        for kind in ("main", "benchmark")
        for f in (sources / kind).rglob("*")
        if f.suffix in {".kt", ".java"}
    }
    counts = Counter()
    for stack in stacks:
        hits = [
            source_hint(match[1], names) for frame in stack if (match := APP_LINE.search(frame))
        ]
        counts.update(set(hits[:1] if nearest else hits))
    return counts


def retrace(stacks, mapping):
    executable = Path(os.environ["ANDROID_HOME"]) / "cmdline-tools/latest/bin/retrace"
    # Delimit samples because one inlined stack element can expand to several lines.
    text = "".join("CT_SAMPLE\n" + "".join(f"    at {f}\n" for f in stack) for stack in stacks)
    result = subprocess.run(
        [executable, "--quiet", mapping],
        input=text,
        text=True,
        capture_output=True,
        check=True,
        timeout=120,
    )
    samples = result.stdout.split("CT_SAMPLE\n")[1:]
    require(len(samples) == len(stacks), "Retrace lost sample boundaries")
    return [sample.splitlines() for sample in samples]


def trace_events(row, pid):
    # A relative clock per process avoids implying cross-trial simultaneity.
    points = row["points"]
    origin = points[0]["ns"]
    events = []
    for i, point in enumerate(points):
        start = (point["ns"] - origin) / 1000
        counters = {key: point[key] for key in FIELDS if key != "ns"}
        events.append(
            {
                "name": "Process counters",
                "ph": "C",
                "pid": pid,
                "tid": 1,
                "ts": start,
                "args": counters,
            }
        )
        if i + 1 < len(points):
            following = points[i + 1]
            events.append(
                {
                    "name": point["stage"] + " to " + following["stage"],
                    "ph": "X",
                    "tid": 1,
                    "pid": pid,
                    "ts": start,
                    "dur": (following["ns"] - point["ns"]) / 1000,
                    "args": {
                        "CPU ms": following["cpu"] - point["cpu"],
                        "allocated bytes": following["allocated"] - point["allocated"],
                        "freed bytes": following["freed"] - point["freed"],
                    },
                }
            )
    return events


def phase_table(trials):
    lines = [
        "| Through | Wall ms | CPU ms | Allocated MiB | Freed MiB | GCs | GC ms | Managed MiB | Native MiB | Anonymous RSS MiB |",
        "|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|",
    ]
    for i, name in enumerate(STAGES):

        def med(key, delta=False, index=i):
            return median(
                t["points"][index][key] - (t["points"][index - 1][key] if delta and index else 0)
                for t in trials
            )

        values = [
            med("ns", True) / 1e6,
            med("cpu", True),
            med("allocated", True) / MIB,
            med("freed", True) / MIB,
            med("gc", True),
            med("gc_ms", True),
            med("managed") / MIB,
            med("native") / MIB,
            med("rss") / 1024,
        ]
        columns = [f"{v:.2f}" if i or j >= 6 else "—" for j, v in enumerate(values)]
        lines.append("| " + name + " | " + " | ".join(columns) + " |")
    return lines


def parked(stack):
    return bool(re.search(r"\.(park|wait|wait0|sleep|sleep0)\(", stack[0]))


def html_report(lines):
    """Render the generated headings and tables offline, with per-column scales."""
    body = [
        """<!doctype html><html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">
<title>CallTrack · Preview profile</title>
<style>
body{margin:auto;padding:3vw;color:#173240;background:#f8fbfb;font:16px/1.55 system-ui;max-width:1240px}
h1{letter-spacing:-.04em;font-size:2.2rem}h2{margin-top:2em;border-top:3px solid #08796d;padding-top:.6em}
p{max-width:86ch}details{margin:1em 0}summary{cursor:pointer;font-weight:600}
div{overflow:auto;margin:.7em 0}table{background:white;width:100%;border-collapse:collapse;font-size:14px;font-variant-numeric:tabular-nums}
th,td{text-align:right;padding:8px;border:1px solid #d6e2e4;white-space:nowrap}
th{background:#183744;color:white}td:first-child,th:first-child{text-align:left;font-weight:600}
td{background:linear-gradient(90deg,#bde9df var(--w,0%),transparent var(--w,0%))}
</style><main>"""
    ]
    i = 0
    while i < len(lines):
        text = lines[i]
        i += 1
        if text.startswith("|"):
            header = [escape(c.strip()) for c in text.strip("|").split("|")]
            i += 1
            rows = []
            while i < len(lines) and lines[i].startswith("|"):
                rows.append([c.strip() for c in lines[i].strip("|").split("|")])
                i += 1
            label = "Worker sample counts" if header[0] == "Source" else "Phase measurements"
            body.append(f"<details open><summary>{label}</summary><div><table><thead><tr>")
            body.extend(f'<th scope="col">{h}</th>' for h in header)
            body.append("</tr></thead><tbody>")
            peaks = [
                max([float(r[j]) for r in rows if r[j] != "—"] or [0])
                for j in range(1, len(header))
            ]
            for row in rows:
                body.append("<tr><td>" + escape(row[0]) + "</td>")
                for value, peak in zip(row[1:], peaks, strict=True):
                    width = 100 * float(value) / peak if value != "—" and peak else 0
                    body.append(f'<td style="--w:{width:.1f}%">{escape(value)}</td>')
                body.append("</tr>")
            body.append(
                "</tbody></table></div><small>Bars scale to the largest value in each column of this table.</small></details>"
            )
        elif text:
            tag = "h" + str(text.index(" ")) if text.startswith("#") else "p"
            body.append(f"<{tag}>{escape(text.lstrip('# '))}</{tag}>")
    return "\n".join([*body, "</main></html>"])


def render(folder):
    record = json.loads((folder / "profile.json").read_text())
    require(record.get("complete") is True, "Incomplete profile")
    mapping = folder / "mapping.txt"
    require(
        hashlib.sha256(mapping.read_bytes()).hexdigest() == record["apks"]["mapping"],
        "R8 map changed",
    )
    label = "Emulator rehearsal" if record["guest"] else "Phone"
    lines = [
        "# CallTrack preview profile",
        "",
        f"{label} · Android 17 · Packaged profile",
        "",
        "The rows show medians for counters-only trials. Times, allocations, reclaimed bytes and collections cover the interval ending at each checkpoint. Memory shows the level at that checkpoint. CPU includes all app threads.",
        "",
        "Each five pages add 2,500 fictional rows. The first preview ends at cancel. Two more 10,000-row previews run in the same process after scrolling. Idle follows a 500 ms wait.",
    ]
    for name in BUILDS:
        trials = record[name][:-1]
        last = record[name][-1]
        require(
            len(trials) == (1 if record["guest"] else 3)
            and all(t["mode"] == "counters" for t in trials)
            and last["mode"] == "stacks"
            and last["stacks"],
            "Missing profile cases",
        )
        require(
            record[name + "_recovery"] and record[name + "_after"] == record["before"],
            "Incomplete cleanup",
        )
        lines.extend(["", f"## {name.title()}", "", *phase_table(trials)])
        for i, row in enumerate(trials, 1):
            save(folder / f"{name}-{i}.trace.json", {"traceEvents": trace_events(row, i)})
        stacks = last["stacks"]
        waiting = [parked(stack) for stack in stacks]
        native = sum("(Native Method)" in stack[0] for stack in stacks)
        if name == "optimised":
            stacks = retrace(stacks, mapping)
        waits = locations([s for s, w in zip(stacks, waiting, strict=True) if w], nearest=True)
        inclusive = locations(stacks)
        nearest = locations(stacks, nearest=True)
        require(inclusive, "No app source lines in the stack samples")
        lines.extend(
            [
                "",
                "### Preview worker samples",
                "",
                f"{len(stacks)} wall-clock stack samples in a separate preview. {native} had a native top frame. {sum(waiting)} stacks showed park, sleep or wait. The nearest app line is the first matched project frame. Inclusive counts include callers and count each line once per stack.",
                "",
                "| Source | Nearest | Waiting at nearest | Inclusive |",
                "|---|---:|---:|---:|",
            ]
        )
        for key in sorted(inclusive, key=lambda k: (-nearest[k], -inclusive[k], k))[:20]:
            lines.append(f"| {key} | {nearest[key]} | {waits[key]} | {inclusive[key]} |")
    lines.extend(
        [
            "",
            "## Interpretation",
            "",
            "Stack samples include waiting and can miss work on other threads. They locate frequently observed lines. Where retrace inferred a Java filename and only a matching Kotlin file exists, this report uses that Kotlin filename. Allocation counts and CPU time belong to the whole process. These diagnostic trials include profiling overhead. The snapshots cannot establish peak memory or a leak.",
        ]
    )
    (folder / "report.html").write_text(html_report(lines))
    (folder / "report.md").write_text("\n".join(lines) + "\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    args = parser.parse_args()
    os.umask(0o077)
    folder = args.folder.resolve()
    require(folder.parent == DIRECTORY.resolve(), "Use a private profile folder")
    render(folder)
    print("Saved report.html, report.md and per-trial trace files")


if __name__ == "__main__":
    main()
