# Free authentication: Login with Amazon + Cloudflare Workers

## Current main-package LAT identity — 12 December 2026

The separately approved Garmentiva Commercial LAT profile is now registered and enabled. The existing Free Worker uses its distinct public client and fixed main-package callback; the QA profile remains intact, while QA sign-in is retired on this endpoint. Signed main-package setup/locale/gate and real HTTPS negative checks pass. Main-package positive sign-in and actual LAT billing remain unvalidated. See [the current billing candidate](PRODUCTION_AMAZON_BILLING.md). Earlier QA sign-in results below are historical evidence, not current commercial-client validation.

Selected 12 December 2026. Infrastructure budget remains zero. No paid plan,
Zero Trust activation, payment method or overage authorization is used.

## Verified provider documentation

Amazon describes [Login with Amazon as free](https://developer.amazon.com/docs/login-with-amazon/faq.html).
Its [authorization-code flow](https://developer.amazon.com/docs/login-with-amazon/authorization-code-grant.html)
supports S256 PKCE, HTTPS callbacks and public clients without a client secret.
Such clients receive an access token but no refresh token; expiry requires new
explicit sign-in. This implementation requests only `profile:user_id`.

## Implemented boundaries

- QA uses AppAuth's system-browser code flow with S256. No Amazon SDK/client secret
  or Cloudflare Access token is added. `garmentivaLatBaseUri` and
  `garmentivaLwaClientId` are public Gradle configuration; both default empty.
- Amazon's registered redirect is the exact HTTPS Worker callback. It returns a
  no-store, no-referrer page with a fixed `com.garmentiva.app.qa://oauth/callback`
  link. There is no caller-selected destination, JavaScript or external asset.
  The app still exchanges the code using the original HTTPS redirect and its
  private verifier. State, client, endpoints, scope and pending expiry are checked;
  pending state is consumed before exchange. Callback links cannot grant Premium.
- Authorization state remains AES-GCM encrypted in Android Keystore-backed
  storage. Stored Access sessions are invalidated by the changed provider/client.
  Sign-out/deletion invalidate in-flight callbacks and clear local credentials.
  Browser sign-out and provider revocation are separate; neither is claimed.
- The Worker validates the opaque bearer online against Amazon's pinned HTTPS
  token-info endpoint on every API call. Issuer, exact configured audience,
  subject and remaining lifetime must match. No client-provided account/customer
  is trusted. The principal includes provider, client and verified user ID.
- The token-info URL contains a bearer as required by Amazon's documented API.
  No code logs that URL, exceptions or provider bodies. Worker observability and
  preview URLs remain disabled. Provider/platform practices still need privacy
  review before exposing the service.
- A durable global pilot throttle (300 identity checks/hour) runs before provider
  work. Existing authenticated limits and atomic grant/outbox behavior remain.
  Free quota, storage, network and verification errors cannot grant an entitlement.
- LWA mode is LAT-only. The archived Access adapter requires an explicit separate
  server provider setting and never acts as a fallback. No Access activation is
  needed. Production and store-preview still exclude authentication and AppAuth.

## Registered QA client and deployed pilot

The owner authorized saving the dedicated **Garmentiva QA** profile on 12 December
2026. Amazon confirmed creation. Exact Web Settings were saved and read back:

- Public client ID: `amzn1.application-oa2-client.46e779fca46e4180bdaa07ec110a111f`
- Profile ID: `amzn1.application.e895bb10d08e44df948fcee5f11580cd`
- Allowed origin: `https://garmentiva-billing-lat.lanraybanks.workers.dev`
- Allowed return URL: `https://garmentiva-billing-lat.lanraybanks.workers.dev/oauth/amazon/callback`
- Consent name: Garmentiva QA; repository privacy policy and original app icon.

No client secret was revealed or used. Worker version
`93e81158-7d1a-43ca-ae72-1c22b4042273` is deployed at that HTTPS origin on the
existing Free plan. Previews and observability remain off; RVS secret is absent.
QA and Worker use the same public client. Default Android builds still use empty
host/client values; normal release has no authentication implementation.

Six real HTTPS negative/callback checks passed. Amazon recognized this client in
the desktop consent flow; Cancel preserved state and returned `access_denied`
through the Worker to the fixed QA app link. No token was obtained. Two checks
passed on physical Fire KFTRWI/API28: TLS rejects missing/invalid synthetic
credentials, and the configured sign-in control is enabled while Buy is disabled.
Evidence: `deliverables/validation/registered-amazon-client`.

Actual Fire sign-in is now verified. CUA operated the official, digest-verified
free scrcpy USB mirror: Amazon consent → HTTPS Worker callback → native return →
PKCE token exchange → hosted verification. Local sign-out and a fresh sign-in
round trip passed. The existing-session observer passed after a forced QA process
stop. Missing/invalid credentials still fail. No account identifiers or credentials
were exported to evidence; no paid service, entitlement or charge occurred.

The first attempt exposed a Workers runtime compatibility fault: redirect:error
was unsupported at the pinned date without an extra flag. Outbound identity, RVS
and archived JWKS requests now use manual mode, with non-success responses rejected
and no redirect followed. Provider outages return a fixed retry response without
raw exceptions/bodies. Exact issuer/audience/subject/expiry checks remain intact.
37 backend cases passed. See `deliverables/validation/live-amazon-sign-in` for
actual failures before the correction and passing device/server evidence.

Actual expiry/re-authentication, different-account switching, offline/quota/CPU
behavior and remote retention/deletion still require validation. These scoped
passes do not establish production authentication or all LAT acceptance cases.
No paid fallback is authorized. The optional diagnostic class in
`QA_ISOLATION.md` reports only fixed validation booleans and HTTP status codes.

## Remaining billing/LAT gates

A Login with Amazon user ID is not an IAP customer ownership proof. Independently
reviewed bindings, valid live RVS receipts, real Premium delivery and verified
fulfilment remain required. The owner-approved server RVS secret is configured.
QA authenticated HTTPS and encrypted receipt retries are installed and tested;
see `AUTHENTICATED_RECEIPT_TRANSPORT.md` for their limits. Purchase UI stays
disabled. Final IAP metadata, privacy/retention/deletion review, signing identity,
reviewed translations and approved LAT distribution remain blockers. The QA ID
and fixed QA callback must not be uploaded as the registered production app.
Unvalidated scanner recognition remains unavailable.
