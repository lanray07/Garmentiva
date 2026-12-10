# Database migrations

## Version 3

`MIGRATION_2_3` is registered alongside `MIGRATION_1_2`. It adds separate garment profiles, composition rows and dated wear entries, without changing the current care record. There is no backfill of purchase prices, fibre percentages or wear counts: missing information remains missing. Existing repair records retain their previous completed/actual-cost semantics; this is not independent verification of the original repair.

Composition updates and profile versions commit together. Unknown percentages are nullable decimal strings. Known totals cannot exceed 100%, and different recorded composition signatures restrict shared laundry candidates. A profile edit cannot relax manufacturer-care restrictions. Wear dates are unique per garment/day and cannot be future dates; retries do not inflate the denominator. All new rows cascade with garment deletion. Repair edits use a version guard and preserve record identity/creation time, so totals count the current expense once.

The version 2 fixture preserves care history and actual repair amounts and verifies that no purchase/composition/wear data is fabricated. The version 1 fixture runs the full migration chain. Isolated QA instrumentation validates these paths without accessing the personal app database.

## Version 2

`GarmentDatabase.MIGRATION_1_2` is registered in the application. There is no destructive migration fallback. Exported schemas 1 and 2 are versioned in `app/schemas` and used by the Android migration fixture.

The migration adds configurable reminder duration, paused remaining time and cancellation status to existing loads, preserving their deadlines, completion state, members and other records. Existing loads retain the prior 60-minute duration. It creates an indexed `care_revisions` table with a unique garment/version constraint and a cascading foreign key.

Every existing confirmed garment contributes one legacy snapshot of its current record. It does not manufacture prior revisions, reinterpret symbols or assign a new confirmation date. A missing original confirmation timestamp stays missing; migration recording time is stored separately. Unconfirmed garments do not receive a confirmed revision.

New explicit manual confirmations update the garment and append its revision atomically. An existing record's version must match the editor's version. A stale edit fails with no partial audit write. Archiving does not alter care history. Entire-data deletion cascades to revisions and deletes private label files.

Migration validation creates an actual version 1 SQLite database from the checked-in schema, inserts confirmed/unknown garments, a linked repair and an active load, opens it through Room version 2 and verifies preservation, provenance and the next revision. Refer to current Android test results for the tested device configurations. This is database migration testing, not a backup/restore implementation.
