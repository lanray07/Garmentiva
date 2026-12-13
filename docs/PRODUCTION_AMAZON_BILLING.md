# Main-package Amazon LAT billing candidate

13 December preservation follow-up: actual saved recovery, encrypted Fire copy
readback and isolated original rollback now pass. The exact signed setup APK
passed five guarded emulator cases and is uploaded to the unsubmitted LAT draft.
See [submission scope and remaining owner certification](LAT_SUBMISSION_REVIEW.md).
Checkout remains disabled pending the controlled billing phase; no new purchase,
live restore, real SDK fulfilment or trusted customer binding was established.
Earlier sign-in/upload/custody-pending statements below are historical where
superseded by the current evidence and release-readiness report.

13 December follow-up: [authenticated test-record deletion](TEST_BILLING_DELETION.md)
adds an explicit QA/LAT account action; production rejects it. The current
Worker version is `cd226c4c-977f-42b0-98c8-9b8bee2e6cf7`. The earlier cutover
version below is historical. No positive main-package sign-in or live LAT
purchase/restore/fulfilment is established by this follow-up.

The opt-in `lat` build type uses `com.garmentiva.app`, a non-debuggable manifest,
Amazon Appstore SDK3.0.9 and public-client PKCE. The normal offline release and
store preview still exclude both SDKs and Internet permission. QA remains a
separate package. Shared Android source files retain their historical `Qa` names;
package/variant checks keep the QA verifier from granting benefits or fulfilling.

## Implemented path

1. A separately configured commercial public client signs in through Amazon. Its
   callback is fixed to `com.garmentiva.app://oauth/callback`; the existing QA
   client is explicitly rejected by the LAT build. Tokens are package-bound and
   encrypted with Android Keystore. No client secret or RVS key enters the APK.
2. The HTTPS verifier authenticates each session and returns a hashed account and
   independently reviewed immutable IAP customer binding. There is no public
   route to claim or transfer a customer. An LWA login or client-provided SDK ID
   alone never creates a binding.
3. Explicit restore callbacks retain the authenticated owner's correlation.
   Receipts enter the encrypted retry journal. The server must freshly validate
   the exact receipt, customer, account, SKU and LAT environment through RVS.
4. An ACTIVE LAT proof can commit **CSV report test access** to an encrypted
   delivery record. A process-local three-minute lease authorizes the real CSV
   export controls. Records alone cannot unlock access. Restart, logout,
   credential expiry or account/customer changes require fresh verification.
   Pending/cancelled/foreign receipts cannot authorize delivery. Backgrounding stops
   new verification/delivery, while an existing bounded lease can survive a brief
   system document-picker round trip. Its credential and expiry are checked
   again before export; a long/expired picker operation reports failure.
5. Only after durable delivery can the LAT adapter call Amazon FULFILLED on the
   main thread. It rechecks the current SDK customer, exact pending receipt,
   cancellation state and non-App-Tester mode. It then reports the call to the
   server acknowledgement endpoint. On a later fresh verification, a receipt
   already marked CLIENT_REPORTED renews local access without another SDK report. The server's CLIENT_REPORTED state is not
   an Amazon acknowledgement. Failures retain retry work; duplicate delivery is
   idempotent and cancellation supersedes stale work.

The main-package test capability is intentionally limited to CSV exports. It
is not the full master-brief Premium offer. Existing garment records, confirmed
care instructions and essential safety remain accessible. The ordinary offline
app's existing CSV export access is unchanged. **Checkout is disabled in code**;
a Gradle property cannot turn it on. Purchase dispatch/preflight is connected,
but activation and fresh live purchase validation remain pending.

## Build and local testing

Use JDK17, the existing Android SDK and the existing provisional local candidate
key outside the checkout. No new key, paid resource or service is required:

```powershell
python scripts/prepare_translation_drafts.py --check
python scripts/prepare_lat_resources.py --check
$client = (Get-Content store/commercial-lat-client-proposal.json -Raw | ConvertFrom-Json).public_client_id
./scripts/Build-SigningCandidate.ps1 -Target Lat -IncludeLatChecks -CommercialLwaClientId $client -LatBaseUri 'https://garmentiva-billing-lat.lanraybanks.workers.dev'
$certificate = (Get-FileHash deliverables/android/lat-candidate/candidate-public-certificate.der -Algorithm SHA256).Hash
python scripts/run_lat_candidate_checks.py --sdk "$env:LOCALAPPDATA/Android/Sdk" --certificate $certificate --configured
```

