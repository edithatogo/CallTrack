# Bounded Android 17 platform probes

These disposable probes used the dedicated `calltrack-android17-local` API 37
emulator and synthetic inputs. They do not add product dependencies or enable
AppFunctions, Handoff, AI or call-history triggers in CallTrack. The source,
build logs and receipts are retained at
`/Volumes/PortableSSD/calltrack-track32-20261208/`. The fixture source manifest
`platform-probe-source-manifest.sha256` has SHA-256
`5c0b21c8a411edc700c33e64c7fdf10d1dd9f8cdf3f9dc7ab3213750102d6707`.

## AppFunctions

A standalone fixture compiled against Jetpack AppFunctions and its compiler
version 1.0.0. Android indexed a fixed, default-disabled synthetic Journal
function. A privileged shell invocation was rejected while disabled; after an
explicit test-only enable, its returned PendingIntent opened the synthetic
internal Journal activity. A separate test app with no AppFunctions execution
permission attempted the enabled function and received `ERROR_DENIED` (1000).
The default-disabled state was restored and both packages were removed.

Receipts `appfunctions-fixture-receipt.json`,
`appfunctions-fixture-intent-receipt.json` and
`appfunctions-caller-receipt.json` have SHA-256 values respectively
`6d20edbe3800322d7a533989790cc001e59bfa2d7e8a014e2f11bb4325ec3eee`,
`65f63c529cff72a7b22d2fa5a1fca09646c4ca1fbbdf22c099021f96096d111b` and
`712cd2c0b1bc7b754f450889512bda877a5926f31a0b6f2edc508a96a7deb3ff`.
The enabled successful call used the privileged shell, so this does not qualify
an authorized external agent, the production caller contract, cancellation,
or callback confirmation behavior. No preview enrollment occurred.

## AI availability

A separate fixture used ML Kit GenAI summarization 1.0.0-beta1 only to call
`checkFeatureStatus()`. The emulator returned `UNAVAILABLE` (0), with AICore
absent before and after. The fixture sent no note and requested neither inference
nor model download; it was removed. `mlkit-fixture-receipt.json` has SHA-256
`b156a1bb7809932fc8ab8253957c5624610d39ca72798cbfe3771e4a92c7091b`.
Inference quality, consent, foreground behavior and supported-device operation
remain open, as do the provider terms recorded in [experiments](experiments.md).

## System Back on adaptive windows

Synthetic touchscreen input completed the system left-edge Back gesture on
compact and expanded windows. In separate cancellation runs, screenshots showed
the system Back indicator during each gesture and the accessibility tree retained
the same synthetic draft afterward. `edge-gesture-receipt.json`,
`edge-cancellation-receipt.json` and `edge-expanded-cancellation-receipt.json`
have SHA-256 values respectively
`3bcc7560326338842d8b18f9e9b83eb168394a1a70fd0ec4e32e494503110f2a`,
`f187f2a805b731761f214b4d2109c15444783f96953feaf2713c1db3bf27c522` and
`2788704915f1b48d6c6f877f59896b39d2b2c4671da8d69ab22e9ee849d0026f`.
The display was restored and the app removed. This does not qualify a physical
gesture, a foldable hinge or assistive-technology navigation.
