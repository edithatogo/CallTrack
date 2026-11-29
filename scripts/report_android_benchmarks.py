# SPDX-License-Identifier: Apache-2.0
"""Summarize paired Jetpack Macrobenchmark measurements on the dedicated phone."""
import argparse
import hashlib
import json
import math
from pathlib import Path
import shutil


MEASURES = {
    'coldStart': ('metrics', 'timeToInitialDisplayMs', 'median', 'Cold start, median'),
    'importHistoryScroll': ('sampledMetrics', 'frameOverrunMs', 'P95', 'History frame overrun, P95'),
}


def report(data, *, include_device=True):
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
    lines = ['## Android 17 performance', '']
    if include_device:
        lines.extend([f"{build['model']} · `{build['fingerprint']}`", ''])
    lines.extend(['| Measurement (ms) | No AOT compilation | Packaged profile |',
                  '| --- | ---: | ---: |'])
    for method, (_, _, _, label) in MEASURES.items():
        if any((method, profile) not in values for profile in ('false', 'true')):
            raise ValueError(f'Missing profile comparison for {method}')
        lines.append(f"| {label} | {values[method, 'false']:.2f} | {values[method, 'true']:.2f} |")
    return '\n'.join(lines)


def retain_evidence(output, measurements, summary, retained, receipt):
    traces = sorted(output.rglob('*.perfetto-trace'))
    if not traces:
        raise ValueError('No Perfetto traces found')
    raw_files = [measurements, *traces]
    if any(path.is_symlink() or not path.is_file() for path in raw_files):
        raise ValueError('Expected regular benchmark evidence files')

    retained.mkdir(mode=0o700, parents=True, exist_ok=False)
    hashes = {}
    for path in raw_files:
        relative = path.relative_to(output)
        target = retained / relative
        target.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
        shutil.copyfile(path, target)
        with path.open('rb') as original, target.open('rb') as saved:
            digest = hashlib.file_digest(saved, 'sha256').hexdigest()
            if digest != hashlib.file_digest(original, 'sha256').hexdigest():
                raise ValueError('Retained benchmark evidence failed readback')
        hashes[relative.as_posix()] = digest

    (retained / 'sha256.json').write_text(json.dumps(hashes, indent=2) + '\n', encoding='utf-8')
    receipt.mkdir(mode=0o700, exist_ok=False)
    (receipt / 'benchmark-results.md').write_text(summary + '\n', encoding='utf-8')
    trace_hashes = [hashes[path.relative_to(output).as_posix()] for path in traces]
    (receipt / 'perfetto-sha256.json').write_text(json.dumps(trace_hashes, indent=2) + '\n',
                                                encoding='utf-8')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output', type=Path)
    parser.add_argument('--retain-to', type=Path)
    parser.add_argument('--receipt-dir', type=Path)
    args = parser.parse_args()
    if (args.retain_to is None) != (args.receipt_dir is None):
        parser.error('Supply --retain-to and --receipt-dir together')
    output = args.output
    reports = list(output.rglob('*-benchmarkData.json'))
    if len(reports) != 1:
        parser.error(f'Expected one device report in {output}, found {len(reports)}')
    measurements = reports[0]
    summary = report(json.loads(measurements.read_text(encoding='utf-8')),
                     include_device=args.retain_to is None)
    if args.retain_to is not None:
        retain_evidence(output, measurements, summary, args.retain_to, args.receipt_dir)
    print(summary)
