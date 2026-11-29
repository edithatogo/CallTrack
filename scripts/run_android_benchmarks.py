# SPDX-License-Identifier: Apache-2.0
"""Keep the selected, unlocked benchmark phone awake for the Gradle measurement."""
import os
import re
import signal
import subprocess
import time


SETTING = 'stay_on_while_plugged_in'


def power_state(shell):
    return dict(re.findall(r'^  (mPlugType|mStayOn|mWakefulness)=(\w+)$',
                           shell('dumpsys', 'power'), re.MULTILINE))


def measure_with_display(shell, measure):
    plug = int(power_state(shell)['mPlugType'])
    if not 0 < plug <= 15:
        raise RuntimeError('Connect the benchmark phone to power.')
    previous = shell('settings', 'get', 'global', SETTING)
    if previous != 'null' and not re.fullmatch(r'-?[0-9]+', previous):
        raise ValueError('Unexpected Android stay-awake setting.')
    temporary = str((0 if previous == 'null' else int(previous)) | plug)
    changed = previous != temporary
    try:
        if changed:
            print(f'{SETTING} was {previous}. Applying {temporary} for this measurement.', flush=True)
            shell('settings', 'put', 'global', SETTING, temporary)
        shell('input', 'keyevent', 'KEYCODE_WAKEUP')
        for _ in range(10):
            power = power_state(shell)
            if power.get('mStayOn') == 'true' and power.get('mWakefulness') == 'Awake':
                break
            time.sleep(0.5)
        else:
            raise RuntimeError('The benchmark display must stay awake while charging.')
        policy = shell('dumpsys', 'window', 'policy')
        keyguard = re.search(r'^    KeyguardServiceDelegate\n((?:      .*(?:\n|$))+)', policy, re.MULTILINE)
        if not keyguard or not {'showing=false', 'inputRestricted=false'} <= set(keyguard[1].split()):
            raise RuntimeError('Unlock the benchmark phone before starting the measurement.')
        measure()
    finally:
        if changed:
            current = shell('settings', 'get', 'global', SETTING)
            if current == temporary:
                if previous == 'null':
                    shell('settings', 'delete', 'global', SETTING)
                else:
                    shell('settings', 'put', 'global', SETTING, previous)
            if shell('settings', 'get', 'global', SETTING) != previous:
                raise RuntimeError(f'Check the benchmark display setting. Its original value was {previous}.')


def stop(signum, _frame):
    raise SystemExit(128 + signum)


if __name__ == '__main__':
    serial = os.environ['ANDROID_SERIAL']

    def device_shell(*args):
        return subprocess.check_output(['adb', '-s', serial, 'shell', *args], text=True, timeout=15).strip('\r\n')

    signal.signal(signal.SIGTERM, stop)
    measure_with_display(device_shell, lambda: subprocess.run(
        ['./gradlew', ':macrobenchmark:verifyBenchmark', '--stacktrace'], check=True))
