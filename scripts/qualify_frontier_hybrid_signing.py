#!/usr/bin/env -S uv run python
"""Qualify disposable Android 17 hybrid APK signing on the dedicated emulator.

No CallTrack APK, release identity, or existing keystore is an input. The only
installed package is an empty synthetic fixture, removed on exit. This does not
qualify Android rollback, a production signing lineage, or a release.
"""
import argparse
import hashlib
import json
from pathlib import Path
import platform
import re
import secrets
import shutil
import signal
import subprocess
import tempfile
import uuid

from audit_release_toolchain import qualified_java_environment, qualified_local_jdk
from parity_targets import ANDROID17_LOCAL_AVD
from verify_python_runtime import verify as verify_python

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = 'org.calltrack.frontier.signingfixture'
SDK = ROOT / '.local/frontier-signing-sdk'
EXPECTED_TOOLS = {
    'platform-tools/adb': 'a1c4253c2f7336dd3e600689aef1c451ca0c74a614ea8495a79058fcd7299de3',
    'build-tools/37.0.0/apksigner': 'b47549e373b895ce6ca620d0c7887e674d9615ffa837a86ac601dcfd04adb0f0',
    'build-tools/37.0.0/aapt2': '13a206c0b022ba3b92f21b6f142f3a4b2d0f3bb1ac0bddfa820ee2c6b00c4c99',
    'build-tools/37.0.0/lib/apksigner.jar': '2defad215d7ff52968a409cde528cdaef7918b115e276b8e3378ca7a178e4180',
    'platforms/android-37.1/android.jar': 'd827b4304f0144ad6332f7a236ccf0659f6bd845f5ba739db475d9e822272c85',
}


