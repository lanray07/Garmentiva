# Garmentiva

Native Kotlin / Jetpack Compose Android application for Fire tablets and compatible Android devices. Development build; **not approved for store submission**.

## Build

Use JDK 17, Android SDK platform 35 / build tools 35, and the checked-in Gradle wrapper. Create `local.properties` with `sdk.dir=...` for your SDK.

```powershell
.\gradlew.bat :core:test :app:assembleDebug :app:assembleRelease :app:assembleQa :app:assembleQaAndroidTest :app:lintDebug :app:lintQa
.\gradlew.bat :app:connectedQaAndroidTest
```

No API keys, credentials, Google Play Services, network access or billing setup are needed for this development build. Version 0.5.0 retains database schema 3 with migrations from schemas 1 and 2. `assembleRelease` produces an **unsigned** artifact; normal release signing remains unset. An explicit local signing-candidate workflow is documented below. No unrelated existing keystore is used.

The separate QA variant contains optional free Login with Amazon sign-in using
AppAuth PKCE and server-side audience validation on Workers/D1 Free. Both public
host/client properties default empty. The owner-approved QA client is now registered
and the Worker is deployed on the existing Free plan. Hosted rejection/callback
checks and Fire setup checks passed. Real Fire consent/PKCE, native return, hosted
verification, logout/re-sign-in and stored-session restart now pass. No paid service or overage authorization is used.
See [free authentication and its handoff](docs/FREE_AUTHENTICATION.md) and the
[free-only constraint](docs/FREE_ONLY_HOSTING.md). Normal release stays offline;
purchases and unvalidated automatic recognition remain unavailable.

QA also includes [authenticated receipt transport and encrypted retries](docs/AUTHENTICATED_RECEIPT_TRANSPORT.md). The approved RVS key is stored only as a Worker secret. Real LAT receipt verification, trusted customer binding, actual Premium delivery and fulfilment remain incomplete; purchases stay disabled.

## Architecture

`core` contains deterministic care/compatibility rules, composition validation, recognition review contracts, conservative chemical-safety triage, decimal-safe financial calculations and a reminder state machine. `app` contains Compose phone/tablet navigation, a lifecycle ViewModel, Room entities and transactional operations. Room is the source of truth. Persisted identifiers are independent of display language. All three database schemas are exported; destructive migrations are not enabled. Introduce tested migrations with every future schema change.

The scanner capture workflow stores bounded JPEGs in private storage, removes original metadata, permits rotation and fixed centre cropping, and requires manual entry and explicit label confirmation. The recognition adapter always returns unsupported: **no model, OCR or symbol detector is bundled**. The lighting heuristic is not a confidence score. The offline [scanner evidence intake](docs/SCANNER_EVIDENCE_INTAKE.md) checks a future model packet’s file identities and completeness; it does not approve rights, accuracy or runtime enablement. No protected care-symbol artwork is reproduced.

Each confirmed manual label save appends a read-only revision in the same transaction as the current record. Stale edits are rejected rather than overwriting newer restrictions. Historical records never feed planning. The migration preserves existing confirmation dates, including unknown dates, without inventing historical versions. Archived status changes separately from care revisions.

Machine-load creation, start and resume validate current records. Load cards also recheck their saved settings and suppress outdated recommendations. Unknown, conflicting, non-machine, special-instruction, colour/fabric separation and colour-bleeding cases fail closed. The candidate uses the lowest confirmed maximum temperature and strictest cycle. It does not select appliance programmes. Bleach is not recommended. Drying and ironing require separate review. Named loads support 1–1440-minute in-app reminders, pause/resume, 15-minute extension, cancellation and explicit completion. Paused remaining time and deadlines persist. Expiry never completes a load automatically. Optional local background notifications are now implemented with explicit opt-in, Android notification permission, persisted duplicate suppression, current-state validation and reboot/update/clock reconciliation. Delivery is inexact and can be delayed; force-stop requires reopening. See `docs/LAUNDRY_NOTIFICATIONS.md`.

Planned loads can change membership, name and reminder duration before starting. Saving re-reads current garment care/composition, recalculates restrictive settings and replaces all members in the same transaction. It checks both the original load fields and membership against the editor snapshot, rejecting stale editors and all started/paused/completed/cancelled loads. Removing an archived garment from a planned load does not change its archive or care record. Failed saves retain editor input; close and reopen to inspect the latest saved version.

Garment details include optional brand, size, category, purchase price/date and composition provenance. Known percentages may total less than 100%; the remainder is never invented. Duplicate materials, invalid shares and known totals over 100% reject. Different recorded compositions trigger additional load review; composition never grants wash permission or overrides the current label.

Explicit wear-day records are unique per garment/date. Only days recorded by the user count, and they never imply a washing requirement. Cost-per-wear views use saved purchase price and actual recorded repair costs. Unknown purchase prices and zero wears remain unavailable; currencies are never combined or converted. Wear entries can be removed with confirmation.

Repairs support planned, in-progress, completed and cancelled states. Unknown actual costs are separate from free repairs. Completed repairs require an explicit actual cost, and hypothetical replacement costs avoided are displayed only for completed records as estimates. All monetary values use decimal strings/BigDecimal; editing a repair does not duplicate its expense.

The stain assistant remains limited to safety triage; it contains no chemical recipes or validated stain-specific treatments. All mixtures reject. Prior treatments and unknown information require review.

