# Call-history trigger recovery observations

These are qualifications of the debug-only, non-delivering WorkManager probe.
They do not enable production scans, establish cloud delivery or close the
[Track 23](../android17_call_routing_20261125/plan.md) and release gates.

On the dedicated Android 17 ARM64 emulator, a synthetic call-history request
was registered before a reboot. The final exploratory run allowed Android's
package-state write to settle, then confirmed the app was not stopped and the
user was unlocked after reboot. A WorkManager job reappeared; a tagged synthetic
call-log insertion was followed by the exact request reporting `SUCCEEDED` and
the CallLog authority. Cleanup removed the fixture and packages. The earlier
immediate-reboot attempts did not establish a regression: one had not confirmed
user unlock, and another found the fresh app stopped after reboot.

The debug app and test APKs were built from Android source at `6a95475`; their
SHA-256 values were `a8fa50d279363ebf7c91c3af149b652d1be878feed1c76a45a4d1232c30d1339`
and `118debc41b4f9034cf66ff94f38743ce764586514df24604481654b5927133f6`.
The local exploratory runner and private receipt are retained in this
qualification workspace; their SHA-256 values are
`25991a81d1844f68a03c69907f7b35089aa972d5829732a0fb8cb331b52c7594`
and `bc21c74f98bf1405dc3bfc55a080be31bea535c39f95b7d7a946787b5d163a2d`.
This local result is not the protected hosted reboot gate.

A [separate hosted diagnostic](https://github.com/edithatogo/CallTrack/actions/runs/47376841728)
reproduced the process-death failure on a fresh Android 17 emulator. Android
started the content-trigger job after the app process was killed with signal 9,
then a replacement job remained pending for another content change while the
same WorkManager request stayed `ENQUEUED`. Cleanup passed. The original
[hosted acceptance failure](https://github.com/edithatogo/CallTrack/actions/runs/47370603843)
remains blocking for that PR head. A shell-driven process-death probe then passed
on the local emulator and on a [fresh hosted Android 17 emulator](https://github.com/edithatogo/CallTrack/actions/runs/47383160695).
It checked the registered job and absent process, inserted one tagged synthetic
call, observed the app restart, and verified that the exact request succeeded
with the CallLog authority. Cleanup passed. This comparison is not the full
hosted acceptance suite and does not enable production content triggers.

A [second hosted diagnostic](https://github.com/edithatogo/CallTrack/actions/runs/47381689344)
captured WorkManager's debug output for the same synthetic request. After the
new app process received `onStartJob`, startup reconciliation scheduled the
same request again; Android then sent `onStopJob` and WorkManager left the
request `ENQUEUED` under a replacement job awaiting another content change.
The instrumentation driver ran in a separate app process; the shell-driven
comparison did not start it and passed once on each emulator. That suggests
driver interference, but does not establish that every cold-start race is
resolved. The production design must not depend on a single notification
surviving this recovery sequence until its own lifecycle gates are covered.
