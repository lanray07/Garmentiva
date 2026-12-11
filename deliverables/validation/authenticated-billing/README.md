# Authenticated billing reference and translation safety follow-up

11 December 2026. This folder is supplementary local evidence, separate from the
historical signed candidate, original regression results and App Tester runs.

`results.json` records actual synthetic Python subprocess outcomes and source
hashes. The accompanying transcripts cover scanner intake/evaluation, localization
formatting, document import, safety-packet identity, RVS decision/ledger logic and
authenticated verification/outbox behavior. The JUnit XML files record 14 passing
Amazon module JVM cases (seven inbox and seven fulfilment coordination cases).
Module lint and the QA translation-preview build also passed locally.

`translation-fire-api28` records 15 passing native draft-locale smoke cases on
the physical Fire API 28 tablet using the revised resources (111.938 seconds wall
time, zero failures/skips). Each checks Home, manual care review with disabled
Save, and More; Arabic also checks RTL. Three current manual-review captures are
included. Arabic and Japanese screenshots were visually spot-checked for glyphs,
notice wrapping and the disabled confirmation control. These tests do not inspect
all 357 safety strings, validate treatment semantics, or cover large fonts,
screen readers and speech. Exact app/test APK hashes are in `results.json` in
that subfolder; matching APKs are retained locally outside Git at
`deliverables/android/qa/safety-editorial`.

The server implementation validates account tokens online at a pinned HTTPS
identity endpoint, including an optional pinned Supabase Auth adapter. It requires
an independently reviewed server-side Amazon customer binding. It never accepts
client-posted verification JSON or chooses ownership from editable user metadata.
These tests use synthetic tokens and RVS responses; **no live authenticated RVS,
real server deployment, actual paid feature delivery or SDK FULFILLED notification
has been validated**. The coordinator has no production dependency implementations
installed and cannot enable the purchase UI.

Thirty QA draft translation entries across 13 locales received model-authored
editorial corrections. This is not independent linguistic/textile approval.
The 17 packets under `localization/safety-review` contain 357 PENDING decisions.
Earlier locale images remain historical and do not certify corrected wording.

LAT preparation is in `docs/LIVE_APP_TESTING.md` and
`store/live-app-testing-readiness.json`. No tester invitation, upload, submission,
IAP publication, hosted-project mutation, real-money purchase or scanner activation
was performed. All remaining identity, deployment, delivery, language review,
privacy/signing and LAT scenario gates remain open.
