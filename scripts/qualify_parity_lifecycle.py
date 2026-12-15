#!/usr/bin/env -S uv run python
"""Dedicated-emulator launcher, reboot, offline and Doze recovery acceptance.

Requires selected device, matching build receipt and absent test packages. On native
failure attempts scoped fixture recovery BEFORE uninstalling its cleanup code.
"""
from parity_targets import is_dedicated_avd
from parity_health import require_healthy_boot
import argparse
import hashlib
import json
import re
import time
from parity_environment import EmulatorEnvironment
from pathlib import Path
import subprocess
import uuid
from run_slice_build import inputs
from lifecycle_status import completed_for_source, status_snapshot
from qualify_parity_ui import runtime_failure_summary

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = 'org.calltrack.community.dev'
TEST_PACKAGE = PACKAGE + '.test'
TEST_CLASS = 'com.markobl.calllogsync.slice.LifecycleProviderTest'
# DataStore's dataStoreFile places the configured name under filesDir/datastore.
# https://developer.android.com/reference/kotlin/androidx/datastore/package-summary
SETTINGS_READ = ('exec-out', 'run-as', PACKAGE, 'cat', 'files/datastore/calltrack_settings.pb')
BOOT_COMPLETED_READ = ('shell', 'getprop', 'sys.boot_completed')
BOOT_ID_READ = ('shell', 'cat', '/proc/sys/kernel/random/boot_id')
SAFE_RUNTIME_CATEGORIES = {
    'runtime-fatal-exception=true', 'runtime-anr=true', 'runtime-permission-denial=true',
    'runtime-permission-controller=true', 'runtime-background-start-blocked=true',
    'runtime-test-process-died=true', 'runtime-app-process-died=true',
    'runtime-shell-pipe-failure=true',
} | {'runtime-fatal-process=' + name for name in
     ('test', 'app', 'driver', 'permission-controller', 'input-method', 'platform', 'other')}
SAFE_RUNTIME_CATEGORIES |= {'runtime-fatal-source=' + name for name in
                            ('test', 'app', 'project', 'permission-controller', 'input-method', 'platform')}


def crash_summary(serial):
    """Return only categorized runtime diagnostics, never raw log text."""
    result = subprocess.run(
        [str(ROOT / '.local/android-sdk/platform-tools/adb'), '-s', serial,
         'logcat', '-d', '-v', 'threadtime', '-t', '1000'],
        capture_output=True, text=True, timeout=45,
    )
    if result.returncode:
        return 'crash-log-unavailable'
    categories = []
    for category in runtime_failure_summary(result.stdout).split():
        if category in SAFE_RUNTIME_CATEGORIES:
            categories.append(category)
        elif category.startswith('runtime-exception='):
            categories.append('runtime-exception-present=true')
        elif category.startswith('runtime-project-frame='):
            categories.append('runtime-project-frame-present=true')
    for label, package in (('test', TEST_PACKAGE), ('app', PACKAGE)):
        if re.search(r"\blowmemorykiller:\s+Kill '" + re.escape(package) + r"'\s*\(\d+\)", result.stdout):
            categories.append('runtime-low-memory-kill-' + label + '=true')
    return ' '.join(category for category in categories if category) or 'no-classified-crash'


def calendar_row_count(stdout, stderr='', allow_boot_delay=False):
    """Distinguish one known post-boot provider-startup condition from real errors."""
    output = (stdout + stderr).strip()
    missing = ['Error while accessing provider:com.android.calendar',
               'java.lang.IllegalStateException: Could not find provider: com.android.calendar']
    if stderr.strip() and (stdout.strip() or not (allow_boot_delay and output.splitlines()[:2] == missing)):
        raise RuntimeError('Scoped calendar read failed')
    if allow_boot_delay and output.splitlines()[:2] == missing:
        return None
    if output == 'No result found.':
        return 0
    rows = output.splitlines()
    if not rows or any(not re.fullmatch(r'Row:\s+\d+\s+_id=\d+', row.strip()) for row in rows):
        raise RuntimeError('Scoped calendar read failed')
    return len(rows)


