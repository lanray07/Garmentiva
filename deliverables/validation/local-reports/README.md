# Local CSV reports

The development app provides three user-initiated CSV reports under More:
garment profiles, repair records and recorded wear days. This is a real local
export feature, not a simulated purchase or a completed Premium entitlement.
Commercial access rules will require separately validated billing integration.

A Room transaction reads a consistent snapshot. Each table is bounded to 10,000
records; excess data rejects the report rather than silently truncating it.
Serialization is bounded to 16 MiB of UTF-8 output and 65,536 characters per cell.
The app performs serialization and file writing off the UI thread. A system
document picker lets the user choose the destination without broad storage
permission. Success is displayed only after the output stream has closed.
Prices, repair amounts/replacement estimates and repair descriptions are omitted
by default and have separate opt-in controls. An explicit privacy confirmation
precedes the picker. The chosen options are frozen for that export. The writer
belongs to the retained ViewModel and continues through Activity recreation.
Cancellation does not claim success. A failed/interrupted provider write can
leave an incomplete file; the UI explains how to retry or remove it.

CSV has a UTF-8 BOM, comma-separated double-quoted fields, doubled embedded
quotes and CRLF record endings. Column identifiers are stable English schema
codes for interoperability, while category/status values follow the app's
language. Dates are ISO dates or explicitly named epoch-millisecond fields;
amounts use decimal points and their recorded currency. Unknown purchase or
repair amounts remain blank. A recorded free repair remains zero. No currency
conversion, guessed wear count, inferred saving or inferred purchase date is
introduced.

Garment reports include IDs, names, brand/size/category, archive status, purchase
details and recorded wear-day counts. Repair reports include description,
status, known cost, currency and separately identified estimated replacement
cost. Wear reports contain recorded dates. Photos, private file paths, care
instructions, credentials, receipts and authentication state are excluded.
Reports cannot restore the database and are not encrypted backups.

Spreadsheet-sensitive cell prefixes need special handling in addition to CSV
quoting. See [OWASP CSV Injection](https://community.owasp.org/attacks/CSV_Injection).
Potential formula prefixes, including full-width variants and leading control
characters, receive a tab inside the quoted field. That tab remains part of the
exported data. Embedded quotes are doubled; row and column delimiters stay quoted.
Spreadsheet applications differ, and editing/re-saving a report can change text
interpretation. Treat exported text as data and do not enable unexpected formulas
or external links. This is not universal spreadsheet-application certification.

The 14 report strings are tracked in `localization/report-copy.json` and checked
by `scripts/prepare_report_translations.py --check`: 17 locales / 238 entries.
EN/FR resources are in the normal app; the other 15 are translation-preview QA
resources only. No human language/safety approval follows from these counts.

## Retained validation — 12 December 2026

The current core suite contains 76 passing cases (five new CSV cases). Seven
report-specific cases passed on the physical Fire HD 10/API 28. Sixteen draft
translation cases passed on the owned API 36 emulator; one of those exercises
the report controls in all 15 additional draft locales. These are distinct scopes,
not a fresh full-product certification. QA/release lint has zero errors and
130/123 warnings. Four draft dialog images were visually checked for rendering,
not approved for language meaning. A first emulator attempt was refused at a
System UI ANR before installation; recovery did not wipe app data.

A manual system document-picker export also saved a real local CSV containing
13 active and one archived garment, with financial fields omitted. Its APK
predates the subsequent touch-target-only follow-up; hashes distinguish both
artifacts. No private CSV records are published. Raw test output, build logs,
source hashes, sanitized observation and limitations are retained in
`deliverables/validation/local-reports/`. The final UI has 48 dp option rows.
PDF reports and encrypted backup/restore remain unimplemented. No purchase,
Premium entitlement, automatic recognition or store submission was enabled.
