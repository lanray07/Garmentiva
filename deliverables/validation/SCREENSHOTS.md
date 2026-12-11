# PASS — development screenshot evidence

Actual screen captures from the running app after final palette and status-bar fixes:

- English tablet home: `screenshots/en-tablet-home.png`
- French tablet home: `screenshots/fr-tablet-home.png`
- French tablet manual label review: `screenshots/fr-tablet-label-review.png`
- English phone home: `screenshots/en-phone-home.png`
- French phone home: `screenshots/fr-phone-home.png`
- French phone manual label review: `screenshots/fr-phone-label-review.png`

Screenshots were visually inspected for translated text and controls. Instrumented English manual-entry/touch-navigation and French rendering tests passed in both layouts. Synthetic QA garment records are used. The earlier `system-anr-diagnostic.png` records an emulator-system failure and is not a product/store asset.

Version 0.2.0 physical Fire HD 10 captures are in `screenshots/fire-hd10`: English confirmed-care history, cancelled laundry load and home; French home and manual label review. The original phone/tablet captures above are the earlier version 0.1.0 evidence. Fire UI cases are rerun with a window-idle wait to avoid capturing dialog-dismissal transitions. These remain QA evidence rather than release artwork.

Version 0.3.0 captures are in `screenshots/v03-qa-fire` and display the isolated **Garmentiva QA** build. Seven images cover garment cost-per-recorded-wear metrics, a completed repair and estimated replacement cost avoided, confirmed-label history, cancelled loads, English/French home and French manual label review. Eight UI cases passed in the screenshot run. New composition/profile/repair resources have English/French key coverage, but the new detailed feature journeys were tested in English; independent safety/translation review remains outstanding.

Version 0.4.0 captures are in `screenshots/v04-qa-fire`, using synthetic records in **Garmentiva QA** on the physical Fire. Ten images include the edited English load with recalculated settings/duration, the French editor with the numeric keyboard open and after Done, and the seven earlier functional screens rendered by this version. Twelve UI cases are rerun for capture, separately from the primary suite counts. English/French load editor text and visible controls were inspected; the test also checks that the editor regains its initial height after the keyboard closes. The pre-fix French keyboard image in `history/v0.4-development` is a diagnostic, not current delivery artwork. Independent translation review and new editor phone/accessibility configurations remain outstanding.

# BLOCKED — store screenshot delivery

These are raw development screenshots, not approved Amazon store compositions. No approved eight-composition package per locale, independent translation approval, complete functionality claim or full store dimension review exists. Do not publish these as final store assets.

## Current 0.4.1 Amazon draft assets

Sixteen actual native Fire screenshots (eight each in English and French) and two original icon PNGs are delivered in `../store-assets/amazon`. The local editable form and ZIP are ready for review; nothing has been uploaded. This supersedes the earlier absence of a draft screenshot package, while independent translation/owner approval and remaining product release gates still block final submission. See `SUBMISSION_PREPARATION.md` for exact capture evidence and limitations. Earlier QA images above remain historical validation evidence.

## Local signed-candidate smoke evidence — 11 December 2026

`release-candidate-smoke/01-onboarding.png` and `02-home.png` are untouched native screenshots from the actual signed non-debuggable APK on the dedicated AOSP API 36 emulator. The script verified the expected AVD and absence of any installed or retained product package before installation. It completed onboarding and checked the empty home state. The XML, launch output and matching APK/certificate hashes accompany the images. Both images were visually inspected. They are limited launch-validation evidence, not new Amazon store assets or physical Fire certification. The exact older preview APK used for the existing store captures is retained locally under `deliverables/android/store-preview/capture-source`, matching the native capture provenance hash.

## Current 0.5.0 native package

The retained Compose 1.8.3 preview produced two passing capture cases (40.168 seconds), sixteen untouched 1920x1200 English/French PNGs and two original icon sizes. Both provenance files pin the actual current preview APK; its exact local binary is retained under android/store-preview/capture-source. Current captures were reviewed in contact sheets with selected full-size screens, including English/French notification settings. The older 0.4.1 package remains archived and is the last remotely verified Amazon set. Current local assets do not establish a new console save.

The current signed non-debuggable 0.5.0 candidate also passed bounded same-certificate update/launch/navigation checks on the owned AVD. Its native home/settings images are in release-candidate-upgrade/0.5.0; they are smoke evidence rather than marketing assets. The older System UI ANR image is explicitly diagnostic. No QA/preview or unsigned APK is suitable for submission.
