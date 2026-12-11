#!/usr/bin/env python3
"""Run synthetic retry persistence checks on the dedicated API 37 emulator."""
import argparse
import hashlib
import json
import re
import sqlite3
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT = None
ADB = str(ROOT / '.local/android-sdk/platform-tools/adb')
SERIAL = None
EXPECTED_AVD = None
APP = 'org.calltrack.community.dev'
TEST = APP + '.test'
NAMESPACE = 'androidx.work.reconciliation'
WORK_NAMESPACE = 'androidx.work.systemjobscheduler'
ACTIVE_ID = '9a5e3162-7bf2-4ce1-9c4e-c47f66c74611'
MISSING_ID = '9a5e3162-7bf2-4ce1-9c4e-c47f66c74612'
TEST_CLASS = 'com.markobl.calllogsync.slice.WorkManagerDurableRetryProbeTest'
RUNNER = TEST + '/androidx.test.runner.AndroidJUnitRunner'
# Android may batch ready background jobs for over 30 minutes. This is a test
# limit, not an execution promise; actual scheduler delivery is still required.
AUTOMATIC_RETRY_WAIT_SECONDS = 40 * 60
APKS = [ROOT / 'app/build/outputs/apk/debug/app-debug.apk',
        ROOT / 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk']
sys.path.insert(0, str(ROOT / 'scripts'))
from run_slice_build import inputs  # noqa: E402


def command(*args, timeout=180):
    result = subprocess.run([ADB, '-s', SERIAL, *args], capture_output=True, text=True,
                            timeout=timeout, check=True)
    return result.stdout.replace('\r', '').strip()


def absent(package):
    return 'package:' + package not in command('shell', 'pm', 'list', 'packages', package).splitlines()


def healthy():
    if command('emu', 'avd', 'name').splitlines()[0] != EXPECTED_AVD:
        raise RuntimeError('Unexpected AVD')
    if command('shell', 'getprop', 'ro.build.version.sdk') != '37':
        raise RuntimeError('Unexpected API level')
    if command('shell', 'getprop', 'ro.kernel.qemu') != '1':
        raise RuntimeError('Not an emulator')
    if command('shell', 'getprop', 'sys.boot_completed') != '1':
        raise RuntimeError('Boot incomplete')
    if command('shell', 'service', 'check', 'phone') != 'Service phone: found':
        raise RuntimeError('Phone service unavailable')


def instrument(method, scenario):
    output = command('shell', 'am', 'instrument', '-w', '-r', '-e', 'durableRetryDiagnostic',
                     'true', '-e', 'class', TEST_CLASS + '#' + method, RUNNER, timeout=300)
    (OUT / (scenario + '-' + method + '.log')).write_text(output + '\n')
    if 'OK (1 test)' not in output or 'FAILURES!!!' in output or 'INSTRUMENTATION_FAILED' in output:
        raise RuntimeError('Instrumentation failed: ' + method)


def state(namespace=NAMESPACE, job_id=0):
    result = subprocess.run([ADB, '-s', SERIAL, 'shell', 'cmd', 'jobscheduler', 'get-job-state',
                             '-n', namespace, APP, str(job_id)], capture_output=True, text=True, timeout=30)
    output = result.stdout.replace('\r', '').strip()
    if result.returncode == 0:
        return output
    if re.fullmatch(r'unknown\([^)]*/jid' + str(job_id) + r'\)', output):
        return 'absent'
    raise RuntimeError('JobScheduler state query failed: ' + output)


def wait_for(predicate, message, seconds, poll_interval=0.5):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        try:
            if predicate():
                return
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
            pass
        time.sleep(poll_interval)
    raise RuntimeError(message)


def install():
    if not absent(APP) or not absent(TEST):
        raise RuntimeError('Refusing to replace an existing app or test package')
    for apk in APKS:
        if 'Success' not in command('install', str(apk)):
            raise RuntimeError('Install did not report success')
    # Match the existing UI acceptance setup and avoid first-launch ART
    # extraction delays being mistaken for a recovery failure.
    for package in (APP, TEST):
        if 'Success' not in command('shell', 'cmd', 'package', 'compile', '-m', 'speed', package):
            raise RuntimeError('Package dex compilation was not confirmed: ' + package)


def uninstall():
    for package in (TEST, APP):
        if not absent(package):
            command('uninstall', package)
    return absent(TEST) and absent(APP)


def launch_test_app(result):
    activity = APP + '/com.markobl.calllogsync.slice.CalendarSliceActivity'
    output = command('shell', 'am', 'start', '-W', '-n', activity)
    if not re.search(r'^Status: ok$', output, re.MULTILINE):
        raise RuntimeError('Synthetic app launcher did not start successfully')
    command('shell', 'input', 'keyevent', 'KEYCODE_HOME')
    result['standby_bucket_before_prepare'] = command('shell', 'am', 'get-standby-bucket', APP)
    if result['standby_bucket_before_prepare'] not in ('active', '10'):
        raise RuntimeError('Synthetic app was not in the active standby bucket after launch')


def run_retry():
    result = command('shell', 'cmd', 'jobscheduler', 'run', '-f', '-n', NAMESPACE, APP, '0')
    if 'Running job' not in result:
        raise RuntimeError('JobScheduler did not start the retry: ' + result)
    wait_for(lambda: state() == 'absent', 'Retry job did not complete', 45)
    return result


def inspect_recovery(result, scenario, *, rebooted):
    result['active_job_state'] = state(WORK_NAMESPACE, 90731)
    result['missing_job_state'] = state(WORK_NAMESPACE, 90732)
    if 'absent' in (result['active_job_state'], result['missing_job_state']):
        raise RuntimeError('A synthetic WorkManager job is absent after recovery')
    pid = command('shell', 'pidof ' + APP + ' || true')
    if pid:
        if not re.fullmatch(r'[1-9][0-9]{0,8}', pid):
            raise RuntimeError('Unexpected recovery process identity')
        logcat = command('logcat', '-d', '-v', 'threadtime', '-s',
                         'WM-ForceStopRunnable:D', 'WM-SystemJobScheduler:D', 'WM-SystemJobService:D')
        matching = [line for line in logcat.splitlines() if re.search(r'\s' + pid + r'\s', line)]
        (OUT / (scenario + '-recovery-logcat.log')).write_text('\n'.join(matching) + '\n')
        command('shell', 'run-as', APP, 'kill', '-9', pid)
        wait_for(lambda: not command('shell', 'pidof ' + APP + ' || true'),
                 'Recovery process survived inspection kill', 15)
    names = command('shell', 'run-as', APP, 'ls', 'no_backup').splitlines()
    database = 'androidx.work.workdb'
    if database not in names:
        raise RuntimeError('Synthetic WorkManager database was not found')
    snapshot = OUT / (scenario + '-database')
    snapshot.mkdir(mode=0o700)
    hashes = {}
    for name in (database, database + '-wal', database + '-shm'):
        if name in names:
            data = subprocess.run([ADB, '-s', SERIAL, 'exec-out', 'run-as', APP, 'cat',
                                   'no_backup/' + name], capture_output=True, timeout=30, check=True).stdout
            (snapshot / name).write_bytes(data)
            hashes[name] = hashlib.sha256(data).hexdigest()
    with sqlite3.connect((snapshot / database).as_uri() + '?mode=ro', uri=True) as db:
        db.execute('PRAGMA query_only=ON')
        rows = db.execute('SELECT id, state, schedule_requested_at FROM WorkSpec WHERE id IN (?, ?)',
                          (ACTIVE_ID, MISSING_ID)).fetchall()
        mappings = db.execute('SELECT work_spec_id, generation, system_id FROM SystemIdInfo '
                              'WHERE work_spec_id IN (?, ?)', (ACTIVE_ID, MISSING_ID)).fetchall()
    by_id = {row[0]: row[1:] for row in rows}
    if set(by_id) != {ACTIVE_ID, MISSING_ID} or any(value[0] != 0 for value in by_id.values()):
        raise RuntimeError('Synthetic work state was not retained')
    if by_id[ACTIVE_ID][1] != 2000 and not (rebooted and by_id[ACTIVE_ID][1] > 0):
        raise RuntimeError('Active job timestamp was not preserved across process death')
    if by_id[MISSING_ID][1] <= 0:
        raise RuntimeError('Missing work was not rescheduled')
    if set(mappings) != {(ACTIVE_ID, 0, 90731), (MISSING_ID, 0, 90732)}:
        raise RuntimeError('Synthetic job mappings changed unexpectedly')
    result['database_sha256'] = hashes
    result['active_timestamp'] = by_id[ACTIVE_ID][1]
    result['missing_timestamp'] = by_id[MISSING_ID][1]
    result['inspection_verified'] = True


def process_death(result):
    # A real user must open the app before enabling its feature. Without a
    # launcher use, a fresh instrumentation-only install can enter NEVER and
    # has no background quota, which tests a different platform state.
    launch_test_app(result)
    args = [ADB, '-s', SERIAL, 'shell', 'am', 'instrument', '-w', '-r',
            '-e', 'durableRetryDiagnostic', 'true', '-e', 'holdForProcessKill', 'true',
            '-e', 'class', TEST_CLASS + '#prepare', RUNNER]
    with (OUT / 'process-death-held-prepare.log').open('w') as stream:
        held = subprocess.Popen(args, stdout=stream, stderr=subprocess.STDOUT, text=True)
        try:
            def ready():
                if held.poll() is not None:
                    raise RuntimeError('Held fixture exited before process termination')
                return command('shell', 'run-as', APP, 'cat', 'cache/durable-retry-ready') == 'ready'

            wait_for(ready, 'Prepared fixture did not signal readiness', 35)
            result['before_kill'] = state()
            if result['before_kill'] == 'absent':
                raise RuntimeError('Retry job was absent before process kill')
            pid = command('shell', 'pidof', APP)
            if not re.fullmatch(r'[1-9][0-9]{0,8}', pid):
                raise RuntimeError('Expected one running app process')
            command('shell', 'run-as', APP, 'kill', '-9', pid)
            wait_for(lambda: not command('shell', 'pidof ' + APP + ' || true'), 'App process survived', 15)
            result['after_kill'] = state()
            if result['after_kill'] == 'absent':
                raise RuntimeError('Retry job did not survive process kill')
            result['abrupt_process_termination_verified'] = True
        finally:
            if held.poll() is None:
                held.terminate()
                try:
                    held.wait(timeout=5)
                except subprocess.TimeoutExpired:
                    held.kill()
                    held.wait(timeout=5)
    started = time.monotonic()
    try:
        wait_for(lambda: state() == 'absent', 'Retry job did not run automatically after process death',
                 AUTOMATIC_RETRY_WAIT_SECONDS, poll_interval=5)
    finally:
        result['automatic_retry_wait_seconds'] = round(time.monotonic() - started, 1)
    result['automatic_retry_verified'] = True
    inspect_recovery(result, 'process-death', rebooted=False)


def reboot(result):
    args = [ADB, '-s', SERIAL, 'shell', 'am', 'instrument', '-w', '-r',
            '-e', 'durableRetryDiagnostic', 'true', '-e', 'holdForProcessKill', 'true',
            '-e', 'class', TEST_CLASS + '#prepare', RUNNER]
    with (OUT / 'reboot-held-prepare.log').open('w') as stream:
        held = subprocess.Popen(args, stdout=stream, stderr=subprocess.STDOUT, text=True)
        try:
            def ready():
                if held.poll() is not None:
                    raise RuntimeError('Held fixture exited before reboot')
                return command('shell', 'run-as', APP, 'cat', 'cache/durable-retry-ready') == 'ready'

            wait_for(ready, 'Prepared reboot fixture did not signal readiness', 35)
            result['before_reboot'] = state()
            if result['before_reboot'] == 'absent':
                raise RuntimeError('Retry job was absent before reboot')
            # Prevent natural dispatch before we can observe persistence; the app is disposable.
            command('shell', 'am', 'set-standby-bucket', APP, 'restricted')
            result['standby_bucket_before_reboot'] = command('shell', 'am', 'get-standby-bucket', APP)
            if result['standby_bucket_before_reboot'] not in ('restricted', '45'):
                raise RuntimeError('Could not hold the disposable app in restricted standby')
            # JobScheduler writes its persistent store asynchronously. Give that write time
            # to finish, then record scheduler state before restarting the emulator.
            time.sleep(12)
            result['before_reboot_after_store_delay'] = state()
            if result['before_reboot_after_store_delay'] == 'absent':
                raise RuntimeError('Retry disappeared before reboot')
            dump = command('shell', 'dumpsys', 'jobscheduler')
            (OUT / 'pre-reboot-jobstore-summary.log').write_text(
                '\n'.join(line for line in dump.splitlines()
                          if 'PersistStats:' in line or APP in line or NAMESPACE in line) + '\n')
            before = command('shell', 'cat', '/proc/sys/kernel/random/boot_id')
            command('reboot')
        finally:
            if held.poll() is None:
                held.terminate()
                try:
                    held.wait(timeout=5)
                except subprocess.TimeoutExpired:
                    held.kill()
                    held.wait(timeout=5)
    wait_for(lambda: command('shell', 'getprop', 'sys.boot_completed', timeout=5) == '1',
             'Emulator did not finish rebooting', 180)
    healthy()
    after = command('shell', 'cat', '/proc/sys/kernel/random/boot_id')
    if before == after or not re.fullmatch(r'[0-9a-f-]{36}', after):
        raise RuntimeError('Emulator boot identity did not change')
    result['boot_identity_changed'] = True
    result['after_reboot'] = state()
    dump = command('shell', 'dumpsys', 'jobscheduler')
    (OUT / 'post-reboot-jobstore-summary.log').write_text(
        '\n'.join(line for line in dump.splitlines()
                  if 'PersistStats:' in line or APP in line or NAMESPACE in line) + '\n')
    log = command('logcat', '-d', '-v', 'threadtime', '-s', 'JobStore:D',
                  'WM-ForceStopRunnable:D', 'WM-SystemJobScheduler:D', 'WM-SystemJobService:D')
    (OUT / 'post-reboot-scheduler-logcat.log').write_text('\n'.join(
        line for line in log.splitlines() if APP in line or 'JobStore:' in line) + '\n')
    if result['after_reboot'] == 'absent':
        result['active_job_state_after_reboot'] = state(WORK_NAMESPACE, 90731)
        result['missing_job_state_after_reboot'] = state(WORK_NAMESPACE, 90732)
        raise RuntimeError('Retry job was not observed after reboot')
    result['forced_run'] = run_retry()
    inspect_recovery(result, 'reboot', rebooted=True)


def emulator_serial(value):
    match = re.fullmatch(r'emulator-([0-9]+)', value)
    if match is None:
        raise RuntimeError('A dedicated emulator serial is required')
    port = int(match.group(1))
    if not 5554 <= port <= 5682 or port % 2:
        raise RuntimeError('A dedicated emulator serial is required')
    return f'emulator-{port}'


def main():
    global OUT, SERIAL, EXPECTED_AVD
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--avd', required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--reboot-only', action='store_true')
    args = parser.parse_args()
    SERIAL = emulator_serial(args.serial)
    if not re.fullmatch(r'[A-Za-z0-9_.-]{1,80}', args.avd):
        raise RuntimeError('A dedicated AVD name is required')
    EXPECTED_AVD, OUT = args.avd, args.output.resolve()
    OUT.mkdir(mode=0o700, parents=True, exist_ok=False)
    healthy()
    if not absent(APP) or not absent(TEST):
        raise RuntimeError('Fixture package already installed')
    build = json.loads((ROOT / '.local/slice-evidence/build-receipt.json').read_text())
    if build['exit_code'] or not build['inputs_unchanged'] or build['inputs'] != inputs():
        raise RuntimeError('Build receipt does not match the current diagnostic source')
    for apk in APKS:
        if build['artifacts'][str(apk.relative_to(ROOT))] != hashlib.sha256(apk.read_bytes()).hexdigest():
            raise RuntimeError('APK differs from source-bound build receipt')
    receipt = {'scope': 'synthetic Android 17 emulator qualification; not physical acceptance',
               'candidate': json.loads((ROOT / 'workmanager-fork/provenance.json').read_text()),
               'artifacts': build['artifacts'], 'scenarios': {}, 'packages_removed': False}
    error = None
    completed = False
    try:
        scenarios = (('process_death', process_death), ('reboot', reboot))
        if args.reboot_only:
            scenarios = (('reboot', reboot),)
        for name, check in scenarios:
            install()
            result = {'result': 'failed', 'fixture_cleanup_verified': False}
            receipt['scenarios'][name] = result
            try:
                check(result)
                result['result'] = 'passed'
            finally:
                result['packages_removed'] = uninstall()
                result['fixture_cleanup_verified'] = result['packages_removed']
                if not result['packages_removed']:
                    raise RuntimeError('Synthetic packages were not removed')
        completed = True
    except Exception as exc:
        error = str(exc)
        receipt['error'] = error
    finally:
        try:
            receipt['packages_removed'] = uninstall()
        except Exception as exc:
            receipt['cleanup_error'] = str(exc)
        receipt['result'] = 'passed' if completed and not error and receipt['packages_removed'] else 'failed'
        (OUT / 'receipt.json').write_text(json.dumps(receipt, indent=2) + '\n')
        print(json.dumps({'result': receipt['result'], 'error': error,
                          'scenarios': receipt['scenarios'], 'packages_removed': receipt['packages_removed']}))
    if receipt['result'] != 'passed':
        raise SystemExit(1)


if __name__ == '__main__':
    main()
