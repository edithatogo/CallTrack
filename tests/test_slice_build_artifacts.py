"""A debug build receipt must not attest to a leftover release artifact."""
import os
import sys
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scripts'))
import run_slice_build as build


class BuildArtifactScope(unittest.TestCase):
    def test_packaged_workmanager_classes_must_be_defined(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            analyzer = root / 'sdk/cmdline-tools/latest/bin/apkanalyzer'
            analyzer.parent.mkdir(parents=True)
            analyzer.touch()
            apk = root / 'app.apk'
            apk.write_bytes(b'synthetic APK')

            def analyze(command, **_kwargs):
                name = command[command.index('--class') + 1]
                descriptor = 'L' + name.replace('.', '/') + ';'
                contents = '.class public ' + descriptor + '\n'
                if name.endswith('.SystemJobScheduler'):
                    contents += '.method static reconcileJobsForRetry(\n.method private static scheduleReconciliationRetry(\n'
                return subprocess.CompletedProcess(command, 0, contents, '')

            with patch.object(build.subprocess, 'run', side_effect=analyze):
                result = build.verify_workmanager_apk(apk, root / 'sdk', root / 'jdk')
            self.assertEqual('passed', result['result'])
            self.assertEqual(3, len(result['classes']))

            # A reference in another class is not a definition of the initializer.
            reference = subprocess.CompletedProcess([], 0,
                '.class public Lother/Class;\nconst-class Landroidx/work/WorkManagerInitializer;\n', '')
            with patch.object(build.subprocess, 'run', return_value=reference):
                with self.assertRaisesRegex(RuntimeError, 'WorkManagerInitializer'):
                    build.verify_workmanager_apk(apk, root / 'sdk', root / 'jdk')

            def unpatched(command, **_kwargs):
                name = command[command.index('--class') + 1]
                return subprocess.CompletedProcess(command, 0,
                    '.class public L' + name.replace('.', '/') + ';\n', '')

            with patch.object(build.subprocess, 'run', side_effect=unpatched):
                with self.assertRaisesRegex(RuntimeError, 'qualified correction'):
                    build.verify_workmanager_apk(apk, root / 'sdk', root / 'jdk')

    def test_stale_release_apk_is_excluded(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for name in ('debug/app-debug.apk', 'androidTest/debug/app-debug-androidTest.apk',
                         'release/app-release-unsigned.apk'):
                path = root / 'app/build/outputs/apk' / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(name.encode())
            with patch.object(build, 'ROOT', root):
                artifacts = build.debug_artifacts()
            self.assertEqual({'app/build/outputs/apk/debug/app-debug.apk',
                              'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'},
                             set(artifacts))

    def test_dependency_trust_policy_changes_invalidate_source_receipt(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for name in ('build.gradle', 'settings.gradle', 'gradle.properties', 'gradlew',
                         'gradle/libs.versions.toml', 'app/build.gradle.kts', 'app/proguard-rules.pro'):
                path = root / name; path.parent.mkdir(parents=True, exist_ok=True); path.write_text('fixture')
            (root / 'gradle/wrapper').mkdir(parents=True, exist_ok=True)
            with patch.object(build, 'ROOT', root):
                before = build.inputs()
                policy = root / 'gradle/verification-metadata.xml'
                policy.write_text('first approved policy')
                added = build.inputs()
                self.assertNotEqual(before, added)
                policy.write_text('different trust policy')
                self.assertNotEqual(added, build.inputs())

    def test_native_app_sources_and_configuration_bind_the_receipt(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            paths = ('build.gradle', 'settings.gradle', 'gradle.properties', 'gradlew',
                     'gradle/libs.versions.toml', 'app/build.gradle.kts', 'app/lint.xml',
                     'app/proguard-rules.pro', 'app/src/main/kotlin/Core.kt')
            for name in paths:
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text('initial')
            with patch.object(build, 'ROOT', root):
                initial = build.inputs()
                (root / 'app/lint.xml').write_text('updated lint configuration')
                self.assertNotEqual(initial['app/lint.xml'], build.inputs()['app/lint.xml'])
                (root / paths[-2]).write_text('updated build configuration')
                config_changed = build.inputs()
                (root / paths[-1]).write_text('updated native source')
                sources_changed = build.inputs()
            self.assertNotEqual(initial[paths[-2]], config_changed[paths[-2]])
            self.assertNotEqual(config_changed[paths[-1]], sources_changed[paths[-1]])

    def test_workmanager_fork_inputs_bind_the_receipt_but_outputs_do_not(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for name in ('build.gradle', 'settings.gradle', 'gradle.properties', 'gradlew',
                         'gradle/libs.versions.toml', 'app/build.gradle.kts', 'app/proguard-rules.pro',
                         'workmanager-fork/build.gradle', 'workmanager-source/src/Service.java',
                         'workmanager-fork/build/patched/work-runtime.aar'):
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text('initial')
            with patch.object(build, 'ROOT', root):
                initial = build.inputs()
                (root / 'workmanager-fork/build/patched/work-runtime.aar').write_text('new output')
                self.assertEqual(initial, build.inputs())
                (root / 'workmanager-source/src/Service.java').write_text('different patch')
                self.assertNotEqual(initial, build.inputs())

    def test_tracked_schema_baselines_bind_receipt_but_generated_outputs_do_not(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for name in ('build.gradle', 'settings.gradle', 'gradle.properties', 'gradlew',
                         'gradle/libs.versions.toml', 'app/build.gradle.kts', 'app/proguard-rules.pro'):
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text('fixture')
            schema = root / 'app/schemas/fixture/1.json'
            schema.parent.mkdir(parents=True)
            schema.write_text('{"synthetic_baseline": 1}')
            documentation = schema.parent / 'README.md'
            documentation.write_text('Not an input schema')
            missing = schema.parent / 'removed.json'
            missing.write_text('{}')
            # Git hooks export repository-local variables. Keep fixture Git commands in the fixture.
            git_variables = subprocess.check_output(['git', 'rev-parse', '--local-env-vars'], text=True).splitlines()
            fixture_env = {name: value for name, value in os.environ.items() if name not in git_variables}
            with patch.dict(os.environ, fixture_env, clear=True), patch.object(build, 'ROOT', root):
                subprocess.run(['git', 'init', '--quiet'], cwd=root, check=True)
                subprocess.run(['git', 'add', '--', 'app/schemas'], cwd=root, check=True)
                missing.unlink()
                generated = schema.parent / '2.json'
                generated.write_text('{"synthetic_output": 2}')
                baseline = build.inputs()
                self.assertIn('app/schemas/fixture/1.json', baseline)
                self.assertNotIn('app/schemas/fixture/README.md', baseline)
                self.assertNotIn('app/schemas/fixture/removed.json', baseline)
                self.assertNotIn('app/schemas/fixture/2.json', baseline)
                generated.write_text('{"synthetic_output": 3}')
                self.assertEqual(baseline, build.inputs())
                schema.write_text('{"synthetic_baseline": 4}')
                self.assertNotEqual(baseline, build.inputs())
                subprocess.run(['git', 'add', '--', 'app/schemas/fixture/2.json'], cwd=root, check=True)
                self.assertIn('app/schemas/fixture/2.json', build.inputs())
