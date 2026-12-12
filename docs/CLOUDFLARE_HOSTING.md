# Garmentiva Cloudflare hosting — 12 December 2026

The owner requires only free services. The Zero Trust checkout was exited without
activation or payment/overage authorization and will not be resumed. The selected
free alternative is **Login with Amazon**, documented in `FREE_AUTHENTICATION.md`.
The dedicated Amazon QA client and callback are saved. Actual authenticated Fire sign-in, hosted verification, local logout/re-sign-in
and restart now pass. Live RVS remains unvalidated; LAT remains blocked.

## Actual hosted state

- Existing account observed on Workers Free. No upgrade, payment or overage authorization.
- Dedicated EU D1 `garmentiva-billing-lat`, ID `6e0edf3b-44d9-46bd-9dba-942f55520503`,
  EEUR; migration 0001 applied.
- Worker version `93e81158-7d1a-43ca-ae72-1c22b4042273` is deployed at
  `https://garmentiva-billing-lat.lanraybanks.workers.dev`.
- `amazon-lwa` is LAT-only. Public client and exact HTTPS callback match the saved
  QA profile. Previews/observability remain disabled. No client secret was revealed.
- Access is inactive and unnecessary for this flow; RVS secret remains absent.
- Six real HTTPS rejection/callback checks, actual Amazon desktop Cancel return,
  and two physical Fire configuration/TLS checks passed. These obtained no token
  and granted no entitlement. Subsequent real Fire consent, PKCE exchange, hosted
  verification, logout/re-sign-in and restart passed. D1 aggregate readback remains
  zero customer bindings and grants; authenticated limiter records now exist.
- Registration metadata: `store/lwa-registration-proposal.json`. Actual evidence:
  `deliverables/validation/registered-amazon-client` and the subsequent
  `deliverables/validation/live-amazon-sign-in`.

## Mobile and billing boundaries

QA source uses Amazon public-client PKCE, encrypted credentials, fixed HTTPS/app
callback mapping and online audience-bound server validation. Default QA remains
unconfigured. Release/debug/store-preview exclude the sign-in implementation and
AppAuth. The 17-locale auth copy is QA-only; extra languages remain draft-preview
only. No new locale was promoted into release.

Cloudflare Access configuration in `store/cloudflare-managed-oauth-proposal.json`
is archived/on hold. Historical Access validation under
`deliverables/validation/cloudflare-hosted-mobile` predates this replacement.
Keep it as historical evidence; do not apply that registration or count its passes
as live Amazon authentication.

Independent customer linking, authenticated Android receipt retries, actual paid
benefits, live RVS and verified fulfilment, final IAP details, remote retention and
deletion, signing and LAT approval remain open. Purchases and unvalidated scanner
recognition stay disabled. See `LIVE_APP_TESTING.md` for the scenario matrix.
