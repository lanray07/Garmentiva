# Garmentiva release readiness — BLOCKED

Assessment date: 10 December 2026. Version 0.4.0 adds safe planned-load membership/name/duration editing, fresh transactional editor snapshots, separate tab scroll positions and a keyboard-aware editor. It retains schema 3 and the isolated QA application. It is not the completed master brief. No store submission, production deployment or purchase has been performed.

| Required report item | Status | Evidence / limit |
|---|---|---|
| 1. Implemented features | PASS | Native Compose source; manual label review and confirmation; private image processing; conservative planner; stain safety triage; repair journal; local records; optional speech integration. Only the tested portions described below are verified. |
| 2. Source location | PASS | Project root `D:\App Projects\Garmentiva`; modules `app` and `core`; architecture/setup in README. |
| 3. Debug APK | PASS | `deliverables/android/debug/Garmentiva-debug.apk`; built and debug signature verified. |
| 4. Release artifact | PASS | `deliverables/android/release/Garmentiva-release-unsigned.apk`; build only, unsigned and not submission-ready. |
| 5. Build commands/results | PASS | Core tests, product debug/unsigned release, QA target/test APKs, and debug/QA lint builds passed. Both lint reports: zero errors, 115 warnings. See README commands and retained logs. |
| 6. Automated tests | PASS | 106 distinct cases: 64 freshly executed JVM cases plus 42 Android cases on each of Fire API 28 and AOSP API 36, for 148 successful primary executions with zero final failures/skips. Screenshot reruns are separate. Version 0.2/0.3 primary results are archived under `validation/history`. The initial failing 0.4 run is retained separately. |
| 7. Verified Fire configurations | PASS | Physical Fire HD 10 KFTRWI, Android 9/API 28, arm64-v8a, build PS7331.4463N: all 42 functional cases passed using `com.garmentiva.app.qa`. The personal product package remained at its previous version/UID. No camera, microphone, recognition-accuracy or IAP certification. |
| 8. Scanner implementation | BLOCKED | Capture/import/preprocessing and manual confirmation implemented. Automatic recognition requires licensed, validated weights/data. Native workflow test evidence is separate. |
| 9. Supported recognition classes | BLOCKED | None enabled. Every automatic recognition request returns unsupported and no instructions. |
| 10. Model provenance | BLOCKED | No model bundled; no invented model card or training claims. |
| 11. Per-class accuracy | NOT TESTED | No independent licensed evaluation dataset/model. No accuracy percentages reported. |
| 12. Recognition limitations | PASS | Explicit in app and `recognition/RECOGNITION_VALIDATION.md`. Fixed centre crop; no interactive crop, blur classifier, OCR or symbol detector. |
| 13. Care-symbol licensing | BLOCKED | GINETEX source register exists; no protected symbol artwork reproduced. Regional/legal clearance outstanding. |
| 14. Model/data licensing | BLOCKED | No authorised recognition package acquired. |
| 15. Laundry compatibility | PASS | JVM tests verify restrictive/unknown cases, lowest maximum, strictest cycle and saved-plan settings. Android tests verify start/resume revalidation, archived/unknown exclusion, planned-load editing, stale metadata/membership rejection and rollback after a forced database write failure. Editors read fresh snapshots on opening and revalidate current care/composition on saving. Current load cards suppress outdated settings. This is conservative candidate planning, not an appliance programme recommendation. |
| 16. Chemical safety rules | PASS | Tests reject all proposed product mixtures, including bleach/ammonia and bleach/acid; unknown fabric/care and previous treatments defer. Independent textile review of release content remains outstanding. |
| 17. Stain source coverage | BLOCKED | CDC/UKHSA mixture-safety references checked. No stain-specific treatment library or product recipes validated. |
| 18. Financial calculations | PASS | Decimal arithmetic covers £80−£15=£65 estimate; £60/30=£2.00; (£60+£15)/30=£2.50; zero/unknown inputs; separate currencies; duplicate expenses; precision/value limits. Actual purchase/wear and repair-edit UI journeys pass. Unknown repair costs remain distinct from free repairs, and estimated avoided replacement costs are limited to completed repairs. Energy estimation remains domain-only. |
| 19. Backup/restore | NOT TESTED | Not implemented. Automatic platform backup disabled. Room persistence is not backup/restore. |
| 20. Voice by device/locale | NOT TESTED | Optional delegated English/French exact-command navigation and TTS integration implemented. No real microphone, TTS voice, speech accuracy, accent or Fire-device certification. Touch alternatives provided. |
| 21. Localization | PASS | English/French each have 257/257 current text entries, including plural forms, with valid placeholders. Literal percentage validation text is declared non-formatting. Fifteen other requested languages remain absent. Resource coverage is not semantic review or full release support. Planned-load editing has English/French UI tests; detailed profile/repair UI journeys remain tested in English. |
| 22. Safety translation review | BLOCKED | Independent semantic review has not been obtained, including French restrictive-language wording. |
| 23. Screenshot package | BLOCKED | Current version 0.4 QA Fire captures include the edited load, French editor/keyboard state and earlier functional screens. They are raw test-package captures with synthetic QA records, not approved store compositions. Earlier ANR, initial failure and pre-fix keyboard diagnostics are separate. Zero approved eight-composition store packs per locale. See `validation/SCREENSHOTS.md`. |
| 24. Amazon purchasing | NOT TESTED | Not implemented; no product/SKU/price approved, no entitlements simulated, no purchases taken. |
| 25. AI assistance | NOT TESTED | No generative service, local AI summaries or cloud upload. Deterministic rules are not represented as generative AI. |
| 26. Privacy/security | NOT TESTED | Controls and limitations documented in SECURITY_REPORT.md. No network permission or embedded credentials. Full audit, legal assessment and malicious-input testing remain outstanding. |
| 27. Remaining blockers | BLOCKED | Recognition model/data and applicable rights; reviewed safety content/translations; other intended Fire configurations; approved Amazon billing configuration; final signing/name/market decisions. Remaining implementation is listed below. |
| 28. Submission readiness | BLOCKED | Mandatory master-brief criteria are incomplete. No production-ready or store-approval claim. |

