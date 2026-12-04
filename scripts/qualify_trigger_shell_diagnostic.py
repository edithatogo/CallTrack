from pathlib import Path
import json
import subprocess
import time
import uuid

out = Path('.local/slice-evidence/trigger-shell-diagnostic')
out.mkdir(exist_ok=False)
serial = 'emulator-5554'
package = 'org.calltrack.community.dev'
test_package = package + '.test'
token = uuid.uuid4().hex
account = package + '.parity.' + token
klass = 'com.markobl.calllogsync.slice.CallHistoryTriggerTest'
adb = [str(Path('.local/android-sdk/platform-tools/adb').resolve()), '-s', serial]
receipt = {'scope': 'debug-only-synthetic-shell-process-probe', 'result': 'failed',
           'completed': [], 'cleanup': False}
installed = []

def cmd(*args, timeout=90):
    result = subprocess.run([*adb, *args], text=True, capture_output=True, timeout=timeout)
    if result.returncode:
        raise RuntimeError(f'adb {args[0]} failed: {result.stderr[:300]}')
    return result.stdout.strip()

def main_pid():
    result = subprocess.run([*adb, 'shell', 'pidof', package], text=True, capture_output=True, timeout=15)
    return result.stdout.strip() if result.returncode == 0 else ''

def has_job():
    dump = cmd('shell', 'dumpsys', 'jobscheduler')
    return any(line.strip().startswith('JOB ') and package in line and
               '#CallHistoryTriggerProbe#' in line for line in dump.splitlines())

def check(method):
    result = cmd('shell', 'am', 'instrument', '-w', '-r', '-e', 'fixtureToken', token,
                 '-e', 'class', klass + '#' + method,
                 test_package + '/androidx.test.runner.AndroidJUnitRunner', timeout=180)
    (out / f'{method}.log').write_text(result + '\n')
    if 'OK (1 test)' not in result or 'FAILURES!!!' in result:
        raise RuntimeError('Instrumentation failed: ' + method)
    receipt['completed'].append(method)
    print(method + ' passed', flush=True)

def scoped_query():
    remote = f'content query --uri content://call_log/calls --projection _id --where "subscription_id=\'{account}\'"'
    result = cmd('shell', remote)
    if 'Exception' in result or 'Error' in result:
        raise RuntimeError('Scoped fixture query failed')
    return result

try:
    assert cmd('emu', 'avd', 'name').splitlines()[0] == 'calltrack-track14-api37'
    assert cmd('shell', 'getprop', 'ro.build.version.sdk') == '37'
    assert cmd('shell', 'getprop', 'sys.boot_completed') == '1'
    assert not cmd('shell', 'pm', 'list', 'packages', package)
    assert scoped_query() == 'No result found.'
    for name, apk in ((package, 'app/build/outputs/apk/debug/app-debug.apk'),
                      (test_package, 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')):
        installed.append(name)
        assert 'Success' in cmd('install', apk, timeout=180)
        assert 'Success' in cmd('shell', 'cmd', 'package', 'compile', '-m', 'speed', name)
    cmd('shell', 'pm', 'grant', package, 'android.permission.READ_CALL_LOG')
    check('callLogProviderWakesRearmedWorkForPhoneAndUnifiedChanges')
    check('prepareCallLogTriggerForProcessDeath')
    work_id = cmd('shell', 'run-as', package, 'cat', 'cache/trigger-probe-' + token)
    assert uuid.UUID(work_id)
    cmd('shell', 'am', 'start', '-n', package + '/com.markobl.calllogsync.slice.CalendarSliceActivity')
    time.sleep(5)
    original = main_pid()
    assert original and original.isdigit()
    cmd('shell', 'input', 'keyevent', 'KEYCODE_HOME')
    time.sleep(2)
    assert has_job()
    cmd('shell', 'run-as', package, 'kill', '-9', original)
    deadline = time.monotonic() + 15
    while main_pid() and time.monotonic() < deadline:
        time.sleep(0.2)
    if main_pid():
        raise RuntimeError('App process survived the signal')
    assert has_job()
    receipt['completed'].append('app process absent with job registered')
    print('App process absent; inserting tagged call', flush=True)
    date = int(time.time() * 1000)
    remote = ('content insert --uri content://call_log/calls '
              f'--bind subscription_id:s:{account} --bind number:s:5550100 '
              f'--bind date:l:{date} --bind type:i:2 --bind duration:l:2 --bind presentation:i:1')
    result = cmd('shell', remote)
    if 'Exception' in result or 'Error' in result:
        raise RuntimeError('Synthetic call fixture insert failed')
    assert scoped_query() != 'No result found.'
    receipt['completed'].append('tagged call inserted while app process absent')
    deadline = time.monotonic() + 40
    restarted = False
    while time.monotonic() < deadline:
        current = main_pid()
        restarted = restarted or bool(current and current != original)
        if restarted and not has_job():
            break
        time.sleep(1)
    else:
        raise RuntimeError('Triggered job did not settle after process death')
    receipt['completed'].append('app restarted and trigger job settled')
    check('verifyCallLogTriggerAfterProcessDeath')
    receipt['result'] = 'passed'
except (AssertionError, RuntimeError, OSError, subprocess.SubprocessError) as error:
    receipt['error'] = str(error) or 'An assertion failed'
finally:
    try:
        if installed:
            check('cleanupCallLogProcessDeathProbe')
            assert scoped_query() == 'No result found.'
            for name in reversed(installed):
                assert 'Success' in cmd('uninstall', name)
            assert not cmd('shell', 'pm', 'list', 'packages', package)
        receipt['cleanup'] = True
    except (AssertionError, RuntimeError, OSError, subprocess.SubprocessError) as error:
        receipt['cleanup_error'] = str(error) or 'Cleanup was not verified'
        receipt['result'] = 'failed'
    (out / 'receipt.json').write_text(json.dumps(receipt, indent=2) + '\n')
    print(json.dumps(receipt, indent=2), flush=True)
if receipt['result'] != 'passed':
    raise SystemExit(1)
