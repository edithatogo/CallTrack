#!/usr/bin/env python3
"""Transfer exact debug APKs and original build receipt within a single CI attempt."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess

APKS = {
    'app-debug.apk': 'app/build/outputs/apk/debug/app-debug.apk',
    'app-debug-androidTest.apk': 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk',
}
RECEIPT = '.local/slice-evidence/build-receipt.json'
COMMAND = ['sh', 'gradlew', '--no-daemon', '--console=plain', ':app:testDebugUnitTest',
           ':app:assembleDebug', ':app:assembleDebugAndroidTest', ':app:lintDebug']
FILES = {**APKS, 'build-receipt.json': RECEIPT}
MAX_JSON = 2 * 1024 * 1024
MAX_APK = 512 * 1024 * 1024


def checked_path(root, relative):
    """All path components are fixed by this module, never by received metadata."""
    candidate = Path(relative)
    if candidate.is_absolute() or '..' in candidate.parts:
        raise ValueError('Refusing path outside bundle root')
    path = root
    if root.is_symlink() or not root.is_dir():
        raise ValueError('Expected a real root directory')
    for part in candidate.parts:
        path = path / part
        if path.is_symlink():
            raise ValueError('Refusing symlink in bundle path')
    return path


def digest_file(path, limit):
    if not path.is_file() or path.is_symlink() or not 0 < path.stat().st_size <= limit:
        raise ValueError('Missing, unsafe or oversized bundle file')
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def unique_pairs(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError('Duplicate key in bundle JSON')
        result[key] = value
    return result


def read_json(path):
    digest_file(path, MAX_JSON)
    return json.loads(path.read_bytes(), object_pairs_hook=unique_pairs)


def validate_receipt(receipt, inputs, hashes):
    if (not isinstance(receipt, dict) or type(receipt.get('exit_code')) is not int
            or receipt['exit_code'] != 0 or receipt.get('inputs_unchanged') is not True
            or not inputs or receipt.get('inputs') != inputs or receipt.get('command') != COMMAND
            or receipt.get('artifacts') != {path: hashes[name] for name, path in APKS.items()}):
        raise ValueError('Build receipt is not the successful exact debug build for this source')


def hash_files(root, paths):
    return {name: digest_file(checked_path(root, relative), MAX_APK if name in APKS else MAX_JSON)
            for name, relative in paths.items()}


def copy_new(source, target, expected, limit):
    target.parent.mkdir(parents=True, exist_ok=True)
    with source.open('rb') as stream, target.open('xb') as destination:
        shutil.copyfileobj(stream, destination)
    if digest_file(target, limit) != expected:
        raise ValueError('Copied file digest differs')


def export_bundle(root, stage, identity, inputs):
    hashes = hash_files(root, FILES)
    validate_receipt(read_json(checked_path(root, RECEIPT)), inputs, hashes)
    stage.mkdir(mode=0o700, exist_ok=False)
    for name, relative in FILES.items():
        copy_new(checked_path(root, relative), stage / name, hashes[name], MAX_APK if name in APKS else MAX_JSON)
    manifest = {'schema': 1, 'identity': identity, 'files': hashes}
    (stage / 'manifest.json').write_text(json.dumps(manifest, indent=2) + '\n')


def restore_bundle(root, stage, identity, inputs):
    if stage.is_symlink() or not stage.is_dir() or {p.name for p in stage.iterdir()} != set(FILES) | {'manifest.json'}:
        raise ValueError('Unexpected artifact inventory')
    manifest = read_json(checked_path(stage, 'manifest.json'))
    hashes = hash_files(stage, {name: name for name in FILES})
    if manifest != {'schema': 1, 'identity': identity, 'files': hashes}:
        raise ValueError('Bundle identity or digests differ from current run')
    validate_receipt(read_json(checked_path(stage, 'build-receipt.json')), inputs, hashes)
    destinations = {name: checked_path(root, relative) for name, relative in FILES.items()}
    if any(path.exists() for path in destinations.values()):
        raise ValueError('Refusing to replace existing build outputs')
    # Install the receipt last: an interrupted copy cannot look like an accepted build.
    for name, target in destinations.items():
        copy_new(checked_path(stage, name), target, hashes[name], MAX_APK if name in APKS else MAX_JSON)
    if hash_files(root, FILES) != hashes:
        raise ValueError('Restored artifact inventory differs')


def run_identity(root):
    def git(*args):
        return subprocess.check_output(['git', *args], cwd=root, text=True, timeout=30).strip()
    revision = git('rev-parse', 'HEAD')
    tree = git('rev-parse', 'HEAD^{tree}')
    run_id = os.environ.get('GITHUB_RUN_ID', '')
    attempt = os.environ.get('GITHUB_RUN_ATTEMPT', '')
    if (os.environ.get('GITHUB_ACTIONS') != 'true' or revision != os.environ.get('GITHUB_SHA')
            or not all(re.fullmatch('[0-9a-f]{40}', x) for x in (revision, tree))
            or not all(re.fullmatch('[1-9][0-9]{0,19}', x) for x in (run_id, attempt))
            or git('status', '--porcelain', '--untracked-files=no')):
        raise ValueError('Expected clean, exact GitHub Actions checkout and run attempt')
    return {'revision': revision, 'tree': tree, 'run_id': run_id, 'attempt': attempt}


def ci_stage(root):
    # Compare the advertised workspace as text only. Neither it nor RUNNER_TEMP
    # supplies a filesystem path; the checkout containing this script owns it.
    if os.environ.get('GITHUB_WORKSPACE') != str(root):
        raise ValueError('Expected repository workflow workspace')
    return checked_path(root, '.local/shared-slice-transfer')


def main():
    from run_slice_build import ROOT, inputs
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode', choices=('export', 'restore'))
    args = parser.parse_args()
    stage = ci_stage(ROOT)
    identity = run_identity(ROOT)
    action = export_bundle if args.mode == 'export' else restore_bundle
    action(ROOT, stage, identity, inputs())
    print(json.dumps({'operation': args.mode, 'identity': identity, 'receipt_sha256':
                      digest_file(ROOT / RECEIPT, MAX_JSON)}))


if __name__ == '__main__':
    main()
