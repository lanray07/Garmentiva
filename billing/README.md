# Authenticated receipt service reference

This is tested local server code, **not a deployed billing service**. No real RVS
secret, identity provider, customer binding or production fulfilment is configured.
The Android purchase UI remains disabled. See [LAT requirements](../docs/LIVE_APP_TESTING.md).

`verified_service.application_from_environment()` is a WSGI application factory.
Set `PYTHONPATH` to this directory on a server. Configure the commented
server variables in `.env.example` through a secret manager; the factory does not
load `.env` files or start a public development server. Configure a documented
HTTPS OIDC userinfo endpoint which validates the intended app's access tokens.
Deploy only after TLS, issuer/audience, persistent private database storage,
backups, secret-redacted access/proxy logs and abuse controls are reviewed.
No wildcard CORS or public binding route is provided. An ingress rate limit is
still required for unauthenticated requests before identity-provider calls.

For the suggested Supabase configuration select `GARMENTIVA_AUTH_PROVIDER=supabase`
and pin the dedicated project ref and publishable key. The adapter calls
[`GET /auth/v1/user` with the access token](https://supabase.com/docs/guides/auth/jwts),
accepts only confirmed non-anonymous email accounts, and ignores user-editable
metadata. It never accepts a service_role key. There is no live project/identity
test yet. Short token lifetimes and strict session revocation checks remain a
deployment review item; online user lookup alone is not a claim of immediate
logout invalidation. No SDK dependency or hosted SQL/schema change was introduced.

All routes accept POST JSON and `Authorization: Bearer <access token>`:

| Path | Body | Purpose |
| --- | --- | --- |
| `/v1/receipts/verify` | `{"receipt":"..."}` | RVS verification using server-bound customer and pinned SKU |
| `/v1/entitlement` | `{}` | Fresh verified account entitlement only |
| `/v1/fulfilments` | `{}` | Fresh pending receipt outbox for this account |
| `/v1/fulfilments/ack` | `{"receipt":"..."}` | Client reports notification after durable actual benefit delivery |

Unknown request fields are rejected. The client cannot choose customer, SKU,
environment, price or a verified result. Configure the environment as `sandbox`,
`lat` or `production`. Customer bindings are immutable and unique per environment;
`bind_reviewed_customer` is an offline operator method requiring independently
reviewed ownership evidence. Never expose it as a self-service endpoint.

Active grants and the pending outbox are written atomically. Revocation tombstones
cannot be undone by delayed successful verification. An expired freshness window
returns no access and no fulfilment work until reverified. Default freshness is
five minutes; this conservative reference will require background/on-access
reverification and an approved offline-access policy before launch. It does not
implement RTN processing, scalable linking/recovery or deletion/retention jobs.
`CLIENT_REPORTED` is not an Amazon delivery confirmation.

Tests, without credentials or network calls:

```
python billing/test_amazon_receipts.py
python billing/test_verified_service.py
python scripts/test_safety_review.py
```

The Android `VerifiedFulfilment` coordinator has synthetic JVM tests for ordering,
identity/environment rejection, delivery failure and lost acknowledgement. No
authenticated HTTP adapter, actual benefit delivery implementation or SDK
FULFILLED notifier is installed. Local tests do not certify live receipt verification.
