# Free authentication: Login with Amazon + Cloudflare Workers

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

## Actual staging and registration handoff

Worker version `31e3e944-d017-4d13-b6e8-1727696ef73e` is uploaded with **no targets**.
The LWA client remains empty, making APIs/callback unavailable. D1 is unchanged.
The account subdomain was read through the authenticated Cloudflare API; no new
subdomain or paid domain was registered.

Prepared registration fields are in `store/lwa-registration-proposal.json`:

- Name: Garmentiva QA
- Consent privacy notice: the repository's current `docs/PRIVACY_POLICY.md` URL
- Allowed origin: `https://garmentiva-billing-lat.lanraybanks.workers.dev`
- Allowed return URL: `https://garmentiva-billing-lat.lanraybanks.workers.dev/oauth/amazon/callback`

The signed-in Amazon Developer Console reports no Login with Amazon setup yet.
The dedicated QA profile form is filled with these fields and remains unsaved
while confirmation to create persistent OAuth credentials is pending. No new
profile/client was created, enabled or associated.
Reuse a suitable dedicated QA profile if one already exists. Review the exact
consent details before creating persistent identity credentials. Do not copy a
client secret: this flow uses only the public client ID.

After registration, configure the same client ID on Worker and QA. Enable a route
only for the reviewed pilot, with normal quotas and no paid fallback. Execute
actual sign-in/cancel, HTTPS-to-app browser return, wrong/replayed/expired callback,
process restart, expiry/re-authentication, offline/quota behavior, account switching
and logout/deletion on Fire. Local tests do not establish these live flows or
performance within the Free plan's CPU allowance.

## Remaining billing/LAT gates

A Login with Amazon user ID is not an IAP customer ownership proof. Independent
reviewed bindings, RVS secret/live receipts, durable Android receipt transport,
real Premium delivery and verified fulfilment remain required. Purchase UI stays
disabled. Final IAP metadata, privacy/retention/deletion review, signing identity,
reviewed translations and approved LAT distribution remain blockers. The QA ID
and fixed QA callback must not be uploaded as the registered production app.
Unvalidated scanner recognition remains unavailable.
