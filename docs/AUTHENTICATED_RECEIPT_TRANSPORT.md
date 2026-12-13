# Authenticated Android receipt transport and retry journal

Historical QA implementation notes follow. The shared main-package LAT adapter
and its limited CSV test capability are described in
[current integration](PRODUCTION_AMAZON_BILLING.md). The subsequent
[test-record deletion path](TEST_BILLING_DELETION.md) does not authorize sales or
replace the remaining commercial release gates.

Developer QA only. Purchases, benefit unlock and fulfilment remain disabled.
The ordinary debug, store preview and release variants exclude this implementation.

## Installed path

The existing QA Amazon SDK listener now hands restore receipts to the verification
pump after an authenticated owner preflight. The preflight must complete before
requesting SDK restoration: without an authenticated owner, no raw callback is
attributed to a new app account. Store customer changes invalidate in-flight work.
The actual SDK must report non-sandbox mode; App Tester receipts cannot enter this
LAT transport. The dedicated App Tester instrumentation still tests the isolated
bridge separately under its explicit SANDBOX guard.

The Worker session response includes a SHA-256 handle of the authenticated
provider/client/subject namespace and the operator-bound store customer, or null.
The handle is a client correlation value, not an ownership proof or an operator
binding identifier. D1 continues using the full server-authenticated namespace.
No client route creates a binding. Receipt responses identify that same handle,
customer, receipt, SKU and server-selected environment. The Android adapter requires
all of them to match before constructing an in-memory VerifiedDelivery.

All requests use fixed HTTPS paths on the configured QA origin, reject redirects,
require no-store JSON, bound request/response sizes and timeouts, and use the app's
encrypted current OAuth state. No token, receipt, account identifier or provider
exception is logged. A changed/expired/cleared session invalidates a captured
credential before and after a request. HTTP errors cannot become verified delivery.

## Durable work and recovery

A separate Android Keystore AES-GCM namespace encrypts receipt retry work. The
original OAuth preference name, key alias and authenticated encryption context
are preserved. Each entry belongs to one server-authenticated account handle and
one SDK customer. Duplicates preserve backoff; cancellation supersedes delayed
success. The journal has a bounded 64-entry capacity and encrypted byte budget.
Persistence failure cannot produce an acknowledgement or a benefit.

Queue read/modify/write operations share a process gate across instances. Sign-out
and local deletion use that gate, invalidate live jobs, then remove encrypted
billing work. An enqueue rechecks its session guard while holding the gate, so a
stale callback cannot re-create cleared work. Amazon restore remains the source
for recovering store transactions after local deletion/reinstallation.

Retries run while the QA activity is foreground and the current SDK customer has
been confirmed. The pump coalesces wakes for 30 seconds, polls every 120 seconds,
and attempts at most two due receipts per round. Exponential delays are bounded
between 30 seconds and one hour. A restarted app recovers encrypted entries when
store discovery/restore is resumed. There is no background timer or paid scheduler.
Account/customer mismatches remain isolated. Server Free quotas/throttles continue
to apply; they never fall back to unauthenticated access or a paid tier.

An ACTIVE receipt is retained as delivery-required work. This marker is not an
entitlement. No real Premium benefit adapter is installed, no SDK FULFILLED call
is made, and no server acknowledgement is sent. A server-confirmed REVOKED result
can remove its exact matching retry entry. Stale results cannot replace newer
cancellation/retry work.

## Validation and remaining gates

Six deterministic journal tests cover restart, account/customer isolation,
backoff, stale cancellation results, undelivered work, storage failure and bounds.
The billing module has 20 tests in total. Backend tests cover stable opaque
account handles, changed users and matched verified receipt metadata in addition
to the existing authenticated RVS/outbox cases. Synthetic server cases are not
live purchase or fulfilment evidence.

Optional Fire instrumentation is compiled with amazonLiveAuthTesting=true and
the reviewed public host/client properties. Run QaReceiptTransportTest with its
explicit current expected count; do not run the unconfigured default suite against
that configured APK. Most tests use billing_test encrypted preferences and restore fixture bytes.
The expiry regression temporarily installs synthetic expired state into normal QA
encrypted stores and restores their original ciphertext in finally. It does not
touch the personal app, export credentials or exercise real provider expiry.
Live checks require the real signed-in, currently unbound QA account. No synthetic
receipt is submitted as a real purchase or used to unlock a benefit.

The QA pump also stages authenticated pending server rows through bounded outbox
pagination. These are unverified hints, including stale pending rows; they cannot
grant access or acknowledge delivery. See `OUTBOX_RECOVERY.md` for the contract,
identity fences and remaining bound-account recovery test requirement.

The approved RVS secret is configured server-side. Still required: trusted
operator ownership binding/recovery,
actual LAT receipts, real Premium benefit delivery and idempotent fulfilment,
expiry/account-switch/device tests, reviewed privacy retention/deletion, independent
safety translations and approved recoverable release signing. Do not submit the
QA package or present this transport as completed billing.

A subsequent physical Fire App Tester run validated a restored synthetic store
receipt against Amazon RVS Cloud Sandbox. See `RVS_CLOUD_SANDBOX.md`. Its non-secret
placeholder and sandbox identity are isolated from this authenticated LAT
transport; it does not validate the configured production key or close LAT gates.
