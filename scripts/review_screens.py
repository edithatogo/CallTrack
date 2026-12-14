# SPDX-License-Identifier: Apache-2.0
"""Compare local synthetic Roborazzi renders with a committed baseline, entirely offline."""

import argparse
import base64
import html
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCENES = Path("app/src/test/screenshots")
TITLES = {
    "home-first-run-light.png": "First run · light",
    "home-first-run-compact-dark.png": "Compact phone · dark",
    "home-saved-calendar.png": "Saved calendar · light",
    "home-saved-dark.png": "Saved calendar · dark",
    "appearance-large-german.png": "Appearance · German, large text",
    "account-routes-dark-large-text.png": "Routing · large text",
    "account-routes-held-large.png": "Held and active routes",
    "recovery-receipt.png": "Event recovery",
    "manual-calendar-before-access.png": "Manual controls",
    "automatic-settings-navigation.png": "Automatic settings",
    "expanded-settings-recovery.png": "Wide layout",
    "historical-import-dark-large-text.png": "Import · large text",
    "historical-import-filters.png": "Import filters",
}

STYLES = """
*{box-sizing:border-box}
body{margin:auto;padding:24px;max-width:1060px;background:#f3f6f6;color:#1b2f3c;font:16px/1.45 system-ui}
header{display:flex;align-items:center;flex-wrap:wrap;justify-content:space-between;gap:10px}
h1,h2,p{margin:0}h1{font-size:32px;letter-spacing:-.04em}h2{font-size:21px;letter-spacing:-.02em}
strong{padding:7px 12px;background:#daeee8;color:#075c50;border-radius:32px;font-size:13px}
p,small{color:#526877}p{margin:8px 0 20px;font-size:15px}
nav{display:flex;gap:6px;flex-wrap:wrap;padding-bottom:16px;border-bottom:1px solid #c8d6d8}
label{cursor:pointer;display:block;padding:10px 13px;font-weight:550;font-size:14px;
 border-radius:14px;background:white;border:1px solid #d3dfe1}
input{position:absolute;opacity:0;width:1px;height:1px}
input:focus-visible+label{outline:3px solid #0066ba;outline-offset:2px}
input:checked+label{color:white;background:#095e53;border-color:#095e53}
article{margin:20px auto;display:none}
section{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:18px;margin:12px auto}
figure{margin:0;padding:16px;background:white;border-radius:20px;border:1px solid #dde6e6;
 box-shadow:0 5px 15px #20354108}
figcaption{display:flex;align-items:baseline;justify-content:space-between;color:#516370;
 font-weight:650;margin:0 0 12px;gap:6px;flex-wrap:wrap}
figure:last-child figcaption{color:#075c50}small{font-weight:450;font-size:12px}
img{display:block;margin:auto;max-width:100%;height:auto;border-radius:9px;outline:1px solid #0e223315}
@media(max-width:720px){body{padding:14px}section{grid-template-columns:1fr}figure{padding:12px}}
@media print{nav{display:none}article{display:block;break-before:page}}
"""


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT)


def baseline(ref):
    commit = git("rev-parse", "--verify", "--end-of-options", ref + "^{commit}").decode().strip()
    names = set(
        git("ls-tree", "--name-only", commit, "--", str(SCENES) + "/").decode().splitlines()
    )
    images = {}
    for name in TITLES:
        path = SCENES / name
        if path.as_posix() in names:
            images[name] = git("show", f"{commit}:{path.as_posix()}")
    if not images:
        raise ValueError("No matching synthetic references in the baseline")
    return images, commit[:8]


def figure(data, label, title):
    if not data.startswith(b"\x89PNG\r\n\x1a\n") or data[12:16] != b"IHDR":
        raise ValueError("Expected a PNG screenshot")
    width = int.from_bytes(data[16:20])
    height = int.from_bytes(data[20:24])
    encoded = base64.b64encode(data).decode("ascii")
    return (
        f"<figure><figcaption>{label}<small>{width} × {height}</small></figcaption>"
        f'<img alt="{title} · {label}" src="data:image/png;base64,{encoded}"></figure>'
    )


def render(previous, revision):
    controls, scenes = [], []
    for index, (name, title) in enumerate(TITLES.items()):
        current = (ROOT / SCENES / name).read_bytes()
        checked = " checked" if not index else ""
        controls.append(
            f'<input type="radio" id="g{index}" name="scene"{checked}>'
            f'<label for="g{index}">{title}</label>'
        )
        old = previous.get(name)
        before = figure(old, "Previous", title) if old is not None else ""
        label = "New scenario" if old is None else ("Unchanged" if old == current else "Updated")
        scenes.append(
            f'<article id="s{index}"><h2>{title}</h2><section>{before}'
            f"{figure(current, label, title)}</section></article>"
        )
    selectors = ",".join(f"body:has(#g{i}:checked) #s{i}" for i in range(len(TITLES)))
    return f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'unsafe-inline'">
<title>CallTrack · Screen review</title><style>{STYLES}{selectors}{{display:block}}</style></head>
<body><header><h1>CallTrack · Screen review</h1><strong>Android 17</strong></header>
<p>Compare synthetic Roborazzi screens from {html.escape(revision)} and this checkout.
Component examples may use sample wording.</p>
<nav aria-label="Screens">{"".join(controls)}</nav>{"".join(scenes)}</body></html>
"""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("revision", nargs="?", default="HEAD")
    previous, revision = baseline(parser.parse_args().revision)
    destination = ROOT / ".local" / f"screen-review-{revision}.html"
    destination.parent.mkdir(exist_ok=True)
    destination.write_text(render(previous, revision), encoding="utf-8")
    print(destination)


if __name__ == "__main__":
    main()
