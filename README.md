# Garmentiva

Native Kotlin / Jetpack Compose Android application for Fire tablets and compatible Android devices. Development build; **not approved for store submission**.

## Build

Use JDK 17, Android SDK platform 35 / build tools 35, and the checked-in Gradle wrapper. Create `local.properties` with `sdk.dir=...` for your SDK.

```powershell
.\gradlew.bat :core:test :app:assembleDebug :app:assembleRelease :app:assembleQa :app:assembleQaAndroidTest :app:lintDebug :app:lintQa
.\gradlew.bat :app:connectedQaAndroidTest
```

No API keys, credentials, Google Play Services, network access or billing setup are needed for this development build. Version 0.4.1 retains database schema 3 with migrations from schemas 1 and 2. `assembleRelease` produces an **unsigned** artifact; normal release signing remains unset. An explicit local signing-candidate workflow is documented below. No unrelated existing keystore is used.

## Architecture

`core` contains deterministic care/compatibility rules, composition validation, recognition review contracts, conservative chemical-safety triage, decimal-safe financial calculations and a reminder state machine. `app` contains Compose phone/tablet navigation, a lifecycle ViewModel, Room entities and transactional operations. Room is the source of truth. Persisted identifiers are independent of display language. All three database schemas are exported; destructive migrations are not enabled. Introduce tested migrations with every future schema change.

The scanner capture workflow stores bounded JPEGs in private storage, removes original metadata, permits rotation and fixed centre cropping, and requires manual entry and explicit label confirmation. The recognition adapter always returns unsupported: **no model, OCR or symbol detector is bundled**. The lighting heuristic is not a confidence score. No protected care-symbol artwork is reproduced.

Each confirmed manual label save appends a read-only revision in the same transaction as the current record. Stale edits are rejected rather than overwriting newer restrictions. Historical records never feed planning. The migration preserves existing confirmation dates, including unknown dates, without inventing historical versions. Archived status changes separately from care revisions.

Machine-load creation, start and resume validate current records. Load cards also recheck their saved settings and suppress outdated recommendations. Unknown, conflicting, non-machine, special-instruction, colour/fabric separation and colour-bleeding cases fail closed. The candidate uses the lowest confirmed maximum temperature and strictest cycle. It does not select appliance programmes. Bleach is not recommended. Drying and ironing require separate review. Named loads support 1–1440-minute in-app reminders, pause/resume, 15-minute extension, cancellation and explicit completion. Paused remaining time and deadlines persist. Expiry never completes a load automatically. Background notifications are not implemented and this limitation is displayed in the app.

Planned loads can change membership, name and reminder duration before starting. Saving re-reads current garment care/composition, recalculates restrictive settings and replaces all members in the same transaction. It checks both the original load fields and membership against the editor snapshot, rejecting stale editors and all started/paused/completed/cancelled loads. Removing an archived garment from a planned load does not change its archive or care record. Failed saves retain editor input; close and reopen to inspect the latest saved version.

Garment details include optional brand, size, category, purchase price/date and composition provenance. Known percentages may total less than 100%; the remainder is never invented. Duplicate materials, invalid shares and known totals over 100% reject. Different recorded compositions trigger additional load review; composition never grants wash permission or overrides the current label.

Explicit wear-day records are unique per garment/date. Only days recorded by the user count, and they never imply a washing requirement. Cost-per-wear views use saved purchase price and actual recorded repair costs. Unknown purchase prices and zero wears remain unavailable; currencies are never combined or converted. Wear entries can be removed with confirmation.

Repairs support planned, in-progress, completed and cancelled states. Unknown actual costs are separate from free repairs. Completed repairs require an explicit actual cost, and hypothetical replacement costs avoided are displayed only for completed records as estimates. All monetary values use decimal strings/BigDecimal; editing a repair does not duplicate its expense.

The stain assistant remains limited to safety triage; it contains no chemical recipes or validated stain-specific treatments. All mixtures reject. Prior treatments and unknown information require review.

Speech uses an optional device speech activity only after an audio-provider disclosure. Exact English/French navigation commands are supported by routing logic; microphone hardware and recognition availability vary. TTS is optional with an explicit stop control. No voice action edits care records or bypasses safety rules.

## Current limitations

English and French resource files are present. Other required locales, independent safety-translation review, region-specific care standards and Fire hardware tests remain outstanding. No release claims should be based on resource coverage alone.

Recognition licensing, model procurement and accuracy evaluation; reviewed stain treatments; Amazon IAP; full onboarding preferences; household profiles; schedules; background notifications; laundry expense management; backup/restore; secure documents; PDF reports; all localized store assets and metadata remain release requirements. See `deliverables/reports/RELEASE_READINESS.md` for evidence and blockers.

A separately delivered local signing candidate is signed and verified; no artifact is submitted or published. No purchasing price/SKU or permanent application ID is commercially approved. `com.garmentiva.app` is the development product ID. Tests now target the separate `com.garmentiva.app.qa` application, labelled **Garmentiva QA**, with its own database/photos/preferences and Android UID. `testBuildType` is `qa`; do not change it to test against personal product records. For connected tests, select the intended device explicitly with `$env:ANDROID_SERIAL = 'emulator-5554'` in the current PowerShell process. Connected test installation may remove **QA** records, while the personal application remains separate.

## Amazon submission draft (0.4.1)

The editable local form is `deliverables/store-assets/amazon/submission/index.html`. Its English/French copy describes implemented features and explicitly discloses unavailable automatic recognition, billing and background notifications. The adjacent JSON and `Garmentiva-Amazon-Draft-0.4.1.zip` contain sixteen untouched native Fire screenshots, two icon sizes and provenance. On 11 December, the prepared English/French listing and sixteen screenshots were saved and verified in an unpublished Amazon draft. No binary was uploaded and no release submitted. See `store/amazon-console-state.json` and `deliverables/validation/AMAZON_DRAFT_SAVED.md`; open release gates still apply.

Settings provide the owner-supplied support email, GitHub Issues support and public GitHub privacy-policy links. External browser/mail apps handle those links; no app network permission was added. See `docs/PRIVACY_POLICY.md` and `docs/SUPPORT.md`.

Default instrumentation still targets the separate QA package. An explicitly opted-in `storePreview` variant provides a separately installed preview package with fictional records for screenshots. See `docs/STORE_CAPTURE.md`; never upload QA, preview or unsigned APKs. Run `python scripts/prepare_submission.py --check` to validate the current native screenshot inventory, icon dimensions and metadata budgets. Regenerate the local form/ZIP with `python scripts/prepare_submission.py` after editing `store/listings.json`.

## Local signing candidate

`scripts/New-SigningCandidate.ps1` and `scripts/Build-SigningCandidate.ps1` provide explicit optional signing using a new Garmentiva-only candidate key outside the checkout, protected by a restricted Windows folder and a DPAPI-encrypted password. Normal builds remain unsigned. See `docs/SIGNING.md` for commands, custody, recovery limits and the approval/backup requirements before adopting this identity for a store.

The actual APK and public certificate/report are in `deliverables/android/release-candidate`. Real-APK checks reject debug, QA, preview, unsigned, wrong-certificate and tampered packages. Fresh-emulator first-launch evidence is in `deliverables/validation/release-candidate-smoke`. These checks do not make the app submission-ready: recognition/model rights, product/localization/billing completion, provider review, physical Fire verification and export/legal requirements remain outstanding. The current private signing key has not been registered with any store.
