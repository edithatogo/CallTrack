"""Keep the prototype's launcher pointed at its actual Android activity."""
from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
HOST = ROOT / 'prototypes/multiplatform-ui/android-host/src/main'
ANDROID_NAME = '{http://schemas.android.com/apk/res/android}name'


class PrototypeHostManifest(unittest.TestCase):
    def test_launcher_matches_activity_class(self):
        manifest = ET.parse(HOST / 'AndroidManifest.xml').getroot()
        launcher = manifest.find('./application/activity')
        self.assertIsNotNone(launcher)

        source = (HOST / 'kotlin/org/calltrack/companion/HostActivity.kt').read_text()
        package = re.search(r'^package\s+([\w.]+)\s*$', source, re.MULTILINE)
        activity = re.search(r'^class\s+(HostActivity)\b', source, re.MULTILINE)
        self.assertIsNotNone(package)
        self.assertIsNotNone(activity)
        self.assertEqual(launcher.get(ANDROID_NAME), f'{package.group(1)}.{activity.group(1)}')


if __name__ == '__main__':
    unittest.main()
