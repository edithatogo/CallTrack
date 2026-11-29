#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Read two immutable synthetic CI artifacts without disclosing rendered content."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import tempfile
import traceback
import xml.etree.ElementTree as ET
import zipfile

REPOSITORY = "edithatogo/CallTrack"
CASES = (
    ("notes", 15312644437, "559161fd47a900588276e27045471b0788242159",
     "551895c46b288edb20c13efeaca7df15fbc8460f62fab31532ecd9e967bd45bd"),
    ("rules", 15313245943, "3f7124f72ee3bd566ee3debd8a8dac763361cd70",
     "d1b679d8bcaa7a5833cbceee05d3852eb7e9f2ea8cf5ce95b54aea42f697cdb4"),
)
SOURCE_FRAME = re.compile(
    r"^\s*at\s+((?:com\.markobl\.calllogsync|androidx\.compose\.ui\.test)"
    r"[A-Za-z0-9_.$]+)\(([A-Za-z0-9_.$-]+\.(?:kt|java)):(\d+)\)",
    re.MULTILINE,
)
SAFE_PATH = re.compile(r"[A-Za-z0-9_./-]+")
XML_FIELDS = (
    "package", "resource-id", "class", "bounds", "focused", "focusable",
    "visible-to-user", "displayed", "enabled", "clickable", "scrollable",
)


def emit(kind, **values):
    print(json.dumps({"kind": kind, **values}, sort_keys=True), flush=True)


def run(args):
    return subprocess.check_output(args, stderr=subprocess.PIPE, timeout=120)


def sha256(content):
    return hashlib.sha256(content).hexdigest()


def safe_path(path):
    assert isinstance(path, str) and SAFE_PATH.fullmatch(path)
    assert not path.startswith("/") and ".." not in Path(path).parts
    return path


def read_member(archive, path, limit=20 * 1024 * 1024):
    info = archive.getinfo(safe_path(path))
    assert 0 <= info.file_size <= limit
    return archive.read(info)


def inspect_xml(case, path, content):
    if len(content) > 5 * 1024 * 1024:
        return
    try:
        root = ET.fromstring(content)
    except ET.ParseError:
        return
    nodes = list(root.iter("node"))
    packages = {node.get("package", "") for node in nodes}
    permission = any("permissioncontroller" in package for package in packages)
    input_method = any("inputmethod" in package for package in packages)
    gboard = "com.google.android.inputmethod.latin" in packages
    private_labels = " ".join(
        node.get("text", "") + " " + node.get("content-desc", "")
        for node in nodes
    )
    contacts_prompt = permission and bool(
        re.search(r"\b(?:contacts|kontakte|kontakten)\b", private_labels, re.I)
    )
    relevant = input_method or permission or bool(
        re.search(r"annotation|routing|rule|failure", path, re.I)
    )
    emit("ui_capture", case=case, path=path, nodes=len(nodes),
         input_method_present=input_method, gboard_present=gboard,
         permission_controller_present=permission,
         contacts_permission_prompt=contacts_prompt)
    if relevant:
        selected = [
            {key: node.get(key, "") for key in XML_FIELDS}
            for node in nodes
            if node.get("resource-id") or node.get("focused") == "true"
            or node.get("clickable") == "true"
        ]
        emit("ui_structure", case=case, path=path,
             nodes=selected[:160], truncated=len(selected) > 160)


def inspect_receipt(case, path, receipt, build, archive):
    assert receipt["inputs"] == build["inputs"]
    emit("native_receipt", case=case, path=path, suite=receipt.get("suite"),
         result=receipt.get("result"),
         fixture_cleanup_verified=receipt.get("fixture_cleanup_verified"),
         packages_removed=receipt.get("packages_removed"))
    for step in receipt.get("steps", []):
        args = step.get("args", [])
        if args[:3] != ["shell", "am", "instrument"] or "class" not in args:
            continue
        method = args[args.index("class") + 1]
        assert re.fullmatch(r"com\.markobl\.calllogsync\.[A-Za-z0-9_.$#]+", method)
        output = step.get("output", "")
        passed = "OK (1 test)" in output and "FAILURES" not in output
        if passed:
            emit("native_pass", case=case, method=method)
            continue
        frames = [
            {"method": match[0], "file": match[1], "line": int(match[2])}
            for match in SOURCE_FRAME.findall(output)
        ]
        unique_frames = list({json.dumps(frame, sort_keys=True): frame
                              for frame in frames}.values())
        categories = [
            name for name, pattern in (
                ("node_missing", r"No node|no node|Expected exactly .*node"),
                ("not_displayed", r"not displayed|is not displayed"),
                ("text_assertion", r"assertTextEquals|Text does not match"),
                ("scroll_action", r"performScrollTo|scrollable parent"),
                ("timed_out", r"timed out|Timeout"),
                ("no_compose_hierarchy", r"No compose hierarchies"),
                ("expected_non_null", r"expected non-null"),
            )
            if re.search(pattern, output)
        ]
        emit("native_failure", case=case, method=method,
             source_frames=unique_frames[:30],
             assertion_categories=categories)
    for ui_path, expected in receipt.get("ui_files", {}).items():
        content = read_member(archive, ui_path)
        assert len(content) == expected["bytes"]
        assert sha256(content) == expected["sha256"]
        if ui_path.endswith(".xml"):
            inspect_xml(case, safe_path(ui_path), content)


