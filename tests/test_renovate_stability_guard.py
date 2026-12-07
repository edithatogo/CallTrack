import io
import json
import unittest
from unittest.mock import patch

from scripts import renovate_stability_guard as guard


SHA = '1' * 40


def pull_request(author=guard.RENOVATE_ID, branch='renovate/example'):
    return {
        'number': 12,
        'state': 'open',
        'user': {'id': author},
        'base': {'ref': 'main'},
        'head': {'sha': SHA, 'ref': branch},
    }


def status(state, creator=guard.RENOVATE_ID):
    return {'context': guard.CONTEXT, 'state': state, 'creator': {'id': creator}}


class RenovateStabilityGuardTest(unittest.TestCase):
    def test_api_uses_a_fixed_host_and_rejects_unexpected_paths(self):
        with patch.object(guard.http.client, 'HTTPSConnection') as connection, \
                patch.dict('os.environ', {'GH_TOKEN': 'test-token'}):
            response = connection.return_value.getresponse.return_value
            response.status = 200
            response.read.return_value = b'[]'
            self.assertEqual([], guard.api(f'commits/{SHA}/statuses?per_page=100&page=1'))
            connection.assert_called_once_with('api.github.com', timeout=30)
            with self.assertRaises(ValueError):
                guard.api('commits/../../other/statuses?per_page=100&page=1')

    def test_pagination_preserves_the_latest_status_first(self):
        first = [status('pending')] + [status('success')] * 99
        with patch.object(guard, 'api', side_effect=[first, [status('success')]]):
            pages = guard.pages(f'commits/{SHA}/statuses?per_page=100')
        self.assertFalse(guard.trusted_success([item for page in pages for item in page]))

    def test_entrypoint_reads_event_from_standard_input(self):
        event = json.dumps({'pull_request': pull_request(author=7, branch='codex/feature')})
        with patch.dict('os.environ', {'GITHUB_REPOSITORY': guard.REPOSITORY}), \
                patch('sys.argv', ['renovate_stability_guard.py', 'check']), \
                patch('sys.stdin', io.StringIO(event)), \
                patch.object(guard, 'api', return_value={'author': {'id': 7}, 'committer': {'id': 7}}):
            guard.main()

    def test_non_renovate_pr_needs_no_native_status(self):
        with patch.object(guard, 'pages', side_effect=AssertionError('unexpected status call')), \
                patch.object(guard, 'api', return_value={'author': {'id': 7}, 'committer': {'id': 7}}):
            guard.check({'pull_request': pull_request(author=7, branch='codex/feature')})

    def test_bot_commit_on_a_human_pr_still_requires_native_status(self):
        pr = pull_request(author=7, branch='codex/feature')
        commit = {'author': {'id': guard.RENOVATE_ID}, 'committer': {'id': 7}}
        with patch.object(guard, 'api', return_value=commit), \
                patch.object(guard, 'pages', return_value=[[status('pending')]]):
            with self.assertRaises(ValueError):
                guard.check({'pull_request': pr})

    def test_bot_and_renovate_named_branches_require_a_trusted_success(self):
        for pr in (pull_request(), pull_request(author=7)):
            with self.subTest(pr=pr), patch.object(guard, 'pages', return_value=[[status('success')]]):
                guard.check({'pull_request': pr})

    def test_missing_pending_failed_and_spoofed_statuses_fail_closed(self):
        for statuses in ([], [status('pending')], [status('failure')],
                         [status('success', creator=7)],
                         [status('pending'), status('success')],
                         [status('success', creator=7), status('success')]):
            with self.subTest(statuses=statuses), patch.object(guard, 'pages', return_value=[statuses]):
                with self.assertRaises(ValueError):
                    guard.check({'pull_request': pull_request()})

    def test_unexpected_target_or_invalid_head_fails_closed(self):
        for key, value in (('ref', 'other'),):
            pr = pull_request()
            pr['base'][key] = value
            with self.assertRaises(ValueError):
                guard.check({'pull_request': pr})
        pr = pull_request()
        pr['head']['sha'] = '../not-a-sha'
        with self.assertRaises(ValueError):
            guard.check({'pull_request': pr})

    def test_native_success_retries_only_matching_completed_guard(self):
        pr = pull_request()
        event = {'context': guard.CONTEXT, 'state': 'success', 'sender': {'id': guard.RENOVATE_ID}, 'sha': SHA}
        running = {'id': 91, 'head_sha': SHA, 'status': 'in_progress', 'conclusion': None,
                   'pull_requests': [{'number': 12}]}
        completed = dict(running, status='completed', conclusion='failure')
        pages = [[pr]], [{'workflow_runs': [running]}], [{'workflow_runs': [completed]}]
        with patch.object(guard, 'pages', side_effect=pages), patch.object(guard, 'api') as api:
            guard.wake(event, sleep=lambda _: None)
        api.assert_called_once_with('actions/runs/91/rerun', post=True)

    def test_untrusted_status_cannot_trigger_rerun(self):
        event = {'context': guard.CONTEXT, 'state': 'success', 'sender': {'id': 7}, 'sha': SHA}
        with patch.object(guard, 'pages', side_effect=AssertionError('unexpected API call')):
            guard.wake(event, sleep=lambda _: None)

    def test_wakeup_does_not_rerun_closed_or_moved_pull_requests(self):
        event = {'context': guard.CONTEXT, 'state': 'success', 'sender': {'id': guard.RENOVATE_ID}, 'sha': SHA}
        closed = dict(pull_request(), state='closed')
        moved = pull_request()
        moved['head']['sha'] = '2' * 40
        with patch.object(guard, 'pages', return_value=[[closed, moved]]), patch.object(guard, 'api') as api:
            guard.wake(event, sleep=lambda _: None)
        api.assert_not_called()

    def test_wakeup_leaves_successful_guard_alone(self):
        event = {'context': guard.CONTEXT, 'state': 'success', 'sender': {'id': guard.RENOVATE_ID}, 'sha': SHA}
        run = {'id': 91, 'head_sha': SHA, 'status': 'completed', 'conclusion': 'success',
               'pull_requests': [{'number': 12}]}
        with patch.object(guard, 'pages', side_effect=[[[pull_request()]], [{'workflow_runs': [run]}]]), \
                patch.object(guard, 'api') as api:
            guard.wake(event, sleep=lambda _: None)
        api.assert_not_called()


if __name__ == '__main__':
    unittest.main()
