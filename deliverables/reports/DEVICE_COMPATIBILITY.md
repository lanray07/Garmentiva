# Device and voice report

## PASS — physical Fire HD 10, version 0.2.0

Amazon Fire HD 10 (KFTRWI), Android 9/API 28, arm64-v8a, build PS7331.4463N. The reported physical display is 1200×1920 at 240 dpi; the tested/captured orientation was landscape at 1920×1200. All 20 instrumented functional cases passed, including schema 1→2 migration, care revision history, stale-edit rejection, pause/resume/extension/cancellation persistence, safety rechecks, image processing, English/French UI and monetary parsing. Five UI cases were also repeated for screenshots; raw captures and logs are retained. These are synthetic QA records.

This is evidence for the tested workflows on this configuration, not complete Fire certification. Camera capture through the device camera app, microphone speech input, audible TTS, background notifications, Amazon purchasing, physical garment recognition and independent recognition accuracy remain NOT TESTED or BLOCKED as applicable. The app was absent before this verification, so no pre-existing Garmentiva household records were used.

## PASS — AOSP emulator verification

Emulator `Carmaintro_API36`, Android API 36, x86_64, landscape 1280×800 at 160 dpi, 3072 MB RAM override, two virtual cores, software graphics, Windows Hypervisor Platform. Version 0.2.0: all 20 instrumented cases passed with zero failures or skips, covering the same functional suite as the Fire device, including migration, revision history and timer transitions. An initial load-control test assumed the target card was already composed; the harness now scrolls to its specific lazy-list item. The unsuccessful run is retained separately.

This validates only the tested AOSP configuration and flows. It does not represent a Fire tablet, prove low-end performance, or validate a recognition model. The initial 1536 MB emulator run displayed a system-process ANR. A new dedicated emulator on C: could not start because of insufficient free space; D: initialization was unsuccessful. The successful suite used the existing emulator with increased RAM after cold boot. No false Fire-compatibility certification is derived from this environment work.

Earlier version 0.1.0 palette/status-bar verification reran three UI cases in both 1280×800 tablet layout and 480×960 phone layout at 160 dpi (six successful case executions). Those English/French screenshots/logs are retained as historical evidence. Phone emulation is not a physical device certification; the new version 0.2.0 controls were tested in the tablet configurations above.

## NOT TESTED — additional physical capabilities

Physical camera capture, gallery-provider interaction, microphone, speech recognition accuracy, spoken voice output, background notifications and Amazon billing were not verified. The image tests use generated synthetic bitmap fixtures, not licensed care-symbol test images. Other Fire models and OS versions remain untested.

Minimum API is 26. Fire OS 6/API 25 devices are therefore excluded. Fire OS 7/API 28 and Fire OS 8/API 30 are intended compatibility targets requiring physical tests. Amazon references checked 10 December 2026: [Fire OS 7](https://developer.amazon.com/docs/fire-tablets/fire-os-7), [Fire OS 8](https://developer.amazon.com/docs/fire-tablets/fire-os-8), [device identification](https://www.developer.amazon.com/docs/device-specs/ft-identify-tablet-devices). Generic Android distribution and Amazon device availability are separate decisions.

## NOT TESTED — voice certification

Device speech integration opens only after the provider-processing disclosure. Exact routed commands: English `home`, `garments`, `laundry`, `care`, `more`; French `accueil`, `vêtements`, `lessive`, `entretien`, `plus`. These mappings are implemented; speech/accent recognition is not certified. The selected device language is requested from the provider. Unsupported, cancelled or unrecognised results return to touch interaction. TTS checks initialization/language availability and supports stopping speech. No edits, purchases, chemical instructions or care restrictions can be changed by voice.
