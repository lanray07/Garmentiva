# Free Amazon authentication validation — 12 December 2026

**LIVE SIGN-IN AND LAT REMAIN BLOCKED.** No LWA client/profile was registered,
no route enabled, no RVS secret configured and no real receipt verified.
No paid service, payment method, overage authorization, tester invitation or
Amazon submission occurred. Scanner recognition and purchases remain disabled.

## Actual checks

- `results.json`, `results.xml`, `instrumentation.txt`: all **64 native cases**
  passed on the physical Fire HD 10 (KFTRWI/API 28), zero failures/skips. These
  include seven QA authentication/Keystore cases, four existing Premium cases
  and the prior 53 care/household workflows. Counts are not added to historical
  primary results. Actual AppAuth generates S256 and preserves the original HTTPS
  token-exchange redirect/verifier after parsing a synthetic fixed app callback.
  This is not a real browser/provider authorization or a live purchase.
- `qa-sign-in-unconfigured.png`: actual More screen, visually inspected. Amazon
  sign-in is correctly disabled with empty public configuration; the QA network
  disclosure is accurate. This is development evidence, not store artwork.
- `core-summary.json` and `core-amazon-oauth-policy.xml`: **71 local core tests**
  passed, including four new exact-endpoint/client/callback/expiry policy cases.
- `worker-tests.txt`: **35 local Node cases** passed. These use real signed
  synthetic Access assertions, mocked LWA/RVS HTTPS, real SQLite and a D1 API shim.
  They cover audience/issuer/expiry rejection, malformed input before provider
  work, throttling, fixed relay links, 17-locale return/error copy and RTL, reviewed
  binding plus RVS before grant/outbox/ack, and all existing receipt safeguards.
  They do not certify actual LWA, hosted D1 receipt grants or fulfilment.
- `worker-dry-run.txt`: final Worker bundle passed. The separately uploaded
  version is `31e3e944-d017-4d13-b6e8-1727696ef73e`, with **No targets deployed**.
  Empty LWA client configuration keeps the API and callback unavailable.
- `provider-endpoint-probe.json`: a real HTTPS call with a deliberately invalid,
  synthetic token returned 400/invalid_token with no identity. This only confirms
  endpoint reachability/rejection; it is not successful sign-in evidence.
- `qa-lint-summary.json`: zero fatal/errors, 129 warnings. QA/test/release/preview
  assemblies passed. `release-isolation.json` pins the final unsigned release and
  confirms absence of Internet permission, AppAuth and the QA controller.
- `scope.json`: canonical LF source identities and scope flags. Tested QA APKs
  remain local, ignored binaries under `deliverables/android/qa/free-amazon-auth`;
  exact application/test hashes are in the native report.

Authentication copy retains 187 structurally checked entries across 17 locales.
Normal QA still packages EN/FR only; 15 extra locales require translation preview.
No independent linguistic or safety approval is claimed. The 357 existing safety
review pairs remain pending. Sixteen EN/FR store screenshots and two icons still
pass their preparation checks; no store assets or signed candidates were replaced.

## Remaining external and release gates

The Amazon Developer Console shows sign-in. Prepared exact registration fields
are in `store/lwa-registration-proposal.json`; existing profile inventory is unknown.
No new credentials were created and no production app association was changed.
`docs/FREE_AUTHENTICATION.md` records the free design and actual staged state.

Actual Fire browser return/cancel/replay/expiry/account-switch tests, free-tier CPU
and quota behavior, independent IAP ownership binding, live RVS, authenticated
Android receipt retries, real durable Premium delivery, verified fulfilment,
final IAP metadata/test state, remote retention/deletion and privacy review,
reviewed translations, approved signing and LAT distribution remain open.

Historical Access evidence in `cloudflare-hosted-mobile` is retained unchanged;
it does not describe this selected provider or certify current live sign-in.
