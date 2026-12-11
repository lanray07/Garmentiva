# Local signing candidates

Normal builds still require no signing secrets and produce an unsigned release APK. Signing is explicitly enabled only with `-PgarmentivaSigning=true`; missing credentials fail rather than using a debug key. QA and preview remain independently debug-signed.

On Windows with JDK 17 and Python available:

```powershell
./scripts/New-SigningCandidate.ps1
./scripts/Build-SigningCandidate.ps1
```

The first command creates a dedicated local candidate key under the current user's `.codex/signing/garmentiva-candidate` folder, outside the checkout. It refuses to replace an existing non-empty directory or use a path within the checkout. The folder is restricted to the current Windows user and SYSTEM. A random password is stored only as a Windows CurrentUser DPAPI-encrypted value; the private PKCS12 file and encrypted configuration are never copied to deliverables. A partial failure retains recovery material instead of overwriting it. No existing app's key is used.

The second command decrypts the password for the build process, supplies signing values through environment variables, and restores the prior process environment afterward. Kotlin compilation is in-process and the single-use Gradle daemon exits at the end. No password is passed as a command-line argument or written to Gradle source/logs. `JAVA_HOME` must point to JDK 17; Android SDK defaults to the local Android SDK unless ANDROID_HOME/ANDROID_SDK_ROOT is supplied.

Before delivery, `verify_release_candidate.py` invokes Android build tools to check the actual APK: product package/version/API values, non-debuggable manifest, absence of INTERNET, valid signature and exact pinned certificate. It rejects QA, preview, debug, unsigned, wrong-certificate and tampered artifacts. This checks the artifact, not release readiness. The normal script output explicitly carries `submission_ready: false`.

The local APK is `deliverables/android/release-candidate/Garmentiva-local-signing-candidate.apk`. Its public certificate, hashes and verification JSON accompany it. The candidate identity is not registered with any store. Do not upload it or adopt it for updates until the owner has reviewed that identity, established recoverable secure backups and resolved all product/legal/device gates. DPAPI recovery depends on the Windows user profile; copying the encrypted configuration to another machine is not a portable password backup. Never lose the original key or rely on that profile as the only recovery route.

This candidate is signed differently from the personal debug installation. Do not uninstall or replace the personal app to test it. Use a fresh dedicated emulator or dedicated test device with a verified data-preservation plan. A valid signature alone does not verify camera, speech, purchasing, recognition accuracy or physical Fire compatibility.

CI generates its own disposable test key, never imports the local candidate key, runs seven real-APK acceptance/rejection cases and removes its signed test APK. The unsigned baseline is restored for artifacts; the ephemeral signed APK is excluded from uploads. CI test certificates are never production identities.

References checked 11 December 2026: [Android app signing and key custody](https://developer.android.com/studio/publish/app-signing), [Oracle keytool environment-password modifiers](https://docs.oracle.com/en/java/javase/21/docs/specs/man/keytool.html). No export/legal compliance certification follows from this workflow.