def digest(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def run(command, *, env=None, expected=0, timeout=120):
    result = subprocess.run(command, env=env, capture_output=True, text=True, timeout=timeout)
    if expected is not None and result.returncode != expected:
        detail = (result.stderr or result.stdout).strip()
        password = (env or {}).get('CT_FIXTURE_PASSWORD')
        if password:
            detail = detail.replace(password, '<redacted>')
        raise RuntimeError(f'{Path(command[0]).name} failed: {detail[:500]}')
    return result


def require_hybrid_support(help_text):
    required = ('--hybrid-signer-role', '--hybrid-min-sdk-version', '--signer-lineage')
    if any(option not in help_text for option in required):
        raise RuntimeError('Installed apksigner lacks required hybrid signing options')


def require_tool_hash(path, expected):
    if not path.is_file() or digest(path) != expected:
        raise RuntimeError('A qualified local Android signing tool is missing or changed')


def emulator_serial(port):
    if port == 5554:
        return 'emulator-5554'
    if port == 5564:
        return 'emulator-5564'
    raise RuntimeError('Expected a qualified Android emulator console port')


def package_present(adb):
    output = adb('shell', 'pm', 'list', 'packages', PACKAGE).stdout.splitlines()
    return 'package:' + PACKAGE in output


def require_device(adb, serial):
    if not re.fullmatch(r'emulator-\d+', serial):
        raise RuntimeError('Only the dedicated Android 17 emulator is permitted')
    identity = adb('emu', 'avd', 'name').stdout.splitlines()
    if not identity or identity[0].strip() != ANDROID17_LOCAL_AVD:
        raise RuntimeError('Unexpected emulator identity')
    if adb('shell', 'getprop', 'ro.build.version.sdk').stdout.strip() != '37':
        raise RuntimeError('Android API 37 required')
    if adb('shell', 'getprop', 'sys.boot_completed').stdout.strip() != '1':
        raise RuntimeError('Emulator boot incomplete')
    if package_present(adb):
        raise RuntimeError('Fixture already installed; refusing to replace it')


def require_rejection(result, reason):
    if result.returncode == 0 or reason not in result.stdout + result.stderr:
        raise RuntimeError('Expected fixture rejection not observed: ' + reason)


def cleanup_fixture(adb, attempted):
    if not attempted:
        return True
    try:
        if package_present(adb):
            adb('uninstall', PACKAGE)
        return not package_present(adb)
    except (RuntimeError, OSError, subprocess.SubprocessError):
        return False


def manifest(version):
    return (f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
            f'package="{PACKAGE}" android:versionCode="{version}" android:versionName="{version}">'
            '<uses-sdk android:minSdkVersion="37" android:targetSdkVersion="37"/>'
            '<application android:label="Disposable signing fixture" android:hasCode="false" '
            'android:debuggable="true" android:allowBackup="false"/></manifest>')


def verify_hybrid(output):
    if ('Verified using v3.2 scheme (APK Signature Scheme v3.2): true' not in output or
            'Verified using v3 scheme (APK Signature Scheme v3): true' not in output):
        raise RuntimeError('Official verifier did not confirm v3 and v3.2 signatures')
    fingerprints = re.findall(
        r'^V3\.2 Hybrid (Classical|PQC) Signer: .* certificate SHA-256 digest: ([0-9a-f]{64})$',
        output, re.MULTILINE)
    if {role for role, _ in fingerprints} != {'Classical', 'PQC'} or len(fingerprints) != 2:
        raise RuntimeError('Expected two hybrid signer fingerprints')
    return dict(fingerprints)


def require_installed_version(adb, version):
    output = adb('shell', 'dumpsys', 'package', PACKAGE).stdout
    if not re.search(r'\bversionCode=' + str(version) + r'(?:\s|$)', output):
        raise RuntimeError(f'Expected installed fixture version {version}')


def require_same_signer_downgrade(adb, apk):
    rejected = adb('install', '--streaming', '-r', str(apk), expected=None)
    require_rejection(rejected, 'INSTALL_FAILED_VERSION_DOWNGRADE')
    require_installed_version(adb, 3)


def require_v4_sidecar(apk):
    idsig = Path(str(apk) + '.idsig')
    if not idsig.is_file() or idsig.stat().st_size == 0:
        raise RuntimeError('Missing or empty v4 sidecar')
    return idsig


def require_v4_verified(output):
    if 'Verified using v4 scheme (APK Signature Scheme v4): true' not in output.splitlines():
        raise RuntimeError('Official verifier did not confirm v4 signature')


def require_incremental_install(adb, apk):
    require_v4_sidecar(apk)
    # Explicit --incremental forbids automatic fallback to a streamed install.
    adb('install', '--incremental', '--wait', '-r', str(apk))
    require_installed_version(adb, 4)


def qualify(port, *, probe_incremental=False):
    verify_python()
    if platform.system() != 'Darwin' or platform.machine() != 'arm64':
        raise RuntimeError('This disposable toolchain is qualified on macOS ARM64 only')
    serial = emulator_serial(port)
    jdk, jdk_evidence = qualified_local_jdk()
    env = qualified_java_environment(jdk)
    env.update(PATH=str(jdk / 'bin') + ':/usr/bin:/bin:/usr/sbin:/sbin',
               CT_FIXTURE_PASSWORD=secrets.token_urlsafe(24))
    if run(['/usr/bin/git', '-C', str(ROOT), 'status', '--porcelain', '--untracked-files=no'], env=env).stdout.strip():
        raise RuntimeError('Commit tracked source before qualifying it')
    revision = run(['/usr/bin/git', '-C', str(ROOT), 'rev-parse', 'HEAD'], env=env).stdout.strip()
    tracked_script = subprocess.run(
        ['/usr/bin/git', '-C', str(ROOT), 'show', 'HEAD:scripts/qualify_frontier_hybrid_signing.py'],
        env=env, capture_output=True, check=True, timeout=120).stdout
    if hashlib.sha256(tracked_script).hexdigest() != digest(__file__):
        raise RuntimeError('Qualifying script differs from the committed source')
    for relative, expected in EXPECTED_TOOLS.items():
        require_tool_hash(SDK / relative, expected)
    build_tools = SDK / 'build-tools/37.0.0'
    android_jar = SDK / 'platforms/android-37.1/android.jar'
    signer, aapt = build_tools / 'apksigner', build_tools / 'aapt2'
    signer_jar = build_tools / 'lib/apksigner.jar'
    java, keytool = jdk / 'bin/java', jdk / 'bin/keytool'
    adb_path = SDK / 'platform-tools/adb'
    require_hybrid_support(run([str(signer), 'sign', '--help'], env=env).stdout)
    def adb(*args, expected=0):
        return run([str(adb_path), '-s', serial, *args], env=env, expected=expected)
    require_device(adb, serial)
    output = ROOT / '.local/frontier-signing-evidence' / uuid.uuid4().hex
    output.mkdir(mode=0o700, parents=True, exist_ok=False)
    receipt = {'scope': 'disposable-synthetic-hybrid-signing', 'revision': revision,
               'script_sha256': digest(__file__), 'fixture_package': PACKAGE,
               'sdk': 37, 'avd': ANDROID17_LOCAL_AVD, 'production_signing': False,
               'release_ready': False, 'rollback_qualified': False, 'result': 'failed',
               'same_signer_downgrade_qualified': False,
               'incremental_requested': probe_incremental, 'incremental_qualified': False,
               'jdk_archive_sha256': jdk_evidence['archive_sha256'],
               'tool_sha256': {'apksigner_jar': digest(signer_jar), 'aapt2': digest(aapt),
                               'java': digest(java), 'android_jar': digest(android_jar)},
               'steps': [], 'cleanup_complete': False}
    attempted = False
    error = None
    completed = False
    try:
        with tempfile.TemporaryDirectory(prefix='fixture-', dir=output) as temporary:
            work = Path(temporary)
            probe = work / 'ProviderProbe.java'
            probe.write_text('import java.security.*; class ProviderProbe { public static void main(String[] a) throws Exception { KeyPairGenerator.getInstance("ML-DSA-65"); Signature.getInstance("ML-DSA-65"); } }')
            run([str(java), str(probe)], env=env)
            receipt['steps'].append('ML-DSA-65 provider available')
            for version in (1, 2, 3, 4):
                xml = work / f'manifest{version}.xml'
                xml.write_text(manifest(version))
                run([str(aapt), 'link', '--manifest', str(xml), '-I', str(android_jar),
                     '-o', str(work / f'unsigned{version}.apk')], env=env)
            run([str(aapt), 'link', '--manifest', str(work / 'manifest2.xml'), '-I',
                 str(android_jar), '-o', str(work / 'unsigned2-repeat.apk')], env=env)
            if digest(work / 'unsigned2.apk') != digest(work / 'unsigned2-repeat.apk'):
                raise RuntimeError('Identical fixture inputs did not reproduce unsigned APK bytes')
            receipt['unsigned_fixture_sha256'] = digest(work / 'unsigned2.apk')
            receipt['steps'].append('unsigned fixture reproduced')
            for alias in ('baseline', 'classical', 'pqc', 'foreign'):
                algorithm = 'ML-DSA-65' if alias == 'pqc' else 'EC'
                args = [str(keytool), '-genkeypair', '-alias', alias, '-keystore', str(work / f'{alias}.p12'),
                        '-storetype', 'PKCS12', '-storepass:env', 'CT_FIXTURE_PASSWORD',
                        '-keyalg', algorithm, '-dname', f'CN=Disposable {alias}', '-validity', '2']
                if algorithm == 'EC':
                    args.extend(['-groupname', 'secp256r1'])
                run(args, env=env)
            for alias in ('classical', 'pqc'):
                run([str(signer), 'rotate', '--out', str(work / f'{alias}.lineage'),
                     '--old-signer', '--ks', str(work / 'baseline.p12'), '--ks-pass', 'env:CT_FIXTURE_PASSWORD',
                     '--new-signer', '--ks', str(work / f'{alias}.p12'), '--ks-pass', 'env:CT_FIXTURE_PASSWORD'], env=env)
            def classical_sign(alias, version, name):
                run([str(signer), 'sign', '--ks', str(work / f'{alias}.p12'), '--ks-pass',
                     'env:CT_FIXTURE_PASSWORD', '--out', str(work / name), str(work / f'unsigned{version}.apk')], env=env)
            def hybrid_sign(version, name, *, require_v4=False):
                command = [str(signer), 'sign', '--hybrid-min-sdk-version', '37', '--ks',
                           str(work / 'baseline.p12'), '--ks-pass', 'env:CT_FIXTURE_PASSWORD']
                if require_v4:
                    command += ['--v4-signing-enabled', 'true']
                for alias, role in (('classical', 'classical'), ('pqc', 'pqc')):
                    command += ['--next-signer', '--ks', str(work / f'{alias}.p12'), '--ks-pass',
                                'env:CT_FIXTURE_PASSWORD', '--hybrid-signer-role', role,
                                '--signer-lineage', str(work / f'{alias}.lineage')]
                run(command + ['--out', str(work / name), str(work / f'unsigned{version}.apk')], env=env)
                verification = [str(signer), 'verify', '--verbose', '--print-certs',
                                '--min-sdk-version', '37']
                if require_v4:
                    verification += ['--v4-signature-file', str(require_v4_sidecar(work / name))]
                result = run(verification + [str(work / name)], env=env)
                if require_v4:
                    require_v4_verified(result.stdout)
                return verify_hybrid(result.stdout)
            classical_sign('baseline', 1, 'baseline.apk')
            fingerprints = hybrid_sign(2, 'hybrid.apk')
            receipt['hybrid_signer_sha256'] = fingerprints
            receipt['hybrid_apk_sha256'] = digest(work / 'hybrid.apk')
            receipt['steps'].append('official verifier confirmed v3 and v3.2')
            attempted = True
            adb('install', '--streaming', str(work / 'baseline.apk'))
            adb('install', '--streaming', '-r', str(work / 'hybrid.apk'))
            if 'versionCode=2 ' not in adb('shell', 'dumpsys', 'package', PACKAGE).stdout:
                raise RuntimeError('Hybrid update version not installed')
            receipt['steps'].append('baseline installed and hybrid update accepted')
            classical_sign('foreign', 4, 'foreign.apk')
            rejected = adb('install', '--streaming', '-r', str(work / 'foreign.apk'), expected=None)
            require_rejection(rejected, 'INSTALL_FAILED_UPDATE_INCOMPATIBLE')
            rejected = adb('install', '--streaming', '-r', '-d', str(work / 'baseline.apk'), expected=None)
            require_rejection(rejected, 'INSTALL_FAILED_UPDATE_INCOMPATIBLE')
            if 'versionCode=2 ' not in adb('shell', 'dumpsys', 'package', PACKAGE).stdout:
                raise RuntimeError('Rejected fixture update changed installed version')
            receipt['steps'].append('foreign and old signers rejected, including with downgrade flag')
            # Restore only the newly generated encrypted PKCS#12 test stores.
            backup = work / 'backup'
            backup.mkdir(mode=0o700)
            for alias in ('baseline', 'classical', 'pqc'):
                original = work / f'{alias}.p12'
                copy = backup / original.name
                shutil.copy2(original, copy)
                before = digest(original)
                original.unlink()
                shutil.copy2(copy, original)
                if digest(original) != before:
                    raise RuntimeError('Disposable keystore restoration changed bytes')
            if hybrid_sign(3, 'restored.apk') != fingerprints:
                raise RuntimeError('Restored fixture keys changed hybrid signers')
            adb('install', '--streaming', '-r', str(work / 'restored.apk'))
            if 'versionCode=3 ' not in adb('shell', 'dumpsys', 'package', PACKAGE).stdout:
                raise RuntimeError('Restored-key update version not installed')
            receipt['steps'].append('encrypted disposable stores restored and update accepted')
            require_same_signer_downgrade(adb, work / 'hybrid.apk')
            receipt['same_signer_downgrade_qualified'] = True
            receipt['steps'].append('same-signer version downgrade refused without downgrade flag')
            if probe_incremental:
                if hybrid_sign(4, 'incremental.apk', require_v4=True) != fingerprints:
                    raise RuntimeError('Incremental fixture changed hybrid signers')
                apk = work / 'incremental.apk'
                receipt['incremental_apk_sha256'] = digest(apk)
                receipt['incremental_idsig_sha256'] = digest(require_v4_sidecar(apk))
                require_incremental_install(adb, apk)
                receipt['incremental_qualified'] = True
                receipt['steps'].append('explicit v4 incremental update accepted without fallback')
        completed = True
    except (OSError, RuntimeError, subprocess.SubprocessError) as exc:
        error = str(exc)
    finally:
        receipt['cleanup_complete'] = cleanup_fixture(adb, attempted)
        if error:
            receipt['error'] = error
        if completed and not error and receipt['cleanup_complete']:
            receipt['result'] = 'passed'
        (output / 'receipt.json').write_text(json.dumps(receipt, indent=2) + '\n')
    if receipt['result'] != 'passed':
        raise RuntimeError(error or 'Fixture cleanup not verified')
    return receipt


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--emulator-port', type=int, default=5564)
    parser.add_argument('--probe-incremental', action='store_true',
                        help='Also require verified v4 and a no-fallback incremental update')
    args = parser.parse_args()
    try:
        result = qualify(args.emulator_port, probe_incremental=args.probe_incremental)
    except (OSError, RuntimeError, subprocess.SubprocessError) as error:
        parser.exit(1, f'{error}\n')
    print(json.dumps(result, indent=2))


def terminate(signum, _frame):
    # Raise through the qualification's finally blocks instead of abandoning the
    # fixture and temporary keys when an orchestrator stops this process.
    raise SystemExit(f'Terminated by signal {signum}')


if __name__ == '__main__':
    signal.signal(signal.SIGTERM, terminate)
    main()
