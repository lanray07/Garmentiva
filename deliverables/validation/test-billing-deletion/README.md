# Test billing deletion validation - 13 December 2026

54/54 local synthetic Worker tests passed, including exact Amazon identity,
authorization, atomic deletion/rollback, idempotence, isolation and late RVS refusal.
15/15 actual Fire QA tests passed: eight delivery/parser checks and seven existing
sign-in/Keystore checks, including disabled deletion while unconfigured. These
use synthetic inputs and never submit an authenticated deletion or real purchase.
QA build/lint passed: zero errors, 130 warnings. Two actual hosted deletion
requests without valid credentials returned 401/no-store. Remote counts remained
zero bindings and grants. The RVS secret NAME/TYPE alone was inspected.

The rebuilt main-package candidate is signed/non-debuggable, with checkout off.
Five actual signed-emulator checks passed, including all 17 deletion-copy drafts,
Arabic RTL, disabled signed-out deletion, and existing hosted refusal/relay checks.
The same-certificate main/test emulator packages were upgraded without clearing
or uninstalling data. The physical Fire personal app remains 0.2.0/code2.

Workers Free/current plan was observed on 13 December. The same Worker and D1
were used; no paid resource, quota expansion or secret transfer was introduced.
No actual signed-in deletion, main-account login, live LAT purchase/restore,
SDK FULFILLED or server acknowledgement was tested. No invitation or submission
succeeded. The Amazon tester-association retry returned its existing generic error.
Request-limit metadata remains; production deletion is refused and retention,
provider handling and human review still block commercial release.

The previous configured APK/verification and emulator results are retained under
history/2026-12-12-configured. APKs remain local/ignored. Source identities use
LF-normalized source bytes. This evidence does not certify production readiness.
