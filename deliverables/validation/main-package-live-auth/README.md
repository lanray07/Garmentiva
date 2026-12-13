# Real main-package session verification — 13 December 2026

**PASS: one actual existing-session instrumentation test, 2.174 seconds.**
The owner completed Amazon login and two-step verification in the owned
GarmentivaRelease_API36 emulator. The real HTTPS callback relay returned to
Garmentiva, which displayed "Tester session verified". No synthetic credential
or manual token injection was used. Instrumentation then restarted the target
process and validated the persisted encrypted credential against the hosted LAT
Worker, with exact registered-client, minimal-scope and S256 checks.

The real `/v1/session` and `/v1/entitlement` responses matched the current owner
and LAT environment. There is no trusted store-customer binding and no active
entitlement. The observer cannot bind an account, grant access, purchase, restore,
delete or fulfil. Its extra status record contains only fixed booleans. The raw
runner success, actual installed product/test hashes and scope are retained in
instrumentation.txt and results.json. The installed product was preserved; only
the pinned test APK was installed. No data clear/uninstall or physical Fire
modification occurred. No runtime source or signing identity changed.

Public health XML is the runner's structural projection: screen text, content
descriptions and input values are removed. No tokens, authorization codes, owner
handles, customer/receipt IDs, private contacts, provider bodies or console
snapshots are included here. Original private diagnostics remain ignored locally.

Separately, Amazon's dashboard showed the existing SKU as **TEST — Approved**
after Submit to Test, dated 13 December. Submit to Test and Live was not selected;
the price was unchanged and no purchase occurred. See the sanitized console
record in store/amazon-iap-test-draft.json. No signed export link was downloaded.

This is an AOSP authentication result, not an Amazon Fire LAT store result. The
LAT app draft still lacks its binary/export certification and was not submitted.
No invitation, customer binding, live purchase, restore, SDK FULFILLED or server
fulfilment acknowledgement was tested. The prior ANR remains unresolved; a
successful authenticated return does not establish a fix. Signing custody, safe
Fire installation, genuine Premium delivery and remaining release gates still
apply. All 17 languages remain required, with 357 human safety decisions pending.
Recognition and checkout remain disabled; no paid service or overage was enabled.

The owner confirmed only the existing personal Fire is available. The read-only
package/signer readback found the unchanged debuggable main app 0.2.0/code 2 and a
different certificate from the LAT candidate. Only its APK was copied privately
for signature inspection; no user data was read/exported and no install, clear,
uninstall or identity change was attempted. A validated preservation/migration
workflow or another existing Fire remains necessary before LAT installation.
