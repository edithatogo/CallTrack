# Hosted Android 17 memory follow-up

[UI run 46564144054](https://github.com/edithatogo/CallTrack/actions/runs/46564144054)
stopped before its first synthetic fixture reported a test result. Its retained
log records Android's low-memory killer terminating both the test and app
processes while the guest was under memory pressure. Cleanup and package
removal passed. The emulator reported a 4,096 MB guest allocation.

The hosted UI workflow now requests 6,144 MB for the same API 37.2 Pixel 6
emulator and records host and guest memory information. This is a candidate
infrastructure repair; the host had not retained free-memory evidence at the
failure, and the larger allocation requires fresh hosted qualification. The
same rendered, accessibility, import and recovery assertions remain required.
This result does not establish the cause of a separate lifecycle failure.

Android documents the emulator's
[`-memory` option](https://developer.android.com/studio/run/emulator-commandline),
and [GitHub documents the standard public Linux runner](https://docs.github.com/en/actions/reference/runners/github-hosted-runners#standard-github-hosted-runners-for-public-repositories).
