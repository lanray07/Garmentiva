# Garmentiva

Native Kotlin / Jetpack Compose Android application for Fire tablets and compatible Android devices. Development build; **not approved for store submission**.

## Build

Use JDK 17, Android SDK platform 35 / build tools 35, and the checked-in Gradle wrapper. Create `local.properties` with `sdk.dir=...` for your SDK.

```powershell
.\gradlew.bat :core:test :app:assembleDebug :app:assembleRelease :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

No API keys, credentials, Google Play Services, network access or billing setup are needed for this development build. `assembleRelease` produces an **unsigned** artifact; release signing is intentionally not configured. No existing user keystore is used.

## Architecture

`core` contains platform-independent, deterministic care and compatibility rules, recognition review contracts, conservative chemical-safety triage, decimal-safe money and timestamp timers. `app` contains Compose phone/tablet navigation, a lifecycle ViewModel, Room entities and transactional operations. Room is the source of truth. Persisted strings are stable identifiers, independent of display language. Database schema version 1 is exported; destructive migrations are not enabled. Introduce tested migrations with every future schema change.

The scanner capture workflow stores bounded JPEGs in private storage, removes original metadata, permits rotation and fixed centre cropping, and requires manual entry and explicit label confirmation. The recognition adapter always returns unsupported: **no model, OCR or symbol detector is bundled**. The lighting heuristic is not a confidence score. No protected care-symbol artwork is reproduced.

Machine-load creation and start both validate current records. Unknown, conflicting, non-machine, special-instruction, colour/fabric separation and colour-bleeding cases fail closed. The candidate uses the lowest confirmed maximum temperature and strictest cycle. It does not select appliance programmes. Bleach is not recommended. Drying and ironing require separate review.

The stain assistant is limited to safety triage; it contains no chemical recipes or validated stain-specific treatments. All mixtures are rejected. Prior treatments and unknown information require review. Repair costs are stored as decimal strings; potential replacement costs avoided are explicitly estimates and currencies remain separate.

Speech uses an optional device speech activity only after an audio-provider disclosure. Exact English/French navigation commands are supported by routing logic; microphone hardware and recognition availability vary. TTS is optional with an explicit stop control. No voice action edits care records or bypasses safety rules.

## Current limitations

English and French resource files are present. Other required locales, independent safety-translation review, region-specific care standards and Fire hardware tests remain outstanding. No release claims should be based on resource coverage alone.

Recognition licensing, model procurement and accuracy evaluation; reviewed stain treatments; Amazon IAP; full onboarding preferences; household profiles; fabric percentages; schedules; notifications; full timer controls; expense management; backup/restore; secure documents; PDF reports; all localized store assets and metadata remain release requirements. See `deliverables/reports/RELEASE_READINESS.md` for evidence and blockers.

No release artifact is signed, submitted or published. No purchasing price/SKU or permanent application ID is considered commercially approved. `com.garmentiva.app` is the development ID.
