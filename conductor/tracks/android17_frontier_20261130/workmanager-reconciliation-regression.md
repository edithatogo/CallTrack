# WorkManager reconciliation: isolated upstream regression candidate

Related [issue #206](https://github.com/edithatogo/CallTrack/issues/206)
and [PR #201](https://github.com/edithatogo/CallTrack/pull/201).
This is a test-only proposal; it changes no CallTrack production code,
private database, dependency or scheduler. The application-level
process-death test remains authoritative and failing.

## Exact upstream target

AndroidX commit `f40868662ced629bbdf35a988e5a9d3a9606b76f`, WorkManager 2.12.0 source comparison.
The existing [JobSchedulerNamespaceTest](https://github.com/androidx/androidx/blob/f40868662ced629bbdf35a988e5a9d3a9606b76f/work/work-runtime/src/androidTest/java/androidx/work/impl/background/systemjob/JobSchedulerNamespaceTest.kt)
blob is `94c9d9e154487550ca69826acbe8391492c5ffc0`.
The [test-only patch](workmanager-reconciliation-regression.patch) extends
the upstream test class and reuses its isolated TestEnv, namespace,
configuration, setup and teardown. It neither modifies the runtime
implementation nor submits an upstream issue/PR.

Two desired-behaviour cases distinguish the conditions:

- A retained completed WorkSpec/mapping has no backing platform job; a
  valid content-trigger job remains. Reconciliation must not reset the
  active request or lose completed history.
- A missing unfinished job coexists with a valid content-trigger job.
  Reconciliation must reset only the missing request and leave the valid
  job and its schedule timestamp unchanged.

The fixtures establish the pending-job inventory and non-sentinel schedule
timestamps before invoking the actual upstream reconciliation method.
Both assertions are predicted RED from the inspected algorithm; that is
a hypothesis, not an observed library test result. Apply only in an isolated
AndroidX checkout at the pinned revision:

```sh
git apply --check /absolute/path/to/workmanager-reconciliation-regression.patch
git apply /absolute/path/to/workmanager-reconciliation-regression.patch
```

Use the pinned AndroidX work-runtime instrumentation task and existing
JobSchedulerNamespaceTest on a dedicated API 34+ emulator. Verify both new
cases compile and fail on the desired-state assertions, not an invalid fixture.
Keep the original upstream tests passing. Before proposing a runtime correction,
add generation-aware, persistence-mismatch, missing-job-enumeration and
concurrent-state controls. Evaluate excluding terminal mappings from the
expected backing-job set and resetting only missing unfinished work.
Re-run the original full CallTrack process-death/CallLog authority probe
with the actual qualified library change, not a simulated replacement.

The patch was constructed against exact upstream source readback; actual
application, native compilation, execution, generation controls and a runtime
fix have not been performed. This environment has no qualified AndroidX
checkout or accessible dedicated device. Periodic recovery and the
production trigger-off policy are unchanged.
