#!/usr/bin/env python3
"""Conservative selection of the two hosted recovery suites; never a required-check skip."""
import argparse
from fnmatch import fnmatchcase
import os
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[1]
SLICE = 'app/src/main/kotlin/com/markobl/calllogsync/slice/'
LIFECYCLE = (
    '.github/workflows/lifecycle-qualification.yml',
    *(SLICE + p for p in ('Automatic*.kt', '*Settings*.kt', '*Delivery*.kt', '*Ledger*.kt',
                          'ActivationControl.kt', 'AndroidCallLogSource.kt', 'AndroidCalendarSink.kt',
                          'AndroidWorkStatusStore.kt', 'WorkStatus.kt')),
    *('app/src/androidTest/java/com/markobl/calllogsync/slice/' + p for p in
      ('LifecycleProviderTest.java', 'ParityProviderTest.java', 'FixtureCallLog.java')),
    'app/src/main/proto/**', 'scripts/qualify_parity_lifecycle.py', 'scripts/lifecycle_status.py',
    'scripts/parity_environment.py',
)
CALLBACK = (
    '.github/workflows/callback-crash-qualification.yml',
    SLICE + '*Callback*.kt', 'app/src/androidTest/kotlin/com/markobl/calllogsync/slice/Callback*.kt',
    'scripts/qualify_callback_crash_windows.py',
)
COMMON = (
    'app/src/main/AndroidManifest.xml', 'app/src/main/res/**', 'app/schemas/**',
    'scripts/run_slice_build.py', 'scripts/parity_health.py', 'scripts/parity_targets.py',
    'scripts/verify_python_runtime.py', 'gradle/**', 'build.gradle', 'gradle.properties',
    'gradlew', 'settings.gradle', 'app/build.gradle.kts', '.python-version',
    '.github/workflows/strict-compose-ci.yml', '.github/workflows/shared-android-build-canary.yml',
    'scripts/shared_slice_bundle.py', 'scripts/recovery_ci_scope.py',
    'tests/test_shared_slice_bundle.py', 'tests/test_recovery_ci_scope.py',
)


def matches(path, patterns):
    # fnmatchcase can overmatch directory boundaries, which is conservative here.
    return any(fnmatchcase(path, pattern) for pattern in patterns)


def select(paths):
    lifecycle = callback = False
    if not paths:
        return True, True
    for path in paths:
        if matches(path, COMMON):
            return True, True
        life = matches(path, LIFECYCLE)
        cb = matches(path, CALLBACK)
        if not life and not cb:
            if path == 'README.md' or (path.startswith('conductor/') and path.endswith('.md')):
                continue
            # New or unclassified inputs cannot silently exclude either suite.
            return True, True
        lifecycle |= life
        callback |= cb
    return lifecycle, callback


def git(*args):
    return subprocess.check_output(['git', *args], cwd=ROOT, timeout=30)


def plan(event, expected_parent):
    if event not in ('push', 'pull_request'):
        return True, True, 'explicit-run'
    try:
        parent = git('rev-parse', 'HEAD^1').decode('ascii').strip()
        # No event-derived argument reaches Git. Multiple-commit pushes, moved
        # bases, shallow history and new refs conservatively run both suites.
        if len(parent) != 40 or not expected_parent or parent != expected_parent:
            return True, True, 'unverified-parent'
        raw = git('diff', '--no-renames', '--name-only', '-z', 'HEAD^1', 'HEAD', '--')
        if not raw.endswith(b'\0'):
            return True, True, 'unverified-diff'
        paths = [os.fsdecode(p) for p in raw[:-1].split(b'\0')]
        if not all(paths):
            return True, True, 'unverified-diff'
        return *select(paths), 'verified-diff'
    except (OSError, UnicodeError, subprocess.SubprocessError):
        return True, True, 'unverified-diff'


def accept(build, lifecycle_selected, lifecycle_result, callback_selected, callback_result):
    allowed = {('true', 'success'), ('false', 'skipped')}
    return (build == 'success' and (lifecycle_selected, lifecycle_result) in allowed
            and (callback_selected, callback_result) in allowed)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode', choices=('plan', 'gate'))
    args = parser.parse_args()
    if args.mode == 'plan':
        lifecycle, callback, reason = plan(os.environ.get('GITHUB_EVENT_NAME', ''),
                                           os.environ.get('RECOVERY_EXPECTED_PARENT', ''))
        print(f'lifecycle={str(lifecycle).lower()}')
        print(f'callback={str(callback).lower()}')
        print(f'reason={reason}')
        return 0
    values = [os.environ.get(name, '') for name in ('BUILD_RESULT', 'LIFECYCLE_SELECTED',
              'LIFECYCLE_RESULT', 'CALLBACK_SELECTED', 'CALLBACK_RESULT')]
    if not accept(*values):
        print('Recovery qualification incomplete or inconsistent; required slice check failed')
        return 1
    print('Strict Compose build and all selected recovery suites passed')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
