#!/usr/bin/env -S uv run python
"""Build/test the root development slice and bind native acceptance to exact inputs/APKs."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import time

ROOT = Path(__file__).resolve().parents[1]


def inputs():
    paths = [ROOT / p for p in ('build.gradle', 'settings.gradle', 'gradle.properties', 'gradlew')]
    paths += sorted((ROOT / 'gradle/wrapper').glob('*'))
    paths += [p for p in (ROOT / 'gradle/verification-metadata.xml', ROOT / 'app/lint.xml') if p.is_file()]
    paths += [ROOT / 'gradle/libs.versions.toml', ROOT / 'app/build.gradle.kts', ROOT / 'app/proguard-rules.pro']
    paths += sorted(p for p in (ROOT / 'app/src').rglob('*') if p.is_file())
    for name in ('run_slice_build.py', 'qualify_workmanager_durable_retry.py'):
        helper = ROOT / 'scripts' / name
        if helper.is_file():
            paths.append(helper)
    # The WorkManager correction is an app dependency. Bind its source and
    # publisher metadata, but not generated class files or AARs.
    for name in ('workmanager-fork', 'workmanager-source'):
        directory = ROOT / name
        paths += sorted(p for p in directory.rglob('*') if p.is_file()
                        and not any(part == 'build' or part.startswith('.')
                                    for part in p.relative_to(directory).parts))
    if (ROOT / 'app/schemas').is_dir():
        # Retained migration baselines are test assets; new KSP exports are outputs,
        # whose separate generated-schema receipt must not appear as changed inputs.
        tracked = subprocess.check_output(['git', 'ls-files', '-z', '--', 'app/schemas'], cwd=ROOT)
        schemas = (ROOT / os.fsdecode(name) for name in tracked.split(b'\0') if name)
        paths += sorted(p for p in schemas if p.suffix == '.json' and p.is_file())
    return {str(p.relative_to(ROOT)): hashlib.sha256(p.read_bytes()).hexdigest() for p in paths}



def debug_artifacts():
    # This runner builds debug and debug instrumentation only. A release APK
    # may remain from an older invocation and has no provenance from these tasks.
    base = ROOT / 'app/build/outputs/apk'
    paths = sorted([*base.glob('debug/*.apk'), *base.glob('androidTest/debug/*.apk')])
    return {str(p.relative_to(ROOT)): hashlib.sha256(p.read_bytes()).hexdigest()
            for p in paths}


def verify_workmanager_apk(apk, sdk, jdk):
    """Require real class definitions in the packaged APK, not just its manifest."""
    analyzers = sorted((sdk / 'cmdline-tools').glob('*/bin/apkanalyzer'))
    latest = sdk / 'cmdline-tools/latest/bin/apkanalyzer'
    if latest.is_file():
        analyzer = latest
    elif analyzers:
        analyzer = analyzers[-1]
    else:
        raise RuntimeError('Android SDK apkanalyzer is unavailable')
    required = ('androidx.work.WorkManagerInitializer',
                'androidx.work.impl.background.systemjob.SystemJobScheduler',
                'androidx.work.impl.background.systemjob.SystemJobService')
    for name in required:
        result = subprocess.run([str(analyzer), 'dex', 'code', '--class', name, str(apk)],
                                env=dict(os.environ, JAVA_HOME=str(jdk)),
                                capture_output=True, text=True, timeout=120)
        descriptor = 'L' + name.replace('.', '/') + ';'
        if result.returncode or not any(line.startswith('.class ') and descriptor in line
                                        for line in result.stdout.splitlines()):
            raise RuntimeError('Packaged WorkManager class missing or unreadable: ' + name)
        if name.endswith('.SystemJobScheduler') and not all(
                marker in result.stdout for marker in
                ('.method static reconcileJobsForRetry(', '.method private static scheduleReconciliationRetry(')):
            raise RuntimeError('Packaged WorkManager scheduler does not contain the qualified correction')
    return {'result': 'passed', 'classes': list(required),
            'apk_sha256': hashlib.sha256(apk.read_bytes()).hexdigest()}


def run(jdk, sdk):
    evidence = ROOT / '.local/slice-evidence'
    evidence.mkdir(parents=True, exist_ok=True)
    before = inputs()
    command = ['sh', 'gradlew', '--no-daemon', '--console=plain', ':app:testDebugUnitTest',
               ':app:assembleDebug', ':app:assembleDebugAndroidTest', ':app:lintDebug']
    start = time.monotonic()
    started_at = time.time_ns()
    with (evidence / 'build.log').open('w') as stream:
        result = subprocess.run(command, cwd=ROOT, env=dict(os.environ, JAVA_HOME=str(jdk),
                                 ANDROID_HOME=str(sdk)), stdout=stream, stderr=subprocess.STDOUT)
    packaging = {'result': 'not-run'}
    if result.returncode == 0:
        try:
            packaging = verify_workmanager_apk(ROOT / 'app/build/outputs/apk/debug/app-debug.apk', sdk, jdk)
        except (OSError, RuntimeError, subprocess.TimeoutExpired) as error:
            packaging = {'result': 'failed', 'error': str(error)}
    unchanged = before == inputs()
    artifacts = debug_artifacts()
    exit_code = result.returncode or (0 if packaging['result'] == 'passed' else 1)
    receipt = {'exit_code': exit_code, 'gradle_exit_code': result.returncode,
               'workmanager_packaging': packaging, 'inputs_unchanged': unchanged, 'inputs': before,
               'artifacts': artifacts, 'command': command, 'jdk': str(jdk), 'sdk': str(sdk),
               'elapsed_seconds': round(time.monotonic() - start, 1)}
    (evidence / 'build-receipt.json').write_text(json.dumps(receipt, indent=2) + '\n')
    print(json.dumps({k: receipt[k] for k in ('exit_code', 'inputs_unchanged', 'elapsed_seconds')}))
    if result.returncode:
        print('Gradle build failed; final build log lines follow:')
        lines = (evidence / 'build.log').read_text(errors='replace').splitlines()
        print('\n'.join(lines[-100:]))
        lint_report = (ROOT / 'app/build/intermediates/lint_intermediate_text_report/debug'
                       / 'lintReportDebug/lint-results-debug.txt')
        if lint_report.is_file() and lint_report.stat().st_mtime_ns >= started_at:
            print('Current build Android lint findings (up to 500 lines):')
            print('\n'.join(lint_report.read_text(errors='replace').splitlines()[:500]))
    elif packaging['result'] != 'passed':
        print('APK packaging verification failed: ' + packaging.get('error', 'unknown error'))
    return exit_code if exit_code else (0 if unchanged else 1)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--jdk', type=Path, required=True)
    parser.add_argument('--sdk', type=Path, required=True)
    args = parser.parse_args()
    raise SystemExit(run(args.jdk.resolve(), args.sdk.resolve()))