`deliverables/android/lat-candidate/Garmentiva-lat-candidate.apk` and the matching
instrumentation APK are local ignored artifacts. Verification requires the main
package, expected version/API, non-debuggable flag, pinned signature, exact OAuth
receiver/public SDK key, LAT marker and disabled checkout in compiled resources.
Offline candidates still reject Internet; LAT acceptance must be explicit.
The emulator runner requires the named disposable `GarmentivaRelease_API36`,
rejects foreign installed certificates and never clears/uninstalls app data.
It does not install on a physical Fire. The existing personal Fire prototype
must not be overwritten to bypass a signing mismatch.

All 17 draft interfaces are assembled reproducibly from the existing translation,
auth and report sources. LAT also exposes all 17 in the manual language selector.
Resource presence/RTL tests are not meaning, voice, accessibility or human safety
approval. All 357 human safety decisions remain pending. Recognition remains
unsupported; no OCR model/runtime is linked into this candidate.

## Configuration and remaining live blockers

The separately approved **Garmentiva Commercial LAT** public client is registered
and enabled. The signed candidate is configured with its public ID and the
existing Free LAT host. Worker version `3f8608df-7645-4d0b-9b54-3b5f612de551` now uses
commercial LAT mode and the main-package callback. The QA profile remains intact;
its audience is retired on this endpoint. The prior QA configuration is retained
in historical evidence. No new Cloudflare resource or secret transfer occurred.

See [commercial client registration](../store/commercial-lat-client-proposal.json).
No trusted customer binding was created; remote counts remain zero bindings and
zero grants. Four unconfigured signed-artifact checks and five configured signed
checks passed, including all 17 draft locale resources, disabled checkout/report
controls and actual HTTPS rejection/main-callback checks. These are not successful
main-package authentication or purchase tests.

No active LAT binary, beta receipt, fresh LAT purchase, live restore, actual SDK
FULFILLED or live server acknowledgement has been validated. App Tester/Cloud
Sandbox evidence remains separate. Tester association, recoverable signing-key
custody, full Premium benefits, remote retention/deletion, 17 human reviews and
localized commercial assets still block release. No paid service or overage is
authorized, and no store upload/submission follows from signing this candidate.

See [release readiness](../deliverables/reports/RELEASE_READINESS.md),
[receipt transport](AUTHENTICATED_RECEIPT_TRANSPORT.md),
[LAT preparation](AMAZON_LAT_PREPARATION.md), and
[Amazon fulfilment requirements](https://developer.amazon.com/docs/in-app-purchasing/iap-implement-iap).

Amazon’s [SDK mode reference](https://amzndevresources.com/iap/appstore-sdk-api-reference/3.0.9/com/amazon/device/drm/LicensingService.html) distinguishes SANDBOX, PRODUCTION and UNKNOWN. The notifier rejects SANDBOX and UNKNOWN; PRODUCTION mode alone does not prove a LAT transaction. The server must separately validate beta receipts. A signed sideloaded emulator APK is not an active Appstore LAT distribution.

## Retained validation

The [validation packet](../deliverables/validation/production-amazon-billing/README.md)
contains 78 passing core cases, 25 billing-module cases, seven actual Fire
storage/parser/protocol cases and three actual Fire App Tester cases. The latter
returned ALREADY_PURCHASED, restored the receipt, passed Cloud Sandbox validation
and refused a real SDK FULFILLED call in SANDBOX. It restored the catalog/property.
Five configured signed-emulator cases and five actual-APK rejection cases pass.
No live LAT transaction, real SDK FULFILLED, server acknowledgement or positive
main-package sign-in has been validated. QA lint has zero errors/130 warnings;
initial LAT lint has zero errors/135 warnings. CI checks the final source again.

CI uses standard public-repository runners and skips hosted jobs if the repository becomes private. Automatic artifact uploads are disabled to avoid additional storage usage; exact signed APKs remain local, while reviewed text evidence is committed. See [GitHub Actions billing](https://docs.github.com/en/billing/concepts/product-billing/github-actions) for the separate compute/storage rules. No budgets or paid account settings were changed.
