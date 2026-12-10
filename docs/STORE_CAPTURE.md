# Native store capture workflow

The preview build has application ID `com.garmentiva.app.preview`, launcher label Garmentiva Preview and debug signing. It has separate Android storage and UID. It never seeds or clears product or QA records. A runtime package assertion precedes all preview fixture deletion. Never upload this APK to a store.

Use JDK 17 and the configured Android SDK. On the verified Fire HD 10 landscape configuration, the native display is 1920×1200. Only the explicit capture class should run in this variant:

```powershell
.\gradlew.bat -PstoreCapture=true :app:assembleStorePreview :app:assembleStorePreviewAndroidTest --max-workers=2
adb -s G001KT0620330AWU install -r app/build/outputs/apk/storePreview/app-storePreview.apk
adb -s G001KT0620330AWU install -r app/build/outputs/apk/androidTest/storePreview/app-storePreview-androidTest.apk
adb -s G001KT0620330AWU shell am instrument -w -e class com.garmentiva.app.StoreScreenshotTest com.garmentiva.app.preview.test/androidx.test.runner.AndroidJUnitRunner
```

First verify the APK instrumentation target is exactly `.preview`. Wait for `OK (2 tests)` before pulling files or removing the runner. Stop on any failure. Pull preview external files from `/sdcard/Android/data/com.garmentiva.app.preview/files/store/` to the corresponding `deliverables/store-assets/amazon/screenshots` and `icons` folders. Preserve each locale's `capture-provenance.json`. Do not pull product data.

The suite renders actual translated English/French UI with fictional records, a fixed fixture date, known purchase/repair amounts, thirty recorded wear days, confirmed care history and a planned load. It navigates real controls and writes native screenshots without resizing, retouching or replacing UI. Preview-only system-bar hiding excludes unrelated OS notifications. Unsupported recognition and reminder limitations are retained. Icons are direct original vector renders to transparent native-size canvases.

Run `python scripts/prepare_submission.py` to regenerate the local form, provenance manifest and ZIP, followed by `python scripts/prepare_submission.py --check`. Inspect all sixteen images for translation, readability, clipping and consistency with enabled functionality. No automated check establishes semantic translation approval or release readiness. After any source change, recapture from the new preview APK and verify its SHA-256 against both locale provenance files.

Ordinary regression testing omits `-PstoreCapture=true` and uses `connectedQaAndroidTest`. Never point either test harness at personal product data. The actual product debug/release title and normal system bars remain unaffected.
