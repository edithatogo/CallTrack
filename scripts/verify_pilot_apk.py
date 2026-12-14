# SPDX-License-Identifier: Apache-2.0
"""Read-only checks for the separate pilot. Use the project's .local/android-sdk.

Invoke as python -m scripts.verify_pilot_apk after local Android qualification setup.
"""
import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import tempfile
import zipfile

from scripts import prepare_release_bundle as bundle

PACKAGE = 'org.calltrack.community.dev.pilot'


def check_badging(text):
    lines = text.splitlines()
    target = re.findall(r"^package: name='([^']+)'", text, re.MULTILINE)
    required = {"minSdkVersion:'37'", "targetSdkVersion:'37'", "application-label:'CallTrack Pilot'"}
    if target != [PACKAGE] or not required.issubset(lines):
        raise ValueError('Unexpected pilot application identity or SDK')
    for marker in ('application-debuggable', 'android.permission.INTERNET',
                   'android.permission.BIND_NOTIFICATION_LISTENER_SERVICE',
                   'android.permission.WRITE_CALL_LOG', 'android.permission.RECORD_AUDIO'):
        if marker in text:
            raise ValueError(f'Unexpected pilot capability {marker}')


def check_signer(proof, expected):
    found = re.findall(r'^.*?certificate SHA-256 digest: ([0-9a-fA-F]{64})$', proof, re.MULTILINE)
    if ('Number of signers: 1' not in proof.splitlines() or not found
            or {value.lower() for value in found} != {expected.lower()}):
        raise ValueError('Pilot signing certificate does not match the trusted fingerprint')


def installed_path(output):
    path = re.fullmatch(r'package:(/data/app/[a-zA-Z0-9._~+=/-]+/base\.apk)', output.strip())
    if path is None or '..' in path.group(1).split('/'):
        raise ValueError('Expected one installed pilot base APK')
    return path.group(1)


def check_installed(output, original, installed):
    installed_path(output)
    if hashlib.sha256(original).digest() != hashlib.sha256(installed).digest():
        raise ValueError('Installed pilot bytes differ from the verified artifact')


def check_payload(data):
    root = bundle.ROOT
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        if len(archive.namelist()) != len(set(archive.namelist())) or archive.testzip():
            raise ValueError('Invalid pilot APK archive')
        for ext in ('prof', 'profm'):
            if not archive.read(f'assets/dexopt/baseline.{ext}'):
                raise ValueError('Empty pilot profile')
        notices = root / 'app/src/main/assets/open_source'
        files = {file.relative_to(notices).as_posix(): file
                 for file in notices.rglob('*') if file.is_file()}
        packaged = {name.removeprefix('assets/open_source/') for name in archive.namelist()
                    if name.startswith('assets/open_source/') and not name.endswith('/')}
        if set(files) != packaged:
            raise ValueError('Packaged attribution inventory changed')
        for name, file in files.items():
            if archive.read('assets/open_source/' + name) != file.read_bytes():
                raise ValueError('Packaged attribution changed')
        bundle.validate_attribution(
            archive.read('assets/open_source/THIRD_PARTY_NOTICES.md'),
            bundle.audited_inventory(bundle.AUDITS),
            (root / 'qualification/release/runtime-licences.tsv').read_bytes(),
        )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('apk', type=Path)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument('--inspect-only', action='store_true')
    mode.add_argument('--certificate-sha256')
    parser.add_argument('--serial')
    args = parser.parse_args()
    if args.serial and not args.certificate_sha256:
        parser.error('Installed readback requires a trusted pilot certificate fingerprint')
    sdk = Path(__file__).resolve().parents[1] / '.local/android-sdk'
    tools = sdk / 'build-tools/37.0.0'
    data = args.apk.read_bytes()
    # Use the same bytes for SDK checks, signature verification and payload validation.
    # Never pass the caller's file name to either external tool.
    with tempfile.TemporaryDirectory(prefix='calltrack-check-') as private:
        snapshot = Path(private) / 'pilot.apk'
        snapshot.write_bytes(data)
        check_badging(subprocess.check_output([tools / 'aapt2', 'dump', 'badging', snapshot], text=True))
        check_payload(data)
        if args.certificate_sha256:
            proof = subprocess.check_output([tools / 'apksigner', 'verify', '--verbose',
                                             '--print-certs', snapshot], text=True)
            check_signer(proof, args.certificate_sha256)
    if data != args.apk.read_bytes():
        raise ValueError('Pilot changed during verification')
    if args.serial:
        adb = [sdk / 'platform-tools/adb', '-s', args.serial]
        output = subprocess.check_output([*adb, 'shell', 'pm', 'path', PACKAGE], text=True)
        installed = subprocess.check_output([*adb, 'exec-out', 'cat', installed_path(output)])
        check_installed(output, data, installed)
    print(json.dumps({'package': PACKAGE, 'sha256': hashlib.sha256(data).hexdigest(),
                      'signature_verified': bool(args.certificate_sha256),
                      'installed_bytes_verified': bool(args.serial)}, sort_keys=True))


if __name__ == '__main__':
    main()
