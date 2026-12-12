# Authenticated pending-receipt recovery

The QA app can discover pending server receipt work after its local encrypted
journal is lost. This is recovery staging only: no Premium entitlement, benefit,
Amazon FULFILLED call or server acknowledgement is installed by this change.

`POST /v1/fulfilments` accepts `{}` for the first page or `{"after":"receipt"}`
for a continuation. The authenticated server binding selects the customer;
clients cannot select an account, customer, SKU or environment. Each response
contains at most one receipt and a matching continuation cursor or explicit null.
The server reads one additional row to determine whether another page exists.
Control characters, malformed cursors and unexpected stored product identifiers
fail closed. One row keeps the response below Android's 64 KiB limit, including
the repeated receipt cursor and maximum supported identifier lengths. An explicit
encoded-byte check also rejects oversized responses for unusual stored Unicode.

Pending ACTIVE rows remain discoverable when their old verification is stale.
`requires_verification: true` identifies them as hints. Revoked or acknowledged
rows are excluded. Entitlement access and acknowledgement still require a fresh
server verification; listing a row never calls RVS, refreshes its verification
time or changes its acknowledgement. No public customer-binding route is added.

The Android parser checks the exact authenticated account/customer, LAT mode,
literal verification flag, SKU, identifier limits, page size and cursor progress.
It creates only UnverifiedReceipt values. The foreground pump requires the SDK
customer to match the trusted server customer, persists each hint in the encrypted
journal, then advances its in-memory cursor. Persistence failure leaves the cursor
unchanged. Identity/lifecycle changes reset pagination; restart replays safely
from the first page. Duplicate hints preserve retry backoff and cannot overwrite
a newer cancellation. Explicit logout/deletion still clear local retry work.

One page is requested per foreground round, subject to the existing 30-second
wake coalescing and 120-second polling. At most two queued receipts are verified
per round. An outage, invalid page, full journal or Free-tier limit cannot grant
access. SDK restore remains necessary for store transactions not represented by
a pending server row, including already acknowledged receipts.

Synthetic schema/queue and SQLite-backed server tests cannot establish real
customer ownership, bound-account reinstall recovery, RVS success or benefit
delivery. Those remain LAT blockers alongside safety review, privacy review and
release signing. Unvalidated recognition and purchases stay disabled.

For the scoped Fire checks, compile the QA app and runner with
`amazonLiveAuthTesting=true` and the reviewed public LAT origin/LWA client
properties. Complete real tester sign-in first. Run
`python scripts/run_device_validation.py --serial G001KT0620330AWU --name authenticated-outbox-recovery --class-filter com.garmentiva.app.QaOutboxRecoveryTest,com.garmentiva.app.QaReceiptTransportTest --expected-tests 11`.
The five outbox cases include four synthetic schema/queue cases and one live
unbound-account check. Six existing transport cases are repeated regressions.
An additional one-case post-deployment run repeats the live case; it is not a
twelfth unique test. Do not run the unconfigured full suite against stored auth.

Before claiming bound-account recovery, test the exact LAT candidate with a
reviewed customer binding and real receipt: verify, lose only the isolated local
retry journal, restart, recover across all pages, reverify and deliver the actual
durable benefit. Repeat with stale verification, offline/rate limits, full or
failed local storage, refund, logout, account switch and interruption around
delivery/notify/ack. None of those positive bound-account journeys is certified
by an empty-outbox response.

QA lint passed with zero errors and 129 warnings. The 16 native EN/FR
screenshots and two icons also passed submission-asset validation.
