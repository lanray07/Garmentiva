# Isolated Amazon SDK bridge — not linked into the product

This Android library compiles against the pinned official `com.amazon.device:amazon-appstore-sdk:3.0.9` dependency. Maven Central metadata checked on 11 December 2026 lists 3.0.9 as release/latest. Only the isolated `:app` QA variant depends on this library; debug, storePreview and release exclude it. A QA-only product availability/restore screen is implemented. No SDK or entitlement unlock has been added to the shipping APK.

The adapter registers the actual SDK listener, obtains customer data and store-localized product title/price, forwards purchase statuses including pending, and pages through purchase restoration (`reset=true`, subsequent pages `false`). It accepts only the exact configured ENTITLED SKU/customer, rejects stale request bindings, clears unverified receipts on account changes and suppresses duplicate forwarding. Cancellation supersedes stale local success. Every receipt stays explicitly unverified. Consumers must durably retry/verify receipts and refresh current-customer state at the appropriate lifecycle point.

Owner approval defaults false and verification-service readiness defaults false. A public authentication key is also required. The existing app's public `AppstoreAuthenticationKey.pem` was downloaded from its Amazon console into this library's assets; it is not a private signing key or RVS shared secret. Its source/hash receipt is in `deliverables/validation/AMAZON_PUBLIC_KEY_RECEIPT.json`. No key/account setting was changed.

Build and check:

```powershell
./gradlew.bat :amazon-iap:testDebugUnitTest :amazon-iap:assembleDebug :amazon-iap:lintDebug
```

The historical bridge packet has seven JVM inbox/configuration cases. The current
module has 25 passing cases: seven inbox, six durable-journal, seven verified-
fulfilment protocol and five restore-batch cases. These cases test the unverified receipt inbox/configuration gate, not live SDK purchase callbacks. SDK mapping and manifest compile successfully, but Fire App Tester discovery, purchase/restore and the purchase safety gate now pass on API28. LAT, pending and account-change behaviour remain untested.

Before enabling production billing, finish trusted customer bindings, valid live
LAT/RVS receipts, durable Premium benefit delivery, verified fulfilment/outbox
recovery and production purchase UX, then review privacy and test the full flow.
QA authenticated transport and an encrypted foreground retry journal are installed;
see [their implementation and test limits](../docs/AUTHENTICATED_RECEIPT_TRANSPORT.md). Never treat `SUCCESSFUL`, a local Boolean, `AwaitingVerification` or `RestoreComplete` as an entitlement. A runtime-ready bridge is not claimed by compilation or fake receipts. See [server foundation](../docs/AMAZON_BILLING_FOUNDATION.md) and [review-only product proposal](../store/amazon-premium-proposal.json).

The bridge initializes license checking before reading the SDK mode, and the manifest declares Amazon package visibility. An explicit test-only purchase gate additionally requires the SDK itself to report SANDBOX. The app controller leaves that gate false. Optional instrumentation is compiled with `-PamazonSandboxTesting=true`; it targets only `.qa` and asserts SANDBOX before discovery/restore checks. This is separate from any paid transaction, entitlement verification, fulfilment or LAT certification.

## Verified Fire App Tester follow-up

Three real SDK checks passed on Fire API28 with SDK3.0.9. The purchase response was **SUCCESSFUL**, restoration completed, and the receipt remained unverified in the inbox. No Premium access or FULFILLED acknowledgement was granted. Only opt-in instrumentation may enable the sandbox transaction gate, and both test and bridge require the actual SDK to report SANDBOX. The app purchase button remains disabled.

Run `./gradlew.bat -PtranslationPreview=true -PamazonSandboxTesting=true :app:assembleQa :app:assembleQaAndroidTest`, then `python scripts/run_amazon_sandbox_checks.py --serial <physical-Fire-serial> --name amazon-sandbox`. The wrapper opens the installed tester normally before SDK calls, merges only the approved SKU and restores the prior catalog bytes and global sandbox property in finally. Do not run another App Tester session concurrently. Android background-service restrictions require the tester to be opened; no background whitelist is applied. Store discovery starts after license initialization without waiting for a DRM response. The harness acknowledges observed test purchase/outcome dialogs, and rejects only this QA SKU’s synthetic receipts with **UNAVAILABLE** to prepare/clean fixtures. It never notifies FULFILLED and never grants an entitlement. Existing other-app transactions are not deleted.

Evidence: `deliverables/validation/release-followup/amazon-sandbox-purchase-restore`. These are App Tester tests, not real-money transactions, live RVS, verified server entitlements, full Fire certification or LAT.

The current restore scope and replay checks, including actual Fire App Tester evidence and remaining live LAT limitations, are described in [restore correlation](../docs/RESTORE_CORRELATION.md).

## Main-package LAT integration

The opt-in `lat` variant now also depends on this module, using the main package,
a separate approved public identity and the existing Free LAT verifier. Its real
CSV test capability is committed before the guarded SDK notifier and server
reporting path. Checkout and automatic recognition stay disabled. Seven Android
delivery/parser cases, three App Tester cases (including actual sandbox FULFILLED
refusal), and five configured signed-emulator setup/negative checks pass. These
are not live LAT purchase or verified-fulfilment results. See
[the current integration and blockers](../docs/PRODUCTION_AMAZON_BILLING.md).
