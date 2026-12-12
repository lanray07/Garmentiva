# Amazon restore correlation and retry validation

Each explicit restore now captures its customer, a bounded opaque correlation identifier and its own receipt-deduplication inbox. Pagination shares that batch. An unchanged unverified receipt can be replayed once in a new restore attempt, allowing verification to retry after an earlier failure. The shared inbox retains cancellation tombstones, so a stale success cannot resurrect a cancelled receipt.

QA starts an explicit UUID-scoped restore only after authenticated preflight. Receipt and completion callbacks must match that scope. Account changes, new attempts, sandbox transitions, errors and lifecycle transitions clear its owner/context. A correlation identifier is callback routing, never ownership or entitlement proof. Purchase callbacks remain unscoped; purchases stay disabled.

Validation on 12 December 2026:

- 25 module JVM cases passed, including five new batch replay/cancellation/customer/correlation cases. An initial receiver-shadowing defect caused three failures; the qualified outer customer fixed them. Both failure and final XML records are retained.
- Configured QA and sandbox instrumentation compiled. QA lint: zero errors, 130 warnings. Amazon library lint: zero errors/warnings.
- Three actual Fire API28 App Tester cases passed, including two explicitly correlated restores and replay of an unchanged receipt after positive Cloud Sandbox verification. The purchase callback was `ALREADY_PURCHASED`, not a fresh successful purchase.
- RVS Cloud Sandbox returned HTTP200 for the test entitlement. Exact receipt/SKU/type/date/cancellation/test flags were checked. Sanitized boolean evidence is retained; customer identifiers and raw receipt tokens are not published.
- The local App Tester catalog and prior global sandbox property were restored. No real-money transaction or SDK FULFILLED notification occurred.

These are App Tester/Cloud Sandbox results. Live LAT purchase, restore, verified benefit delivery, SDK FULFILLED and server acknowledgement remain untested. The authenticated production binding, recovery and actual Premium delivery path are not complete. See [evidence](../deliverables/validation/scoped-restore/README.md) and [LAT blockers](AMAZON_LAT_PREPARATION.md).
