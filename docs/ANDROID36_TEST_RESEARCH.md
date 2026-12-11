# Android 16 modal-input test investigation

Checked 11 December 2026. No root cause or dependency fix for Garmentiva's intermittent silent modal taps was established by this bounded primary-source review. No app/test code, dependencies, emulator configuration or device data was changed for this research.

The active validation supplied this context: Compose BOM `2025.04.01`, Activity Compose `1.10.1`, compile/target API 35; physical Fire API 28 passes 53 cases. The owned API 36 AVD intermittently misses physical modal open/save/selector taps. One SystemUI ANR was observed; later health checks were clear. Its fingerprint is `Android/sdk_phone64_x86_64/emu64x:16/BE2A.250530.026.D1/13818094:userdebug/test-keys`, preview SDK 0, default x86_64 image revision 2/extension 17. Previous and current AVD resource/profile differences are confounders, not a demonstrated explanation.

## Relevant upstream evidence

| Evidence | Established scope | What it does not establish |
|---|---|---|
| AndroidX commit `3f8e32d`, 5 March 2025, bug 399055247 | Upstream changed its Dialog/Popup tests because they did not wait long enough for dismissal on `cuttlefish_main_next`. The affected files are upstream tests. [Commit](https://android.googlesource.com/platform/frameworks/support/+/3f8e32df031c2ded5d99b65eadee1132eea5e8df) | A production Compose input fix, a known failing Garmentiva window, or proof that a dependency upgrade resolves this case. |
| Android 16 preview release notes | Simulated ADB/accessibility touch failures are documented among historical Developer Preview/Beta known issues. [Preview notes](https://developer.android.com/about/versions/16/release-notes) | Applicability to the installed `BE2A.250530.026.D1` image or a verified fixed stable image revision. API 36 alone is insufficient to match those reports. |
| Compose UI 1.8.2, released 20 May 2025 | Fixes an NPE when a dialog is removed during an active event stream. 1.8.3, released 18 June, includes focus-rectangle/IME NEXT fixes. [Release notes](https://developer.android.com/jetpack/androidx/releases/compose-ui#1.8.2) | A documented fix for silent taps without that exception or focus symptom. |
| Compose UI 1.10.1, released 14 January 2026 | Release notes describe a `PopupPositionProvider` absolute-versus-relative coordinate fix. [Release notes](https://developer.android.com/jetpack/androidx/releases/compose-ui#1.10.1) | An Android 16 `Dialog`/`performClick` fix or compatibility with the present build stack. A popup placement bug is not automatically the same failure. |
| AndroidX popup-coordinate source change | The commit explains distinct screen-origin handling for nested popups and popups parented to activities/dialogs. [Source commit](https://android.googlesource.com/platform/frameworks/support/+/762d56329fc96cc786cbdb0f7870672fe82c258f) | That Garmentiva's dialogs use the affected popup path, or which stable release should be adopted for this case. |

Activity 1.10.1's published fix concerns resolving view-tree owners through disjoint parents. Activity 1.11.0 moves compilation to API 36; the reviewed notes do not identify a matching silent-modal-tap fix. Upgrading Activity is therefore not an evidence-backed remedy here. [Activity notes](https://developer.android.com/jetpack/androidx/releases/activity#1.10.1)

## Supported diagnostic steps

Google's Espresso setup guidance recommends disabling window, transition and animator-duration animations to reduce test flakiness. A controlled experiment on the owned AVD is justified: record original values, change only animation settings, run the same failing native-touch cases repeatedly, then restore the exact originals, including an absent/default value. A pass would establish sensitivity to that test environment; it would not by itself prove a product fix. [Official setup guidance](https://developer.android.com/training/testing/espresso/setup#set-up-test-environment)

Compose actions/assertions synchronize with Compose, while external work can require explicit condition-based waiting. Check modal attachment, focus and stable displayed bounds before injection, and wait for actual dismissal/state changes afterward. Prefer those observable conditions to arbitrary sleeps. [Compose synchronization guidance](https://developer.android.com/develop/ui/compose/testing/synchronization)

Capture the selected semantics node, visible bounds, dialog/window origin, keyboard/inset state, window focus and native screenshot at a missed tap. Compare a physical tap with a semantics `OnClick` only as a diagnostic: semantic success can help separate event delivery from business callbacks, but bypasses real hit testing and must not replace native-touch release acceptance. Keep ANR/input-dispatch diagnostics separate from ordinary business-state assertions. Do not label a missed callback as a database defect without evidence.

## Version experiment boundaries

Official Google Maven POM metadata was read in memory, without installing dependencies: [BOM 2025.04.01](https://dl.google.com/dl/android/maven2/androidx/compose/compose-bom/2025.04.01/compose-bom-2025.04.01.pom) maps UI, UI Test, UI Test JUnit4, Foundation and Runtime to **1.8.0**; [BOM 2025.06.01](https://dl.google.com/dl/android/maven2/androidx/compose/compose-bom/2025.06.01/compose-bom-2025.06.01.pom) maps those libraries to **1.8.3**. The latter is a small-line comparison candidate if environment/synchronization checks do not resolve the failure, not an established fix. Its build compatibility and full Fire/API 36 regressions still require testing. Do not override only one Compose library or adopt a much newer release without checking its AAR metadata, compile SDK, Kotlin/AGP and aligned library requirements.

If resource configuration is tested, change CPU count, RAM and device profile one at a time while retaining image revision, APK/test hashes and layout. The earlier 4-core/1536 MB profile and current 2-core/3072 MB setup do not isolate a single cause. Do not wipe unrelated AVDs or reinterpret an earlier 43-case pass as evidence for the present artifact.
