# SPDX-License-Identifier: Apache-2.0
"""Current-schema synthetic bytes; these host checks are not native acceptance."""
import json
from pathlib import Path
import re
import unittest

from scripts.lifecycle_status import MAX_SETTINGS_BYTES, completed_for_source, status_snapshot


AUTOMATIC = bytes.fromhex('08 01 10 01')  # Generation 1, enabled.
EXECUTION = bytes.fromhex('08 01 10 d0 0f 22 08 43 4f 4d 50 4c 45 54 45')  # At 2000, COMPLETE.


def message(tag, payload):
    """The fixed small fixture messages all fit a one-byte length."""
    assert len(payload) < 128
    return bytes((tag, len(payload))) + payload


CURRENT = message(0x1a, AUTOMATIC) + message(0x22, EXECUTION)


class LifecycleStatusTest(unittest.TestCase):
    def test_current_status_accepts_only_matching_active_generation_and_fresh_time(self):
        observed = status_snapshot(CURRENT)
        self.assertTrue(completed_for_source(observed, 2000))
        self.assertFalse(completed_for_source(observed, 2001))
        for field, value in (
            ('automaticEnabled', False),
            ('automaticGeneration', 0),
            ('automaticGeneration', 2),
            ('automaticStatusGeneration', 0),
            ('automaticStatusGeneration', 2),
            ('automaticStatusCode', 'NOT_COMPLETE'),
        ):
            with self.subTest(field=field, value=value):
                self.assertFalse(completed_for_source({**observed, field: value}, 1000))

    def test_absent_messages_never_count_as_completion(self):
        for encoded in (b'', message(0x1a, AUTOMATIC), message(0x22, EXECUTION)):
            with self.subTest(encoded=encoded):
                self.assertFalse(completed_for_source(status_snapshot(encoded), 1000))

    def test_reordered_and_unrelated_wire_fields_do_not_change_status(self):
        unknown = (bytes.fromhex('a1 06') + b'12345678'  # Unknown fixed64.
                   + bytes.fromhex('ad 06') + b'1234'  # Unknown fixed32.
                   + bytes.fromhex('b0 06 96 01')  # Unknown varint.
                   + bytes.fromhex('ba 06 03') + b'abc')  # Unknown bytes.
        encoded = (message(0x22, EXECUTION + unknown)
                   + unknown + message(0x1a, AUTOMATIC + unknown))
        self.assertEqual(status_snapshot(CURRENT), status_snapshot(encoded))

    def test_duplicate_embedded_messages_merge_and_last_scalar_wins(self):
        merged = (message(0x22, b'\x08\x01\x22\x08COMPLETE')
                  + message(0x1a, b'\x08\x01')
                  + message(0x22, b'\x10\xd0\x0f')
                  + message(0x1a, b'\x10\x01'))
        self.assertEqual(status_snapshot(CURRENT), status_snapshot(merged))
        overwritten = merged + message(0x22, b'\x22\x06PAUSED\x10\x00')
        observed = status_snapshot(overwritten)
        self.assertEqual('NOT_COMPLETE', observed['automaticStatusCode'])
        self.assertEqual(0, observed['automaticStatusAt'])
        self.assertFalse(completed_for_source(observed, 1000))
        self.assertFalse(completed_for_source(
            status_snapshot(merged + message(0x1a, b'\x10\x00')), 1000))

    def test_signed_negative_values_are_not_huge_positive_generations_or_times(self):
        negative = b'\xff' * 9 + b'\x01'
        for encoded, field in (
            (CURRENT + message(0x22, b'\x10' + negative), 'automaticStatusAt'),
            (CURRENT + message(0x1a, b'\x08' + negative), 'automaticGeneration'),
            (CURRENT + message(0x22, b'\x08' + negative), 'automaticStatusGeneration'),
        ):
            with self.subTest(field=field):
                observed = status_snapshot(encoded)
                self.assertEqual(-1, observed[field])
                self.assertFalse(completed_for_source(observed, 1000))

    def test_private_fields_and_unknown_code_are_never_published(self):
        private = b'fixture-private-value'
        encoded = (message(0x12, private)  # Namespace.
                   + message(0x1a, AUTOMATIC + message(0x1a, private))  # Route.
                   + message(0x22, EXECUTION + message(0x1a, private)))  # Token.
        self.assertEqual(status_snapshot(CURRENT), status_snapshot(encoded))
        observed = status_snapshot(encoded + message(0x22, message(0x22, private)))
        self.assertEqual('NOT_COMPLETE', observed['automaticStatusCode'])
        self.assertNotIn(private.decode(), json.dumps(observed))
        self.assertFalse(completed_for_source(observed, 1000))

    def test_malformed_or_unsupported_wire_data_is_rejected(self):
        cases = (
            b'\x00',  # Field zero.
            b'\x80',  # Incomplete tag.
            b'\x80\x80\x80\x80\x10\x00',  # Field above the protobuf limit.
            b'\x08' + b'\xff' * 9 + b'\x02',  # Overflowing uint64.
            b'\x08' + b'\x80' * 10,  # Unterminated uint64.
            b'\x12\x03ab',  # Truncated bytes.
            b'\x19short',  # Truncated fixed64.
            b'\x1dabc',  # Truncated fixed32.
            b'\x1b',  # Groups are not in the tracked proto3 schema.
            b'\x1f',  # Illegal wire type.
            b'\x18\x01',  # Automatic settings must be an embedded message.
            b'\x1a\x03\x0a\x01a',  # Generation must be a varint.
            b'\x22\x02\x20\x01',  # Status code must be bytes.
        )
        for encoded in cases:
            with self.subTest(encoded=encoded):
                with self.assertRaises(ValueError):
                    status_snapshot(encoded)

    def test_excessive_or_text_input_is_rejected_without_echoing_payload(self):
        for encoded in (b'x' * (MAX_SETTINGS_BYTES + 1), 'fixture-private-text'):
            with self.assertRaises(ValueError) as raised:
                status_snapshot(encoded)
            self.assertNotIn('fixture-private', str(raised.exception))

    def test_selected_wire_contract_matches_tracked_production_schema(self):
        root = Path(__file__).resolve().parents[1]
        proto = (root / 'app/src/main/proto/calltrack_settings.proto').read_text()
        contracts = {
            'CallTrackSettings': {'automatic': ('AutomaticSettings', 3),
                                 'execution': ('ExecutionStatus', 4)},
            'AutomaticSettings': {'generation': ('int64', 1), 'enabled': ('bool', 2)},
            'ExecutionStatus': {'generation': ('int64', 1), 'at': ('int64', 2),
                                'code': ('string', 4)},
        }
        for name, fields in contracts.items():
            body = re.search(r'\bmessage\s+' + name + r'\s*\{([^}]+)\}', proto).group(1)
            for field, (kind, number) in fields.items():
                with self.subTest(message=name, field=field):
                    self.assertRegex(body, rf'\b{kind}\s+{field}\s*=\s*{number}\s*;')
        store = (root / 'app/src/main/kotlin/com/markobl/calllogsync/slice/AndroidSettingsStore.kt').read_text()
        self.assertIn('fileName = "calltrack_settings.pb"', store)
