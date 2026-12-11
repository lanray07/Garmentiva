# Device and voice report

## PASS — local signed-candidate first launch, 11 December 2026

The exact non-debuggable signed 0.4.1 candidate was installed only after the named disposable `GarmentivaRelease_API36` emulator was verified and no installed/retained product package was found. API 36 x86_64, landscape 1280×800 at 160 dpi: launch returned Status ok, onboarding completed and the empty product home showed zero active garments. The screenshots, XML, launch result and matching APK/certificate hashes are retained under `validation/release-candidate-smoke`. This is limited first-launch evidence, not full critical-journey, voice/camera/IAP/recognition or physical Fire acceptance. The test emulator was stopped afterward; the Fire's personal product remained version 0.2.0/code 2/UID 10826.


## PASS — isolated QA, version 0.4.1

All 43 Android cases passed on the physical Fire HD 10 KFTRWI/API 28 and AOSP API 36 tablet emulator, including English/French public support controls and preserved QA identity. Fresh JVM execution passed 64 cases: 107 distinct cases and 150 successful primary executions with no failures/errors/skips. Debug, unsigned release, QA and preview builds passed; debug/QA/preview lint each has zero errors and 116 warnings.

Two additional native preview capture cases passed on the Fire. Sixteen 1920×1200 screenshots in English/French and transparent original icons were exported from the isolated `.preview` package with fictional records. Source APK hash and native metadata accompany them. Preview-only presentation hides unrelated system bars; ordinary product/QA behavior is unchanged. No screenshot or functional result certifies recognition, billing, physical voice/camera behavior, accessibility combinations or other devices. The personal product package was checked only for version/UID preservation; no personal database was accessed.


## PASS — historical isolated QA, version 0.4.0

All 42 Android cases passed on the same physical Fire HD 10/API 28 and AOSP API 36 tablet configurations described below. Eight new persistence/safety cases exercise planned-load replacement, current care/composition checks, stale metadata/member snapshots, locked reminder states, input limits and forced write-failure rollback. Four new UI journeys exercise save/cancel, archived-member removal, stale-editor recovery and French editing. The fresh 64-case JVM suite passed: 106 distinct cases and 148 primary successful executions, zero failures/skips. Screenshot reruns are reported separately in `validation/SCREENSHOTS.md`.

Version 0.4 retains schema 3. The Fire product package remains version 0.2.0 with its original UID; only the separate QA package was installed for these tests. The 0.4 product debug APK is delivered separately. New editor phone layouts, large fonts, assistive technology and other Fire models have not been certified. Background notification, microphone, camera, model accuracy and purchasing limitations remain unchanged.

## PASS — historical isolated QA, version 0.3.0

All 30 Android cases passed in `com.garmentiva.app.qa` on both the physical KFTRWI Fire HD 10 (Android 9/API 28, arm64-v8a, build PS7331.4463N) and the AOSP API 36 x86_64 emulator. They include schema 1→3 and 2→3 upgrades, composition validation, purchase/wear persistence, duplicate wear-day handling, repair-state/cost editing, cost-per-wear UI and the earlier safety/timer journeys. The 64-case JVM suite also passed: 94 unique cases, 124 successful suite executions. Eight UI cases were repeated for the current QA screenshots.

The QA APK has a distinct application ID, launcher label and Android UID; instrumentation explicitly targets that package. The Fire's personal `com.garmentiva.app` package remained installed at version 0.2.0 with the same UID before and after testing. Personal database contents were not read or modified by the test harness. The 0.3.0 product debug APK is delivered separately; it has not been installed over that personal build.

Physical captures use the same landscape 1920×1200 Fire display configuration, 240 dpi. Current screenshots are in `validation/screenshots/v03-qa-fire`; previous results/captures below are historical. See `docs/QA_ISOLATION.md` for future test commands. Product release signing, other Fire models, camera/microphone capabilities and store purchasing remain outside this verification.

## PASS — historical physical Fire HD 10, version 0.2.0

