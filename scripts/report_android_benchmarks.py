# SPDX-License-Identifier: Apache-2.0
"""Summarize paired Jetpack Macrobenchmark measurements on the dedicated phone."""
import argparse
import json
import math
from pathlib import Path


MEASURES = {
    'coldStart': ('metrics', 'timeToInitialDisplayMs', 'median', 'Cold start, median'),
    'importHistoryScroll': ('sampledMetrics', 'frameOverrunMs', 'P95', 'History frame overrun, P95'),
}


def report(data):
    build = data['context']['build']
    if build['version']['sdk'] != 37:
        raise ValueError('Expected results from Android 17')
    values = {}
    for result in data['benchmarks']:
        method = result['name'].partition('[')[0]
        if result['className'] != 'org.calltrack.benchmark.CallTrackBenchmark' or method not in MEASURES:
            continue
        profile = result['params']['withBaselineProfile']
        key = (method, profile)
        group, metric, statistic, _ = MEASURES[method]
        measurement = result[group][metric]
        runs = measurement['runs']
        if (key in values or profile not in {'true', 'false'} or len(runs) < 2
                or result['repeatIterations'] != len(runs) or not math.isfinite(measurement[statistic])):
            raise ValueError(f'Invalid or incomplete measurements for {key}')
        values[key] = measurement[statistic]
    lines = ['## Android 17 performance', '', f"{build['model']} · `{build['fingerprint']}`", '',
             '| Measurement (ms) | No AOT compilation | Packaged profile |',
             '| --- | ---: | ---: |']
    for method, (_, _, _, label) in MEASURES.items():
        if any((method, profile) not in values for profile in ('false', 'true')):
            raise ValueError(f'Missing profile comparison for {method}')
        lines.append(f"| {label} | {values[method, 'false']:.2f} | {values[method, 'true']:.2f} |")
    return '\n'.join(lines)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output', type=Path)
    output = parser.parse_args().output
    reports = list(output.rglob('*-benchmarkData.json'))
    if len(reports) != 1:
        parser.error(f'Expected one device report in {output}, found {len(reports)}')
    print(report(json.loads(reports[0].read_text())))
