# Track 33 — Account-aware call sources

## Purpose and baseline

On Android 17, I want to see which calls can reach each calendar and change
one source without disturbing the others. This feature owns R36. It extends
[Track 23 routing](../android17_call_routing_20261125/spec.md) and retains
[Track 31 privacy rules](../routing_rules_20261129/spec.md).

At main `0321ae8d` and pilot #246 `4d9cb943`, automatic logging already stores
several sources per calendar. Its picker edits one at a time. Conventional
calls share one Phone group and integrated calls use the app package. Manual
logging reads the latest conventional call. An import selects one source.
These builds provide the baseline for comparison only.

## User decisions and acceptance criteria

### AC1 — Identify accounts without assuming coverage

Combine enabled call-capable accounts from [TelecomManager](https://developer.android.com/reference/android/telecom/TelecomManager#getCallCapablePhoneAccounts())
with Android 17 [unified history](https://developer.android.com/develop/connectivity/telecom/call-log-integration),
saved choices and existing app discovery. Check available subscription metadata
where permitted. A registered account does not guarantee a shared history row.
A participating app can have history without appearing in the account list.

Match a row to the current profile, account component and opaque account ID
when Android exposes a reliable match. Keep app attribution and Telecom UUID
evidence distinct from account identity. Never infer a SIM from its slot,
display label, phone number, default dialler or package alone. Offer app-level
selection where that is the finest reliable scope and say so. Separate
accounts within the same app only when distinguishable.

### AC2 — Review all automatic routes together

Show SIMs and participating apps together with independent controls for zero,
one or several writable calendars per source. Each source has an independently
expandable section. Keep its coverage and saved or proposed routes visible when
collapsed. Opening one section must leave other sections open. For each calendar
offer Off, Automatic and Review first. Start with no destination selected,
even if manual logging has a saved calendar. Show the complete proposed
mapping and applicable call types, exclusions and disclosure before activation.
Confirmation affects future calls only. Cancellation leaves active policy intact.
Make the list and summary usable with keyboard, screen reader and large text.

Report registration or discovery, observed shared history and verified delivery
to each destination separately. Show unknown, unavailable, denied and limited
history honestly. A bounded search with no matches cannot establish that an
app never shares calls. Keep Android's integration settings reachable even if
the list is empty. Warn that disabling system integration can purge that app's
native history. Never change integration settings automatically.

### AC3 — Select several sources for deliberate writes

For manual logging, preview the newest eligible call across the selected sources,
even when the newest overall call is excluded. Order by call time and use the
provider row ID to break ties. For import, preview one combined, bounded history
with source labels, exclusions, coverage limits and the chosen calendar.
Show a partial result as partial. Never present an uncertain latest call as final.

Freeze source choices, row identities, scope and destination for review.
Require explicit confirmation before writing. Revalidate on confirmation and
resume. A changed row or destination needs fresh review. Cancellation, empty
selection and preview alone cause no writes. Preserve existing single-source
sessions without expanding their scope.

### AC4 — Contain uncertainty and preserve data

Hold only the affected route when identity is ambiguous, replaced or unavailable.
Show the reason and require review to rebind. A returning account remains
held until the user selects a mode and confirms the proposal. If a different
calendar inherits an ID, retain the old binding until its routes are removed.
Require a new selection for the replacement. Continue unaffected routes,
including those targeting the same calendar. Never redirect to the default
SIM or silently fall back to a broader source. Preserve pending work without
unapproved replay. Loss of a shared permission blocks every dependent operation.

Preserve legacy group selections, pause state, exclusions, privacy choices,
existing calendar edits, import checkpoints and delivery receipts on upgrade.
Never infer new account permissions from an old group. Use the existing durable
writer and calendar identity checks. Overlapping selections, repeated scans,
manual logging, resumed imports and retries must produce at most one event
per eligible call per approved calendar.

### AC5 — Qualify the pilot separately

Demonstrate two SIM accounts, two integrated apps, duplicate labels, missing
attribution and account replacement with synthetic Android 17 fixtures. Verify
that excluded calls produce zero writes and approved routes produce the exact
expected events. Record separate results for the precise build, physical
accounts, controlled app calls, local calendar readback and remote sync. Mark
unavailable combinations unverified. A one-phone pilot can establish only the
routes exercised. [Track 5](../release_20261020/verification.md#active-release-gates)
retains observation and publication decisions.

## Privacy and scope

Use public APIs and the least access needed. Keep identifiers local and out of
logs, exports, calendar text and test receipts. Support denied permissions
without requesting phone numbers solely for nicer labels. No new network
access, direct cloud connector, call recording or automatic calls.

CallTrack consumes shared history. It will not replace the dialler, implement
a calling service, access private registries or change audio routing.
[Android Telecom](https://developer.android.com/develop/connectivity/telecom)
describes those roles. The [Core-Telecom release notes](https://developer.android.com/jetpack/androidx/releases/core#core-telecom-1.1.0-alpha01)
describe opt-in logging and per-call exclusion by the calling app. Adding that
library cannot recover withheld calls. No new dependency is selected.

## Approved pilot extension

Offer progressive permissions, no default calendar and independent review mode per source and destination. Retain limited functionality on denial. Verify all phases with Track 36 before device deployment.

## Matching table

| Evidence | Allowed route |
|---|---|
| Current profile, unique enabled component and opaque ID, consistent subscription and row kind | Exact account or explicitly selected group |
| Phone row without a reliable handle | Explicit Phone group only |
| UUID and valid app component, no unique current account | Explicit package only |
| Duplicate, stale or missing exact binding, changed subscription, conflicting kind | Hold affected account. Never rebind by label or slot |
| Overlapping active matches | One delivery per destination. Review takes precedence |
| Lost call or calendar permission | Block dependent reads or writes until restored |

AndroidCallLogSource reads the account ID in ordinary history. Unified history
also supplies component and UUID. The latter marks app attribution and never
identifies an account by itself. Journal and legacy sessions retain their
original group semantics. The provider namespace and row ID still own the
receipt. Use a separate fingerprint for preview identity and account matching.
Package discovery alone cannot distinguish accounts. Prefer public Telecom
handles and permitted subscription metadata over adding a calling service.
A provider that recycles an indistinguishable handle without any changed
metadata cannot prove continuity. Confirm changes through a new review.

## Approved visual refinement on 15 December 2026

Put calendar setup before secondary tools. Keep one primary next step,
a truthful summary of saved automatic logging and the warning about
provider sync. Leave destinations unselected on first use. Keep journal
access independent of calendar permission. Align route modes beside
calendar names where space permits. Keep coverage, delivery and held
route reasons distinct. Explain the read-only calendar check and
separate stopping retries from checking, preserving its confirmation.
Use Lagoon by default and offer the Android system palette under
**Appearance** on the home screen. Keep the choice on this device,
independent of calendar and calling permissions. Both palettes follow
light and dark mode. Support narrow windows, large text, keyboard and
screen reader navigation.
