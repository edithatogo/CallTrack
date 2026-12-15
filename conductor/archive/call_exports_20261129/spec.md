# Specification: Explicit CSV, JSON and ICS exports

Requirement: [R30](../../requirements.md#approved-android-product-successors--2026-11-29). Preview and save the selected journal records as a CSV, versioned JSON or ICS document through Android's document picker. The chosen document provider may sync files to cloud storage. Exports have no delivery or restore authority.

Export only the reviewed journal selection after an explicit user action. Show the selected scope and whether identifying fields will be included. Use Android's Storage Access Framework to select the destination; handle cancellation and failed/partial writes without claiming success. No background export, email, shared remote endpoint or implicit calendar insertion is part of this slice.

Names and phone numbers have separate inclusion choices and are excluded by default. Pre-encoded reviewed bytes may remain in memory during the explicitly opened picker or activity rotation, but raw history/query state clears on pause. Permission is checked before and during saving; denial clears pending bytes. Process death requires fresh review. A user-selected document provider may sync the exported document to the cloud.

Reuse existing serialization/date/identity utilities where compatible and the platform document APIs. Compare the historical CallLogExport prototype before adapting it; do not silently change its frozen interchange contract. CSV must quote correctly and neutralize formula-prefixed identity text on initial import, with an explicit caveat about spreadsheet rewrites. JSON must have a versioned documented schema and deterministic escaping, and ICS must escape text, use valid time/UID fields and fold UTF-8 lines correctly. Default export content should minimize identifying fields; inclusion of identifiers must be visible and deliberate. Exported hashes or UIDs are not anonymisation or permission to replay a calendar write. See the [format contract](formats.md).

The [shared acceptance and dependency decision](../../product-roadmap-android17.md) applies. Android 17 remains the only product platform. Existing signed candidates retain their original source and qualification scope.
