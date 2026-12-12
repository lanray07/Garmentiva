# Garmentiva Live App Testing preparation

Updated 12 December 2026. **NOT READY TO DISTRIBUTE.** Nothing has been submitted to LAT.
The current production APK excludes billing. The QA APK has a disabled buy button;
neither is a billing-enabled LAT candidate. Historical signed 0.5.0 artifacts must
not be relabelled as containing this work.

## Verified requirements and environment split

Amazon says [LAT uses live Amazon services and testers are not charged](https://developer.amazon.com/docs/in-app-purchasing/iap-testing-overview).
LAT receipts use the **production RVS endpoint**. App Tester uses the sandbox
endpoint. [RVS documents `betaProduct` as indicating a LAT product](https://developer.amazon.com/docs/in-app-purchasing/iap-rvs-for-android-apps).
The new server mode `lat` therefore uses the live endpoint, requires a beta receipt
for an ACTIVE result, and stores records under a separate `lat` namespace.
Production rejects beta/test receipts. Never turn production receipt checks off
to accommodate testing. Explicitly select the environment on the server; do not
accept it from the Android request.

Amazon requires [receipt verification before fulfilment](https://developer.amazon.com/docs/in-app-purchasing/iap-implement-iap.html).
The coordinator calls verification, durable content delivery, SDK notification,
then server acknowledgement in that order. Its dependencies are intentionally not
installed in the app. The notifier is a void call; `CLIENT_REPORTED` means the
client reports invoking it, not that Amazon confirmed receipt. Lost acknowledgements
leave the server outbox pending for an idempotent retry.

## Before uploading a candidate

- Confirm the final Premium benefits and test their durable delivery. A verified
  receipt alone is not evidence that the paid functionality was provided.
- Honor the owner's free-only infrastructure constraint in `FREE_ONLY_HOSTING.md`.
  Zero Trust billing activation/overages are declined. Do not resume that checkout
  or weaken authentication; the QA Amazon client is registered; basic Fire sign-in and hosted session verification now pass; wider validation remains.
- Use the owner's selected **Cloudflare Workers + D1** backend. The local Worker,
  migration and signed-token/SQL tests are in `billing/cloudflare`.
  The selected free identity provider is Login with Amazon. QA PKCE and Worker
  token-info audience validation are implemented. The dedicated QA profile and
  exact callback are saved; the Free Worker is deployed. Hosted rejection checks,
  actual desktop Cancel return and two Fire setup checks passed. Successful
  authenticated Fire sign-in, local logout/re-sign-in and restart now pass. RVS
  remains unvalidated; account switching, actual expiry and quota/CPU checks remain. Public consumer account
  management remains incomplete. See `FREE_AUTHENTICATION.md`.
- The owner-approved existing RVS key is configured in Worker secret storage.
  Dashboard reload and CLI presence passed; valid live receipts remain untested.
  Keep outbound URL logging disabled and the key out of Android/Git/chat.
- Establish independently reviewed Amazon customer bindings. There is no public
  self-link endpoint. Neither a client-posted ID nor an LWA subject establishes
  ownership of an IAP customer. Pilot bindings require trusted operator review;
  a scalable customer-link/recovery protocol remains a release blocker.
- Deploy behind TLS, ingress/body/rate limits and authentication. Verify issuer
  and token audience/client configuration, private storage/backups and revocation.
  The local SQLite implementation is a single-host reference, not a hosted backend.
- QA authenticated HTTP and an encrypted foreground retry journal are installed
  with identity-change cancellation. Complete real SDK-to-RVS tests, outbox
  recovery, fresh entitlement checks and idempotent Premium benefit delivery. Keep purchase UI disabled until these pass with actual RVS receipts.
- Finish truthful unpublished IAP descriptions/icons and submit the IAP to the
  required test state only after owner authorization. Its last observed status
  was Ready to Submit after English/French descriptions and original icons were
  saved and reloaded. Submit IAP has not been clicked.
- Approve/secure the signing identity and build a separate LAT candidate with the
  correct registered app identity. Do not upload the QA/preview application IDs.
- Review SDK, sign-in, receipt/backend privacy disclosures, retention and deletion.
  Preserve all free safety warnings and keep automatic recognition unavailable.
- Choose reviewed launch languages. The additional 15 machine drafts remain QA-only.
- Record exact APK SHA-256, version/code, signing certificate, environment, device
  matrix, server revision/configuration and IAP state before requesting distribution.
- Obtain authorization for the concrete LAT upload/distribution and tester list.
  Preparing this packet does not send invitations or publish a product.

## Required test evidence

All cases below are **NOT RUN IN LAT**. App Tester and synthetic tests do not close them.
Record redacted outcomes against the exact candidate/server revisions. Keep raw
customer IDs, receipts, tokens and screenshots containing personal information private.

| Case | Required result |
| --- | --- |
| Discovery and price | Exact ENTITLED SKU and actual localized Amazon price |
| Successful purchase | Authenticated RVS result, durable benefit, then fulfilment |
| Cancel and decline | No grant, no successful fulfilment |
| Pending then completed | No grant while pending; completion verified once |
| Missing/expired/wrong token | No grant or receipt disclosure |
| Wrong customer or unbound account | No claim; no automatic account linking |
| Replayed receipt on another account | Rejected without moving ownership |
| Duplicate callbacks/restore | One durable grant, safe notification retries |
| Offline/server failure/rate limit | No unverified grant; eventual bounded retry |
| Restart before/after grant/notify/ack | No lost paid benefit; idempotent recovery |
| Reinstall and new device | Authenticated restore recovers correct account only |
| Amazon/app account switch | Cancel stale work; never leak prior account access |
| Refund/revocation | Reverify/revoke; stale success cannot resurrect receipt |
| Pagination and multiple receipts | Process all pages, deduplicate exact receipts |
| LAT versus production | LAT uses live RVS; beta receipts never grant production access |
| Privacy and deletion | No secret/receipt logs; documented retention and recovery |

## Translation safety handoff

`localization/safety-review/` contains 17 version-pinned packets covering 21 critical
strings per language (357 source/target pairs). These cover negation, unknown
instructions, professional cleaning, bleach/chemical mixing, confirmation and
recognition limitations. Thirteen QA draft locales have model-authored editorial
corrections, recorded in `localization/safety-editorial-corrections.json` and the
document reimport overrides. Medical terminology was incorrectly used for garment
stain treatment; Polish/Japanese/Korean restriction terms also needed correction.
These edits are **not independent approval**. EN/FR safety review also remains open.

Have an independent competent language reviewer and garment-care reviewer record
their findings against each source/target fingerprint, inspect the actual UI and
speech, and test RTL, large fonts and screen-reader output. Any text change
invalidates its previous fingerprint. CI detects stale generated packets and
editorial regressions; it does not judge translation meaning or enable locales.
