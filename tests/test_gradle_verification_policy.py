from pathlib import Path
import sys
import unittest
import hashlib
import json
import re
import tomllib
import xml.etree.ElementTree as ET
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scripts'))
import audit_gradle_verification as policy
from prepare_release_bundle import validate_attribution


class VerificationPolicyTest(unittest.TestCase):
    def test_catalog_and_compile_only_updates_have_verified_artifacts(self):
        """Catch declaration-only updates before Gradle has to download the graph."""
        root = Path(__file__).resolve().parents[1]
        catalog = tomllib.loads((root / 'gradle/libs.versions.toml').read_text(encoding='utf-8'))
        rows = policy.rows((root / 'gradle/verification-metadata.xml').read_bytes())
        approved = {(row['coordinate'], row['name']) for row in rows}
        missing = []
        packages = set()

        def require(coordinate, *suffixes):
            group, module, version = coordinate.split(':')
            packages.add(f'{group}:{module}')
            for suffix in suffixes:
                name = f'{module}-{version}{suffix}'
                if (coordinate, name) not in approved:
                    missing.append(f'{coordinate}  {name}')

        for alias in ('openrewrite', 'ksp', 'roborazzi'):
            plugin = catalog['plugins'][alias]
            name = plugin['id']
            version = catalog['versions'][plugin['version']['ref']]
            require(f'{name}:{name}.gradle.plugin:{version}', '.pom')

        for alias, suffixes in {
            'protobuf-lite': ('.pom', '.jar'),
            'protoc': ('.pom', '-linux-x86_64.exe', '-osx-aarch_64.exe'),
            'roborazzi': ('.module', '.aar'),
            'roborazzi-compose': ('.module', '.aar'),
            'androidx-activity': ('.module', '.aar'),
            'androidx-activity-compose': ('.module', '.aar'),
            'javaparser': ('.pom', '.jar'),
        }.items():
            library = catalog['libraries'][alias]
            if isinstance(library, str):
                coordinate = library
            else:
                version = catalog['versions'][library['version']['ref']]
                coordinate = f"{library['module']}:{version}"
            require(coordinate, *suffixes)

        # Activity and Activity Compose also resolve the matching KTX module.
        require(f"androidx.activity:activity-ktx:{catalog['versions']['activity']}", '.module', '.aar')

        app = (root / 'app/build.gradle.kts').read_text(encoding='utf-8')
        for module in ('com.google.crypto.tink:tink', 'com.google.errorprone:error_prone_annotations'):
            pattern = r'^[ \t]*add\(variant,\s*"' + re.escape(module) + r':([^"\n]+)"\)'
            versions = re.findall(pattern, app, re.MULTILINE)
            self.assertEqual(1, len(versions), f'Review compile-only declaration for {module}')
            require(f'{module}:{versions[0]}', '.pom', '.jar')

        if missing:
            self.fail('Missing reviewed Gradle metadata or artifacts. See qualification/release/trust/README.md\n'
                      + '\n'.join(missing))

        # The shared non-major preset supplies both a group slug and automatic merge.
        config = json.loads((root / 'renovate.json').read_text(encoding='utf-8'))
        rules = [r for r in config['packageRules'] if r.get('groupSlug') == 'gradle-verification']
        self.assertEqual(len(rules), 1)
        self.assertEqual(rules[0]['matchManagers'], ['gradle'])
        self.assertCountEqual(rules[0]['matchPackageNames'], packages)
        self.assertIs(rules[0]['automerge'], False)

    def test_activity_runtime_attribution_tracks_the_catalog(self):
        root = Path(__file__).resolve().parents[1]
        release = root / 'qualification/release'
        notices = root / 'app/src/main/assets/open_source'
        sources = json.loads((release / 'runtime-sources.json').read_bytes())['artifacts']
        validate_attribution((notices / 'THIRD_PARTY_NOTICES.md').read_bytes(), sources,
                             (release / 'runtime-licences.tsv').read_bytes())
        version = tomllib.loads((root / 'gradle/libs.versions.toml').read_text())['versions']['activity']
        expected = {f'androidx.activity:{module}:{version}'
                    for module in ('activity', 'activity-compose', 'activity-ktx')}
        for records in (sources, json.loads((notices / 'retained-index.json').read_bytes())):
            self.assertEqual(expected, {r['coordinate'] for r in records
                                        if r['coordinate'].startswith('androidx.activity:')})
        artifacts = policy.rows((root / 'gradle/verification-metadata.xml').read_bytes())
        approved = {item['coordinate']: item['sha256'] for item in artifacts
                    if item['name'].endswith('.aar') and item['coordinate'] in expected}
        for source in sources:
            if source['coordinate'] in expected:
                self.assertIn(source['runtime_sha256'], approved[source['coordinate']])

    def document(self, checksum='a' * 64, metadata='true', trust=''):
        return ('<verification-metadata><configuration><verify-metadata>' + metadata + '</verify-metadata>' + trust + '</configuration><components><component group="org.test" name="test" version="1"><artifact name="test-1.jar"><sha256 value="' + checksum + '"/></artifact></component></components></verification-metadata>').encode()

    def test_unverified_metadata_or_broad_trust_is_refused(self):
        for data in (self.document(metadata='false'), self.document(trust='<trust group=".*"/>')):
            with self.assertRaises(ValueError):
                policy.rows(data)

    def test_missing_or_invalid_hash_is_refused(self):
        with self.assertRaises(ValueError):
            policy.rows(self.document(checksum='generated is not trusted'))
        self.assertEqual(['a' * 64], policy.rows(self.document())[0]['sha256'])

    def test_gradle_metadata_rejects_dtd_in_utf8_and_utf16(self):
        xml = '<!DOCTYPE verification-metadata [<!ENTITY x "value">]>' + self.document().decode()
        for encoding in ('utf-8', 'utf-16'):
            with self.subTest(encoding=encoding), self.assertRaisesRegex(ET.ParseError, 'DTD declarations are not allowed'):
                policy.rows(xml.encode(encoding))
        with self.assertRaises(ET.ParseError):
            policy.rows(b'<verification-metadata>')

    def test_renamed_variant_artifact_requires_allowlisted_module_bytes(self):
        artifact = b'aar payload'
        artifact_hash = hashlib.sha256(artifact).hexdigest()
        module = json.dumps({'variants': [{'files': [{'name': 'ui.aar', 'sha256': artifact_hash, 'url': 'ui.aar'}]}]}).encode()
        module_hash = hashlib.sha256(module).hexdigest()
        row = {'coordinate': 'androidx.compose.ui:ui-android:1.12.1', 'name': 'ui.aar'}
        allowed = {
            (row['coordinate'], 'ui-android-1.12.1.module'): {module_hash},
        }
        url = policy.module_fallback_url(row, artifact_hash, module, allowed)
        self.assertTrue(url.endswith('/ui-android/1.12.1/ui.aar'))
        with self.assertRaises(ValueError):
            policy.module_fallback_url(row, artifact_hash, module, {})
