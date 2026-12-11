# Translation drafts and QA preview

Spanish (`es`) and German (`de`) now have complete 270-entry machine-generated drafts, including onboarding, controls, errors, safety warnings and notifications. They require independent linguistic/textile review. The other 13 requested additional languages do not yet have drafts. No additional language is packaged or advertised by the normal product release.

The JSON source in `drafts/` is the review surface. Generate deterministic Android XML with `python scripts/prepare_translation_drafts.py`; `--check` rejects stale outputs, missing keys, invalid placeholders and plural mismatches. Preserve stable keys, unknown/prohibited distinctions, explicit user confirmation and all chemical-mixing restrictions. Translation is not manufacturer verification. Marking a draft complete does not approve its meaning.

Build QA-only translated resources:

```powershell
./gradlew.bat -PtranslationPreview=true :app:assembleQa :app:assembleQaAndroidTest
python scripts/run_device_validation.py --serial emulator-5562 --name translation-drafts --class-filter com.garmentiva.app.TranslationDraftTest --expected-tests 2
```

Use only the owned `GarmentivaRelease_API36` emulator with this command. The runner refuses unexpected targets and preserves product records. `translationPreview` adds drafts only to `.qa`, and cannot be combined with store captures. Default QA, preview and release builds retain EN/FR. Production language choice and speech aliases have not been expanded. Do not upload QA draft screenshots to the store.

The two native Android 36 smoke cases passed after recovering an emulator System UI boot ANR. Both render Home, manual label review and More, and verify unconfirmed care cannot be saved. Six original native screenshots and raw status output are in `deliverables/localization/draft-preview/api36`. The original boot ANR and subsequent healthy states are retained, and original animation settings were restored. There is no Fire, narrow phone, RTL, large-font, screen-reader, voice or independent translation certification in this evidence. The Fire connection was unauthorized; no personal Fire app was modified.

Next: obtain independent ES/DE safety-language review, complete the remaining draft languages, test locale-specific formatting/plurals/RTL/voice and longer layouts, add approved language selection, and generate actual localized store assets for each approved release locale.
