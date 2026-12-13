# Authenticated test purchase-record deletion

The QA/LAT implementation adds a separate action after verified sign-in, with a
localized irreversible-deletion confirmation. Local garment deletion remains a
separate operation. All 17 language drafts include the new copy; none is a human
translation approval.

`POST /v1/test-account/delete` requires the existing authenticated provider session,
JSON content type, and exactly `{"confirmation":"DELETE_TEST_BILLING_DATA"}`.
The server derives ownership exclusively from the verified provider identity.
There is no account/customer selector. Production mode refuses this test route.

A primary-session D1 batch deletes matching grants/outbox rows and the immutable
customer link together. Other accounts/environments are untouched. Missing rows
are a successful idempotent result. An RVS request that was already in flight
cannot insert after the binding is deleted. A failed transaction rolls everything
back. This guard applies while the binding remains absent; a subsequent independently
reviewed re-link is a new ownership operation. No RVS verification, refund,
purchase or Amazon-account deletion is performed.

The minimal request-limit row and shared provider throttle remain. Their
retention/cleanup and provider backup/log practices still require review. This
is deliberately not represented as complete personal-data erasure or commercial
privacy compliance. A production deletion policy remains blocked.

The client accepts only an exact HTTP 200 / DELETED / lat response over the
existing pinned, no-store HTTPS transport. During deletion, a process gate stops
new receipt verification/delivery, invalidates existing jobs and clears local
receipt/delivery work. Completion uses a separate main-thread handler so closing
the sign-in panel cannot strand that gate. A successful response clears a local
session only if it is still the same captured credential; another session cannot
be cleared by a stale result. Failed/uncertain requests can be retried after
sign-in. Process termination cannot preserve an access lease.

The feature does not establish trusted ownership or make the SKU sale-ready.
Successful deletion removes the reviewed store link; future test restoration
requires independent ownership review again. Recognition and checkout stay off.

Validation is recorded separately. Synthetic server/Android protocol tests are
not live signed-in deletion, main-account sign-in, purchase or fulfilment evidence.
The current signed candidate was rebuilt and passed five emulator guard checks.
The preceding configured candidate and results are preserved in dated history.
