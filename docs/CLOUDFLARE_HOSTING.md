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
- Worker version `ce2cdf62-d7d6-4024-95fd-586995908930` is deployed at
  `https://garmentiva-billing-lat.lanraybanks.workers.dev`.
- `amazon-lwa` is LAT-only. Public client and exact HTTPS callback match the saved
  QA profile. Previews/observability remain disabled. No client secret was revealed.
- Access is inactive and unnecessary for this flow. The owner-approved RVS key is
  configured as an encrypted Worker secret; no real receipt has been verified.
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
