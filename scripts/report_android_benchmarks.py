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
    'historicalPreview': ('metrics', 'CallTrack.importHistorySumMs', 'median', '10,000-row preview, median'),
    'importHistoryScroll': ('sampledMetrics', 'frameOverrunMs', 'P95', 'History frame overrun, P95'),
}


STAGES = {'coldStart': 'Startup', 'importHistoryScroll': 'Scroll', 'historicalPreview': 'Preview'}


def measurements_for(data):
    build = data['context']['build']
    if build['version']['sdk'] != 37:
        raise ValueError('Expected results from Android 17')
    values = {}
    peaks = {}
    for result in data['benchmarks']:
        method = result['name'].partition('[')[0]
        if result['className'] != 'org.calltrack.benchmark.CallTrackBenchmark' or method not in MEASURES:
            continue
        profile = result['params']['withBaselineProfile']
        key = (method, profile)
        group, metric, statistic, _ = MEASURES[method]
        try:
            measurement = result[group][metric]
            memory = result['metrics']['memoryRssAnonMaxKb']['runs']
        except KeyError as error:
            raise ValueError(f'Missing benchmark metric for {key}') from error
        if len(memory) != 8 or any(not math.isfinite(kb) or kb <= 0 for kb in memory):
            raise ValueError(f'Invalid or incomplete memory measurements for {key}')
        peaks[key] = max(memory)
        runs = measurement['runs']
        if (key in values or profile not in {'true', 'false'} or len(runs) != 8
                or result['repeatIterations'] != len(runs) or not math.isfinite(measurement[statistic])):
            raise ValueError(f'Invalid or incomplete measurements for {key}')
        if method == 'historicalPreview' and any(not math.isfinite(v) or v <= 0 for v in runs):
            raise ValueError('Expected a trace section for every preview')
        values[key] = measurement[statistic]
    for method in MEASURES:
        if any((method, profile) not in values for profile in ('false', 'true')):
            raise ValueError(f'Missing profile comparison for {method}')
    return values, peaks


def report(data, *, include_device=True):
    values, peaks = measurements_for(data)
    build = data['context']['build']
    lines = ['## Android 17 performance', '']
    if include_device:
        lines.extend([f"{build['model']} · `{build['fingerprint']}`", ''])
    lines.extend(['| Measurement (ms) | No AOT compilation | Packaged profile |',
                  '| --- | ---: | ---: |'])
    for method, (_, _, _, label) in MEASURES.items():
        lines.append(f"| {label} | {values[method, 'false']:.2f} | {values[method, 'true']:.2f} |")
    lines.extend(['', '| Memory (KiB) | No AOT compilation | Packaged profile |',
                  '| --- | ---: | ---: |'])
    for method, label in STAGES.items():
        lines.append(f"| {label} peak anonymous RSS | {peaks[method, 'false']:.2f} | {peaks[method, 'true']:.2f} |")
    return '\n'.join(lines)


def comparison(baseline, candidate):
    if baseline == candidate:
        raise ValueError('Expected distinct measurement files')
    before = baseline['context']['build']
    after = candidate['context']['build']
    if any(not before.get(key) or before[key] != after.get(key)
           for key in ('model', 'fingerprint')):
        raise ValueError('Cannot compare missing or different device builds')
    original, previous_memory = measurements_for(baseline)
    updated, current_memory = measurements_for(candidate)
    lines = ['## Android 17 build comparison', '',
             '| Measurement | Compilation | Baseline | Candidate | Change |',
             '| --- | --- | ---: | ---: | ---: |']
    for method, (_, _, _, label) in MEASURES.items():
        for title, old, new in (
            (f'{label} (ms)', original, updated),
            (f'{STAGES[method]} peak anonymous RSS (KiB)', previous_memory, current_memory),
        ):
            for flag, mode in (('false', 'No AOT'), ('true', 'Packaged profile')):
                start, end = old[method, flag], new[method, flag]
                lines.append(f'| {title} | {mode} | {start:.2f} | {end:.2f} | {end - start:+.2f} |')
    return '\n'.join(lines)


def measurement_file(output):
    reports = list(output.rglob('*-benchmarkData.json'))
    if len(reports) != 1:
        raise ValueError(f'Expected one device report in {output}, found {len(reports)}')
    return reports[0]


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
    parser.add_argument('--baseline-output', type=Path, help='Compare two separately retained benchmark runs')
    args = parser.parse_args()
    if (args.retain_to is None) != (args.receipt_dir is None):
        parser.error('Supply --retain-to and --receipt-dir together')
    output = args.output
    measurements = measurement_file(output)
    data = json.loads(measurements.read_text(encoding='utf-8'))
    if args.baseline_output is not None:
        if args.retain_to is not None:
            parser.error('Retain each run separately before comparing the two outputs')
        baseline = measurement_file(args.baseline_output)
        print(comparison(json.loads(baseline.read_text(encoding='utf-8')), data))
        raise SystemExit(0)
    summary = report(data, include_device=args.retain_to is None)
    if args.retain_to is not None:
        retain_evidence(output, measurements, summary, args.retain_to, args.receipt_dir)
    print(summary)
