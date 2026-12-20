"""Source trust metadata can only be expanded after fresh canonical byte checks."""
import hashlib
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import audit_room3_metadata as audit


def policy(entries):
    components = []
    for group, name, version, artifact, digest in entries:
        components.append(
            f'<component group="{group}" name="{name}" version="{version}">'
            f'<artifact name="{artifact}"><sha256 value="{digest}"/></artifact></component>'
        )
    return ('<verification-metadata><configuration><verify-metadata>true</verify-metadata>'
            '</configuration><components>' + ''.join(components) +
            '</components></verification-metadata>').encode()


class CandidateTrust(unittest.TestCase):
    def test_reject_dropping_or_changing_existing_approved_hash(self):
        previous = policy([("example", "core", "1.0", "core-1.0.jar", "a" * 64)])
        with self.assertRaisesRegex(ValueError, "may not be removed"):
            audit.pending(previous, policy([("example", "other", "1.0", "other-1.0.jar", "c" * 64)]))
        with self.assertRaisesRegex(ValueError, "may not be removed"):
            audit.pending(previous, policy([("example", "core", "1.0", "core-1.0.jar", "b" * 64)]))

    def test_verifies_one_new_canonical_artifact(self):
        body = b"real canonical artifact"
        digest = hashlib.sha256(body).hexdigest()
        prior = policy([("example", "core", "1.0", "core-1.0.jar", "a" * 64)])
        changed = policy([
            ("example", "core", "1.0", "core-1.0.jar", "a" * 64),
            ("example", "new", "2.0", "new-2.0.jar", digest),
        ])
        records, names = audit.pending(prior, changed)
        self.assertEqual(1, len(records))
        with patch.object(audit, "canonical_sha256", return_value=digest):
            verified = audit.verify_one(records[0], names)
        self.assertTrue(verified["sha256_verified"])

    def test_rejects_ambiguous_new_artifact(self):
        original = ("example", "core", "1.0", "core-1.0.jar", "a" * 64)
        new = ("example", "new", "2.0", "new-2.0.jar", "b" * 64)
        prior = policy([original])
        with self.assertRaisesRegex(ValueError, "Duplicate artifact identity"):
            audit.pending(prior, policy([original, new, new]))
        first = b'<sha256 value="' + b"b" * 64 + b'"/>'
        second = b'<sha256 value="' + b"c" * 64 + b'"/>'
        ambiguous = policy([original, new]).replace(first, first + second)
        with self.assertRaisesRegex(ValueError, "exactly one SHA256"):
            audit.pending(prior, ambiguous)

    def test_rejects_incorrect_bytes(self):
        entry = dict(coordinate="example:new:2.0", name="new-2.0.jar", sha256="0" * 64)
        with patch.object(audit, "canonical_sha256", return_value=hashlib.sha256(b"not trusted").hexdigest()):
            with self.assertRaisesRegex(ValueError, "Canonical hash mismatch"):
                audit.verify_one(entry, {})

    def test_falls_back_to_gradle_plugin_portal_on_404(self):
        from urllib.error import HTTPError

        digest = hashlib.sha256(b"plugin bytes").hexdigest()
        entry = dict(coordinate="org.openrewrite:plugin:7.39.0", name="plugin-7.39.0.jar", sha256=digest)
        calls = []

        def fake_sha(url):
            calls.append(url)
            if url.startswith("https://repo.maven.apache.org/"):
                raise HTTPError(url, 404, "Not Found", {}, None)
            return digest

        with patch.object(audit, "canonical_sha256", side_effect=fake_sha):
            verified = audit.verify_one(entry, {})
        self.assertTrue(verified["sha256_verified"])
        self.assertTrue(verified["canonical_url"].startswith("https://plugins.gradle.org/m2/"))
        self.assertEqual(len(calls), 2)

    def test_resolves_portal_module_variant_against_portal_base(self):
        import json
        from urllib.error import HTTPError

        variant_bytes = b"portal variant jar"
        variant_sha = hashlib.sha256(variant_bytes).hexdigest()
        module_doc = json.dumps({
            "variants": [
                {
                    "files": [
                        {
                            "name": "plugin-7.39.0.jar",
                            "url": "plugin-7.39.0-renamed.jar",
                            "sha256": variant_sha,
                        }
                    ]
                }
            ]
        }).encode()
        module_sha = hashlib.sha256(module_doc).hexdigest()
        entry = dict(coordinate="org.openrewrite:plugin:7.39.0", name="plugin-7.39.0.jar", sha256=variant_sha)
        approved = {("org.openrewrite:plugin:7.39.0", "plugin-7.39.0.module"): {module_sha}}
        sha_calls = []

        def fake_sha(url):
            sha_calls.append(url)
            if url == "https://plugins.gradle.org/m2/org/openrewrite/plugin/7.39.0/plugin-7.39.0-renamed.jar":
                return variant_sha
            raise HTTPError(url, 404, "Not Found", {}, None)

        def fake_read(url):
            if url.startswith("https://repo.maven.apache.org/"):
                raise HTTPError(url, 404, "Not Found", {}, None)
            return module_doc

        with patch.object(audit, "canonical_sha256", side_effect=fake_sha), patch.object(audit, "read_publication", side_effect=fake_read):
            verified = audit.verify_one(entry, approved)
        self.assertTrue(verified["sha256_verified"])
        self.assertEqual(
            verified["canonical_url"],
            "https://plugins.gradle.org/m2/org/openrewrite/plugin/7.39.0/plugin-7.39.0-renamed.jar",
        )
        self.assertEqual(sha_calls[-1], verified["canonical_url"])


if __name__ == "__main__":
    unittest.main()
