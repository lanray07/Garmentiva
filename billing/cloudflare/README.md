# Cloudflare billing backend — free LAT pilot

## Test-record deletion follow-up — 13 December 2026

Current Worker version: `cd226c4c-977f-42b0-98c8-9b8bee2e6cf7`.
The authenticated test-only deletion route is implemented; production refuses it.
All 54 local synthetic Worker tests and two hosted unauthenticated deletion
refusals pass. No live signed-in deletion or purchase was performed. Remote
bindings/grants remain zero and Workers Free was rechecked. Request-limit
metadata is retained; production retention/deletion still needs review. See
[the endpoint and mobile contract](../../docs/TEST_BILLING_DELETION.md).

## Prior main-package LAT deployment — 12 December 2026

Worker version `3f8608df-7645-4d0b-9b54-3b5f612de551` uses the separately approved commercial LAT public client with APP_VARIANT=commercial and LAT receipt rules. The QA profile remains intact, but its audience is no longer accepted by this endpoint. Workers Free was rechecked; previews/observability remain disabled. The existing encrypted RVS_SECRET binding is still present; no value was read or transferred. All 49 local synthetic backend cases and three hosted rejection/relay checks pass. Remote readback shows zero bindings and zero grants. Main-package positive sign-in, beta receipt verification, purchase, restore and actual SDK fulfilment remain unvalidated. Earlier QA-active statements below retain their historical scope. See [current Android integration](../../docs/PRODUCTION_AMAZON_BILLING.md).

Workers/D1 stay on the existing Free plan. No paid service, Zero Trust activation,
payment method or overage authorization is used. The selected identity is free
Login with Amazon (LWA), with public-client PKCE in isolated Android QA. See
[the implemented flow and registration handoff](../../docs/FREE_AUTHENTICATION.md).

## Actual staging

A dedicated EU D1 database is migrated. Worker version
`7b46e0ea-b8e9-47e8-bad0-9b04210ace6e` is deployed at
`https://garmentiva-billing-lat.lanraybanks.workers.dev` with the saved dedicated
Amazon QA public client. Previews/observability remain disabled. No LWA client secret is used. The owner
approved storing the existing RVS key as an encrypted Worker secret; its value
was not exported into chat, Git or APKs. Hosted negative checks, provider Cancel and Fire
setup checks passed. Actual Fire PKCE, hosted verification, logout/re-sign-in and
restart now pass. RVS remains unvalidated. Outbound requests use manual redirect
mode and reject non-success responses; see ../../deliverables/validation/live-amazon-sign-in.
Purchases and unvalidated scanner recognition stay disabled. See
`../../docs/FREE_AUTHENTICATION.md` for current evidence and exact client settings.

## Identity and API boundary

The active `AUTH_PROVIDER=amazon-lwa` QA deployment requires LAT mode, an exact configured public client ID,
a pinned Worker origin and D1. Every authenticated request validates its opaque
bearer with Amazon's HTTPS token-info endpoint, checking issuer, exact audience,
subject and remaining expiry. No redirect, stale cached identity or client-chosen
subject is accepted. A durable pilot throttle runs before provider work. Limits,
provider/network failures or missing configuration never bypass verification.
Token-info URLs contain a bearer: do not log URLs/errors or enable tracing/APM
that retains them. Amazon/platform privacy handling still needs release review.

The archived Access adapter requires an explicit `cloudflare-access` provider,
runtime Access context and signed JWT validation. It is not a fallback and its
billing-dependent activation proposal remains on hold. Subjects are namespaced
by provider/client. Neither an LWA user ID nor a posted IAP customer ID proves
ownership of a purchase. Trusted operators must review bindings independently;
no public route creates or moves them.

POST JSON endpoints are `/v1/session`, `/v1/receipts/verify`, `/v1/entitlement`,
`/v1/fulfilments` and `/v1/fulfilments/ack`. Verify/ack accept exactly
`{"receipt":"..."}`; session/entitlement accept `{}`. Outbox accepts
`{}` or a validated `{"after":"receipt"}` continuation. Session validation needs no RVS
secret and cannot grant Premium. Invalid/oversized JSON rejects before identity
provider work. RVS uses the environment pinned in server configuration, never a
client-selected mode/customer/SKU. LAT requires beta receipts from live RVS;
production rejects test/beta receipts in the archived reference adapter.

