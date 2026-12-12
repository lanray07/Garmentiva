# Garmentiva Cloudflare hosting — 12 December 2026

The owner requires only free services. The Zero Trust checkout was exited without
activation or payment/overage authorization and will not be resumed. The selected
free alternative is **Login with Amazon**, documented in `FREE_AUTHENTICATION.md`.
No replacement provider client has been registered yet: the signed-in Amazon
console has a prepared QA profile form awaiting creation confirmation. Local source validation does not certify live authentication or LAT.

## Actual hosted state

- Existing account observed on Workers Free. No upgrade or payment was made.
- Dedicated D1 `garmentiva-billing-lat`, ID `6e0edf3b-44d9-46bd-9dba-942f55520503`,
  EU jurisdiction / EEUR. Migration 0001 is already applied.
- Worker `garmentiva-billing-lat`, version `31e3e944-d017-4d13-b6e8-1727696ef73e`,
  uploaded with **No targets deployed**. workers.dev and previews stay disabled.
- Provider is now `amazon-lwa`, LAT only. `LWA_CLIENT_ID` is empty. The public origin
  is reserved in configuration but no public endpoint is enabled. RVS secret is
  absent. Access is inactive and is not needed for the selected free design.
- Public callback registration and owner-console handoff are prepared in
  `store/lwa-registration-proposal.json`. No profile/client was created and no
  expanded CLI billing/Access scopes were requested.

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
