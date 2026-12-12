# Garmentiva hosted LAT foundation — 12 December 2026

## Actual hosted state

The existing account's dashboard shows **Workers Free**. No plan upgrade, payment,
new account-wide permission, tester invitation or Amazon submission was made.

- Dedicated D1: `garmentiva-billing-lat`, ID `6e0edf3b-44d9-46bd-9dba-942f55520503`.
  EU jurisdiction; Cloudflare placed it in EEUR. Migration 0001 applied remotely;
  a primary readback confirmed all three billing tables.
- Worker: `garmentiva-billing-lat`, uploaded version
  `cfc012e2-2734-4bf8-942b-8a91ec9ef762`. Wrangler reported **No targets deployed**.
  `workers_dev=false`, previews disabled, no custom route configured.
- Access issuer/AUD are still placeholders. No RVS secret is configured. This is
  **private staging**, not a functioning public verifier or a LAT-ready service.
- The existing CLI token can manage Workers/D1 but Access and billing API reads
  returned 403. Dashboard sign-in succeeded with the existing account.

Zero Trust is not activated. Its Free-plan checkout shows $0 due today but requires
payment details, terms acceptance and authorization for future overage charges.
No card/address was entered and neither authorization checkbox was selected. The
owner subsequently specified **only free**. The checkout was exited without
activation. Payment details and future overage authorization are not approved;
do not return to this checkout as a prerequisite. See `FREE_ONLY_HOSTING.md`.

## QA mobile sign-in implementation

The QA variant adds AppAuth Android 0.11.1, a system-browser authorization-code
flow with S256 PKCE, dynamic public-client registration and an exact custom URI:

`com.garmentiva.app.qa://oauth/callback`

Discovery is fetched only from the pinned LAT resource. Authorization, registration
and token endpoints must use HTTPS on that resource or the explicitly configured
Access issuer. Redirects on back-channel requests are disabled. Resource indicators
are sent in authorization, code exchange and refresh requests. No client secret
is embedded. Cloudflare's [Managed OAuth](https://developers.cloudflare.com/cloudflare-one/access-controls/applications/http-apps/managed-oauth/)
resolves opaque user tokens at the edge; the Worker continues to validate the signed
Access assertion and runtime context. The app never treats an opaque token as a JWT.

Pending state, verifier, client and expiry are checked before exchanging a callback;
the pending record is consumed first. AuthState and refresh credentials are encrypted
with an Android Keystore AES-GCM key. There is no plaintext fallback. Sign-out and
the UI's local-data deletion action invalidate in-flight callbacks and clear the
encrypted app session. Browser login may remain; server-side revocation/deletion
is not claimed. A successful `/v1/session` response verifies sign-in only and cannot
grant Premium. That route can operate without the RVS secret; verification cannot.

The feature and network permission are QA-only. Normal release/store-preview
builds have a no-op panel and no AppAuth dependency. Default QA builds leave both
public configuration properties empty and disable sign-in. There are eleven QA-only
copy entries in 17 locales (187 entries), all additional translations unreviewed.
Normal QA packages EN/FR only; the additional 15 join full draft UI resources only
with `-PtranslationPreview=true`, preventing partial-language activation.
No draft language was promoted into release. Scanner recognition is unchanged.

## Archived Access setup — on hold under the free-only constraint

The following prepared steps are retained as technical reference and are not
authorized for application under the current free-only restriction. A compatible
free authentication alternative still needs implementation and live validation.

1. Create one dedicated self-hosted Access application for the exact LAT Worker
   hostname, with a policy limited to named, approved pilot testers. Do not allow
   Everyone, bypass policies or service-token authentication for user purchases.
2. Enable Managed OAuth and public dynamic registration. The prepared settings
   fragment is `store/cloudflare-managed-oauth-proposal.json`. Allow only the exact
   QA callback above; localhost/loopback/wildcard callbacks stay disabled. Proposed
   access lifetime: five minutes; grant session: 24 hours.
3. Record the actual team issuer, app AUD and public resource origin. Enable a route
   only once Access covers it and validate direct/preview/bypass requests. Do not
   enable account-wide Access changes on unrelated Workers.
4. Configure the Worker issuer/AUD and approved RVS secret in server secret storage.
   Avoid outbound URL/error/APM logs: the Amazon URL includes that secret. Keep
   sandbox, LAT and production records/keys separate.
5. Build isolated QA with `-PgarmentivaLatBaseUri=https://garmentiva-billing-lat.<subdomain>.workers.dev/`
   and `-PgarmentivaAccessIssuer=https://<team>.cloudflareaccess.com`. These are public
   configuration values, not secret inputs. Never put RVS or manager credentials
   into Gradle, an APK, command arguments or chat.
6. Test actual browser sign-in/cancel, state/replay/mix-up rejection, opaque bearer
   request, refresh, expired/revoked sessions, app/process restart, lost connectivity,
   account changes and local logout/deletion on Fire. Local SDK/crypto tests do not
   substitute for these provider/device flows.

## Remaining LAT gates

Independent Amazon customer binding/recovery, authenticated receipt delivery and
durable retries in Android, actual paid benefits, verified fulfilment, final IAP
metadata/test state, remote retention/deletion, privacy review, approved signing
identity, a production-identity LAT build and the LAT scenario matrix remain open.
The QA application ID/callback must not be submitted as the registered production
app. Public consumer authentication/scalability and account management still need
review; this restricted Access pilot is not a worldwide public identity launch.
