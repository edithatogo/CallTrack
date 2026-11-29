# Plan: Call journal and search

The initial increment was natively qualified and merged in [PR #155](https://github.com/edithatogo/CallTrack/pull/155). The usability follow-up below has its own acceptance boundary. Public release and affected physical/account acceptance remain separate.

- [x] Map the existing provider/model, native screen state and permission boundaries; record the reuse decision.
- [x] Implement a bounded read-only journal and search using the existing native stack; source-bound native qualification passes at the shared checkpoint.
- [x] Qualify direction/source/date/text selection, empty/denied/revoked access, stable ordering and truncation. JVM contracts passed in the source-bound hosted run recorded at the shared checkpoint; native provider and screen acceptance now pass at the shared checkpoint.
- [x] Verify browsing creates no calendar event, receipt, scheduler activation or import session.
- [x] Verify navigation, recreation, large text, keyboard and accessible result descriptions on Android 17.
- [x] Bind accepted source/tests to the shared checkpoint; retain physical and release gates.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint) for accepted commands/results, source revision and outstanding checks. Do not duplicate raw logs or count authored code as passing qualification.

## Journal usability increment

The owner authorised continued implementation on 30 November 2026. This implements
the date shortcuts and readable durations approved in the
[product review](../../product-review-20261129.md), within Tracks 25 and 26.
Metadata's accepted source remains the PR #155 baseline, not acceptance of this follow-up.

Today, Yesterday, This week and This month populate the existing inclusive-start,
exclusive-end fields from the loaded snapshot's local date and timezone. Weeks
explicitly start on Monday. java.time preserves calendar boundaries, including
23/25-hour daylight-saving days. Clear dates resets only the two date fields.
Custom dates and Apply remain; shortcuts preserve source/type/search and identity
choices. Exports stay disabled until the changed selection is applied.

Rows, totals and groups display localized hours/minutes/seconds using Android ICU
MeasureFormat. BigInteger arithmetic and CSV/JSON/ICS integer seconds are unchanged.
No serializer, dependency, permission, schema or database changes. Busy/picker
states reject shortcut changes; pause or revoked access clears the reference with
cached history. A shortcut can repair invalid dates without rereading history.

- [x] Implement shortcuts and localized durations through existing native APIs.
- [x] Add five JVM regressions for zone/calendar/DST boundaries, explicit Apply and invalid-date recovery, duration precision and unchanged exports; strengthen existing picker/privacy tests.
- [x] Extend the already-registered panel and accessibility journeys for all five controls, custom dates, rendered duration and large-text/RTL/native-keyboard behavior.
- [x] Pass pinned ktfmt and changed-file hooks; match all English/German resource keys and positional placeholders.
- [ ] Pass source-bound Android compilation, lint, JVM suites and native journeys.
- [ ] Bind accepted source and hosted artifacts before marking this follow-up accepted.

The local environment has Python 3.15.2 and the pinned formatter but no qualified
JDK 25, Android SDK or dedicated AVD. Hosted workflows supply Android/JVM/native
evidence. Source review is not test execution. Existing physical/account and
public-release gates remain separate.
