# Garmentiva release readiness — BLOCKED

Assessment date: 10 December 2026. Version 0.2.0 adds confirmed-care history, migration safety and configurable laundry reminder controls. It is not the completed master brief. No store submission, production deployment or purchase has been performed.

| Required report item | Status | Evidence / limit |
|---|---|---|
| 1. Implemented features | PASS | Native Compose source; manual label review and confirmation; private image processing; conservative planner; stain safety triage; repair journal; local records; optional speech integration. Only the tested portions described below are verified. |
| 2. Source location | PASS | Project root `D:\App Projects\Garmentiva`; modules `app` and `core`; architecture/setup in README. |
| 3. Debug APK | PASS | `deliverables/android/debug/Garmentiva-debug.apk`; built and debug signature verified. |
| 4. Release artifact | PASS | `deliverables/android/release/Garmentiva-release-unsigned.apk`; build only, unsigned and not submission-ready. |
| 5. Build commands/results | PASS | `gradlew :core:test :app:assembleDebug :app:assembleRelease :app:lintDebug`; retained build log. Lint: zero errors, 71 warnings. |
| 6. Automated tests | PASS | 75 distinct cases: 55 JVM plus 20 Android cases executed on both Fire API 28 and AOSP API 36, for 95 successful suite executions with zero final failures/skips. Screenshot reruns are logged separately. Initial selector/scroll-assumption failures are retained as diagnostics, distinct from passing final runs. |
| 7. Verified Fire configurations | PASS | Physical Fire HD 10 KFTRWI, Android 9/API 28, arm64-v8a, build PS7331.4463N: all 20 functional test cases passed. Scope is limited to the tested flows; no camera, microphone, recognition accuracy or IAP certification. |
| 8. Scanner implementation | BLOCKED | Capture/import/preprocessing and manual confirmation implemented. Automatic recognition requires licensed, validated weights/data. Native workflow test evidence is separate. |
| 9. Supported recognition classes | BLOCKED | None enabled. Every automatic recognition request returns unsupported and no instructions. |
| 10. Model provenance | BLOCKED | No model bundled; no invented model card or training claims. |
| 11. Per-class accuracy | NOT TESTED | No independent licensed evaluation dataset/model. No accuracy percentages reported. |
| 12. Recognition limitations | PASS | Explicit in app and `recognition/RECOGNITION_VALIDATION.md`. Fixed centre crop; no interactive crop, blur classifier, OCR or symbol detector. |
| 13. Care-symbol licensing | BLOCKED | GINETEX source register exists; no protected symbol artwork reproduced. Regional/legal clearance outstanding. |
| 14. Model/data licensing | BLOCKED | No authorised recognition package acquired. |
| 15. Laundry compatibility | PASS | JVM tests verify restrictive/unknown cases, lowest maximum, strictest cycle and saved-plan settings. Android tests verify start/resume revalidation, archived/unknown exclusion, and stale edits. Current load cards suppress outdated settings. This is conservative candidate planning, not an appliance programme recommendation. |
| 16. Chemical safety rules | PASS | Tests reject all proposed product mixtures, including bleach/ammonia and bleach/acid; unknown fabric/care and previous treatments defer. Independent textile review of release content remains outstanding. |
| 17. Stain source coverage | BLOCKED | CDC/UKHSA mixture-safety references checked. No stain-specific treatment library or product recipes validated. |
| 18. Financial calculations | PASS | JVM tests cover £80−£15=£65 estimate, purchase/total cost per wear, zero wears, energy estimate, duplicate IDs, currency separation, precision and value limits. Some calculators are domain-only and have no UI yet. |
| 19. Backup/restore | NOT TESTED | Not implemented. Automatic platform backup disabled. Room persistence is not backup/restore. |
| 20. Voice by device/locale | NOT TESTED | Optional delegated English/French exact-command navigation and TTS integration implemented. No real microphone, TTS voice, speech accuracy, accent or Fire-device certification. Touch alternatives provided. |
| 21. Localization | PASS | English/French each have 167/167 current text entries, including plural forms, with valid placeholders. Fifteen other requested languages are absent; see machine-generated coverage. Resource coverage is not full release support. |
| 22. Safety translation review | BLOCKED | Independent semantic review has not been obtained, including French restrictive-language wording. |
| 23. Screenshot package | BLOCKED | Prior phone/tablet QA captures plus five actual physical Fire QA captures (English history, cancelled load and home; French home/manual-review) under `validation/screenshots`. One earlier system-ANR diagnostic is labelled separately. Zero approved eight-composition store packs per locale. |
| 24. Amazon purchasing | NOT TESTED | Not implemented; no product/SKU/price approved, no entitlements simulated, no purchases taken. |
| 25. AI assistance | NOT TESTED | No generative service, local AI summaries or cloud upload. Deterministic rules are not represented as generative AI. |
| 26. Privacy/security | NOT TESTED | Controls and limitations documented in SECURITY_REPORT.md. No network permission or embedded credentials. Full audit, legal assessment and malicious-input testing remain outstanding. |
| 27. Remaining blockers | BLOCKED | Recognition model/data and applicable rights; reviewed safety content/translations; Fire hardware; approved Amazon billing configuration; final signing/name/market decisions. Remaining implementation is listed below. |
| 28. Submission readiness | BLOCKED | Mandatory master-brief criteria are incomplete. No production-ready or store-approval claim. |

## Remaining implementation

Household profiles; complete garment lifecycle and composition percentages; manufacturer/fabric reference library; washing-machine profiles; load editing and drying workflows; background notifications and recurring schedules; stain-specific reviewed content; repair queue and richer maintenance records; wear tracking and cost-per-wear UI; laundry and clothing expense management; seasonal storage; secure documents; transactional backup/restore; reports/exports; complete onboarding region/currency/temperature preferences; DataStore preferences; complete 17-locale resources, RTL and long-text/accessibility tests; complete original creative package; approved localized store metadata and screenshots; Amazon IAP; final release signing and exact-artifact device validation.

Confirmed manual care revisions, read-only history, stale-edit rejection and the schema 1→2 migration are implemented. Reminders support custom names/durations, pause/resume, a 15-minute extension, cancellation and explicit completion; they do not notify while the app is closed, and this limitation is displayed. No historical record can be selected to bypass current restrictions.

## Verification limits

Lint warnings include target SDK currency, newer dependency versions, dynamic resource lookups, potential plurals, backup rules, unused resources and Kotlin convenience APIs. They are retained in the report, not silently suppressed. Dependencies are pinned; future upgrades require compatibility tests. A system-level emulator ANR was captured as a diagnostic, not a store screenshot. Failed and successful environment runs must be distinguished in the validation record.
