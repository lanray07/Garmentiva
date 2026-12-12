# Cloudflare billing backend — private LAT pilot

Selected on 12 December 2026 in place of the earlier proposed Supabase backend.
The dedicated D1 database and private Worker version are now staged; there is no
public target or configured Access application/RVS secret. See
[the actual hosted state and mobile handoff](../../docs/CLOUDFLARE_HOSTING.md).
The Android purchase UI and scanner remain disabled.

The owner requires [free-only infrastructure](../../docs/FREE_ONLY_HOSTING.md).
The Zero Trust activation checkout was exited without submitting it. Access
setup below is on hold; do not add billing, authorize overages or expose this
Access-dependent handler without a validated replacement authentication path.

## Components

- **Workers** runs the authenticated receipt API in `src/worker.js`.
- **D1** holds reviewed customer bindings, grants and the fulfilment outbox.
  A grant and its pending acknowledgement share one atomic record; multi-statement
  changes use [D1 batch transactions](https://developers.cloudflare.com/d1/worker-api/d1-database/).
  Each request starts a primary-first session to avoid stale replica reads.
- **Worker secrets** holds `RVS_SECRET`. The secret appears in Amazon's URL, so
  logs, tracing and third-party request instrumentation must not retain that URL.
- **Cloudflare Access** protects the private tester pilot. The handler requires
  the runtime's [Access context](https://developers.cloudflare.com/workers/configuration/cloudflare-access/)
  and also validates the signed application JWT using pinned issuer, audience,
  RS256 key set, validity period, subject and user email. A header alone is not
  authentication. Subjects are namespaced by issuer and audience, not by email.

Access is a **private pilot** identity solution here. QA-only mobile sign-in source
now implements browser PKCE, resource indicators, encrypted state, refresh and
local logout, but live provider/device flows are not validated. Public-release
identity integration and account recovery remain open. Do not embed an Access
service token in the app. An Access subject
still does not prove ownership of an Amazon IAP customer ID. Bindings require an
independent reviewed process; there is no public self-link endpoint.

All API paths are POST JSON: `/v1/session`, `/v1/receipts/verify`, `/v1/entitlement`,
`/v1/fulfilments`, `/v1/fulfilments/ack`. Verification/ack accept exactly
`{"receipt":"..."}`; the session and two read routes accept `{}`. Session
verification does not require an RVS secret and never grants a paid entitlement. The client cannot choose
customer, SKU, environment, price or verification result. Records have a five-minute
freshness window; stale records do not grant access or permission to fulfil.

`CLIENT_REPORTED` records a client's report that it invoked Amazon's void notifier
after actual durable Premium delivery. It is not confirmation from Amazon. The
Android `VerifiedFulfilment` coordinator still has no installed transport/delivery
adapters, and no actual FULFILLED call or hosted receipt has been tested.

## Local validation

Node 24 is required for the SQLite-backed synthetic integration tests.

```
npm ci --ignore-scripts
npm test
npm run check
```

Tests use real signed synthetic JWTs, local SQLite and a D1 API shim. They execute
the production SQL/transactions but do not certify hosted D1, Access or RVS.
`npm run check` bundles a dry run; it does not deploy or provision anything.
Wrangler and JOSE versions are pinned with a lockfile. Untracked local data lives
under `.wrangler`; real local secrets belong in ignored `.dev.vars`.

## Hosted setup still required

1. Select the owner's Cloudflare account and review the applicable plan/costs.
   Do not create a paid resource or change account-wide Access settings implicitly.
2. The dedicated LAT D1 database and migration are staged and remotely checked.
   Use a separate Worker/database,
   secret and Access application for production. Review location/jurisdiction,
   backup/recovery and data retention/deletion requirements.
3. Create an Access application/policy limited to approved pilot testers. Protect
   **all** invocation domains and previews. Replace issuer/AUD placeholders. Keep
   `workers_dev` and preview URLs disabled until protection is verified. Test that
   direct/bypass/service-binding invocations and service tokens fail closed.
4. Configure the RVS secret through Worker secret storage. Add ingress/WAF abuse
   limits before authentication/JWKS work. Application per-account limits are not
   a replacement for edge limits. Keep sensitive request logging disabled/redacted.
5. Provision only independently reviewed pilot customer bindings through a trusted
   operator process. Account identifiers use `issuer|audience|Access-subject`.
   Never derive Amazon identity from that subject or accept a client-posted ID.
6. Revalidate the real authenticated purchase, actual feature delivery, outbox retry,
   refund/revocation, offline and account-change flows in the LAT test plan.
7. Review the exact candidate and obtain deployment/distribution authorization
   where required. This source preparation does not publish or invite testers.

`BILLING_ENVIRONMENT=lat` uses Amazon's live RVS endpoint but requires a beta receipt
for an ACTIVE result. Production rejects beta/test receipts. The fixed approved
SKU is `garmentiva_premium_lifetime`. No receipt in this implementation bypasses
those environment rules to accommodate testing.