def inspect(case, artifact_id, source, expected_digest, directory):
    prefix = f"repos/{REPOSITORY}/actions/artifacts/{artifact_id}"
    metadata = json.loads(run(["gh", "api", prefix]))
    assert metadata["id"] == artifact_id and not metadata["expired"]
    assert metadata["workflow_run"]["head_sha"] == source
    assert metadata["workflow_run"]["repository_id"] == 1431030250
    assert metadata["digest"] == "sha256:" + expected_digest
    assert metadata["size_in_bytes"] < 100 * 1024 * 1024
    destination = directory / f"{artifact_id}.zip"
    with destination.open("wb") as stream:
        subprocess.run(["gh", "api", prefix + "/zip"], stdout=stream,
                       stderr=subprocess.PIPE, timeout=120, check=True)
    assert destination.stat().st_size == metadata["size_in_bytes"]
    assert sha256(destination.read_bytes()) == expected_digest
    run(["git", "fetch", "--no-tags", "origin", source])
    with zipfile.ZipFile(destination) as archive:
        assert len(archive.infolist()) < 1000
        assert sum(info.file_size for info in archive.infolist()) < 300 * 1024 * 1024
        names = archive.namelist()
        assert len(names) == len(set(names))
        build_bytes = read_member(archive, ".local/slice-evidence/build-receipt.json")
        build = json.loads(build_bytes)
        assert build["inputs_unchanged"] is True
        for path, expected in build["inputs"].items():
            actual = run(["git", "show", source + ":" + safe_path(path)])
            assert sha256(actual) == expected
        emit("verified_artifact", case=case, artifact_id=artifact_id,
             run_id=metadata["workflow_run"]["id"], source=source,
             archive_sha256=expected_digest, verified_inputs=len(build["inputs"]),
             build_exit_code=build["exit_code"])
        suites = [ET.fromstring(read_member(archive, name)) for name in names
                  if "/TEST-" in name and name.endswith(".xml")]
        emit("jvm_summary", case=case, **{
            key: sum(int(suite.get(key, "0")) for suite in suites)
            for key in ("tests", "failures", "errors", "skipped")
        })
        schema_path = ".local/slice-evidence/room-schema-outputs.json"
        if schema_path in names:
            schemas = json.loads(read_member(archive, schema_path))
            assert schemas["build_receipt_sha256"] == sha256(build_bytes)
            for path, expected in schemas["schemas"].items():
                assert sha256(read_member(archive, path)) == expected
            emit("verified_schemas", case=case,
                 checkout_revision=schemas["checkout_revision"],
                 schemas=schemas["schemas"])
        receipts = [name for name in names
                    if "/parity-ui" in name and name.endswith("receipt.json")]
        assert receipts
        for path in receipts:
            inspect_receipt(case, safe_path(path),
                            json.loads(read_member(archive, path)), build, archive)


def main():
    failed = False
    with tempfile.TemporaryDirectory(prefix="calltrack-artifact-diagnostic-") as temporary:
        for case, artifact_id, source, digest in CASES:
            try:
                inspect(case, artifact_id, source, digest, Path(temporary))
            except Exception as error:
                failed = True
                emit("diagnostic_failure", case=case,
                     exception_type=type(error).__name__,
                     source_lines=[frame.lineno for frame in
                                   traceback.extract_tb(error.__traceback__)[-5:]])
    raise SystemExit(1 if failed else 0)


if __name__ == "__main__":
    main()
