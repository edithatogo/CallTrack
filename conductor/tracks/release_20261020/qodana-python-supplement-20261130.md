# Qodana Python supplement — 30 November 2026

Status: implemented candidate; hosted and receiving-main acceptance pending.

## Scope and source

The security workflow appends a separate supplementary step after the existing
OpenGrep command in `workflow-lint`. It uses the repo-local environment verified
against `.python-version` and the same OpenGrep 2.0.0 Linux executable already acquired
and verified by `scripts/run-opengrep.sh`. Binary SHA-256:
`37e93f4da5fd04a18c5c1febbdd12f7e98dfccd4d0c9cf2593bcb25eeb462da0`.

The reusable action is pinned to
[`1a07bac74f4d7bfbc3933eff1f127ff445363a2c`](https://github.com/edithatogo/repository-standards/tree/1a07bac74f4d7bfbc3933eff1f127ff445363a2c/.github/actions/opengrep-qodana).
Its 68 Python rules are exact copies from Qodana commit
`ef50bd41b9200455901676fa816c9597e5b3b3a0`. Each retains its MIT/GitLab notice,
and the action includes the original licence and a per-rule identity/digest
manifest. Manifest SHA-256:
`a004b78f0f7cbe4594fdfeed85e6238e5fb3b405a9d7df4b71e42f2db0ea532b`.
This does not assign MIT terms to other Qodana rules, which have mixed licences.

All severities are considered. Findings remain advisory; changed rule bytes,
invalid engine identity, parser/configuration failures, skipped rules or explicit
targets and incomplete coverage fail. The action emits aggregate counts, keeps
raw diagnostics temporary and does not upload source or findings.

The source target is limited to tracked Python files under `scripts/`, already
inside the existing scan scope. The existing scanner command/configuration,
events, permissions, Android rules, app source, other checks and offline image
are unchanged. Failure of the original check prevents the supplement running.
This adds no Kotlin/Java rules and makes no Android runtime or release claim.
The local shell runner remains the existing blocking check; the supplement is
currently invoked by CI.

## Qualification

Current inspected main: `83cb523c31e79a8da7808123147ec3e3809234b6`.
The six open PR file inventories were checked before implementation; none
owned the changed workflow, security statement or this new record.

The pinned action implementation was run locally with the exact 2.0.0 Linux
binary on the unchanged source. It loaded all **68** original rule IDs and
scanned **32/32** tracked Python files, with **35 advisory findings**, zero
analysis errors and no skipped rules or paths. Aggregate receipt SHA-256:
`250f6cb1940e84b3ee5ab9ec7179c0a1547105bc7a3ce49ab092bf31bb9dfc3c`.
The findings remain unadjudicated; this is not a clean-source or vulnerability
count. No vulnerable upstream test programs or exploit fixtures were used.

The shared implementation has source/integration agent review and source PR
checks, but remains a candidate in
[repository-standards #154](https://github.com/edithatogo/repository-standards/pull/154).
This receiving workflow needs its own exact-head hosted execution. Apple Silicon
execution of the supplement, complete finding disposition, source signature/build
attestation and any receiving-main claim remain unverified. Existing native,
physical/provider, signing and release gates are unaffected.

Rollback is the removal of the three appended setup/supplement steps and these
new documentation paragraphs; the original scanner and its rules remain intact.
