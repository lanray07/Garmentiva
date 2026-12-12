# Main-package Amazon LAT validation â€” 12 December 2026

This packet records 78 passing core JVM cases, 25 passing billing-module cases,
seven passing actual Fire delivery/parser cases and three passing actual Fire
App Tester cases. The SDK status was ALREADY_PURCHASED, not a fresh purchase.
Cloud Sandbox returned HTTP200 and matched the test receipt/SKU/type/date flags.
A matching synthetic delivery proof was refused by the real SDK adapter in
SANDBOX mode; no SDK FULFILLED or live server acknowledgement was sent.
The App Tester catalog and prior sandbox property were restored.

The seven delivery cases use actual Android Keystore/SharedPreferences and
synthetic verifier/notifier inputs. They exercise persistence/new-instance reads,
owner/environment/expiry checks, delivery-before-notifier ordering, interrupted
acknowledgement retry and strict already-reported receipt parsing. They do not
prove live purchase ownership, process-restart recovery or Amazon acceptance.

See `summary.json`, raw per-device result/terminal status files, retained JVM XML,
QA lint (zero errors/130 warnings), and the initial LAT lint (zero errors/135
warnings). Five actual-APK rejection checks cover variant confusion, wrong
certificate and tampering. The mixed-source initial signing failure and unquoted
QA-property rejection are retained alongside final successful builds. An initial
Python hosted probe encountered a non-JSON response without a retained status;
the separate later probe and actual signed-device HTTP checks passed.

The configured signed main-package APK and matching test APK passed five actual
emulator checks, including presence of all 17 draft locale resources, disabled
checkout/report controls and real HTTPS rejection/main-callback responses. See
[raw signed-candidate evidence](../main-package-lat/results.json). The prior four
unconfigured checks are retained in that folderâ€™s history. Exact signed APKs stay
local and ignored under `deliverables/android/lat-candidate/`.

The separately approved Amazon public client is registered. Cloudflareâ€™s dashboard
showed the current Workers Free plan. Worker version
`3f8608df-7645-4d0b-9b54-3b5f612de551` uses commercial LAT identity while keeping LAT
receipt rules. All 49 synthetic backend cases pass. The old QA profile is intact,
but its audience is retired on this endpoint. The existing secret binding is
present; no secret value was read/transferred. Remote counts are zero bindings
and zero grants. Only sanitized metadata is published; tester contacts, valid
authentication tokens, raw customer/receipt identifiers and catalogs are excluded.

The personal Fire prototype remains version0.2.0/code2 and was not replaced.
Main-package positive sign-in and real LAT purchase/restore/verified fulfilment
remain unvalidated. No commercial submission, real-money purchase, paid service
or recognition activation occurred. Human safety approval remains pending for
all 357 decisions across 17 languages. See [integration and remaining release
requirements](../../../docs/PRODUCTION_AMAZON_BILLING.md).

Public fingerprint reports omit redundant OAuth client IDs and refer to the registration record. Exact original reports remain local. GitHub push protection rejected the original client-ID/fingerprint combinations; no client secret was read and protection was not bypassed.
