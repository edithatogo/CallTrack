"""Keep WorkManager's Room runtime aligned with its diagnostic, not app storage."""
from pathlib import Path
import tomllib
import unittest

ROOT = Path(__file__).resolve().parents[1]


class WorkManagerDiagnosticCatalogTest(unittest.TestCase):
    def test_room2_runtime_and_diagnostic_share_a_catalogued_version(self):
        catalog = tomllib.loads((ROOT / 'gradle/libs.versions.toml').read_text())
        build = (ROOT / 'app/build.gradle.kts').read_text()
        self.assertEqual(catalog['libraries']['androidx-workmanager-room-runtime'],
                         'androidx.room:room-runtime:2.8.5')
        self.assertEqual(build.count('libs.androidx.workmanager.room.runtime'), 2)
        self.assertIn('implementation(libs.androidx.workmanager.room.runtime)', build)
        self.assertIn('androidTestImplementation(libs.androidx.workmanager.room.runtime)', build)
        self.assertNotIn('androidTestImplementation("androidx.room:room-runtime:', build)
        self.assertEqual(catalog['libraries']['androidx-room-runtime']['module'],
                         'androidx.room3:room3-runtime')
        self.assertEqual(catalog['versions']['room'], '3.0.3')
        self.assertIn('implementation(libs.androidx.room.runtime)', build)

    def test_app_owned_source_does_not_use_room2(self):
        source = ROOT / 'app/src/main'
        files = [*source.rglob('*.kt'), *source.rglob('*.java')]
        self.assertTrue(files)
        for path in files:
            with self.subTest(path=path.relative_to(ROOT)):
                self.assertNotIn('androidx.room.', path.read_text())


if __name__ == '__main__':
    unittest.main()
