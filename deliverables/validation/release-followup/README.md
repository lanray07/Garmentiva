# Garmentiva language and billing follow-up

11 December 2026. Development version 0.5.0; not submission-ready.

- All 15 additional machine drafts cover 283 English-entry equivalents. The final 13 documents passed unchanged-English detection, key/marker and formatter checks. Seven formatter strings and two Italian terms have explicit model-authored corrections. Independent linguistic/textile approval remains required; production bundles remain EN/FR.
- `../../localization/draft-preview/fire-api28` retains **19 successful focused cases**: 15 native locale workflows and four Premium UI-state checks. It includes 45 locale images and one unavailable-store image. Arabic RTL, Hindi glyphs and Traditional Chinese layout were visually spot-checked. These are QA images, not store assets.
- `premium-final` reruns the four Premium UI cases against the latest app SDK integration; all pass. UI-state simulations are identified separately from actual SDK callbacks.
- `amazon-sandbox-purchase-restore` retains **three successful real App Tester SDK cases**. The actual purchase status is SUCCESSFUL. Product discovery, purchase confirmation, receipt forwarding and restore completed. The receipt stayed unverified; no Premium access or FULFILLED acknowledgement was granted. Only opt-in test code rejects this QA SKU’s synthetic fixtures with UNAVAILABLE. No real-money transaction occurred.
- `python-tests.json` records **54 passing synthetic Python checks**; `amazon-inbox-unit-tests.xml` records seven SDK-inbox/configuration JVM cases. These do not validate live RVS or independent translation meaning.

Exact APK hashes are included in each device result; matching local QA APK copies are kept outside Git under `deliverables/android/qa/language-premium` and `amazon-purchase-restore`. The language run and later SDK run use separately identified APKs. The language resources themselves were unchanged between these runs. Historical failed exports/SDK initialization attempts are retained as failed evidence, not counted as current passes.

The test wrapper restores the original App Tester catalog bytes and global sandbox property. It opens App Tester normally to avoid Fire’s idle background-service restriction. Only Garmentiva QA’s synthetic transaction was cancelled/rejected during fixture preparation; other apps’ transactions were not deleted. The personal product identity was checked before/after without reading its records. No device security protection was weakened.

Production debug/release/store-preview variants exclude the purchasing SDK. The QA app purchase button remains disabled until an authenticated verification service exists. Sandbox API calls are guarded by both the explicit test flag and the actual SDK SANDBOX mode. Automatic garment recognition remains unavailable.

Outstanding: independent language/safety review, approved language selection/voice/store assets, authenticated RVS deployment, durable entitlement delivery and verified fulfilment, final Premium benefits, real pending/refund/account-switch/multiple-device/offline cases and Live App Testing. No production submission or IAP publication was performed.
