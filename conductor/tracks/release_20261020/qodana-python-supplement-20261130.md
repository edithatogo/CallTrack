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

## Corrected full-profile follow-up — 30 November 2026

Status: local receiving qualification complete; advisory triage and exact-head
hosted acceptance remain open. This is a new follow-up to merged
[PR173](https://github.com/edithatogo/CallTrack/pull/173).
The historical record above remains intact. The follow-up starts from current
main `8b9d08e3a700dc4027ecdc35c37d6cd8cb07e4b7`, tree
`394d56630d29f0fe3c66ad4ad95af227eb0c4170`, on a new branch; it does not reopen
or rewrite the merged pilot branch.

The original upstream Python wildcard rule placed a selector at an unsupported
schema level. Earlier helper versions did not reject that ignored-field
diagnostic, so their complete rule-ID/target counts did not establish that every
selector was honoured. The earlier 68-rule, 32-file and 35-match receipt remains
historical evidence for its stated implementation and source, not qualification
of the corrected selector or this expanded scan.

The final supplemental step now uses
`edithatogo/repository-standards/.github/actions/opengrep-qodana-profiles@4057d1a05f862b62abba308c4eced9e0018ac180`,
with `source_path: .` and `profiles: auto`. It verifies all 393 original rule
files from Qodana commit `ef50bd41b9200455901676fa816c9597e5b3b3a0`, with
retained licence/NOTICE material and full manifest SHA-256
`9a3be44a7c0f48e6220784fcc303bcbe54e4cfbd1e55f7826676f7689298993b`.
The provider records its temporary compatibility derivatives and retains the
original rule bytes. Python selector semantics and rule-field diagnostics use
the corrected implementation; new matches remain advisory, while rule/engine
identity, parse errors, skipped rules/targets and incomplete receipts fail.

The inspected base selects 137 rules over 128 tracked files: 68 Python rules
over 62 files, 62 C/C++ rules over one header, two Java rules over 54 files and
five Swift rules over 11 files. The execution below confirms that inventory.
Historical source is included without reopening its native-platform acceptance.
Qodana supplies no Kotlin profile.

The existing selected repo-local Python 3.15.2 and verified standalone
OpenGrep 2.0.0 engine are reused. Every workflow byte preceding the last
supplemental step remains unchanged, including the original blocking
`sh scripts/run-opengrep.sh` command and its `config/opengrep.yml` rules.
TruffleHog history scanning, events, permissions, runner labels, current
Actionlint build, offline policy and native Android owners retain their scopes.
Allowed changes are that final step, the current supplemental paragraph in
`SECURITY.md` and this appended record. The only open PR inspected, PR175 at
`973ba358546fda9166b25cbfd6d8573e544e073d`, has no overlap with these paths.

Receiving qualification requires the original blocking runner, full-profile
scan, exact current Actionlint build, maintained ShellCheck, ordinary pre-commit
and pre-push stages, including full host unittest and Conductor integrity.
The existing historical receipts and all native, physical/provider, signing,
offline and release gates remain intact. No new suppression or finding
acceptance is implied by advisory status. Rollback restores the preceding
supplement through the normal reviewed route and appends its disposition here;
the original blocking scanner remains unchanged.

### Actual local execution

The updated workflow is Git blob
`0de6a11c0c22dc98b6a33b1c77cbf4404b6c5d05`, SHA-256
`a030a08fac8476b5bd16bdf9c7529a44709f2f51835285beb7edce38a74f44a7`.
All 128 selected source blobs still equal the receiving main above. Their
sorted path/mode/blob inventory SHA-256 is
`ac349325822a22e303636e6af5182d743e3cebfd91196b2eea9e3e3b1b307b66`.

The corrected provider export was independently verified against published
commit `4057d1a05f862b62abba308c4eced9e0018ac180`, tree
`6bc93ca223f780784f6b248a0194b41d5f40d415`. Its profile helper ran from this
checkout with the exact verified 2.0.0 engine, `--source . --profiles auto`,
using the owned repo-local CPython 3.15.2. It exited **0**, loaded all
**137 applicable rule IDs**, scanned **128/128 tracked targets**, and reported
**39 advisory matches**, **zero analysis errors and no skipped rules/targets**.

| Profile | Rules loaded | Scanned / tracked | Advisory matches |
| --- | ---: | ---: | ---: |
| Python | 68 | 62 / 62 | 39 |
| C / C++ | 62 | 1 / 1 | 0 |
| Java | 2 | 54 / 54 | 0 |
| Swift | 5 | 11 / 11 | 0 |

The Python selector derivative is recorded in the aggregate. Eight exact
version-qualified option notices were accepted across four profile passes;
no ignored-rule-field warning was accepted. Outer stderr was empty. Aggregate
JSON SHA-256:
`617f6d27748adc6e23147b9b1bffbb4f7624f6e35b6321fa1cd0ea018723e729`.
All 393 original bundled rule files and licence/NOTICE records were verified
before selection. Temporary raw reports were removed by the helper. The 39
matches await private triage; they are not confirmed vulnerabilities or accepted
risk. The changed scope and corrected selector prevent treating the difference
from the earlier 35-match receipt as a count of newly introduced defects.

The unchanged original `sh scripts/run-opengrep.sh` also exited **0**:
**152 scanned files**, **zero findings and zero reported errors**, within its
original application/tooling scope. Its aggregate SHA-256 is
`0cbbd2b9a43e2414e7a15354db89a12ca74fb907c9e2fe3b54e96ac8b59854c7`.

All other planned local commands exited **0**:

| Command | Actual result |
| --- | --- |
| `.venv/bin/python scripts/verify_python_runtime.py` | Actual repository-local CPython 3.15.2 verified |
| Qualified `actionlint -no-color` | All workflows passed, with qualified ShellCheck available on PATH |
| `shellcheck scripts/*.sh fuzz/*.sh` | All three maintained shell scripts passed with ShellCheck 0.11.0 |
| `.venv/bin/python -m pre_commit run --hook-stage pre-commit --verbose --files <three changed paths>` | Every applicable declared hook passed; JSON selector had no files |
| `.venv/bin/python -m pre_commit run --hook-stage pre-push --verbose --files <three changed paths>` | Every applicable declared hook passed, including both full local gates below |
| `.venv/bin/python -m unittest discover -s tests -q` | All 274 host regression tests passed through the declared pre-push hook |
| `.venv/bin/python scripts/verify_conductor.py` | 299 documents, 31 tracks and 25 synthetic scenarios passed through the declared pre-push hook; private inputs not checked |

Actionlint matches the unchanged workflow's exact 1.7.12 source, both pinned
upstream backports, x/sys 0.47.0 and Go 1.27.4 build. The declared dependency
hashes, module verification and upstream core tests passed; the CLI package
reported no test files and built successfully. Binary SHA-256:
`b421e1d6803d8abb43c4f3b76aad6b82378440a4a7ee50c418601ed6e1512be8`.
Its reported `v1.7.12+dirty` identifies those declared source changes.
ShellCheck was acquired from the official 0.11.0 release and checked against
its published asset SHA-256
`8c3be12b05d5c177a04c29e3c78ce89ac86f1595681cab149b65b97c4e227198`;
no repository tool pin or configuration was changed.

Both hook stages were explicit invocations of the full declared pre-commit
4.7.0 runner, with this repository's `.venv/bin` first on PATH. The checkout
had no installed non-sample Git hooks and no `core.hooksPath` override; this
receipt does not claim commit- or transport-invoked hooks. No hook installation,
configuration change, matching-hook skip or gate waiver occurred. The host
tests' synthetic failure-path output is test evidence, not an executed native
emulator qualification.

The coordinating agent independently reviewed the three-file source diff and
confirmed preservation of every preceding workflow byte and the original
runner/config. Its wording correction, distinguishing unqualified diagnostics
from the explicitly accepted option notices, is incorporated. Local source
qualification does not establish exact published-head execution, finding
acceptance, Apple Silicon supplemental execution, native/provider acceptance,
complete detection coverage, signature/build attestation or release readiness.

### Receiving-base reconciliation after PR175 merged

While the three-file follow-up was being qualified, PR175 was externally merged
into main `4ea0335a33cca44b13810fc03c84114333539fdc`, tree
`d777ea8252bdeccdee900161af767652ae385b05`. The previous `8b9d08e` execution
above remains historical; this newer main is the receiving base for the final
candidate. Its two commits changed 17 paths, all disjoint from the three owned
paths. A normal fast-forward retained the working diff byte-for-byte and
preserved the old pilot branch. No reset, stash or owner-source rewrite occurred.

The merge changed one scanned Python helper, `scripts/qualify_parity_ui.py`, so
both scanners and the declared pre-push gate were executed again. The new
128-file source inventory SHA-256 is
`3a943c2c34c7c4312e8accb21804df5d4506b2fab69124f9f33e59b56f372011`.
The workflow, engine, provider, rules, profile selection and strict diagnostic
checks are unchanged from the qualified identities above.

Fresh execution of the unchanged blocking runner on this base exited **0**:
**153 scanned files**, **zero findings and zero reported errors**. Its new
aggregate SHA-256 is
`539bf587b5623c814121114204119814188f8573aa7027704b741f7b481ce91d`.

Fresh corrected-provider execution also exited **0**: **137 rules**, **128/128
targets**, **39 Python advisory matches**, **zero analysis errors or skipped
rules/targets**, and **eight qualified option notices**. C/C++, Java and Swift
again reported zero matches. This new execution produced the same value-free
aggregate SHA-256 as the earlier run:
`617f6d27748adc6e23147b9b1bffbb4f7624f6e35b6321fa1cd0ea018723e729`.
Matching aggregate counts do not substitute for source identity; this receipt
binds the fresh execution to `4ea0335` and the new inventory digest above.

The ordinary declared pre-push stage on the updated source passed all
**274 host regression tests** and Conductor's **299 documents, 31 tracks and
25 synthetic scenarios**. The final three-file receipt also passes the normal
pre-commit and pre-push stages before commit. These remain explicit hook-runner
invocations, not an installed Git hook chain. The earlier exact Actionlint and
ShellCheck evidence applies to byte-identical workflow and maintained-shell
inputs; PR175 changed none of them.

PR175's native Android acceptance stays with its original owner. This
reconciliation receives its merged source and refreshes the affected source
checks; it does not reopen or independently claim that native qualification.
Advisory triage, exact published-head execution and the previously stated
platform, offline, signing and release holds remain open.

### Private advisory review at main 88a8c373

On source `88a8c37390277dfd1d4b98a4b0b4bb8fd734ffd9`, the pinned provider and
verified OpenGrep 2.0.0 scanned all 129 selected targets with 137 rules and no
analysis errors. It reported 45 Python advisory matches. A capture-only wrapper
was first checked against the unmodified provider at the original PR head:
both returned the same complete aggregate, including the original 39 matches.
The raw reports and per-finding classification remain private at
`~/.codex/native-evidence/calltrack/qodana-private-triage-20261201/`; the
classification receipt SHA-256 is
`0cbc3acca2b47adf4c27abe868d5e699f63131cfeb6d22f6f5728e6afe13a21c`.

Of the 45 matches, 28 are assertions in the Conductor verifier, which refuses
optimized Python and has a focused fail-closed regression; three are synthetic
SDK checksum tests; seven parse repository or synthetic test fixtures; and
three are the shared DTD-rejecting parser itself, with rejection tests. Two raw
lifecycle parser calls are removed by pending PR #187. The remaining two raw
calls are in the synthetic-emulator telephony harness. This candidate switches
them to the existing DTD-rejecting parser and adds cleanup regressions for both
reads. The new tests fail with the previous parser and pass with the repair.

These are source-specific classifications, not a claim of complete detection
coverage or of a clean future tree. Re-run the pinned profiles and existing
security and native gates on the final receiving source; the lifecycle and
telephony paths retain their respective qualification boundaries.

### Receiving scan after the lifecycle and telephony repairs

The pinned provider scanned candidate `d5c368ce75e4c6da121042dbaf172475f3bfc359`
with OpenGrep 2.0.0: all 134 selected files were scanned with 137 rules and
zero analysis errors. Its 42 Python advisory matches were classified in the
private receipt SHA-256
`654d4387cdfd2f36b31a1dc3cedbf73ecc2e043f7661e5d4702f0785b92bca78`.
Compared with the earlier source, the four direct XML-parser matches were
removed by the merged lifecycle repair and this candidate's telephony repair.
One new match is the synthetic callback fixture's UUID-v3 calculation, which
matches Android's `UUID.nameUUIDFromBytes` and is explicitly not used for
security. The other 41 matches retain the earlier source-line classifications.

This result is advisory and source-bound; it does not establish complete
detection coverage. Requalify the final receiving head and retain the existing
security, Android, accessibility and recovery gates.

### Receiving scan after source-discovery integration

At source commit `5ad07b047ec7b05d82d2709a4f8fc511e6151039`, the pinned
OpenGrep 2.0.0 provider scanned all 134 selected files with 137 rules and zero
analysis errors. The sorted selected path, mode and blob inventory has SHA-256
`e449eed305ea7fb81e70290457f8b5537037cce82dfa1178dac1db5080d977ac`.
The 42 advisory findings and their source blobs were identical to the preceding
privately classified result; the refreshed aggregate has SHA-256
`daa7f864c0382b05b080e4a01500eb5899cea9b67d2f28f4f63f3e9ff552f221`.

This is local, supplementary evidence, not a finding that no vulnerabilities
exist. Exact-head hosted checks and the final receiving source inventory remain
to be verified. Existing security, Android, accessibility and recovery gates
remain in force.

### Provisional combined-source scan

The local combined source `3821a997a2ac601565fca7d2e84b92f8a3b2bc67` includes
the rules-test fixture repair and the proposed reboot-observation repair. The
same pinned profiles scanned all 134 selected files with 137 rules and zero
analysis errors. The selected path, mode and blob inventory has SHA-256
`97ad82af3ce04cf69e12912c6feb3e7ea38f16a9ed049c532c761419e3b0c13c`.
All 42 advisory finding records and their source blobs matched the prior
private classification. This local combination is provisional; the final
receiving head still requires current hosted and offline checks.
