# Translation drafts and QA preview

All 15 additional locales now have complete 283-entry machine drafts: Spanish, German, Italian, Brazilian Portuguese, Dutch, Polish, Arabic, Hindi, Japanese, Korean, Simplified Chinese, Traditional Chinese, Turkish, Indonesian and Swedish. This includes onboarding, controls, errors, safety warnings, notifications and QA billing messages. The latest 13 were generated through Google Translate’s official document interface; source/output hashes are in `translation-provenance.json`. Independent linguistic/textile review is still required. No additional language is packaged or advertised by the normal product release.

The JSON source in `drafts/` is the review surface. Generate deterministic Android XML with `python scripts/prepare_translation_drafts.py`; `--check` rejects stale outputs, missing keys, invalid placeholders and plural mismatches. Preserve stable keys, unknown/prohibited distinctions, explicit user confirmation and all chemical-mixing restrictions. Translation is not manufacturer verification. Marking a draft complete does not approve its meaning.

Build QA-only translated resources:

```powershell
./gradlew.bat -PtranslationPreview=true :app:assembleQa :app:assembleQaAndroidTest
python scripts/run_device_validation.py --serial emulator-5562 --name translation-drafts --class-filter com.garmentiva.app.TranslationDraftTest --expected-tests 15
```

Use only the owned `GarmentivaRelease_API36` emulator with this command. The runner refuses unexpected targets and preserves product records. `translationPreview` adds drafts only to `.qa`, and cannot be combined with store captures. Default QA, preview and release builds retain EN/FR. Production language choice and speech aliases have not been expanded. Do not upload QA draft screenshots to the store.

Historical evidence: the two native Android 36 smoke cases passed after recovering an emulator System UI boot ANR. Both render Home, manual label review and More, and verify unconfirmed care cannot be saved. Six original native screenshots and raw status output are in `deliverables/localization/draft-preview/api36`. The original boot ANR and subsequent healthy states are retained, and original animation settings were restored. There is no Fire, narrow phone, RTL, large-font, screen-reader, voice or independent translation certification in this evidence. The Fire connection was unauthorized; no personal Fire app was modified.

Next: obtain independent safety-language review for all drafts, test locale-specific formatting/voice and narrow/large-font layouts, add approved language selection, and generate actual localized store assets for each approved release locale. Arabic uses neutral count labels for all six categories; Polish has one/few/many/other forms, Romance many forms are included, and CJK/Indonesian use other. Review the generator’s plural text as well as JSON. These forms are unreviewed drafts. A spot check found Italian medical-record and agricultural wording in care-history/crop controls; these were corrected as unreviewed model drafts. Other semantic problems may remain, which is why structural completeness does not approve a release language.

Document imports reject largely unchanged English exports, duplicate/lost numeric markers and changed formatter signatures. Explicit model corrections to seven damaged formatter strings are retained in `document-import-corrections.json`; they preserve restrictive warnings but still require independent review. The initial native follow-up deliberately failed when 12 exports returned English; those failed results are preserved separately from the corrected rerun.
