"""Launcher-visible metadata and variant identity contracts; no Android device access."""

from pathlib import Path
import unittest
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
ANDROID = "{http://schemas.android.com/apk/res/android}"
ENTRY = "com.markobl.calllogsync.slice.LauncherShortcutActivity"
ACTIONS = {
    "open_journal": "com.markobl.calllogsync.action.OPEN_JOURNAL",
    "open_callbacks": "com.markobl.calllogsync.action.OPEN_CALLBACKS",
    "open_recovery": "com.markobl.calllogsync.action.OPEN_RECOVERY",
}


class LauncherShortcutMetadataTest(unittest.TestCase):
    def test_every_package_variant_has_only_the_reviewed_generic_entries(self):
        packages = {
            "main": "org.calltrack.community.dev",
            "community": "io.github.edithatogo.calltrack",
            "benchmark": "org.calltrack.community.dev.benchmark",
        }
        for source_set, package in packages.items():
            with self.subTest(source_set=source_set):
                root = ET.parse(
                    ROOT / f"app/src/{source_set}/res/xml/launcher_shortcuts.xml"
                ).getroot()
                self.assertEqual(root.tag, "shortcuts")
                ids = [shortcut.get(ANDROID + "shortcutId") for shortcut in root]
                self.assertCountEqual(ids, ACTIONS)
                for shortcut, action in zip(root, ids, strict=True):
                    self.assertEqual(shortcut.tag, "shortcut")
                    self.assertEqual(shortcut.get(ANDROID + "enabled"), "true")
                    self.assertEqual(len(shortcut), 1)
                    intent = shortcut[0]
                    self.assertEqual(intent.tag, "intent")
                    self.assertEqual(
                        intent.attrib,
                        {
                            ANDROID + "action": ACTIONS[action],
                            ANDROID + "targetClass": ENTRY,
                            ANDROID + "targetPackage": package,
                        },
                    )
                    self.assertEqual(len(intent), 0)

    def test_launcher_metadata_and_tasks_preserve_internal_screen_boundary(self):
        application = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot().find(
            "application"
        )
        activities = {
            activity.get(ANDROID + "name"): activity
            for activity in application.findall("activity")
        }
        launcher = activities[".slice.CalendarSliceActivity"]
        metadata = launcher.findall("meta-data")
        self.assertEqual(
            [(item.get(ANDROID + "name"), item.get(ANDROID + "resource")) for item in metadata],
            [("android.app.shortcuts", "@xml/launcher_shortcuts")],
        )
        entry = activities[".slice.LauncherShortcutActivity"]
        self.assertEqual(entry.get(ANDROID + "exported"), "true")
        self.assertEqual(entry.get(ANDROID + "taskAffinity"), "")
        self.assertEqual(entry.get(ANDROID + "excludeFromRecents"), "true")
        self.assertEqual(entry.findall("intent-filter"), [])
        journal = activities[".slice.JournalShortcutActivity"]
        self.assertEqual(journal.get(ANDROID + "exported"), "false")
        self.assertEqual(journal.get(ANDROID + "taskAffinity"), "${applicationId}.journal_shortcut")
        self.assertEqual(journal.findall("intent-filter"), [])
        for component, affinity in (
            ("CallbackShortcutActivity", "callback_shortcut"),
            ("RecoveryShortcutActivity", "recovery_shortcut"),
        ):
            entry = activities[f".slice.{component}"]
            self.assertEqual(entry.get(ANDROID + "exported"), "false")
            self.assertEqual(entry.get(ANDROID + "taskAffinity"), "${applicationId}." + affinity)
            self.assertEqual(entry.findall("intent-filter"), [])
        for name in (".slice.CallbackQueueActivity", ".slice.ReceiptRecoveryActivity"):
            self.assertEqual(activities[name].get(ANDROID + "exported"), "false")

    def test_journal_task_affinity_is_valid_and_distinct_in_every_package_variant(self):
        application = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot().find(
            "application"
        )
        journal = next(
            activity for activity in application.findall("activity")
            if activity.get(ANDROID + "name") == ".slice.JournalShortcutActivity"
        )
        for source_set in ("main", "community", "benchmark"):
            with self.subTest(source_set=source_set):
                intent = ET.parse(
                    ROOT / f"app/src/{source_set}/res/xml/launcher_shortcuts.xml"
                ).getroot().find("shortcut/intent")
                package = intent.get(ANDROID + "targetPackage")
                affinity = journal.get(ANDROID + "taskAffinity").replace(
                    "${applicationId}", package
                )
                self.assertRegex(affinity, r"^[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z][A-Za-z0-9_]*)+$")
                self.assertNotEqual(affinity, package)

    def test_labels_are_localized_resource_references_with_bounded_lengths(self):
        root = ET.parse(ROOT / "app/src/main/res/xml/launcher_shortcuts.xml").getroot()
        for locale in ("values", "values-de"):
            labels = {
                element.get("name"): element.text
                for element in ET.parse(
                    ROOT / f"app/src/main/res/{locale}/launcher_shortcuts.xml"
                ).getroot()
            }
            for shortcut in root:
                for attribute, maximum in (("shortcutShortLabel", 10), ("shortcutLongLabel", 25)):
                    reference = shortcut.get(ANDROID + attribute)
                    self.assertTrue(reference.startswith("@string/"))
                    value = labels[reference.removeprefix("@string/")]
                    self.assertTrue(value and value.strip())
                    self.assertLessEqual(len(value), maximum)
                icon = shortcut.get(ANDROID + "icon")
                self.assertTrue(icon.startswith("@drawable/"))
                self.assertTrue((ROOT / f"app/src/main/res/drawable/{icon.split('/')[1]}.xml").is_file())


if __name__ == "__main__":
    unittest.main()
