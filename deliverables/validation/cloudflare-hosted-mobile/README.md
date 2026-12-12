# Cloudflare staging and QA mobile sign-in — 12 December 2026

**LAT remains BLOCKED.** The hosted database and private Worker exist, but there
is no public route, activated Access application, RVS secret or live sign-in.
No tester invitations, billing activation, Amazon submission or scanner activation
occurred. `docs/CLOUDFLARE_HOSTING.md` records the actual hosted identifiers and
remaining setup. The Cloudflare Free checkout requires owner review of payment
details, terms and future overage authorization; it was not submitted.

## Retained evidence

- `results.json`, `results.xml`, `instrumentation.txt`: final focused run on the
  physical Fire HD 10 (KFTRWI, API 28), 11 passed, zero failed/skipped. Seven cases
  exercise QA authentication fallbacks, real AppAuth S256 request generation,
  Android Keystore encryption/tamper rejection, local deletion and EN/FR resources.
  The More-screen case verifies the QA privacy disclosure and disabled sign-in.
  Four Premium cases cover simulated UI states and real SDK unavailability; these
  do not establish a new actual purchase, restore verification or fulfilment.
- `qa-sign-in-unconfigured.png`: actual final native More screen, inspected for
  the accurate QA network disclosure and disabled sign-in control.
- `core-summary.json`, `core-oauth-policy.xml`: 67 JVM core cases passed, including
  three new pinned endpoint, metadata/PKCE and callback/replay policy cases.
- `worker-tests.txt`: 19 local Node cases passed using real signed synthetic JWTs,
  local SQLite and a D1 API shim. The session route is independent of RVS and
  cannot grant Premium. These tests do not certify hosted Access or Amazon RVS.
- `remote-d1-empty-readback.json`: actual EU primary D1 readback returned zero
  customer bindings and zero verified grants after the migration.
- `release-isolation.json`: final unsigned release APK contains no Internet
  permission, AppAuth classes or QA sign-in controller. The AppAuth license is
  packaged in QA. The release is not a signed store candidate.
- `scope.json`: canonical LF source identities for the tested implementation.
  The exact tested QA APKs are retained locally under
  `deliverables/android/qa/cloudflare-sign-in` (ignored binaries); their hashes
  are in the native result file.

The final QA, QA test, release and store-preview assemblies passed. Earlier
compile failures from incorrect AppAuth builder method names and incomplete
locale packaging were corrected before the successful build. Extra languages are
included only with explicit translation preview; all 187 authentication-copy
entries across 17 languages remain drafts. No independent translation approval
is claimed. The earlier More screenshot exposed inaccurate offline-only QA
privacy copy; it was replaced and the final test asserts the corrected disclosure.
Earlier successful focused executions are diagnostic history, not extra passes
added to this result. Historical primary product evidence is not replaced.

Live provider browser sign-in/cancel/refresh/revocation, authenticated receipt
transport, independently reviewed Amazon customer binding, durable benefit
delivery, verified fulfilment, reviewed privacy/retention, final IAP metadata,
signing and LAT distribution remain open. Scanner recognition and purchase UI
remain disabled.

## Full native regression follow-up

The final default QA execution in `full-regression` passed all 64 cases with zero
failures/skips against the same APK/test APK hashes as the focused run. Its 64
include the 11 focused cases; these are not 75 different tests. The historical
53-case primary evidence remains unchanged. The new total includes four existing
Premium cases plus seven authentication cases.

The first full execution reported all 64 native passes, but the host runner
correctly rejected its configured expected count of 60. That diagnostic output
remains locally under `app/build/device-validation/.../cloudflare-mobile-regression`.
The runner default/documentation were corrected to 64 and a fresh complete native
execution passed; only that final execution is retained here. No raw statuses
were edited or counts synthesized.

`ci.json` records successful Cloudflare/Android CI for implementation commit
2d753e3, after retrying an initial KSP plugin resolution failure. It includes lint,
store-capture and draft/sandbox compilation, and disposable-key signing checks.
It does not establish provider sign-in, real RVS verification or LAT distribution.