## Remaining implementation

Household profiles; complete garment lifecycle actions and richer maintenance history; manufacturer/fabric reference library; washing-machine profiles; drying workflows; background notifications and recurring schedules; stain-specific reviewed content; laundry expense management; seasonal storage; secure documents; transactional backup/restore; reports/exports; complete onboarding region/currency/temperature preferences; DataStore preferences; complete 17-locale resources, RTL and long-text/accessibility tests; complete original creative package; approved localized store metadata and screenshots; Amazon IAP; final release signing and exact-artifact device validation.

Confirmed manual care revisions, read-only history, stale-edit rejection and the schema 1→2 migration are implemented. Reminders support custom names/durations, pause/resume, a 15-minute extension, cancellation and explicit completion; they do not notify while the app is closed, and this limitation is displayed. No historical record can be selected to bypass current restrictions.

Schema 3 adds optional brand/size/category/purchase date and price, composition with provenance and nullable percentages, unique recorded wear days, and explicit repair states/cost-known flags. Migrations from both earlier schemas preserve care history/repair amounts without inventing purchase prices, wear counts or fibre percentages. Different recorded compositions restrict shared-load candidates. Financial views use recorded wear days and actual spending only; currencies are never converted. QA tests run under a distinct package/UID and cannot access the personal product database.

## Verification limits

Version 0.4 changes planned loads only. Running, paused, completed and cancelled loads remain locked against membership/name/duration editing. Edits never update garment care/history. A stale editor retains unsaved input and requires closing/reopening to review the latest saved load. New editor layouts were tested on the two landscape tablet configurations; narrow phones, large-font/accessibility combinations and very large wardrobes remain unverified. No new voice commands, background notifications, safety recipes, billing or recognition classes were introduced.

Lint warnings include target SDK currency, newer dependency versions, dynamic resource lookups, potential plurals, backup rules, unused resources and Kotlin convenience APIs. They are retained in the report, not silently suppressed. Dependencies are pinned; future upgrades require compatibility tests. A system-level emulator ANR was captured as a diagnostic, not a store screenshot. Failed and successful environment runs must be distinguished in the validation record.
