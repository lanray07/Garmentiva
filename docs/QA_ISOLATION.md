# Isolated Android QA

The product debug/release package remains `com.garmentiva.app`. The `qa` build type uses `com.garmentiva.app.qa`, the launcher label **Garmentiva QA**, and debug signing. Instrumentation targets `.qa` only through the default `testBuildType` of `qa`. The app uses context-derived private paths and FileProvider authorities, so photos, Room data and preferences are separate.

Use `assembleQa`, `assembleQaAndroidTest`, and `connectedQaAndroidTest`. Always set `ANDROID_SERIAL` to the intended device when multiple devices are attached. Verify the instrumentation manifest's target package before introducing changes to this configuration. Product APKs can be built separately through `assembleDebug` and `assembleRelease`; the release artifact is unsigned.

Connected test cleanup may uninstall or clear the QA package. It must not target the personal app. Instrumentation asserts the QA application ID and checks distinct Android UIDs when the personal package is visible. The connected Fire's product version/UID is checked separately before and after test runs. No personal database is read or copied as part of that check.

Tests use synthetic, clearly labelled QA records. Screenshots from this package are development evidence, not final store artwork. Do not publish or monetize the QA application. For final signed-product verification, use a dedicated test device/account with an approved data-preservation plan.

The optional `-PstoreCapture=true` property selects `storePreview` instrumentation instead. This is only for the explicit screenshot class and never for ordinary regression testing. Preview fixtures assert the exact `.preview` package before database deletion. The preview launcher says Garmentiva Preview; its product screen title matches the actual product. Only preview builds hide system bars during capture. See `STORE_CAPTURE.md`.

## Reproducible 0.5.0 device runner

`scripts/run_device_validation.py --serial <explicit-device> --reset-qa --name current-qa --expected-tests 73` validates both APK identities and the instrumentation target before installation. The historical primary suite had 53 cases; the current default adds four existing Premium cases and seven isolated sign-in/Keystore cases, plus seven local-report database, provider, lifecycle and UI cases and two exact-form/photo confirmation cases. Historical results are not overwritten or recounted. Optional translation/sandbox filters still need their own explicit expected count. Reset is optional and only ever names `com.garmentiva.app.qa`; it cannot clear product records. Owned emulator execution additionally checks the AVD identity and rejects visible ANR dialogs before/after the run. The raw AndroidJUnitRunner status stream is retained. Its terminal test statuses are mechanically translated to JSON/JUnit without inventing per-case timings. Nonzero statuses, skips, duplicate/missing cases and an absent final OK prevent a complete result. Physical-device emulator-health fields are not a separate OS certification.

Device data is separate for each serial. These runs can execute on Fire and the owned AVD in parallel after APK assembly, without concurrent Gradle builds. Android 36 evidence records the exact system-image fingerprint and system animation settings; use the documented instrumentation environment and preserve/restore fixture settings. Native QA screenshots can be collected before removing the runner. Store captures use only the separate preview application and explicit capture class.

QA-only AppAuth and INTERNET permission support the free Amazon tester flow. Both
public host/client properties are empty by default, so sign-in is disabled. EN/FR sign-in copy is
packaged normally; the other 15 machine drafts join the existing draft resources
only with `-PtranslationPreview=true`. The sign-in test source set is excluded from
store-preview instrumentation. No AppAuth dependency, sign-in panel or network
permission is added to debug/release/store-preview. See `FREE_AUTHENTICATION.md`.

## Registered Amazon QA checks

The optional `-PamazonLiveAuthTesting=true` source set requires the public QA host
and registered client properties in `.env.example`. It cannot be combined with
translationPreview, storeCapture or amazonSandboxTesting. Compile with
`:app:assembleQa :app:assembleQaAndroidTest`; this never performs a login.

Run only the explicit setup filter before owner sign-in:

```powershell
python scripts/run_device_validation.py --serial G001KT0620330AWU --class-filter com.garmentiva.app.LiveAuthSetupTest --expected-tests 2 --name registered-client-setup
```

Both cases passed on physical Fire. They preserve settings, refuse to clear an
existing auth session, reject absent/synthetic credentials over real TLS, and check
that sign-in is enabled while Buy stays disabled. No token is acquired.

After the owner completes real Amazon sign-in on that QA device, run:

```powershell
python scripts/run_device_validation.py --serial G001KT0620330AWU --class-filter com.garmentiva.app.LiveAuthExistingSessionTest --expected-tests 1 --name registered-client-session
```

The observer initially failed before real consent, then exposed a hosted transport
fault after consent. Following the Worker redirect-mode correction it passed,
including after a forced QA process stop. CUA also observed the actual app's
verified status, local sign-out and a fresh consent/return/verification round trip.
Earlier failures remain historical evidence, not current sign-in blockers.

The optional `LiveAuthProviderDiagnosticTest` filter (expected count 1) also passed:
it validates the encrypted access token against the pinned Amazon endpoint and
real Worker. It exports only fixed schema booleans/status codes, never raw provider
bodies, credentials or account identifiers. Raw failure/success evidence and APK
hashes are under `deliverables/validation/live-amazon-sign-in`. Do not run
all default cases against configured QA: default configuration tests intentionally
expect empty host/client values. Preserve the configured APK separately before
rebuilding other variants. This QA APK must not be uploaded as a production/LAT
candidate. No user sign-in, purchase, entitlement or fulfilment is simulated.


## Authenticated receipt journal checks

The same configured amazonLiveAuthTesting source set now contains
QaReceiptTransportTest has six cases. Most use billing_test encrypted preferences.
The local-expiry regression temporarily installs synthetic credentials/work into
the normal QA encrypted stores, preserving and restoring their original ciphertext.
No fixture touches the personal product package or exports credentials.
They cover real Keystore persistence/tamper/clear guards, real unbound-account HTTPS
rejection, and authenticated owner preflight followed by durable synthetic retry
work in the test namespace. That synthetic receipt is never sent to RVS.

```powershell
python scripts/run_device_validation.py --serial G001KT0620330AWU --class-filter com.garmentiva.app.QaReceiptTransportTest --expected-tests 6 --name receipt-expiry-recovery-final
```

All six passed, including retention of pending work when a synthetic expired
credential ends authentication. Explicit sign-out/deletion still clear the journal. Three explicitly filtered simulated PremiumPanel gate cases also
passed. They do not constitute real billing or fulfilment evidence. See
`AUTHENTICATED_RECEIPT_TRANSPORT.md` and the supplemental validation packet.
