# Production identity preparation

## Main-package LAT follow-up — 12 December 2026

A separately approved commercial LAT public client is registered, the existing Free Worker now runs commercial LAT mode, and a non-debuggable signed main-package candidate is configured. Production non-beta sales remain inactive. The historical QA-default and unregistered-client statements below describe the previous stage. See [the current integration](PRODUCTION_AMAZON_BILLING.md).

This is local backend contract preparation, not an activated production service.
The deployed Free LAT Worker, QA client and native callback remain unchanged.
No production Amazon client, database, Worker, secret transfer or account grant
has been created. The ordinary release APK still excludes sign-in and billing.

The LWA verifier supports a separate production configuration only when all
of these server-controlled settings agree:

- BILLING_ENVIRONMENT is production and PRODUCTION_AUTH_READY is explicitly true.
- APP_VARIANT is commercial; the default QA variant cannot activate production.
- The host is the dedicated garmentiva-billing Workers subdomain, separate from LAT.
- The exact production LWA client ID is valid and differs from the explicitly
  configured QA client ID. Token-info audience must match the production client.
- D1 is configured. Request limits, bindings, grants and outbox records retain
  their environment namespace. Authenticated principals also include the client.

Changing the existing LAT environment alone does not activate production.
Commercial candidates can also use APP_VARIANT=commercial with LAT billing mode
and the LAT host. This deliberately separates the main application callback from
receipt environment: a main-package LAT candidate must not return to the QA app,
and changing its callback must not allow production receipts to pass LAT rules.
The API rejects a foreign request origin before spending provider work. Callback
URLs are fixed: QA returns to com.garmentiva.app.qa, while the commercial variant
returns to com.garmentiva.app. Neither accepts a posted redirect target. Receipt verification
still rejects beta/test transactions in production and requires trusted customer
binding. This change adds no customer-linking route or purchase grant shortcut.

`billing/cloudflare/wrangler.production.example.toml` is deliberately inactive
and contains unusable client/database placeholders. It is excluded from the
normal deploy command. Keep resources on the Free plan, observability/previews
off and all credentials server-side. Do not upgrade or authorize overages.

49 local backend tests pass, including separate client/host activation, rejection
of a QA-audience token, isolated production throttle records, the production
callback scheme, foreign-host rejection and rejection of LAT/App Tester receipt
markers. A separate commercial-LAT case verifies the main package callback while
keeping beta-receipt requirements. They use synthetic identities and SQLite,
not live production providers.
The LAT Worker was updated to version `7b46e0ea-b8e9-47e8-bad0-9b04210ace6e` on 12 December 2026, including these contracts with the existing QA-default settings. Commercial/production activation remains unconfigured; no production identity, secret or database was provisioned.

Before activation, finish the actual Premium benefits and durable delivery,
customer ownership/recovery, authenticated mobile production variant, reviewed
signing identity and recoverable backup, privacy/retention/deletion and human
safety review. Register the exact production client/callback against the reviewed
candidate, provision a separate Free database/Worker, obtain the needed specific
credential-transfer authorization, and test real production-identity/LAT billing
flows with the proper environment isolation. No synthetic case substitutes for
those checks or authorizes store submission.
