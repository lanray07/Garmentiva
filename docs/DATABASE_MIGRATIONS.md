# Database version 2

`GarmentDatabase.MIGRATION_1_2` is registered in the application. There is no destructive migration fallback. Exported schemas 1 and 2 are versioned in `app/schemas` and used by the Android migration fixture.

The migration adds configurable reminder duration, paused remaining time and cancellation status to existing loads, preserving their deadlines, completion state, members and other records. Existing loads retain the prior 60-minute duration. It creates an indexed `care_revisions` table with a unique garment/version constraint and a cascading foreign key.

Every existing confirmed garment contributes one legacy snapshot of its current record. It does not manufacture prior revisions, reinterpret symbols or assign a new confirmation date. A missing original confirmation timestamp stays missing; migration recording time is stored separately. Unconfirmed garments do not receive a confirmed revision.

New explicit manual confirmations update the garment and append its revision atomically. An existing record's version must match the editor's version. A stale edit fails with no partial audit write. Archiving does not alter care history. Entire-data deletion cascades to revisions and deletes private label files.

Migration validation creates an actual version 1 SQLite database from the checked-in schema, inserts confirmed/unknown garments, a linked repair and an active load, opens it through Room version 2 and verifies preservation, provenance and the next revision. Refer to current Android test results for the tested device configurations. This is database migration testing, not a backup/restore implementation.