def observe_completion(read_count, read_status, expected, source_at, timeout, allow_boot_delay=False):
    """Observe the exact event and source-bound status within one fixed deadline."""
    deadline = time.monotonic() + timeout
    provider_starting = allow_boot_delay
    while time.monotonic() < deadline:
        count = read_count(provider_starting)
        if count is None:
            if not provider_starting:
                raise RuntimeError('Scoped calendar read failed')
            time.sleep(1)
            continue
        provider_starting = False
        if count > expected:
            raise RuntimeError('Unexpected duplicate calendar effect')
        if count == expected and time.monotonic() < deadline:
            try:
                status = read_status()
                if completed_for_source(status, source_at) and time.monotonic() < deadline:
                    return
            except RuntimeError:
                pass  # Missing, malformed or unavailable state never counts as completion.
        time.sleep(1)
    raise RuntimeError('Verified event/status did not appear within the observation window')


def canonical_boot_id(value):
    """Parse only canonical UUID text; malformed observations are not identities."""
    try:
        parsed = uuid.UUID(value)
    except (AttributeError, TypeError, ValueError):
        return None
    return parsed if str(parsed) == value else None


def boot_id_fingerprint(fixture_token, boot_id):
    """Keep identities comparable within this fixture without storing their text."""
    return hashlib.sha256((fixture_token + ':' + str(boot_id)).encode('ascii')).hexdigest()


def observe_reboot(command, before_boot, receipt, timeout=180):
    """Observe a completed new boot, allowing only bounded read-only reconnects."""
    deadline = time.monotonic() + timeout
    timeouts = receipt.setdefault('reboot_observation_timeouts', {'boot_completed': 0, 'boot_id': 0})

    def read(category, *args):
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            return None
        try:
            return command(*args, timeout=min(45, remaining))
        except subprocess.TimeoutExpired:
            # Retain the kind of timeout, not the exception's potentially private output.
            timeouts[category] += 1
        except RuntimeError:
            pass  # The owned guest's ADB connection can be offline during reboot.
        return None

    while time.monotonic() < deadline:
        if read('boot_completed', *BOOT_COMPLETED_READ) == '1':
            boot_id = canonical_boot_id(read('boot_id', *BOOT_ID_READ))
            if boot_id is not None and boot_id != before_boot and time.monotonic() < deadline:
                receipt['boot_id_after_sha256'] = boot_id_fingerprint(receipt['fixture_token'], boot_id)
                return
        remaining = deadline - time.monotonic()
        if remaining > 0:
            time.sleep(min(2, remaining))
    raise RuntimeError('Reboot completion not verified')


def ensure_legacy_fixture_root(command):
    """Restore explicitly selected API26 fixture privilege after its real guest reboot."""
    if (command('shell', 'getprop', 'ro.kernel.qemu') != '1'
            or not is_dedicated_avd(command('emu', 'avd', 'name'))):
        raise RuntimeError('Refusing fixture root outside a dedicated emulator')
    if command('shell', 'getprop', 'ro.build.version.sdk') != '26':
        raise RuntimeError('Legacy fixture root is restricted to API26')
    if command('shell', 'id', '-u') == '0':
        return False
    output = command('root')
    if 'cannot' in output.lower():
        raise RuntimeError('Legacy userdebug fixture root unavailable')
    deadline = time.monotonic() + 30
    while time.monotonic() < deadline:
        try:
            if command('shell', 'id', '-u') == '0':
                return True
        except RuntimeError:
            pass  # Only the owned guest's adbd is reconnecting.
        time.sleep(0.25)
    raise RuntimeError('Legacy fixture root readback timed out')


