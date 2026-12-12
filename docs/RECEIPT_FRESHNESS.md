# Receipt freshness and revocation validation

On 12 December 2026, the Worker freshness predicates were tightened to require
`now - 300000 <= verified_at <= now`. A future-dated stored grant can no longer
permit entitlement access or acknowledgement. A fresh authenticated RVS check
can replace its timestamp; outbox discovery alone still cannot grant access.

49 local backend tests pass against synthetic identities/mock providers and real
SQLite, including future-date rejection and an actually interleaved delayed
successful RVS response after a newer revocation. The revocation tombstone wins:
access stays inactive, acknowledgement rejects and pending delivery stays empty.
This tests the server protocol, not a live Amazon purchase or device fulfilment.

The existing LAT Worker was updated to version
`7b46e0ea-b8e9-47e8-bad0-9b04210ace6e`. Its QA client, host, EU D1 binding,
Free-plan configuration, disabled previews and disabled observability are retained.
No paid plan, overage, new database or credential transfer was requested. The
existing encrypted `RVS_SECRET` name/type was confirmed through Wrangler without
reading its value. The inactive production example remains unused. The deployment
also carries the previously locally tested identity-isolation contracts, with
QA still the default. No commercial client or production service was activated.

Four hosted rejection checks passed: GET requires POST; session and receipt
verification reject unauthenticated requests; oversized JSON rejects before
identity work. All have `Cache-Control: no-store`. The first default Python
user-agent request received edge HTTP 403/error 1010. An explicitly identified
Garmentiva QA probe reached the Worker; no edge security setting was changed.
These probes do not test authenticated mobile sign-in against the new version,
RVS_SECRET validity, a real LAT receipt, purchase/restore, benefits or fulfilment.

Raw local test output, dry-run/deployment logs, sanitized hosted observations and
source hashes are retained in `deliverables/validation/receipt-freshness/`.
All 17 launch languages, human safety review, scanner accuracy/rights, trusted
customer binding, actual Premium delivery, real LAT billing and the remaining
commercial acceptance requirements still block submission. Scanner recognition
and purchases remain disabled.
