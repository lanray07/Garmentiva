# Isolated Amazon SDK bridge — not linked into the product

This Android library compiles against the pinned official `com.amazon.device:amazon-appstore-sdk:3.0.9` dependency. Maven Central metadata checked on 11 December 2026 lists 3.0.9 as release/latest. Only the isolated `:app` QA variant depends on this library; debug, storePreview and release exclude it. A QA-only product availability/restore screen is implemented. No SDK or entitlement unlock has been added to the shipping APK.

The adapter registers the actual SDK listener, obtains customer data and store-localized product title/price, forwards purchase statuses including pending, and pages through purchase restoration (`reset=true`, subsequent pages `false`). It accepts only the exact configured ENTITLED SKU/customer, rejects stale request bindings, clears unverified receipts on account changes and suppresses duplicate forwarding. Cancellation supersedes stale local success. Every receipt stays explicitly unverified. Consumers must durably retry/verify receipts and refresh current-customer state at the appropriate lifecycle point.

Owner approval defaults false and verification-service readiness defaults false. A public authentication key is also required. The existing app's public `AppstoreAuthenticationKey.pem` was downloaded from its Amazon console into this library's assets; it is not a private signing key or RVS shared secret. Its source/hash receipt is in `deliverables/validation/AMAZON_PUBLIC_KEY_RECEIPT.json`. No key/account setting was changed.

Build and check:

```powershell
./gradlew.bat :amazon-iap:testDebugUnitTest :amazon-iap:assembleDebug :amazon-iap:lintDebug
```

Seven JVM unit cases passed and current module lint has zero errors/warnings. These cases test the unverified receipt inbox/configuration gate, not live SDK purchase callbacks. SDK mapping and manifest compile successfully, but actual Fire App Tester/LAT purchase/restore/pending/account-change behaviour is untested.

Before enabling production billing, connect an authenticated verification service and durable verified entitlement store, implement verified fulfilment acknowledgement/retries, production purchase UI and product-lifecycle UX, review all SDK/network/privacy requirements, and test the full real Fire flow. Never treat `SUCCESSFUL`, a local Boolean, `AwaitingVerification` or `RestoreComplete` as an entitlement. A runtime-ready bridge is not claimed by compilation or fake receipts. See [server foundation](../docs/AMAZON_BILLING_FOUNDATION.md) and [review-only product proposal](../store/amazon-premium-proposal.json).

The bridge initializes license checking before reading the SDK mode, and the manifest declares Amazon package visibility. An explicit test-only purchase gate additionally requires the SDK itself to report SANDBOX. The app controller leaves that gate false. Optional instrumentation is compiled with `-PamazonSandboxTesting=true`; it targets only `.qa` and asserts SANDBOX before discovery/restore checks. This is separate from any paid transaction, entitlement verification, fulfilment or LAT certification.