def qualify(serial):
    if not re.fullmatch(r'emulator-\d+', serial):
        raise RuntimeError('Provider harness refuses a physical-device serial')
    evidence = ROOT / '.local/slice-evidence'
    build = json.loads((evidence / 'build-receipt.json').read_text())
    if build['exit_code'] != 0 or not build['inputs_unchanged'] or build['inputs'] != inputs():
        raise RuntimeError('Successful build receipt does not match current source')
    apks = [ROOT / 'app/build/outputs/apk/debug/app-debug.apk',
            ROOT / 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk']
    aapt = ROOT / '.local/android-sdk/build-tools/35.0.0/aapt'
    for package, apk in zip((PACKAGE, TEST_PACKAGE), apks):
        if build['artifacts'].get(str(apk.relative_to(ROOT))) != hashlib.sha256(apk.read_bytes()).hexdigest():
            raise RuntimeError('Artifact differs from successful build')
        identity = subprocess.check_output([str(aapt), 'dump', 'badging', str(apk)], text=True)
        if "package: name='" + package + "'" not in identity:
            raise RuntimeError('Unexpected APK identity')
    receipt = {'fixture_token': uuid.uuid4().hex, 'steps': [], 'artifacts': build['artifacts'],
               'inputs': build['inputs'], 'status_source': SETTINGS_READ[-1]}
    installed = []
    fixture_possible = False
    fixture_clean = False
    environment = None
    metadata = {}

    def command(*args, timeout=None):
        started = time.monotonic()
        reading_status = args == SETTINGS_READ
        if timeout is None:
            timeout = 180 if 'instrument' in args else 45
        result = subprocess.run([str(ROOT / '.local/android-sdk/platform-tools/adb'), '-s', serial, *args],
                                capture_output=True, text=not reading_status,
                                timeout=timeout)
        status = None
        if reading_status:
            # Do not decode or log the settings bytes or stderr, even on failure.
            # A passive file read does not launch instrumentation or request recovery.
            shown = '<settings unavailable>'
            if result.returncode == 0:
                try:
                    status = status_snapshot(result.stdout)
                    shown = json.dumps(status)
                except ValueError:
                    shown = '<invalid settings protobuf>'
        else:
            shown = result.stdout + result.stderr
        # ADB may terminate a boot ID with CRLF; do not trim other characters.
        boot_id_output = result.stdout.removesuffix('\n').removesuffix('\r') if args == BOOT_ID_READ else None
        if args in (BOOT_COMPLETED_READ, BOOT_ID_READ):
            # Boot observations may include arbitrary guest output even on failure.
            if result.returncode:
                shown = 'device-offline' if 'device offline' in (result.stdout + result.stderr).lower() else 'read-error'
            elif args == BOOT_COMPLETED_READ:
                shown = 'boot-complete' if result.stdout.strip() == '1' else 'boot-unconfirmed'
            else:
                shown = 'boot-id-valid' if canonical_boot_id(boot_id_output) is not None else 'boot-id-invalid'
        elif args == ('shell', 'dumpsys', 'power'):
            shown = '\n'.join(line for line in shown.splitlines() if 'mWakefulness=' in line)
        elif args == ('shell', 'cmd', 'wifi', 'status'):
            shown = shown.splitlines()[0] if shown.splitlines() else shown
        receipt['steps'].append({'args': list(args), 'exit_code': result.returncode, 'output': shown,
                                 'host_monotonic_started': started, 'elapsed_seconds': time.monotonic() - started})
        if result.returncode:
            raise RuntimeError('ADB command failed: ' + ' '.join(args))
        if reading_status:
            if status is None:
                raise RuntimeError('Persisted worker status unavailable')
            return status
        # Android's content command reports provider errors on stderr even when
        # adb exits successfully; keep those errors visible to the row validator.
        if args[:3] == ('shell', 'content', 'query'):
            return result.stdout, result.stderr
        if args == BOOT_ID_READ:
            return boot_id_output
        return result.stdout.strip()

    def check(method):
        output = command('shell', 'am', 'instrument', '-w', '-r', '-e', 'fixtureToken', receipt['fixture_token'],
                         '-e', 'class', TEST_CLASS + '#' + method,
                         TEST_PACKAGE + '/androidx.test.runner.AndroidJUnitRunner')
        for key, value in re.findall(r'INSTRUMENTATION_STATUS: (fixtureCalendar|expectedEvents|fixtureSourceAt)=(\d+)', output):
            metadata[key] = int(value)
        crashed = 'shortMsg=Process crashed' in output
        if crashed or 'OK (1 test)' not in output or 'FAILURES' in output or 'INSTRUMENTATION_FAILED' in output:
            if crashed:
                try:
                    receipt['runtime_failure_summary'] = crash_summary(serial)
                except Exception:
                    receipt['runtime_failure_summary'] = 'crash-log-unavailable'
            raise RuntimeError('Native acceptance failed: ' + method)

    def event_count(allow_boot_delay=False):
        calendar = metadata['fixtureCalendar']
        stdout, stderr = command('shell', 'content', 'query', '--uri', 'content://com.android.calendar/events',
                                 '--projection', '_id', '--where', 'calendar_id=' + str(calendar))
        count = calendar_row_count(stdout, stderr, allow_boot_delay)
        if count is None:
            receipt['calendar_provider_boot_waits'] = receipt.get('calendar_provider_boot_waits', 0) + 1
        return count

    def wait_effect_and_status(timeout=90, allow_boot_delay=False):
        observe_completion(event_count, lambda: command(*SETTINGS_READ), metadata['expectedEvents'],
                           metadata['fixtureSourceAt'], timeout, allow_boot_delay)

    def launch():
        output = command('shell', 'am', 'start', '-W', '-n', PACKAGE + '/com.markobl.calllogsync.slice.CalendarSliceActivity')
        if 'Status: ok' not in output:
            raise RuntimeError('Launcher reopen not confirmed')

    def terminate_held_insertion():
        expected = metadata['expectedEvents'] + 1
        args = ['shell', 'am', 'instrument', '-w', '-r', '-e', 'fixtureToken', receipt['fixture_token'],
                '-e', 'class', TEST_CLASS + '#insertAndWaitBeforeReturningProviderId',
                TEST_PACKAGE + '/androidx.test.runner.AndroidJUnitRunner']
        process = subprocess.Popen([str(ROOT / '.local/android-sdk/platform-tools/adb'), '-s', serial, *args],
                                   stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        terminated = False
        recorded = False
        try:
            deadline = time.monotonic() + 40
            while time.monotonic() < deadline:
                if process.poll() is not None:
                    raise RuntimeError('Held insertion exited before host termination')
                if event_count() == expected:
                    if PACKAGE not in command('shell', 'ps', '-A', '-o', 'NAME').splitlines():
                        raise RuntimeError('Held application process disappeared before host termination')
                    if process.poll() is not None:
                        raise RuntimeError('Held insertion exited before host termination')
                    command('shell', 'am', 'force-stop', PACKAGE)
                    if PACKAGE in command('shell', 'ps', '-A', '-o', 'NAME').splitlines():
                        raise RuntimeError('Held application process survived force-stop')
                    terminated = True
                    break
                time.sleep(0.25)
            if not terminated:
                raise RuntimeError('Held insertion effect not observed')
            output, _ = process.communicate(timeout=30)
            receipt['steps'].append({'args': args, 'exit_code': process.returncode,
                                     'output': output, 'expected_process_termination': True})
            recorded = True
            for key, value in re.findall(r'INSTRUMENTATION_STATUS: (fixtureCalendar|expectedEvents|fixtureSourceAt)=(\d+)', output):
                metadata[key] = int(value)
            if metadata['expectedEvents'] != expected:
                raise RuntimeError('Held insertion metadata was not committed before process termination')
            receipt['held_process_termination_verified'] = True
        finally:
            if not recorded:
                # Early guest death and cleanup-only termination are failure evidence.
                try:
                    if process.poll() is None:
                        command('shell', 'am', 'force-stop', PACKAGE)
                except (RuntimeError, OSError, subprocess.SubprocessError) as error:
                    receipt['held_insertion_stop_error'] = type(error).__name__
                try:
                    try:
                        output, _ = process.communicate(timeout=15)
                    except subprocess.TimeoutExpired:
                        # Stop only the owned host adb subprocess after scoped guest cleanup.
                        process.kill()
                        output, _ = process.communicate(timeout=15)
                    receipt['steps'].append({'args': args, 'exit_code': process.returncode,
                                             'output': output, 'expected_process_termination': False})
                except (OSError, subprocess.SubprocessError) as error:
                    receipt['held_instrumentation_capture_error'] = type(error).__name__

    if command('shell', 'getprop', 'ro.kernel.qemu') != '1':
        raise RuntimeError('Not an emulator')
    if not is_dedicated_avd(command('emu', 'avd', 'name')):
        raise RuntimeError('Not the dedicated CallTrack AVD')
    require_healthy_boot(command)
    for package in (PACKAGE, TEST_PACKAGE):
        if 'package:' + package in command('shell', 'pm', 'list', 'packages', package).splitlines():
            raise RuntimeError('Refusing to replace existing package ' + package)
    try:
        receipt['sdk'] = command('shell', 'getprop', 'ro.build.version.sdk')
        environment = EmulatorEnvironment(command, sdk=receipt['sdk'])
        receipt['emulator_original'] = environment.snapshot().copy()
        receipt['android'] = command('shell', 'getprop', 'ro.build.version.release')
        if receipt['sdk'] == '26' and command('shell', 'id', '-u') != '0':
            raise RuntimeError('Select temporary userdebug adb root for API26 call fixtures first')
        for package, apk in zip((PACKAGE, TEST_PACKAGE), apks):
            # A timeout is an unknown outcome, not evidence that installation did not occur.
            installed.append(package)
            if 'Success' not in command('install', str(apk)):
                raise RuntimeError('Installation not confirmed')
        if receipt['sdk'] == '37':
            # Match the UI suite's ART preparation before starting any fixture.
            # Repeated instrumentation processes then share precompiled code.
            for package in (PACKAGE, TEST_PACKAGE):
                if command('shell', 'cmd', 'package', 'compile', '-m', 'speed', package,
                           timeout=180) != 'Success':
                    raise RuntimeError('Package dex compilation not confirmed: ' + package)
        for permission in ('READ_CALENDAR', 'WRITE_CALENDAR'):
            command('shell', 'pm', 'grant', PACKAGE, 'android.permission.' + permission)
        fixture_possible = True
        check('prepareReopenFixtureWithoutScheduledWork')
        command('shell', 'pm', 'grant', PACKAGE, 'android.permission.READ_CALL_LOG')
        command('shell', 'am', 'force-stop', PACKAGE)
        if PACKAGE in command('shell', 'ps', '-A', '-o', 'NAME').splitlines():
            raise RuntimeError('Force-stop left the app process running')
        launch()
        wait_effect_and_status()
        check('verifyExpectedDeliveryAndReceipt')
        check('launcherResumeWithoutSystemWakeRequestsRecovery')
        # Actual death after CalendarContract insertion and before the returned ID is saved.
        terminate_held_insertion()
        launch()
        wait_effect_and_status()
        check('verifyExpectedDeliveryAndReceipt')
        check('prepareNextCallWithoutWake')
        before_boot = canonical_boot_id(command(*BOOT_ID_READ))
        if before_boot is None:
            raise RuntimeError('Original boot ID unavailable or malformed')
        receipt['boot_id_before_sha256'] = boot_id_fingerprint(receipt['fixture_token'], before_boot)
        environment.reboot()
        # Offline ADB is expected during reboot; include connection recovery in the boot budget.
        observe_reboot(command, before_boot, receipt)
        receipt['reboot_verified'] = True
        receipt['boot_observation_window_seconds'] = 180
        # Only the read-only, exact provider-not-yet-registered response may wait in this budget.
        wait_effect_and_status(timeout=180, allow_boot_delay=True)
        if receipt['sdk'] == '26':
            receipt['fixture_root_reacquired_after_observed_boot'] = ensure_legacy_fixture_root(command)
        check('verifyExpectedDeliveryAndReceipt')
        check('prepareNextCallWithoutWake')
        environment.offline()
        check('requestOfflineWakeAndVerifyDelivery')
        receipt['offline_restore'] = environment.restore()
        if not receipt['offline_restore']['verified']:
            raise RuntimeError('Offline environment restoration failed')
        check('prepareDelayedCallForDoze')
        command('shell', 'input', 'keyevent', 'KEYCODE_HOME')
        environment.doze()
        # Delay exceeds the staged request's30-second eligibility, without starting the app.
        hold_until = time.monotonic() + 40
        while time.monotonic() < hold_until:
            if event_count() != metadata['expectedEvents'] - 1:
                raise RuntimeError('Doze request delivered before deferred-recovery observation')
            time.sleep(2)
        if command('shell', 'dumpsys', 'deviceidle', 'get', 'deep') != 'IDLE':
            raise RuntimeError('Deep idle ended before deferral observation')
        receipt['doze_deferral_verified'] = True
        receipt['doze_restore'] = environment.restore()
        if not receipt['doze_restore']['verified']:
            raise RuntimeError('Doze environment restoration failed')
        wait_effect_and_status()  # Observe effect before starting verification instrumentation.
        check('verifyExpectedDeliveryAndReceipt')
        check('cleanupFixture')
        fixture_clean = True
        receipt['result'] = 'passed'
    except Exception as error:
        receipt['result'] = 'failed'
        receipt['error'] = str(error)
        # Observe scheduler/permission/status state before cleanup changes the failed condition.
        if fixture_possible:
            for args in [('shell', 'dumpsys', 'activity', 'exit-info', PACKAGE),
                         ('shell', 'dumpsys', 'meminfo', PACKAGE),
                         ('shell', 'dumpsys', 'package', PACKAGE),
                         ('shell', 'dumpsys', 'jobscheduler', PACKAGE),
                         ('shell', 'cmd', 'appops', 'get', PACKAGE, 'READ_CALL_LOG'),
                         SETTINGS_READ]:
                try:
                    command(*args)
                except Exception as diagnostic_error:
                    receipt.setdefault('diagnostic_errors', []).append(str(diagnostic_error))
    finally:
        if environment is not None:
            receipt['emulator_restored'] = environment.restore()
            if not receipt['emulator_restored']['verified']:
                receipt['result'] = 'failed'
        if fixture_possible and not fixture_clean:
            try:
                for permission in ('READ_CALENDAR', 'WRITE_CALENDAR'):
                    command('shell', 'pm', 'grant', PACKAGE, 'android.permission.' + permission)
                check('cleanupFixture')
                fixture_clean = True
            except Exception as error:
                receipt['cleanup_error'] = str(error)
        receipt['fixture_cleanup_verified'] = fixture_clean if fixture_possible else True
        # Preserve the cleanup instrumentation if fixture removal cannot be verified.
        if receipt['fixture_cleanup_verified']:
            removal_checks = []
            for package in reversed(installed):
                try:
                    # A failed/uncertain install may have left no package; absence is the gate.
                    command('uninstall', package)
                except Exception as error:
                    receipt.setdefault('uninstall_notes', []).append(str(error))
                try:
                    absent = 'package:' + package not in command('shell', 'pm', 'list', 'packages', package).splitlines()
                    removal_checks.append(absent)
                except Exception as error:
                    removal_checks.append(False)
                    receipt['cleanup_error'] = str(error)
            receipt['packages_removed'] = all(removal_checks)
        else:
            receipt['packages_removed'] = False
        if (not receipt['fixture_cleanup_verified'] or not receipt['packages_removed']
                or not receipt.get('emulator_restored', {'verified': True})['verified']):
            receipt['result'] = 'failed'
        (evidence / 'parity-lifecycle-receipt.json').write_text(json.dumps(receipt, indent=2) + '\n')
    print(json.dumps({k: receipt.get(k) for k in ('result', 'fixture_cleanup_verified', 'packages_removed', 'error')}))
    return 0 if receipt.get('result') == 'passed' else 1


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    raise SystemExit(qualify(parser.parse_args().serial))
