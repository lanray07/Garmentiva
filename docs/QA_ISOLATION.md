# Isolated Android QA

The product debug/release package remains `com.garmentiva.app`. The `qa` build type uses `com.garmentiva.app.qa`, the launcher label **Garmentiva QA**, and debug signing. Instrumentation targets `.qa` only through the default `testBuildType` of `qa`. The app uses context-derived private paths and FileProvider authorities, so photos, Room data and preferences are separate.

Use `assembleQa`, `assembleQaAndroidTest`, and `connectedQaAndroidTest`. Always set `ANDROID_SERIAL` to the intended device when multiple devices are attached. Verify the instrumentation manifest's target package before introducing changes to this configuration. Product APKs can be built separately through `assembleDebug` and `assembleRelease`; the release artifact is unsigned.

Connected test cleanup may uninstall or clear the QA package. It must not target the personal app. Instrumentation asserts the QA application ID and checks distinct Android UIDs when the personal package is visible. The connected Fire's product version/UID is checked separately before and after test runs. No personal database is read or copied as part of that check.

Tests use synthetic, clearly labelled QA records. Screenshots from this package are development evidence, not final store artwork. Do not publish or monetize the QA application. For final signed-product verification, use a dedicated test device/account with an approved data-preservation plan.

The optional `-PstoreCapture=true` property selects `storePreview` instrumentation instead. This is only for the explicit screenshot class and never for ordinary regression testing. Preview fixtures assert the exact `.preview` package before database deletion. The preview launcher says Garmentiva Preview; its product screen title matches the actual product. Only preview builds hide system bars during capture. See `STORE_CAPTURE.md`.

## Reproducible 0.5.0 device runner

`scripts/run_device_validation.py --serial <explicit-device> --reset-qa --name current-qa --expected-tests 64` validates both APK identities and the instrumentation target before installation. The historical primary suite had 53 cases; the current default adds four existing Premium cases and seven isolated sign-in/Keystore cases. Historical results are not overwritten or recounted. Optional translation/sandbox filters still need their own explicit expected count. Reset is optional and only ever names `com.garmentiva.app.qa`; it cannot clear product records. Owned emulator execution additionally checks the AVD identity and rejects visible ANR dialogs before/after the run. The raw AndroidJUnitRunner status stream is retained. Its terminal test statuses are mechanically translated to JSON/JUnit without inventing per-case timings. Nonzero statuses, skips, duplicate/missing cases and an absent final OK prevent a complete result. Physical-device emulator-health fields are not a separate OS certification.

Device data is separate for each serial. These runs can execute on Fire and the owned AVD in parallel after APK assembly, without concurrent Gradle builds. Android 36 evidence records the exact system-image fingerprint and system animation settings; use the documented instrumentation environment and preserve/restore fixture settings. Native QA screenshots can be collected before removing the runner. Store captures use only the separate preview application and explicit capture class.

QA-only AppAuth and INTERNET permission support the free Amazon tester flow. Both
public host/client properties are empty by default, so sign-in is disabled. EN/FR sign-in copy is
packaged normally; the other 15 machine drafts join the existing draft resources
only with `-PtranslationPreview=true`. The sign-in test source set is excluded from
store-preview instrumentation. No AppAuth dependency, sign-in panel or network
permission is added to debug/release/store-preview. See `FREE_AUTHENTICATION.md`.
