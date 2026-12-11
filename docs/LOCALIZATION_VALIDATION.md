# Localisation validation and remaining work

English and French currently pass 283/283 English-entry equivalents. This count retains the previous report convention: each English plural quantity contributes an entry. Extra grammatical quantities in a locale are checked but do not inflate the count. Passing syntax/coverage is separate from independent safety-language review, which remains BLOCKED for every locale.

`scripts/validate_localization.py` now uses explicit Android resource directories: Brazilian Portuguese `values-pt-rBR`, Simplified Chinese `values-b+zh+Hans`, Traditional Chinese `values-b+zh+Hant`, and Indonesian `values-in`. The other requested locales use their language qualifiers. The previous generic `values-<BCP47 tag>` construction was incorrect for these cases. Android documents the resource qualifier conventions in [App resources](https://developer.android.com/guide/topics/resources/providing-resources).

Checks reject duplicate resource names, empty translations, missing/duplicate/invalid plural categories, type changes, unknown keys and broken formatter arguments. Numbered argument reordering is allowed; argument multiplicity and conversion types are preserved. Width and precision may vary. `formatted="false"` resources and plain literal percent text remain supported. Every extra locale-specific plural category is checked against the corresponding English signature or `other`; locales are not forced to copy English grammatical categories. This checker covers the string/plural types currently used, not every Android resource type.

Missing future locales are recorded as release blockers. A format defect in any present locale, or coverage regression in current EN/FR, fails CI. Ten synthetic validator tests cover these rules. No new language is advertised or activated by the validator.

All 15 additional locales now have complete QA-only 283-entry drafts and validated generated XML. Their separate report is `localization/drafts/coverage-report.json`; the release-resource report deliberately still marks these locales missing. The document importer rejects largely unchanged English exports and formatter damage. Five additional synthetic import tests protect the document workflow.

Remaining in order: independently review care/safety/voice wording, finish language selection and speech aliases for each approved locale, verify device fallback and formatting, test RTL and long text/large fonts/screen readers, then render each store locale from its actual translated UI. Current screenshots remain EN/FR only. Do not mark an untranslated or unreviewed language release-ready because English fallback renders.

The next safety pass corrected 30 draft entries in 13 locales, including
medical-advice mistranslations and garment-specific restriction terminology.
These are model-authored editorial changes, not independent semantic approval.
The overrides are recorded in `localization/safety-editorial-corrections.json`
and included in the document importer corrections for reproducibility.
`python scripts/prepare_safety_review.py --check` validates 17 version-pinned
review packets (21 critical strings each). Their 357 review decisions remain
PENDING; CI cannot approve a translation by inspecting a hash or placeholder.
