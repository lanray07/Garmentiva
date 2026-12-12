# Cloudflare billing backend — free LAT pilot

Workers/D1 stay on the existing Free plan. No paid service, Zero Trust activation,
payment method or overage authorization is used. The selected identity is free
Login with Amazon (LWA), with public-client PKCE in isolated Android QA. See
[the implemented flow and registration handoff](../../docs/FREE_AUTHENTICATION.md).

## Actual staging

A dedicated EU D1 database is migrated. Worker version
`93e81158-7d1a-43ca-ae72-1c22b4042273` is deployed at
`https://garmentiva-billing-lat.lanraybanks.workers.dev` with the saved dedicated
Amazon QA public client. Previews/observability remain disabled. No secret was
revealed; RVS secret is absent. Hosted negative checks, provider Cancel and Fire
setup checks passed. Actual Fire PKCE, hosted verification, logout/re-sign-in and
restart now pass. RVS remains unvalidated. Outbound requests use manual redirect
mode and reject non-success responses; see ../../deliverables/validation/live-amazon-sign-in.
Purchases and unvalidated scanner recognition stay disabled. See
`../../docs/FREE_AUTHENTICATION.md` for current evidence and exact client settings.

## Identity and API boundary

`AUTH_PROVIDER=amazon-lwa` requires LAT mode, an exact configured public client ID,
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
`{"receipt":"..."}`; the others accept `{}`. Session validation needs no RVS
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
benefit delivery; it is not an Amazon acknowledgement. Android transport/delivery
adapters and real FULFILLED/RVS evidence remain missing.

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
