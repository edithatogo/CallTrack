# SPDX-License-Identifier: Apache-2.0
"""Compare the versions Gradle selected on the PR base and candidate."""
import argparse
import json
from pathlib import Path

ANDROIDX = 'https://developer.android.com/jetpack/androidx'
NOTES = {
    'androidx.compose:compose-bom': 'https://developer.android.com/develop/ui/compose/bom/bom-mapping',
    'org.jetbrains.kotlinx:ktfmt': 'https://github.com/Kotlin/ktfmt/releases',
    'com.android.tools.build:gradle': 'https://developer.android.com/build/releases/gradle-plugin',
}


def release_notes(coordinate, version):
    group, name = coordinate.split(':', 1)
    if coordinate == 'org.gradle:gradle':
        return f'https://docs.gradle.org/{version}/release-notes.html'
    if group == 'androidx.test':
        return 'https://developer.android.com/jetpack/androidx/releases/test'
    if coordinate in NOTES:
        return NOTES[coordinate]
    if group == 'org.jetbrains.kotlinx':
        for family in ('coroutines', 'serialization', 'collections-immutable'):
            if name.startswith(f'kotlinx-{family}'):
                repository = 'kotlinx.' + family.replace('-', '.')
                return f'https://github.com/Kotlin/{repository}/releases'
        return f'https://central.sonatype.com/artifact/{group}/{name}/versions'
    if group == 'org.jetbrains.kotlin':
        return 'https://kotlinlang.org/docs/releases.html'
    if group.startswith('androidx.'):
        return ANDROIDX + '/releases/' + group.removeprefix('androidx.').replace('.', '-')
    return ANDROIDX + '/versions/stable-channel'


def report(base, candidate):
    changed = [key for key in sorted(base.keys() | candidate.keys())
               if base.get(key) != candidate.get(key)]
    lines = ['## Resolved Android dependency changes', '']
    if not changed:
        return '\n'.join(lines + ['The selected libraries and build tools are unchanged.\n'])
    lines.extend(['| Library | Base | Candidate | Release notes |',
                  '| --- | --- | --- | --- |'])
    for key in changed:
        lines.append(f'| `{key}` | {base.get(key, "—")} | {candidate.get(key, "—")} '
                     f'| [Release notes]({release_notes(key, candidate.get(key) or base[key])}) |')
    return '\n'.join(lines) + '\n'


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('base', type=Path)
    parser.add_argument('candidate', type=Path)
    arguments = parser.parse_args()
    print(report(json.loads(arguments.base.read_text()),
                 json.loads(arguments.candidate.read_text())), end='')
