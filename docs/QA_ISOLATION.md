# Isolated Android QA

The product debug/release package remains `com.garmentiva.app`. The `qa` build type uses `com.garmentiva.app.qa`, the launcher label **Garmentiva QA**, and debug signing. Instrumentation targets `.qa` only through the default `testBuildType` of `qa`. The app uses context-derived private paths and FileProvider authorities, so photos, Room data and preferences are separate.

Use `assembleQa`, `assembleQaAndroidTest`, and `connectedQaAndroidTest`. Always set `ANDROID_SERIAL` to the intended device when multiple devices are attached. Verify the instrumentation manifest's target package before introducing changes to this configuration. Product APKs can be built separately through `assembleDebug` and `assembleRelease`; the release artifact is unsigned.

Connected test cleanup may uninstall or clear the QA package. It must not target the personal app. Instrumentation asserts the QA application ID and checks distinct Android UIDs when the personal package is visible. The connected Fire's product version/UID is checked separately before and after test runs. No personal database is read or copied as part of that check.

Tests use synthetic, clearly labelled QA records. Screenshots from this package are development evidence, not final store artwork. Do not publish or monetize the QA application. For final signed-product verification, use a dedicated test device/account with an approved data-preservation plan.

The optional `-PstoreCapture=true` property selects `storePreview` instrumentation instead. This is only for the explicit screenshot class and never for ordinary regression testing. Preview fixtures assert the exact `.preview` package before database deletion. The preview launcher says Garmentiva Preview; its product screen title matches the actual product. Only preview builds hide system bars during capture. See `STORE_CAPTURE.md`.
