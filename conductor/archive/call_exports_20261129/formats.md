# Journal document formats, version 1

These documents contain the explicitly selected source-call records. They are
not backups, supported restore inputs or evidence that a calendar event exists.
The older `CallLogExport` prototype remains a different, unchanged contract.

All formats are UTF-8, accept at most 10,000 records and produce at most 5 MiB.
Encoding finishes before the document picker opens. Invalid source identity,
duplicate rows, malformed selected text, unsupported times or an oversized result
fails the entire preparation; the user can narrow the selection. No partial
document is created by encoding. A provider error during subsequent file writing
can leave a partial document and is reported separately.

## Common fields and identity policy

| Field | Meaning |
|---|---|
| `schema_version` | Integer `1` |
| `snapshot_captured_at_ms` | UTC epoch milliseconds at the start of the bounded read; the system provider is not transactionally frozen |
| `exported_at_ms` | UTC epoch milliseconds when the explicit export was prepared |
| `timezone` | Captured display/filter timezone; source instants remain UTC epoch milliseconds |
| `source_snapshot_capped` | True if the extra sentinel row established that more than 10,000 source rows were available; filters do not expand this bound |
| `record_id` / `id` / ICS UID | SHA-256 over the versioned source namespace/row identity and source facts; stable for unchanged calls, independent of name/number options; not anonymous or transferable delivery authority |
| `source` | `phone`, a validated attributed app package, or `unattributed` |
| `call_type`, `direction` | Raw Android type and `Incoming`, `Outgoing`, `Missed` or `Unknown` label |
| `started_at_ms`, `duration_seconds` | Original start instant and actual duration, with no one-minute marker or billing rounding |
| `cached_name`, `number` | Only when that field is selected and number presentation permits identity; no contacts lookup |

Source namespaces, raw row IDs, phone account IDs, calendar destinations, receipts,
settings and search strings are not exported. Times, durations, sources and hashes
remain potentially sensitive even when names and numbers are excluded. Each row
counts once; several calendar deliveries do not create duplicate journal records.

## CSV

MIME `text/csv`, extension `.csv`, CRLF record endings, double-quoted cells and
doubled embedded quotes. Metadata columns repeat per record. Cached-name and
number columns exist only when selected; restricted/missing values are empty.
Every non-null selected identity cell has an apostrophe prefix so it is treated
as text on initial spreadsheet import, including formula-like values and numbers
with leading zero or plus. Spreadsheet import settings and subsequent save/reopen
operations can change that behavior; CSV is not an exact-text round trip. Use JSON
when exact selected text is required.

## JSON

MIME `application/json`, extension `.json`. The envelope has
`schema: "io.github.edithatogo.calltrack.journal"`, common metadata,
`names_included`, `numbers_included`, `record_count` and `calls`.
Each call contains `id`, `source`, `call_type`, `direction`, `started_at_ms`
and `duration_seconds`. Permitted selected non-null names/numbers are included
under `cached_name`/`number`; otherwise the keys are absent. The existing Android
`org.json` implementation owns string escaping. Object key order has no meaning.

## ICS

MIME `text/calendar`, extension `.ics`, RFC 5545 VCALENDAR/VEVENT records.
UTC `DTSTART`, `DTEND` and `DTSTAMP` avoid a separate VTIMEZONE definition.
Source milliseconds and actual duration are retained as `X-CALLTRACK-*` fields;
standard event timestamps use whole seconds. Zero-duration calls omit DTEND,
which denotes zero duration for a DATE-TIME DTSTART. Events are private/free and
contain no attendees, organizer, alarm or scheduling METHOD. Import remains a
separate user action in another application; this file cannot guarantee how a
calendar program will display zero-duration calls or handle repeated imports.

Text escapes backslash, comma, semicolon and newlines; physical lines use CRLF
and fold at 75 UTF-8 octets without splitting a code point. Calendar metadata
records the version, capture/export times, coverage, timezone and selected fields.
All formats validate arithmetic and the supported 1970–9999 calendar interval.

Normative format reference: [RFC 5545](https://www.rfc-editor.org/rfc/rfc5545).
Spreadsheet threat reference: [OWASP CSV Injection](https://owasp.org/www-community/attacks/CSV_Injection).
Implementation and tests are linked from the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint).
