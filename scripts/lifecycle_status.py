# SPDX-License-Identifier: Apache-2.0
"""Passive, redacted status observation for the dedicated lifecycle fixture.

This is a bounded reader of calltrack_settings.proto, not an application store or
general protobuf implementation. It never writes settings. Deprecated group wire
types are rejected; the tracked proto3 schema uses none.

Wire format, field ordering and embedded-message merge rules:
https://protobuf.dev/programming-guides/encoding/
"""

MAX_SETTINGS_BYTES = 1024 * 1024


def _varint(data, offset):
    value = 0
    for shift in range(0, 70, 7):
        if offset >= len(data):
            raise ValueError('Truncated settings protobuf varint')
        byte = data[offset]
        offset += 1
        if shift == 63 and byte > 1:
            raise ValueError('Overflowing settings protobuf varint')
        value |= (byte & 127) << shift
        if byte < 128:
            return value, offset
    raise ValueError('Invalid settings protobuf varint')


def _fields(data):
    offset = 0
    while offset < len(data):
        tag, offset = _varint(data, offset)
        number, wire = tag >> 3, tag & 7
        if not 0 < number < (1 << 29):
            raise ValueError('Invalid settings protobuf field')
        if wire == 0:
            value, offset = _varint(data, offset)
        else:
            if wire == 2:
                size, offset = _varint(data, offset)
            elif wire in (1, 5):
                size = 8 if wire == 1 else 4
            else:
                raise ValueError('Unsupported settings protobuf wire type')
            end = offset + size
            if end > len(data):
                raise ValueError('Truncated settings protobuf field')
            value, offset = data[offset:end], end
        yield number, wire, value


def _int64(value):
    return value if value < (1 << 63) else value - (1 << 64)


def status_snapshot(encoded):
    """Return only activation/status guards; discard identifiers, routes and tokens."""
    if not isinstance(encoded, bytes) or len(encoded) > MAX_SETTINGS_BYTES:
        raise ValueError('Invalid settings protobuf size or encoding')
    # These field numbers/types are checked against the tracked app schema by tests.
    selected = {3: {1: 0, 2: 0}, 4: {1: 0, 2: 0, 4: 2}}
    messages = {3: {}, 4: {}}
    for number, wire, value in _fields(encoded):
        if number not in selected:
            continue
        if wire != 2:
            raise ValueError('Invalid settings protobuf message')
        for field, field_wire, scalar in _fields(value):
            if field in selected[number]:
                if field_wire != selected[number][field]:
                    raise ValueError('Invalid settings protobuf status field')
                # Last scalar wins; repeated embedded messages merge into the same map.
                messages[number][field] = scalar
    automatic, execution = messages[3], messages[4]
    return {
        'automaticGeneration': _int64(automatic.get(1, 0)),
        'automaticEnabled': bool(automatic.get(2, 0)),
        'automaticStatusGeneration': _int64(execution.get(1, 0)),
        'automaticStatusAt': _int64(execution.get(2, 0)),
        # An unknown code might contain private text; it is never included in receipts.
        'automaticStatusCode': 'COMPLETE' if execution.get(4) == b'COMPLETE' else 'NOT_COMPLETE',
    }


def completed_for_source(status, source_at):
    """Mirror the native generation guard before accepting a fresh completion."""
    return (status['automaticEnabled']
            and status['automaticGeneration'] > 0
            and status['automaticStatusGeneration'] == status['automaticGeneration']
            and status['automaticStatusCode'] == 'COMPLETE'
            and status['automaticStatusAt'] >= source_at)
