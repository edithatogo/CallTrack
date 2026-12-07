"""Fail closed on Renovate's native release-age status for its PRs.

Run only from the trusted default branch. Never check out pull-request code in
the privileged workflows that invoke this script.
"""

import http.client
import json
import os
import re
import sys
import time


REPOSITORY = 'edithatogo/CallTrack'
RENOVATE_ID = 29139614
CONTEXT = 'renovate/stability-days'
GUARD_WORKFLOW = 'renovate-stability-guard.yml'
ALLOWED_PATH = re.compile(
    r'(?:commits/[0-9a-f]{40}'
    r'|commits/[0-9a-f]{40}/(?:statuses|pulls)\?per_page=100(?:&page=[1-9][0-9]*)?'
    r'|actions/workflows/renovate-stability-guard\.yml/runs\?event=pull_request_target'
    r'&head_sha=[0-9a-f]{40}&per_page=100(?:&page=[1-9][0-9]*)?'
    r'|actions/runs/[1-9][0-9]*/rerun)'
)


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


def api(path, *, post=False):
    if not ALLOWED_PATH.fullmatch(path):
        raise ValueError('Unexpected GitHub API path')
    connection = http.client.HTTPSConnection('api.github.com', timeout=30)
    try:
        connection.request('POST' if post else 'GET', f'/repos/{REPOSITORY}/{path}', headers={
            'Accept': 'application/vnd.github+json',
            'Authorization': 'Bearer ' + os.environ['GH_TOKEN'],
            'User-Agent': 'CallTrack-Renovate-Stability-Guard',
            'X-GitHub-Api-Version': '2022-11-28',
        })
        response = connection.getresponse()
        body = response.read()
        if not 200 <= response.status < 300:
            raise RuntimeError(f'GitHub API returned HTTP {response.status}')
        return json.loads(body) if body else None
    finally:
        connection.close()


def pages(path):
    result = []
    for page in range(1, 101):
        response = api(f'{path}&page={page}')
        entries = response if isinstance(response, list) else response['workflow_runs']
        result.append(response)
        if len(entries) < 100:
            return result
    raise RuntimeError('GitHub pagination exceeded its safety bound')


def valid_sha(value):
    if not isinstance(value, str) or not re.fullmatch(r'[0-9a-f]{40}', value):
        raise ValueError('Invalid pull-request head SHA')
    return value


def requires_native_status(pr, sha):
    if is_renovate_pr(pr):
        return True
    commit = api(f'commits/{sha}')
    if not isinstance(commit, dict) or 'author' not in commit or 'committer' not in commit:
        raise ValueError('Missing GitHub commit identity')
    return any((commit[key] or {}).get('id') == RENOVATE_ID for key in ('author', 'committer'))


def check(event):
    pr = event['pull_request']
    sha = valid_sha(pr['head']['sha'])
    if pr['base']['ref'] != 'main':
        raise ValueError('Unexpected target branch')
    if not requires_native_status(pr, sha):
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
        and pr['head']['sha'] == sha and requires_native_status(pr, sha)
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
                    print('Requested a guard rerun.')
                break
            if attempt < 11:
                sleep(5)
        else:
            raise RuntimeError('No completed guard run for the matching pull request')


def main():
    if os.environ.get('GITHUB_REPOSITORY') != REPOSITORY:
        raise ValueError('Unexpected repository')
    event = json.load(sys.stdin)
    if sys.argv[1:] == ['check']:
        check(event)
    elif sys.argv[1:] == ['wake']:
        wake(event)
    else:
        raise ValueError('Expected check or wake')


if __name__ == '__main__':
    try:
        main()
    except (KeyError, TypeError, ValueError, RuntimeError, OSError) as exc:
        print(f'Renovate stability guard: {exc}', file=sys.stderr)
        sys.exit(1)
