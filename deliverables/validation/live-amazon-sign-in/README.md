# Live Amazon sign-in on physical Fire — 12 December 2026

Actual KFTRWI/API28 and Silk: CUA operated an official, digest-verified free scrcpy
USB mirror. Amazon consent, HTTPS Worker callback, fixed native app return and
PKCE token exchange occurred on the device. No password/OTP entry was required.
No credentials or account identifiers were copied into evidence or public logs.

The first live attempt stored a valid token but the hosted verifier failed. A
schema diagnostic on Fire passed; the Worker reported PROVIDER_TRANSPORT. See
before-fix for these real failures. The original negative-only probes did not
establish that an outbound provider request worked.

Root cause: redirect:error is unsupported at the pinned 2026-12-01 Workers
compatibility date without an extra flag. The adapter now uses manual mode and
rejects non-200 identity responses without following Location. The same correction
covers RVS and archived JWKS transport. A bound global fetch wrapper and explicit
provider-outage classification prevent unrelated receiver/error-conflation faults.
No audience/issuer/expiry/ownership verification was weakened. The lowercase
Amazon endpoint was aligned with current documentation; that alone did not fix it.

References:
- [Cloudflare Request redirect compatibility](https://developers.cloudflare.com/workers/runtime-apis/request/)
- [Amazon token verification sample](https://developer.amazon.com/docs/login-with-amazon/customer-profile-other-platforms-cbl-docs.html)

After the runtime correction, real Worker session and provider/Worker schema
checks passed. CUA then observed Tester session verified in the actual app, local
sign-out, and a fresh consent → callback → app-return → verified round trip.
A forced QA process stop followed by the existing-session observer passed.
Missing and invalid synthetic credentials still returned 401. Each of four
redacted device runs here has one passed case; the negative case covers two
requests. These are scoped checks, not a claim of four new unique product tests.

37 backend tests passed; dry-run and final deploy passed. Final Worker version:
93e81158-7d1a-43ca-ae72-1c22b4042273. Provider-schema evidence records only status
codes and fixed validation booleans. D1 evidence contains aggregate counts only.
Configured QA APK hashes and LF source hashes are in summary.json. Ignored local
APK copies live under android/qa/live-amazon-sign-in. No QA APK was submitted.

Expiry/different-account/quota/CPU and remote deletion reviews remain open.
Customer ownership binding, RVS secret/live receipts, authenticated Android receipt
transport, durable Premium delivery/fulfilment, independent safety-language review,
approved recoverable signing and exact LAT candidate remain release blockers.
Purchases and unvalidated recognition stay disabled. No charges, grant, tester
invitation, production submission, paid upgrade or overage authorization occurred.
