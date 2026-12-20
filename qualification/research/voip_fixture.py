# SPDX-License-Identifier: Apache-2.0
"""Synthetic comparison only. Never consumes a notification, audio or device input."""
from dataclasses import dataclass
import json


@dataclass(frozen=True)
class Example:
    start: int | None
    caller: str | None
    category: str | None
    received: int | None
    shown: str | None
    enterprise_block: bool = False


FIXTURES = (
    Example(60, 'A', 'call', 63, 'A'),
    Example(90, 'B', 'call', 98, 'shared'),
    Example(None, None, 'call', 105, 'group reminder'),
    Example(120, 'C', None, None, None, True),
    Example(180, 'D', 'service', 183, None),
    Example(None, None, 'message', 185, None),
)


def measure(examples):
    results = dict(true_positive=0, false_positive=0, false_negative=0, true_negative=0,
                   caller_correct=0, visible_caller_fields=0, enterprise_withheld=0,
                   absolute_timing_errors_s=[], write_authorisations=0)
    for row in examples:
        detected = not row.enterprise_block and row.category == 'call' and row.received is not None
        actual = row.start is not None
        results[('true' if detected == actual else 'false') + ('_positive' if detected else '_negative')] += 1
        results['enterprise_withheld'] += row.enterprise_block
        results['visible_caller_fields'] += row.shown is not None and not row.enterprise_block
        if actual and detected:
            results['caller_correct'] += row.shown is not None and row.shown == row.caller
            results['absolute_timing_errors_s'].append(abs(row.received - row.start))
    return results


if __name__ == '__main__':
    print(json.dumps(measure(FIXTURES)))