GET `/oauth/amazon/callback` is the fixed HTTPS-to-QA-app callback relay. It checks
state/code shape and duplicate/foreign parameters, emits no external content and
exchanges/stores no tokens. It does not authenticate an API request or grant an
entitlement. This endpoint also remains unavailable until LWA is configured.

D1 primary-first sessions and atomic batch transactions maintain immutable
reviewed bindings, durable grants, revocation tombstones and a pending fulfilment
outbox. Five-minute grant freshness remains mandatory. `CLIENT_REPORTED` means
the client reports calling Amazon's void fulfilment notifier after actual durable
benefit delivery; it is not an Amazon acknowledgement. QA Android transport is installed; actual benefit delivery
adapters and real FULFILLED/LAT RVS evidence remain missing.

## Local checks

Node 24 is required:

```
npm ci --ignore-scripts
npm test
npm run check
```

Signed synthetic JWT, mocked HTTPS providers, real local SQLite and a D1 API shim
exercise validation/SQL. They are not hosted Access/LWA/RVS or purchase tests.
The dry run bundles only. `store/lwa-registration-proposal.json` has the exact
reviewable free registration fields. Keep client ID identical on QA and Worker;
no LWA client secret belongs in this public-client flow. Configure RVS_SECRET
only in Worker secret storage after the separate billing/privacy review.

## Release gates

Validate actual browser/code return/cancel/replay/expiry/logout on Fire and Free
CPU/quota behavior before enabling any target. Finish independent Amazon customer
binding, durable Android retries, actual paid benefit delivery, RVS/fulfilment,
IAP metadata and test state, remote retention/deletion, provider/SDK disclosures,
translation safety review, approved signing and the LAT scenario matrix. The QA
application ID/callback is not a registered production candidate. No invites or
store submission are authorized by provisioning code.

## Authenticated receipt transport follow-up

QA now includes a fixed-HTTPS adapter and an encrypted foreground retry journal.
Five Fire transport/journal cases and three purchase-gate cases passed; the billing
module has 20 passing tests and Worker has 38. The server returns a hashed owner
handle and trusted customer binding for exact response matching. The original
provider subject is not returned to the app. No route creates a customer binding.

RVS_SECRET presence was verified in the dashboard after reload and by CLI name/type
only. The active version includes the previous code plus that secret binding.
No actual LAT/RVS receipt, Premium benefit or fulfilment has passed. Purchases and
unvalidated recognition stay off. See `AUTHENTICATED_RECEIPT_TRANSPORT.md` in docs
and `deliverables/validation/authenticated-receipt-transport` from repository root.

## Inactive commercial identity preparation

The local verifier also supports explicitly configured commercial LAT/production
contracts with a distinct public client, fixed main-package callback and pinned
environment/host. 47 synthetic backend tests and a bundle check pass. The example
production configuration is inactive and has unusable placeholders. It has not
been deployed; the active LAT Worker/version above is unchanged. No production
resource, credential transfer, binding, purchase or benefit has been created.
See `docs/PRODUCTION_AUTHENTICATION.md` and the validation packet under
`deliverables/validation/commercial-auth-preparation` from repository root.

## Pending outbox recovery follow-up

The Free Worker now returns one authenticated recovery hint per page, with a
validated continuation cursor. Stale pending rows remain discoverable but require
fresh RVS verification; listing cannot refresh entitlement or acknowledge work.
The QA foreground pump stages matching customer/owner hints in its encrypted
journal before advancing. See `docs/OUTBOX_RECOVERY.md` from the repository root.
43 Worker tests and 11 scoped Fire checks passed (four new synthetic recovery
cases, one live unbound-outbox check and six prior transport regressions).
Bound purchasing-account recovery, real Premium delivery and fulfilment remain
unvalidated. No binding, purchase, benefit, acknowledgement or submission occurred.
The RVS secret name/type remains present after deployment; its value was not read.
