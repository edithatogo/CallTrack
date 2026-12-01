#!/usr/bin/env -S uv run python
"""Qualify three callback crash boundaries on the explicitly selected Android 17 AVD.

Both native phases attach with --no-restart; a durable checkpoint and PID death,
not an instrumentation failure alone, identify the intentional crash. This is
coordinator replay qualification, not automatic timing or physical notification
qualification. No provider permissions, reboot or global settings are changed.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import time
import uuid

from parity_health import require_healthy_boot
from parity_targets import ANDROID17_LOCAL_AVD
from run_slice_build import inputs
from verify_python_runtime import verify as verify_runtime

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = 'org.calltrack.community.dev'
TEST_PACKAGE = PACKAGE + '.test'
TEST_CLASS = 'com.markobl.calllogsync.slice.CallbackReminderCrashWindowTest'
ACTIVITY = PACKAGE + '/com.markobl.calllogsync.slice.CalendarSliceActivity'
APKS = ('app/build/outputs/apk/debug/app-debug.apk',
        'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')
BOUNDARIES = ('saved', 'scheduled', 'submitted')


def artifact_hashes():
    return {path: hashlib.sha256((ROOT / path).read_bytes()).hexdigest() for path in APKS}


def validated_build(sdk):
    raw = (ROOT / '.local/slice-evidence/build-receipt.json').read_bytes()
    build = json.loads(raw)
    if (build.get('exit_code') != 0 or build.get('inputs_unchanged') is not True
            or build.get('inputs') != inputs()):
        raise RuntimeError('Successful build receipt does not match current source')
    if build.get('artifacts') != artifact_hashes():
        raise RuntimeError('Exact two APKs differ from successful build')
    aapt = sdk / 'build-tools/35.0.0/aapt'
    for package, path in zip((PACKAGE, TEST_PACKAGE), APKS):
        identity = subprocess.check_output(
            [str(aapt), 'dump', 'badging', str(ROOT / path)], text=True, timeout=30)
        names = re.findall(r"^package: name='([^']+)'", identity, re.MULTILINE)
        if names != [package]:
            raise RuntimeError('Unexpected APK identity')
        permissions = set(re.findall(
            r"uses-permission(?:-sdk-23)?: name='android\.permission\.([A-Z_]+)'", identity))
        if permissions & {'WRITE_CALL_LOG', 'READ_CONTACTS', 'WRITE_CONTACTS',
                          'CALL_PHONE', 'RECORD_AUDIO', 'INTERNET'}:
            raise RuntimeError('APK requests a permission outside the callback fixture scope')
    return build, hashlib.sha256(raw).hexdigest()


def callback_id(token):
    # Match Java UUID.nameUUIDFromBytes; this is fixture identity, not security.
    digest = hashlib.md5(('callback-crash-' + token).encode(), usedforsecurity=False).digest()
    return str(uuid.UUID(bytes=digest, version=3))


def checkpoint_matches(data, token, boundary, pid):
    expected = {'format_version': 1, 'kind': 'callback-reminder-crash-checkpoint',
                'checkpoint': 'before_process_kill', 'fixture_token': token,
                'boundary': boundary, 'callback_id': callback_id(token), 'pid': pid,
                'process': PACKAGE, 'unfinished_work': 0 if boundary == 'saved' else 1,
                'unfinished_recovery': 1, 'revision': 1, 'generation': 1, 'notified_generation': 0,
                'reminder_state': 'RETRY' if boundary == 'saved' else 'WAITING'}
    if any(data.get(key) != value or type(data.get(key)) is not type(value)
           for key, value in expected.items()):
        raise RuntimeError('Crash checkpoint identity or scheduling evidence differs')
    if type(data.get('due_at_milliseconds')) is not int or data['due_at_milliseconds'] <= 0:
        raise RuntimeError('Crash checkpoint lacks durable reminder state')
    active = data.get('active_notification')
    if boundary == 'submitted':
        if (not isinstance(active, dict) or active.get('tag') != 'calltrack.callback.' + callback_id(token)
                or type(active.get('id')) is not int or active['id'] != 1
                or type(active.get('post_time')) is not int or active['post_time'] <= 0):
            raise RuntimeError('Crash checkpoint lacks the exact submitted notification')
    elif 'active_notification' not in data or active is not None:
        raise RuntimeError('Unexpected notification at scheduling boundary')


def result_matches(data, token, boundary, before_pid, after_pid):
    expected = {'format_version': 1, 'kind': 'callback-reminder-crash-result',
                'fixture_token': token, 'boundary': boundary, 'callback_id': callback_id(token),
                'previous_pid': before_pid, 'pid': after_pid, 'recovered': True,
                'cleanup_verified': True, 'provider_permissions_denied': True,
                'notification_permission_granted': True, 'one_unfinished_work_after_reconcile': True,
                'marker_advanced_after_replay': True, 'repeat_delivery_ignored': True,
                'reconcile_preserved_active_notification': True if boundary == 'submitted' else None,
                'automatic_delivery_qualified': False, 'physical_notification_qualified': False}
    if (before_pid == after_pid or any(key not in data or data[key] != value
            or type(data[key]) is not type(value) for key, value in expected.items())):
        raise RuntimeError('Recovery receipt lacks exact process, recovery or cleanup evidence')


def require_instrumentation(output, method, crash=False):
    if (f'INSTRUMENTATION_STATUS: test={method}' not in output.splitlines()
            or f'INSTRUMENTATION_STATUS: class={TEST_CLASS}' not in output.splitlines()
            or 'FAILURES' in output or 'INSTRUMENTATION_FAILED' in output
            or re.search(r'^INSTRUMENTATION_STATUS_CODE: -[12]$', output, re.MULTILINE)):
        raise RuntimeError('Native phase failed before its required result')
    if crash:
        if not re.search(r'^INSTRUMENTATION_RESULT: shortMsg=Process crashed\.?$', output, re.MULTILINE):
            raise RuntimeError('Intentional native process-death result is missing')
    elif 'OK (1 test)' not in output or 'shortMsg=' in output:
        raise RuntimeError('Native recovery phase did not pass exactly one test')


def qualify(serial, sdk=None):
    if not re.fullmatch(r'emulator-\d+', serial):
        raise RuntimeError('Callback harness refuses a physical-device serial')
    runtime = verify_runtime(ROOT)
    sdk = (sdk or ROOT / '.local/android-sdk').resolve()
    build, build_hash = validated_build(sdk)
    token = uuid.uuid4().hex
    directory = ROOT / '.local/callback-crash-evidence' / token
    directory.mkdir(mode=0o700, parents=True, exist_ok=False)
    if directory.resolve() != directory:
        raise RuntimeError('Evidence directory must not traverse symlinks')
    receipt = {'result': 'failed', 'run_token': token, 'serial': serial, 'sdk_path': str(sdk),
               'build_receipt_sha256': build_hash, 'inputs': build['inputs'],
               'script_sha256': hashlib.sha256(Path(__file__).read_bytes()).hexdigest(),
               'python_runtime': runtime,
               'artifacts': build['artifacts'], 'steps': [], 'cases': [], 'installed': [],
               'automatic_delivery_qualified': False, 'physical_notification_qualified': False}

    def save(name='receipt.json', value=None):
        temporary = directory / (name + '.next')
        with temporary.open('x', encoding='utf-8') as stream:
            json.dump(receipt if value is None else value, stream, indent=2)
            stream.write('\n')
            stream.flush()
            os.fsync(stream.fileno())
        os.replace(temporary, directory / name)
        descriptor = os.open(directory, os.O_RDONLY | os.O_DIRECTORY)
        try:
            os.fsync(descriptor)
        finally:
            os.close(descriptor)

    def command(*args, allow_failure=False, timeout=30):
        step = {'args': list(args)}
        receipt['steps'].append(step)
        try:
            result = subprocess.run([str(sdk / 'platform-tools/adb'), '-s', serial, *args],
                                    capture_output=True, text=True, timeout=timeout)
            step.update(exit_code=result.returncode, output=result.stdout + result.stderr)
            if result.returncode and not allow_failure:
                raise RuntimeError('ADB command failed: ' + ' '.join(args[:3]))
            return result
        except subprocess.TimeoutExpired:
            step['timed_out'] = True
            raise RuntimeError('ADB command timed out; no native qualification inferred') from None
        finally:
            save()

    def output(*args):
        return command(*args).stdout.strip()

    def absent(package):
        return 'package:' + package not in output('shell', 'pm', 'list', 'packages', package).splitlines()

    def launch():
        if 'Status: ok' not in output('shell', 'am', 'start', '-W', '-n', ACTIVITY):
            raise RuntimeError('Normal callback host activity launch not confirmed')
        value = output('shell', 'pidof', PACKAGE)
        if not re.fullmatch(r'[1-9]\d*', value):
            raise RuntimeError('Expected exactly one live application main PID')
        output('shell', 'test', '-d', '/proc/' + value)
        return int(value)

    def phase(method, fixture_token, boundary):
        crash = method == 'crashAtReminderBoundary'
        result = command('shell', 'am', 'instrument', '--no-restart', '-w', '-r',
                         '-e', 'callbackCrashWindow', 'true', '-e', 'fixtureToken', fixture_token,
                         '-e', 'callbackCrashBoundary', boundary, '-e', 'class',
                         TEST_CLASS + '#' + method, TEST_PACKAGE + '/androidx.test.runner.AndroidJUnitRunner',
                         allow_failure=crash, timeout=120)
        require_instrumentation(result.stdout, method, crash)

    def read_native(fixture_token, suffix, name):
        raw = output('exec-out', 'run-as', PACKAGE, 'cat',
                     'no_backup/callback-crash-' + fixture_token + suffix + '.json')
        data = json.loads(raw)
        if not isinstance(data, dict):
            raise RuntimeError('Native checkpoint or result is not an object')
        save(name, data)
        return data, hashlib.sha256((directory / name).read_bytes()).hexdigest()

    try:
        baseline = {key: output('shell', 'getprop', prop) for key, prop in (
            ('qemu', 'ro.kernel.qemu'), ('api', 'ro.build.version.sdk'),
            ('fingerprint', 'ro.build.fingerprint'))}
        baseline['avd'] = output('emu', 'avd', 'name').splitlines()[0]
        receipt['baseline'] = baseline
        if baseline['qemu'] != '1' or baseline['api'] != '37' or baseline['avd'] != ANDROID17_LOCAL_AVD:
            raise RuntimeError('Requires exactly the dedicated CallTrack Android 17 emulator')
        require_healthy_boot(output)
        for package in (PACKAGE, TEST_PACKAGE):
            if not absent(package):
                raise RuntimeError('Refusing to replace existing package ' + package)
        for package, path in zip((PACKAGE, TEST_PACKAGE), APKS):
            receipt['installed'].append(package)  # Persist ownership before any uncertain install.
            save()
            if 'Success' not in command('install', str(ROOT / path), timeout=60).stdout.splitlines():
                raise RuntimeError('Installation not confirmed')
        output('shell', 'pm', 'grant', PACKAGE, 'android.permission.POST_NOTIFICATIONS')
        for boundary in BOUNDARIES:
            fixture_token = uuid.uuid4().hex
            case = {'boundary': boundary, 'fixture_token': fixture_token, 'result': 'failed'}
            receipt['cases'].append(case)
            before = launch()
            case['before_pid'] = before
            phase('crashAtReminderBoundary', fixture_token, boundary)
            checkpoint, case['checkpoint_sha256'] = read_native(fixture_token, '', boundary + '-checkpoint.json')
            checkpoint_matches(checkpoint, fixture_token, boundary, before)
            deadline = time.monotonic() + 10
            while True:
                dead = command('shell', 'test', '!', '-d', '/proc/' + str(before), allow_failure=True)
                if dead.returncode == 0:
                    break
                if dead.returncode != 1 or dead.stderr.strip() or time.monotonic() >= deadline:
                    raise RuntimeError('Original native process death was not verified')
                time.sleep(0.1)
            case['old_pid_gone'] = True
            after = launch()
            if before == after:
                raise RuntimeError('Recovery did not start a different process')
            case['after_pid'] = after
            phase('recoverReminderBoundary', fixture_token, boundary)
            result, case['result_sha256'] = read_native(fixture_token, '-result', boundary + '-result.json')
            result_matches(result, fixture_token, boundary, before, after)
            case['result'] = 'passed'
        if inputs() != build['inputs'] or artifact_hashes() != build['artifacts']:
            raise RuntimeError('Source or artifacts changed during native qualification')
        receipt['result'] = 'passed'
    except Exception as error:
        receipt['error'] = str(error)
    finally:
        removals = {}
        for package in reversed(receipt['installed']):
            try:
                command('uninstall', package, allow_failure=True, timeout=60)
            except Exception as error:
                receipt.setdefault('cleanup_notes', []).append(str(error))
            try:
                removals[package] = absent(package)
            except Exception as error:
                removals[package] = False
                receipt.setdefault('cleanup_notes', []).append(str(error))
        receipt['packages_removed'] = removals
        receipt['cleanup_verified'] = all(removals.values())
        if not receipt['cleanup_verified']:
            receipt['result'] = 'failed'
        save()
    print(json.dumps({key: receipt.get(key) for key in ('result', 'run_token', 'cleanup_verified', 'error')}))
    return 0 if receipt['result'] == 'passed' else 1


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--sdk', type=Path, help='Default: repository .local/android-sdk')
    arguments = parser.parse_args()
    raise SystemExit(qualify(arguments.serial, arguments.sdk))
