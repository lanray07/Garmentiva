# Cloudflare backend preparation — 12 December 2026

The owner selected Cloudflare in place of the earlier proposed Supabase setup.
This evidence covers the selected Workers/D1 implementation; older authenticated
billing reports retain their original source hashes and former Supabase test cases
as historical evidence. They do not certify the current code.

- **18 passing Worker cases** use real signed synthetic RSA JWTs and local SQLite
  through a D1 API shim. They check authenticated user scope, expiry/audience/issuer,
  atomic grants/outbox, ownership conflicts, late binding removal, cancellation
  tombstones, freshness, acknowledgement, rate limits and failure handling.
- **Wrangler dry-run bundle passes** without account login, deployment or resources.
- The D1 migration applied successfully with explicit **local** mode. The local
  workerd/D1 readback identifies all three billing tables in `local-d1-schema.json`.
  This validates the migration/readback, not every request against hosted D1.
- Production-dependency audit reported zero known vulnerabilities at this check.
  This is an audit result, not a security certification.
- The current Python reference regression checks pass: 14 RVS and 16 authenticated
  service cases. The three Supabase-specific tests were removed with the adapter.
- Recognition intake still reports runtime disabled; safety-review packets remain
  BLOCKED; existing 16 EN/FR screenshots and two icons still pass submission checks.

`results.json` records actual command exit codes and source hashes. Text files
retain actual command output. No real RVS secret, customer receipt or user token
is included. Dependency download initially delayed bundling until installation
finished; the retained final dry run completed successfully.

No hosted Cloudflare resource, Access policy, route, secret or deployment was
created, and no tester invitation or Amazon submission was sent. There is no
actual authenticated Access/D1/RVS purchase/fulfilment evidence yet. Access is the
restricted tester-pilot gate; consumer mobile authentication and token handoff
remain unimplemented. Independent Amazon ownership linking, actual Premium
delivery, Android billing adapters and LAT execution remain release blockers.
Scanner recognition and production purchases remain disabled.
