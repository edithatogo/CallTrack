"""Boundary tests for a distributable source/notices archive."""
import io
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest
from unittest import mock
import zipfile

SPEC = importlib.util.spec_from_file_location('release_bundle', Path(__file__).resolve().parents[1] / 'scripts/prepare_release_bundle.py')
bundle = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(bundle)


class BundleBoundaries(unittest.TestCase):
    def test_rejects_private_or_escaping_archive_paths(self):
        for name in ('../outside', '/absolute', '.local/phone.apk', 'secrets.jks', '.git/config', 'x/../y', 'x\\evil'):
            with self.subTest(name=name), self.assertRaises(ValueError):
                bundle.safe_path(name)

    def test_candidate_inventory_must_match_binary_names_and_hashes(self):
        rows = [{'coordinate': 'a:b:1', 'name': 'b-1.jar', 'sha256': 'a' * 64}]
        bundle.validate_inventory(rows, rows)
        for changed in ([], [dict(rows[0], sha256='b' * 64)], [dict(rows[0], name='other.jar')]):
            with self.assertRaises(ValueError):
                bundle.validate_inventory(changed, rows)

    def test_runtime_audits_require_an_explicit_known_replacement(self):
        prior = {'coordinate': 'a:b:1', 'name': 'b.jar', 'sha256': 'a' * 64}
        replacement = dict(prior, coordinate='a:b:2', sha256='b' * 64)
        with tempfile.TemporaryDirectory() as tmp, mock.patch.object(bundle, 'ROOT', Path(tmp)):
            (bundle.ROOT / 'prior.json').write_text(json.dumps({'artifacts': [prior]}))
            candidate = bundle.ROOT / 'candidate.json'
            paths = ('prior.json', 'candidate.json')
            candidate.write_text(json.dumps({'artifacts': [replacement]}))
            with self.assertRaises(ValueError):
                bundle.validate_inventory([replacement], bundle.audited_inventory(paths))
            candidate.write_text(json.dumps({
                'artifacts': [replacement], 'superseded_coordinates': ['a:b:1'],
            }))
            bundle.validate_inventory([replacement], bundle.audited_inventory(paths))
            candidate.write_text(json.dumps({
                'artifacts': [replacement], 'superseded_coordinates': ['a:b:11'],
            }))
            with self.assertRaisesRegex(ValueError, 'Unknown superseded runtime coordinate'):
                bundle.audited_inventory(paths)

    def test_shaded_sources_must_cover_the_audited_embedded_coordinates(self):
        embedded = {'coordinate': 'c:d:2', 'source_file': 'embedded/source.jar'}
        binary = {'coordinate': 'a:b:1', 'sha256': 'a' * 64, 'embedded_coordinates': ['c:d:2']}
        source = {'coordinate': 'a:b:1', 'runtime_sha256': binary['sha256']}
        with self.assertRaisesRegex(ValueError, 'Embedded dependency source coverage'):
            bundle.validate_source_inventory([source], [binary])
        complete = dict(source, embedded_sources=[embedded])
        bundle.validate_source_inventory([complete], [binary])
        self.assertEqual([complete, embedded], list(bundle.source_publications([complete])))

    def test_modified_or_external_source_cache_is_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root/'source.jar').write_bytes(b'changed')
            with self.assertRaises(ValueError):
                bundle.checked_file(root, 'source.jar', 'a' * 64)
            (root/'outside-link').symlink_to('/etc/hosts')
            with self.assertRaises(ValueError):
                bundle.checked_file(root, 'outside-link', 'a' * 64)

    def test_source_jars_reject_traversal_and_missing_source(self):
        for path in ('../evil.java', '/evil.java', 'only.txt'):
            data = io.BytesIO()
            with zipfile.ZipFile(data, 'w') as archive:
                archive.writestr(path, 'text')
            with self.subTest(path=path), self.assertRaises(ValueError):
                bundle.validate_source_zip(data.getvalue())

    def test_metadata_only_source_jars_are_explicitly_qualified(self):
        data = io.BytesIO()
        with zipfile.ZipFile(data, 'w') as archive:
            archive.writestr('META-INF/module.kotlin_module', 'metadata')
        self.assertFalse(bundle.validate_source_zip(data.getvalue(), require_source=False))

        with_source = io.BytesIO()
        with zipfile.ZipFile(with_source, 'w') as archive:
            archive.writestr('META-INF/module.kotlin_module', 'metadata')
            archive.writestr('src/Example.kt', 'class Example')
        self.assertTrue(bundle.validate_source_zip(with_source.getvalue()))

    def test_reproducible_archive_preserves_manifest_and_never_follows_links(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root/'a.txt').write_text('owned source')
            bundle.write_archive(root/'one.tar', {'source/a.txt': root/'a.txt'})
            bundle.write_archive(root/'two.tar', {'source/a.txt': root/'a.txt'})
            self.assertEqual((root/'one.tar').read_bytes(), (root/'two.tar').read_bytes())
            (root/'link').symlink_to(root/'a.txt')
            with self.assertRaises(ValueError):
                bundle.write_archive(root/'bad.tar', {'source/link': root/'link'})
