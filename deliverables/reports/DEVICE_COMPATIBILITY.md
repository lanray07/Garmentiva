# Device and voice report

## PASS — AOSP emulator verification

Emulator `Carmaintro_API36`, Android API 36, x86_64, landscape 1280×800 at 160 dpi, 3072 MB RAM override, two virtual cores, software graphics, Windows Hypervisor Platform. Fourteen instrumented tests passed with zero failures or skips: image import bounds/rotation/cropping/lighting and unreadable input; locale-aware monetary input/display; French rendering and confirmation state; Room records/repairs/load timers across database reopening; transactional load revalidation; unknown/archived garment exclusion; manual confirmation UI; touch navigation.

This validates only the tested AOSP configuration and flows. It does not represent a Fire tablet, prove low-end performance, or validate a recognition model. The initial 1536 MB emulator run displayed a system-process ANR. A new dedicated emulator on C: could not start because of insufficient free space; D: initialization was unsuccessful. The successful suite used the existing emulator with increased RAM after cold boot. No false Fire-compatibility certification is derived from this environment work.

After final palette/status-bar changes, three UI cases were rerun successfully in both 1280×800 tablet layout and 480×960 phone layout at 160 dpi (six successful case executions). Actual English/French screenshots and the direct instrumentation logs are retained under `validation`. Phone emulation verifies responsive layout behavior on the same API 36 image; it is not a separate physical device certification.

## NOT TESTED — Fire hardware and physical capabilities

No Fire hardware, physical camera capture, gallery-provider interaction, microphone, speech service, speech recognition accuracy, spoken voice output, background notifications or Amazon billing was verified. The image tests use generated synthetic bitmap fixtures, not licensed care-symbol test images.

Minimum API is 26. Fire OS 6/API 25 devices are therefore excluded. Fire OS 7/API 28 and Fire OS 8/API 30 are intended compatibility targets requiring physical tests. Amazon references checked 10 December 2026: [Fire OS 7](https://developer.amazon.com/docs/fire-tablets/fire-os-7), [Fire OS 8](https://developer.amazon.com/docs/fire-tablets/fire-os-8), [device identification](https://www.developer.amazon.com/docs/device-specs/ft-identify-tablet-devices). Generic Android distribution and Amazon device availability are separate decisions.

## NOT TESTED — voice certification

Device speech integration opens only after the provider-processing disclosure. Exact routed commands: English `home`, `garments`, `laundry`, `care`, `more`; French `accueil`, `vêtements`, `lessive`, `entretien`, `plus`. These mappings are implemented; speech/accent recognition is not certified. The selected device language is requested from the provider. Unsupported, cancelled or unrecognised results return to touch interaction. TTS checks initialization/language availability and supports stopping speech. No edits, purchases, chemical instructions or care restrictions can be changed by voice.