Speech uses an optional device speech activity only after an audio-provider disclosure. Exact English/French navigation commands are supported by routing logic; microphone hardware and recognition availability vary. TTS is optional with an explicit stop control. No voice action edits care records or bypasses safety rules.

## Current limitations

English and French resource files are present. Other required locales, independent safety-translation review, region-specific care standards and Fire hardware tests remain outstanding. No release claims should be based on resource coverage alone.

Recognition licensing, model procurement and accuracy evaluation; reviewed stain treatments; Amazon IAP; full onboarding preferences; household profiles; recurring schedules; laundry expense management; backup/restore; secure documents; PDF reports; all localized store assets and metadata remain release requirements. See `deliverables/reports/RELEASE_READINESS.md` for evidence and blockers.

A separately delivered current 0.5.0 local signing candidate is signed and verified; no artifact is submitted or published. The one-time Premium test SKU and GBP4.99 unpublished draft price are owner-approved; commercial feature scope and release billing remain unvalidated. The permanent application ID is not commercially approved. `com.garmentiva.app` is the development product ID. Tests now target the separate `com.garmentiva.app.qa` application, labelled **Garmentiva QA**, with its own database/photos/preferences and Android UID. `testBuildType` is `qa`; do not change it to test against personal product records. For connected tests, select the intended device explicitly with `$env:ANDROID_SERIAL = 'emulator-5554'` in the current PowerShell process. Connected test installation may remove **QA** records, while the personal application remains separate.

## Amazon submission drafts

The live unpublished Amazon draft remains version 0.4.1, with the previously saved English/French descriptions, sixteen screenshots, icons and privacy/audience answers. No binary was uploaded or submitted. See `store/amazon-console-state.json` and `deliverables/validation/AMAZON_DRAFT_SAVED.md`.

The current 0.5.0 local form and assets are generated under `deliverables/store-assets/amazon`; they are not verified in the console. Historical 0.4.1 assets remain in `deliverables/store-assets/history/v0.4.1-amazon`. The new copy describes optional background reminders and their timing limits. Local generation does not update the live listing; release gates still apply.

## Local signing candidate

`scripts/New-SigningCandidate.ps1` and `scripts/Build-SigningCandidate.ps1` provide explicit optional signing using a new Garmentiva-only candidate key outside the checkout, protected by a restricted Windows folder and a DPAPI-encrypted password. Normal builds remain unsigned. See `docs/SIGNING.md` for commands, custody, recovery limits and the approval/backup requirements before adopting this identity for a store.

The actual APK and public certificate/report are in `deliverables/android/release-candidate`. Real-APK checks reject debug, QA, preview, unsigned, wrong-certificate and tampered packages. Fresh-emulator first-launch evidence is in `deliverables/validation/release-candidate-smoke`. These checks do not make the app submission-ready: recognition/model rights, product/localization/billing completion, provider review, physical Fire verification and export/legal requirements remain outstanding. The current private signing key has not been registered with any store.

## Version 0.5.0 verification

Optional local laundry notifications and English/French permission controls are implemented. Current evidence records 64 JVM tests, 53 Fire cases and 53 Android 36 cases, with supplemental modal/permission/capture checks kept separate. Compose is aligned to 1.8.3; emulator diagnostics and the bounded dependency comparison are documented. `scripts/run_device_validation.py` verifies isolated QA identities and retains actual Android runner statuses.

A signed current local candidate passed seven checks and an owned-AVD upgrade/launch/navigation smoke. It remains provisional and is not uploaded. Source setup, architecture and detailed remaining requirements are in this README and `deliverables/reports/RELEASE_READINESS.md`; current validation is `deliverables/validation/LAUNDRY_NOTIFICATIONS.md`. Model/data rights and independent care-symbol evaluation remain external scanner gates; see `docs/SCANNER_RELEASE_RESEARCH.md`.

## Release validation tooling

The [scanner evaluator](docs/SCANNER_EVALUATION.md) measures supplied, pinned held-out outputs and rejects missing predictions, image/garment leakage and permissive care substitutions. No actual model/corpus is supplied. [Localisation checks](docs/LOCALIZATION_VALIDATION.md) validate Android qualifiers, plural forms and formatter arguments. The [Amazon receipt foundation](docs/AMAZON_BILLING_FOUNDATION.md) is a server-only RVS helper and durable entitlement ledger; it is not integrated into the Android app or deployed. All production blockers remain open.

The commercial scanner [candidate review](docs/COMMERCIAL_SCANNER_CANDIDATES.md) now identifies concrete weights/datasets and records pinned OCR intake. All 15 additional [draft translations](localization/README.md) cover 283 English-entry equivalents each; they are not release languages. The real [Amazon SDK bridge](amazon-iap/README.md) is connected to a QA-only Premium availability/restore screen. Debug, store preview and release APKs exclude the SDK. Purchases and entitlement unlock remain disabled in the app UI pending authenticated receipt verification. The owner-approved Premium test SKU and GBP4.99 draft price are registered but unpublished; actual purchase verification remains incomplete.

The [Fire follow-up evidence](deliverables/validation/release-followup/README.md) records 15 localized draft workflows, four Premium UI cases, and a SUCCESSFUL App Tester purchase/restore with the receipt kept unverified. Production billing and automatic recognition remain disabled.
