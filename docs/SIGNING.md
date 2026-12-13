# Local signing candidates

13 December follow-up: the [protected recovery and Fire migration workflow](ENCRYPTED_BACKUP_AND_FIRE_MIGRATION.md)
adds an owner-operated local Windows utility, purpose-bound encrypted portable
copies and a recovered-key signing challenge. It reuses this existing identity;
no rotation, store registration or adoption is performed. Synthetic recovery and
native DPAPI compatibility checks pass. Actual owner phrase re-entry, saved-key
signing recovery without DPAPI and the independent encrypted Fire copy now pass;
see [observed recovery results](../deliverables/validation/private-recovery/README.md).
The provisional identity has still not been adopted as the release identity.

Normal builds still require no signing secrets and produce an unsigned release APK. Signing is explicitly enabled only with `-PgarmentivaSigning=true`; missing credentials fail rather than using a debug key. QA and preview remain independently debug-signed.

On Windows with JDK 17 and Python available:

```powershell
./scripts/New-SigningCandidate.ps1
./scripts/Build-SigningCandidate.ps1
```

The first command creates a dedicated local candidate key under the current user's `.codex/signing/garmentiva-candidate` folder, outside the checkout. It refuses to replace an existing non-empty directory or use a path within the checkout. The folder is restricted to the current Windows user and SYSTEM. A random password is stored only as a Windows CurrentUser DPAPI-encrypted value; the private PKCS12 file and encrypted configuration are never copied to deliverables. A partial failure retains recovery material instead of overwriting it. No existing app's key is used.

The second command decrypts the password for the build process, supplies signing values through environment variables, and restores the prior process environment afterward. Kotlin compilation is in-process and the single-use Gradle daemon exits at the end. No password is passed as a command-line argument or written to Gradle source/logs. `JAVA_HOME` must point to JDK 17; Android SDK defaults to the local Android SDK unless ANDROID_HOME/ANDROID_SDK_ROOT is supplied.

Before delivery, `verify_release_candidate.py` invokes Android build tools to check the actual APK: product package/version/API values, non-debuggable manifest, absence of INTERNET, valid signature and exact pinned certificate. It rejects QA, preview, debug, unsigned, wrong-certificate and tampered artifacts. This checks the artifact, not release readiness. The normal script output explicitly carries `submission_ready: false`.

The current local APK is `deliverables/android/release-candidate/Garmentiva-local-signing-candidate.apk` (0.5.0/code 6). Its public certificate and verification report accompany it; the original 0.4.1 artifact is retained under history. The same provisional candidate identity was reused. No new key is needed for a routine update. Seven actual-APK checks and a pinned same-certificate upgrade/launch/navigation smoke passed. See `deliverables/validation/SIGNING_CANDIDATE.md` for limits. The identity has not been adopted or registered with a store. Owner review and portable secure backup remain required; CurrentUser DPAPI recovery alone is not portable.

This candidate is signed differently from the personal debug installation. Do not uninstall or replace the personal app to test it. Use a fresh dedicated emulator or dedicated test device with a verified data-preservation plan. A valid signature alone does not verify camera, speech, purchasing, recognition accuracy or physical Fire compatibility.

CI generates its own disposable test key, never imports the local candidate key, runs seven real-APK acceptance/rejection cases and removes its signed test APK. The unsigned baseline is restored for artifacts; the ephemeral signed APK is excluded from uploads. CI test certificates are never production identities.

References checked 11 December 2026: [Android app signing and key custody](https://developer.android.com/studio/publish/app-signing), [Oracle keytool environment-password modifiers](https://docs.oracle.com/en/java/javase/21/docs/specs/man/keytool.html). No export/legal compliance certification follows from this workflow.

## Main-package LAT candidate

`Build-SigningCandidate.ps1 -Target Lat -IncludeLatChecks` explicitly builds and signs the network-enabled, non-debuggable main-package LAT candidate and its matching test runner. It reuses the provisional local key, keeps credentials outside the checkout and verifies the exact artifact with `verify_release_candidate.py --lat`. The ordinary verifier still rejects network-enabled APKs. This does not adopt the key as a release identity or configure a commercial client. See [the implemented LAT path and remaining blockers](PRODUCTION_AMAZON_BILLING.md).
