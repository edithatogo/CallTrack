"""Keep the diagnostic's legacy Room compile edge isolated from production."""
from pathlib import Path
import tomllib
import unittest

ROOT = Path(__file__).resolve().parents[1]


class WorkManagerDiagnosticCatalogTest(unittest.TestCase):
    def test_room2_is_catalogued_and_android_test_only(self):
        catalog = tomllib.loads((ROOT / 'gradle/libs.versions.toml').read_text())
        build = (ROOT / 'app/build.gradle.kts').read_text()
        self.assertEqual(catalog['libraries']['androidx-workmanager-room-runtime'],
                         'androidx.room:room-runtime:2.7.0')
        self.assertEqual(build.count('libs.androidx.workmanager.room.runtime'), 1)
        self.assertIn('androidTestImplementation(libs.androidx.workmanager.room.runtime)', build)
        self.assertNotIn('androidTestImplementation("androidx.room:room-runtime:', build)
        self.assertEqual(catalog['libraries']['androidx-room-runtime']['module'],
                         'androidx.room3:room3-runtime')
        self.assertEqual(catalog['versions']['room'], '3.0.3')
        self.assertIn('implementation(libs.androidx.room.runtime)', build)


if __name__ == '__main__':
    unittest.main()