Amazon Fire HD 10 (KFTRWI), Android 9/API 28, arm64-v8a, build PS7331.4463N. The reported physical display is 1200×1920 at 240 dpi; the tested/captured orientation was landscape at 1920×1200. All 20 instrumented functional cases passed, including schema 1→2 migration, care revision history, stale-edit rejection, pause/resume/extension/cancellation persistence, safety rechecks, image processing, English/French UI and monetary parsing. Five UI cases were also repeated for screenshots; raw captures and logs are retained. These are synthetic QA records.

This is evidence for the tested workflows on this configuration, not complete Fire certification. Camera capture through the device camera app, microphone speech input, audible TTS, background notifications, Amazon purchasing, physical garment recognition and independent recognition accuracy remain NOT TESTED or BLOCKED as applicable. The app was absent before this verification, so no pre-existing Garmentiva household records were used.

## PASS — historical AOSP emulator verification

Emulator `Carmaintro_API36`, Android API 36, x86_64, landscape 1280×800 at 160 dpi, 3072 MB RAM override, two virtual cores, software graphics, Windows Hypervisor Platform. Version 0.2.0: all 20 instrumented cases passed with zero failures or skips, covering the same functional suite as the Fire device, including migration, revision history and timer transitions. An initial load-control test assumed the target card was already composed; the harness now scrolls to its specific lazy-list item. The unsuccessful run is retained separately.

This validates only the tested AOSP configuration and flows. It does not represent a Fire tablet, prove low-end performance, or validate a recognition model. The initial 1536 MB emulator run displayed a system-process ANR. A new dedicated emulator on C: could not start because of insufficient free space; D: initialization was unsuccessful. The successful suite used the existing emulator with increased RAM after cold boot. No false Fire-compatibility certification is derived from this environment work.

Earlier version 0.1.0 palette/status-bar verification reran three UI cases in both 1280×800 tablet layout and 480×960 phone layout at 160 dpi (six successful case executions). Those English/French screenshots/logs are retained as historical evidence. Phone emulation is not a physical device certification; the new version 0.2.0 controls were tested in the tablet configurations above.

## NOT TESTED — additional physical capabilities

Physical camera capture, gallery-provider interaction, microphone, speech recognition accuracy, spoken voice output, background notifications and Amazon billing were not verified. The image tests use generated synthetic bitmap fixtures, not licensed care-symbol test images. Other Fire models and OS versions remain untested.

Minimum API is 26. Fire OS 6/API 25 devices are therefore excluded. Fire OS 7/API 28 and Fire OS 8/API 30 are intended compatibility targets requiring physical tests. Amazon references checked 10 December 2026: [Fire OS 7](https://developer.amazon.com/docs/fire-tablets/fire-os-7), [Fire OS 8](https://developer.amazon.com/docs/fire-tablets/fire-os-8), [device identification](https://www.developer.amazon.com/docs/device-specs/ft-identify-tablet-devices). Generic Android distribution and Amazon device availability are separate decisions.

## NOT TESTED — voice certification

Device speech integration opens only after the provider-processing disclosure. Exact routed commands: English `home`, `garments`, `laundry`, `care`, `more`; French `accueil`, `vêtements`, `lessive`, `entretien`, `plus`. These mappings are implemented; speech/accent recognition is not certified. The selected device language is requested from the provider. Unsupported, cancelled or unrecognised results return to touch interaction. TTS checks initialization/language availability and supports stopping speech. No edits, purchases, chemical instructions or care restrictions can be changed by voice.

## Version 0.5.0 current checks

The retained Compose 1.8.3 build passed 53 QA cases on the physical Fire HD 10/API 28 and 53 on the owned AOSP Android 36 AVD. Real local alarm delivery and optional notification controls are included. Android 36 system animations were disabled for instrumentation and restored afterward; Fire retained normal animations. Eleven modal cases and a real permission-denial check passed separately. Other physical Fire configurations, long Doze/reboot notification behaviour, actual voice/camera and billing remain unverified. Exact-device evidence is in validation/LAUNDRY_NOTIFICATIONS.md.
