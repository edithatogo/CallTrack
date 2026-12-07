"""Fail closed on Renovate's native release-age status for its PRs.

Run only from the trusted default branch. Never check out pull-request code in
the privileged workflows that invoke this script.
"""

import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time


REPOSITORY = 'edithatogo/CallTrack'
RENOVATE_ID = 29139614
CONTEXT = 'renovate/stability-days'
GUARD_WORKFLOW = 'renovate-stability-guard.yml'


def is_renovate_pr(pr):
    """Include human-opened PRs from a Renovate-named branch conservatively."""
    author = pr['user']['id']
    branch = pr['head']['ref']
    return author == RENOVATE_ID or branch.startswith('renovate/')


def trusted_success(statuses):
    """The latest matching status must be a success from Renovate itself."""
    for status in statuses:
        if status.get('context') == CONTEXT:
            return (
                status.get('state') == 'success'
                and (status.get('creator') or {}).get('id') == RENOVATE_ID
            )
    return False


def api(path, *, paginate=False, post=False):
    command = ['gh', 'api']
    if paginate:
        command.extend(['--paginate', '--slurp'])
    if post:
        command.extend(['--method', 'POST'])
    command.append(f'repos/{REPOSITORY}/{path}')
    result = subprocess.run(command, check=True, capture_output=True, text=True)
    return json.loads(result.stdout) if result.stdout.strip() else None


def pages(path):
    result = api(path, paginate=True)
    if not isinstance(result, list):
        raise ValueError('Unexpected paginated GitHub response')
    return result


def valid_sha(value):
    if not isinstance(value, str) or not re.fullmatch(r'[0-9a-f]{40}', value):
        raise ValueError('Invalid pull-request head SHA')
    return value


def check(event):
    pr = event['pull_request']
    sha = valid_sha(pr['head']['sha'])
    if pr['base']['ref'] != 'main':
        raise ValueError('Unexpected target branch')
    if not is_renovate_pr(pr):
        print('Not a Renovate pull request; release-age status is not applicable.')
        return
    status_pages = pages(f'commits/{sha}/statuses?per_page=100')
    statuses = [status for page in status_pages for status in page]
    if not trusted_success(statuses):
        raise ValueError('The latest Renovate release-age status is missing or not successful')
    print('Renovate release-age status passed for the exact pull-request head.')


def wake(event, sleep=time.sleep):
    """Rerun a failed guard when Renovate posts a successful native status."""
    if (
        event.get('context') != CONTEXT
        or event.get('state') != 'success'
        or (event.get('sender') or {}).get('id') != RENOVATE_ID
    ):
        return
    sha = valid_sha(event.get('sha'))
    pulls = [pr for page in pages(f'commits/{sha}/pulls?per_page=100') for pr in page]
    relevant = [
        pr for pr in pulls
        if pr['state'] == 'open' and pr['base']['ref'] == 'main'
        and pr['head']['sha'] == sha and is_renovate_pr(pr)
    ]
    for pr in relevant:
        for attempt in range(12):
            run_pages = pages(
                f'actions/workflows/{GUARD_WORKFLOW}/runs'
                f'?event=pull_request_target&head_sha={sha}&per_page=100'
            )
            runs = [run for page in run_pages for run in page['workflow_runs']]
            matching = [
                run for run in runs
                if run['head_sha'] == sha
                and any(item['number'] == pr['number'] for item in run['pull_requests'])
            ]
            if matching and matching[0]['status'] == 'completed':
                run = matching[0]
                if run['conclusion'] != 'success':
                    api(f"actions/runs/{int(run['id'])}/rerun", post=True)
                    print(f"Requested a guard rerun for pull request {pr['number']}.")
                break
            if attempt < 11:
                sleep(5)
        else:
            raise RuntimeError(f"No completed guard run for pull request {pr['number']}")


def main():
    if os.environ.get('GITHUB_REPOSITORY') != REPOSITORY:
        raise ValueError('Unexpected repository')
    event = json.loads(Path(os.environ['GITHUB_EVENT_PATH']).read_text())
    if sys.argv[1:] == ['check']:
        check(event)
    elif sys.argv[1:] == ['wake']:
        wake(event)
    else:
        raise ValueError('Expected check or wake')


if __name__ == '__main__':
    try:
        main()
    except (KeyError, TypeError, ValueError, RuntimeError, subprocess.CalledProcessError) as exc:
        print(f'Renovate stability guard: {exc}', file=sys.stderr)
        sys.exit(1)
