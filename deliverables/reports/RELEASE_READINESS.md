# Garmentiva release readiness — BLOCKED

Assessment date: 10 December 2026. This is the first native Android development milestone, not the completed master brief. No store submission, production deployment or purchase has been performed.

| Required report item | Status | Evidence / limit |
|---|---|---|
| 1. Implemented features | PASS | Native Compose source; manual label review and confirmation; private image processing; conservative planner; stain safety triage; repair journal; local records; optional speech integration. Only the tested portions described below are verified. |
| 2. Source location | PASS | Project root `D:\App Projects\Garmentiva`; modules `app` and `core`; architecture/setup in README. |
| 3. Debug APK | PASS | `deliverables/android/debug/Garmentiva-debug.apk`; built and debug signature verified. |
| 4. Release artifact | PASS | `deliverables/android/release/Garmentiva-release-unsigned.apk`; build only, unsigned and not submission-ready. |
| 5. Build commands/results | PASS | `gradlew :core:test :app:assembleDebug :app:assembleRelease :app:lintDebug`; retained build log. Lint: zero errors, 65 warnings. |
| 6. Automated tests | PASS | 42 JVM tests plus 14 Android instrumentation tests: 56 total, zero failures or skips. Detailed XML and logs retained in `validation/test-results` and `android/build-logs`. |
| 7. Verified Fire configurations | NOT TESTED | No physical Fire device connected. AOSP emulation cannot certify Fire OS, camera, speech or Amazon IAP behavior. |
| 8. Scanner implementation | BLOCKED | Capture/import/preprocessing and manual confirmation implemented. Automatic recognition requires licensed, validated weights/data. Native workflow test evidence is separate. |
| 9. Supported recognition classes | BLOCKED | None enabled. Every automatic recognition request returns unsupported and no instructions. |
| 10. Model provenance | BLOCKED | No model bundled; no invented model card or training claims. |
| 11. Per-class accuracy | NOT TESTED | No independent licensed evaluation dataset/model. No accuracy percentages reported. |
| 12. Recognition limitations | PASS | Explicit in app and `recognition/RECOGNITION_VALIDATION.md`. Fixed centre crop; no interactive crop, blur classifier, OCR or symbol detector. |
| 13. Care-symbol licensing | BLOCKED | GINETEX source register exists; no protected symbol artwork reproduced. Regional/legal clearance outstanding. |
| 14. Model/data licensing | BLOCKED | No authorised recognition package acquired. |
| 15. Laundry compatibility | PASS | JVM tests verify restrictive and unknown cases, lowest maximum, strictest cycle and separation. Android tests verify persisted-load revalidation, archived-garment rejection and unknown-care blocking. This is conservative candidate planning, not an appliance programme recommendation. |
| 16. Chemical safety rules | PASS | Tests reject all proposed product mixtures, including bleach/ammonia and bleach/acid; unknown fabric/care and previous treatments defer. Independent textile review of release content remains outstanding. |
| 17. Stain source coverage | BLOCKED | CDC/UKHSA mixture-safety references checked. No stain-specific treatment library or product recipes validated. |
| 18. Financial calculations | PASS | JVM tests cover £80−£15=£65 estimate, purchase/total cost per wear, zero wears, energy estimate, duplicate IDs, currency separation, precision and value limits. Some calculators are domain-only and have no UI yet. |
| 19. Backup/restore | NOT TESTED | Not implemented. Automatic platform backup disabled. Room persistence is not backup/restore. |
| 20. Voice by device/locale | NOT TESTED | Optional delegated English/French exact-command navigation and TTS integration implemented. No real microphone, TTS voice, speech accuracy, accent or Fire-device certification. Touch alternatives provided. |
| 21. Localization | PASS | English/French each have 140/140 current string keys and valid placeholders. 15 other requested languages absent; see machine-generated coverage report. Resource coverage is not full release support. |
| 22. Safety translation review | BLOCKED | Independent semantic review has not been obtained, including French restrictive-language wording. |
| 23. Screenshot package | BLOCKED | Six actual QA screenshots: English home and French home/manual-review in tablet and phone layouts, under `validation/screenshots`. One earlier system-ANR diagnostic is labelled separately. Zero approved eight-composition store packs per locale. |
| 24. Amazon purchasing | NOT TESTED | Not implemented; no product/SKU/price approved, no entitlements simulated, no purchases taken. |
| 25. AI assistance | NOT TESTED | No generative service, local AI summaries or cloud upload. Deterministic rules are not represented as generative AI. |
| 26. Privacy/security | NOT TESTED | Controls and limitations documented in SECURITY_REPORT.md. No network permission or embedded credentials. Full audit, legal assessment and malicious-input testing remain outstanding. |
| 27. Remaining blockers | BLOCKED | Recognition model/data and applicable rights; reviewed safety content/translations; Fire hardware; approved Amazon billing configuration; final signing/name/market decisions. Remaining implementation is listed below. |
| 28. Submission readiness | BLOCKED | Mandatory master-brief criteria are incomplete. No production-ready or store-approval claim. |

## Remaining implementation

Household profiles; complete garment lifecycle and composition percentages; full care history/audit; manufacturer/fabric reference library; washing-machine profiles; load editing and drying workflows; configurable timer pause/resume/cancel/extend UI and notifications; recurring schedules; stain-specific reviewed content; repair queue and richer maintenance records; wear tracking and cost-per-wear UI; laundry and clothing expense management; seasonal storage; secure documents; transactional backup/restore; reports/exports; complete onboarding region/currency/temperature preferences; DataStore preferences; complete 17-locale resources, RTL and long-text/accessibility tests; complete original creative package; approved localized store metadata and screenshots; Amazon IAP; final release signing and exact-artifact device validation.

## Verification limits

Lint warnings include target SDK currency, newer dependency versions, dynamic resource lookups, potential plurals, backup rules, unused resources and Kotlin convenience APIs. They are retained in the report, not silently suppressed. Dependencies are pinned; future upgrades require compatibility tests. A system-level emulator ANR was captured as a diagnostic, not a store screenshot. Failed and successful environment runs must be distinguished in the validation record.
