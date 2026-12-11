# Amazon billing foundation — integration incomplete

Historical foundation checkpoint, followed by the updates below. The release APK has no purchasing SDK, receipt upload, server account or entitlement unlock. Its existing no-purchases copy/privacy and current 0.5.0 screenshots remain accurate. The module below is server-side preparation only; it has not been deployed or used for a real purchase.

Amazon documents the Appstore SDK, app-specific public authentication key and a pinned Maven dependency as the integration path. Its Billing Compatibility SDK stopped receiving maintenance/support on 15 September 2026, so it is not the proposed new integration. [SDK integration](https://developer.amazon.com/docs/appstore-sdk/integrate-appstore-sdk), [Amazon discontinuation notice](https://community.amazondeveloper.com/t/appstore-billing-compatibility-sdk-support-discontinued/28183).

Amazon's IAP guide calls for server receipt verification, idempotent receipt processing and paginated purchase updates/restoration. RVS exposes separate sandbox/production paths; its response identifies product/receipt, purchase/test state and cancellation. HTTP 410 denotes a cancelled receipt. [IAP flow](https://developer.amazon.com/docs/in-app-purchasing/iap-implement-iap.html), [RVS specification](https://developer.amazon.com/docs/in-app-purchasing/iap-rvs-for-android-apps).

## Implemented helper

`billing/amazon_receipts.py` provides an HTTPS RVS transport and a transactional SQLite ledger for the proposed **one-time ENTITLED** Premium purchase. It is not subscription or consumable support. It:

- Pins the Amazon hostname, URL-encodes values, refuses redirects, bounds response bytes, sets a timeout and avoids propagating response errors/URLs that could contain the shared secret.
- Checks the expected receipt/SKU/type, explicit test markers, purchase date and cancellation state. A client purchase-success JSON alone cannot grant access.
- Rejects sandbox/LAT receipts in production, isolates ledger environments and binds each receipt to one Amazon user/SKU.
- Makes duplicate delivery idempotent and keeps permanent revocation tombstones for cancelled one-time receipts. A later repurchase needs a new receipt ID.
- Retains prior state on transient verification failure but requires callers to supply a verification-freshness cutoff for access checks. No unapproved offline grace duration is invented.

The helper has **14 synthetic transport/ledger tests**, run with `python billing/test_amazon_receipts.py`. They do not contact Amazon or prove sandbox purchases, provider identity binding, restore UI or Fire SDK behaviour. The transport is not exercised against a live RVS service without authorised receipts/configuration.

## Integration gates

Latest local implementation: `billing/verified_service.py` now supplies an
authenticated WSGI reference with operator-reviewed customer bindings, durable
grants, a fulfilment outbox, freshness and revocation checks. It is not deployed
or connected to the Android UI. `VerifiedFulfilment` is a tested coordination
component with no installed production adapters. See `billing/README.md` and
`docs/LIVE_APP_TESTING.md` for exact implemented boundaries and remaining gates.

1. Confirm the one-time Premium scope and exact approved Amazon SKU. Retrieve the actual app public key and verify the chosen pinned SDK version/dependencies. Do not invent product IDs or prices from design proposals.
2. Choose and configure a server/authentication design that binds the app user to the correct Amazon user ID. The helper is **not an HTTP service** and does not establish this identity. Do not expose `decide()` or accept client-posted RVS bodies as verified evidence.
3. Store the RVS developer shared secret only in server secret storage. It appears in the official RVS path: redact outbound proxy/access/APM logs, including URLs. Never place it in Android resources, command history, Git, exception messages or analytics. Keep receipt/customer IDs and the ledger private with appropriate retention/deletion and access controls.
4. Integrate actual SDK product discovery and localized store prices, purchase/pending/error/cancel states, restore pagination, user switching, durable fulfilment and verified entitlements. Add the approved freshness/reverification/revocation policy and notification processing. Preserve all free safety information.
5. Test real App Tester/RVS sandbox and Live App Testing flows on intended Fire devices: success, pending, interrupted/offline, duplicate callbacks, reinstall/restore, pagination, account changes, refunds/revocation and unavailable products. Retain actual receipts privately; publish only redacted evidence. Current tests do not satisfy this gate.
6. Review the newly introduced SDK/network/backend data handling, consent/disclosures and production security before enabling purchases or replacing the current APK. No service was provisioned, account/product created, secret obtained or paid action performed in this checkpoint.

Read-only console check on 11 December 2026: Garmentiva’s In-App Items page displayed `(0)` and “You have no in-app items. Add one today!” No product, SKU, price, purchase, key or account setting was created or changed. The saved app draft was left available. An approved product must still be configured before real purchase testing.

## SDK and unpublished product update — 11 December 2026

The owner approved registering the one-time test entitlement `garmentiva_premium_lifetime` at GBP4.99. Amazon accepted product amzn1.dex.title.452b7de12ac443edbb1c5c886f9046eb; the base price and display title persisted after reload. The product remains Incomplete, with Submit IAP disabled and no submission/publication. Description/icons remain unfinished pending a truthful validated feature offering. The actual Amazon-generated App Tester JSON was downloaded to store/test-catalog/amazon.sdktester.json; its default price is USD6.44 and GB mapping GBP4.99, with placeholder description/icon fields. It is preparation data, not a passed purchase test.

An isolated :amazon-iap library now compiles against SDK3.0.9 with real listener/product/purchase/restore mappings and the existing app public authentication key. Seven inbox/configuration tests and module lint pass (zero errors/warnings). It forwards unverified receipts and never grants or acknowledges fulfilment. The product app does not depend on the library. Current app no-purchase/privacy disclosures therefore remain accurate. Deployment/authenticated verification, durable client retries, verified fulfilment, real product UI and Fire App Tester/LAT checks remain open. See amazon-iap/README.md and store/amazon-premium-proposal.json.

## QA app integration update — 11 December 2026

The `.qa` variant now links the real SDK library through an app controller and a localized Premium panel. Loading product information shows only store-returned prices. Restore requests use the SDK bridge; empty, unverified, pending, failure and unavailable states never unlock access. A 20-second timeout prevents the UI remaining indefinitely busy. Leaving the panel detaches its UI callbacks. All purchase buttons remain disabled because no authenticated verification service is configured. Debug, store-preview and release variants use a disabled controller and exclude the SDK/public authentication key.

Automated UI-state simulations are distinct from real store callbacks. The connected Fire device already has Amazon App Tester. Optional sandbox instrumentation verifies the actual SDK mode and exercises discovery, restore and the purchase safety gate; it cannot authorize a production purchase. Runtime results are recorded separately when run. No real money purchase, receipt verification, fulfilment or LAT acceptance is claimed. The catalog and global sandbox property must be preserved/restored around each test session.

The SDK requires early lifecycle registration and both permission-protected IAP and DRM response receivers when license initialization is used to identify sandbox mode. These are included only in QA. See [IAP manifest/lifecycle requirements](https://developer.amazon.com/docs/in-app-purchasing/iap-implement-iap) and [DRM receiver requirements](https://developer.amazon.com/docs/in-app-purchasing/drm-android). Early registration does not query the store customer; loading Premium initiates that request.

## Successful sandbox purchase and restoration

The Fire API28 App Tester follow-up passed three SDK cases, including an actual SUCCESSFUL purchase response, subsequent restoration and an unverified receipt retained without Premium access. Four focused Premium UI checks cover unavailable, pending, unverified, restore and disabled purchase states. App Tester catalog bytes and the sandbox property were restored, and the personal product identity remained unchanged. Exact APK hashes and original instrumentation are retained in `deliverables/validation/release-followup`.

The opt-in instrumentation uses UNAVAILABLE only to reject its own synthetic QA-SKU receipts, rather than acknowledging FULFILLED. The app/adapter does not grant entitlements or acknowledge content delivery. Production verification/authentication, durable retries, verified fulfilment, final Premium benefits and LAT remain blocked. No real-money purchase or published IAP was enabled.
