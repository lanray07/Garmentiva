# Local signing-candidate verification — 11 December 2026

The 0.4.1 APK is genuinely signed with a new Garmentiva-only provisional key. Product package com.garmentiva.app, version code 5, minimum API 26, target API 35, non-debuggable manifest, no INTERNET permission. APK Signature Scheme v2 verifies, and the certificate matches the explicit pinned fingerprint. The exact APK is in `android/release-candidate` with its public DER certificate and machine-readable verification report.

Certificate SHA-256: 1ba79f73db72a9b62a2678b335df9dd12d834af678c009bca3cfad3c4ca2e1b9.

APK SHA-256: 70ca241b5a3a39ba79bf567b6c883fec53d1f196618bf259f88666bfd436f5ad.

## Acceptance and rejection cases

Seven real-APK cases passed: the expected signed product candidate is accepted; wrong fingerprint, debug, QA, preview, unsigned release and a copy with an added ZIP entry are rejected. A separate explicit-signing call with missing credentials failed at configuration instead of falling back to debug signing. Re-invoking candidate-key creation refused the non-empty directory; the existing private key hash was unchanged. The initial acceptance harness expected AGP's unsigned output to remain after signing; AGP removes it, so the local harness now uses the retained unsigned baseline when necessary. The corrected full seven-case run passed. The initial diagnostic is separate and not counted as success.

## Key custody and scope

The key is outside the checkout in the current user's `.codex/signing/garmentiva-candidate` folder. Only that user and SYSTEM have folder access. A cryptographically random password is persisted only as CurrentUser DPAPI ciphertext. No existing app's key was reused. The public certificate has a generic application-candidate subject and is not evidence of legal publisher identity or trademark clearance. Private key/configuration files are not deliverables and were not uploaded to GitHub or Amazon.

This identity is provisional and has never been registered with a store. Owner review and recoverable secure backup are prerequisites to adopting it. DPAPI recovery relies on the Windows profile; no claim of portable recovery is made. CI uses an independent disposable key, removes its signed test APK, restores the unsigned baseline and excludes the ephemeral APK from uploaded artifacts.

## Exact-candidate emulator smoke

The harness verified the dedicated AVD name and absence of any installed or retained product package before installation. The exact candidate hash launched successfully on AOSP API 36 x86_64. Onboarding was completed through its visible Start caring control, and the home screen showed Garmentiva and Active garments: 0. Both native screenshots were visually inspected; XML and launch results are retained. This is only a first-launch/onboarding/empty-home check. No full release-journey, microphone/camera, recognition accuracy, Amazon IAP or physical Fire certification is claimed.

The fresh AVD's initial bootstrap attempts did not reach ADB; the same disposable AVD eventually completed startup with verbose logging and the existing Windows Hypervisor Platform. No Windows security/virtualization setting was changed and no existing AVD was wiped. Only the named test emulator was stopped. The Fire's personal product stayed version 0.2.0/code 2/UID 10826; no personal database was accessed.

## Release remains blocked

The signed candidate does not satisfy outstanding product/model/rights, safety translation, billing, exact-provider privacy, physical-device and export requirements. Amazon's draft still has no binary, supported devices or export certification. No signing identity was adopted externally and no release was submitted. Existing store screenshots remain the actual 10 December captures; their exact original preview APK is preserved locally under `android/store-preview/capture-source` before newer build artifacts replace the general preview output.

## Final build regression and custody checks

The 64-case JVM suite was explicitly rerun on 11 December with zero failures. Normal debug, unsigned release, QA target/test and preview assemblies passed with signing disabled. Release lint reports zero errors and 114 warnings. The normal release APK fails signature verification as expected for an unsigned artifact, and the default test manifest still targets `.qa`. Existing Android primary cases remain the 10 December runs; the new signing seven-case result and signed-candidate smoke are separate.

A scan using the actual candidate password found neither its clear value nor its DPAPI ciphertext in source, logs or deliverables. No private keystore/configuration file was delivered. The candidate-folder ACL contains only the Windows user and SYSTEM and has inheritance disabled. These scoped checks are retained in `signing-key-custody.json`; a secure portable backup is still not confirmed. The initial scan ran while a build log was locked and was repeated successfully after the build finished; no unfinished evidence was published.
