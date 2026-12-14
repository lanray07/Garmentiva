# Encrypted binding evidence update â€” private LAT draft

## Code 8 private LAT submitted; activation pending

On 14 December 2026 renewed code 7 sign-in succeeded on the Fire. The first
encrypted evidence export failed immediately, leaving only a new zero-byte file;
the existing recovery vaults were not replaced. No customer binding or purchase
was created. The picker result can precede Activity resume, causing the old
foreground guard to reject it. Code 8 defers collection until resume and retains
the fresh SDK, signer, installer, authenticated-session and final-write checks.

The signed code 8 APK passed 114 unit cases, QA assembly, full LAT lint without
errors, signature/configuration checks and seven emulator cases, including the
new lifecycle regression. Both CI jobs passed at `764da1b`. Amazon retained code 8,
the existing Garmentiva Billing LAT group and 12 Fire tablets after reload.
Following the owner's action-time approval, Submit Test completed and Amazon shows
Test submitted for code 8. Code 7 remains Test in-progress while activation is pending.

The physical Fire remains on Amazon-signed code 7 with preserved records and
profiles. Code 8 physical export/decryption, independent ownership review, binding,
a separately permitted checkout update, owned purchase/restore and real fulfilment
remain pending. Checkout and recognition remain off; all 17 launch languages and
human safety review remain required. Only free services were used. Older sections
below record historical states, not the current submission state.

The exact **0.5.0-lat / code 7** APK passed signature/configuration verification,
88 core cases, 26 billing cases, QA assembly and full LAT lint with no errors.
Six actual signed-emulator cases pass, including Android RSA/AES providers,
rejection of sideloaded origin, all 17 localized pilot controls, disabled
checkout/report access and the hosted authentication/callback guards.
The JVM envelope also decrypted successfully with the local Python recipient
using synthetic fields. Python envelope and immutable-binding-plan cases pass.
These are not physical-Fire evidence-export or live billing acceptance results.

The source is pushed at `189e1d1`. The new export requests a fresh SDK observation,
checks the Amazon signer/installer, encrypts only minimal ownership identifiers
to the local public recipient, and creates no account link or entitlement.
Passwords, tokens, receipts, garment records and private keys are excluded.
The private recipient key and future real observations stay outside Git.
See [rollout and guard details](../../../docs/LAT_BINDING_CHECKOUT_REVIEW.md).

On 14 December 2026 the owner explicitly approved Amazon's export declaration
and submission of this exact private update. Submit Test completed; the console
then changed from Test submitted to **Test in-progress** for code 7. The existing
Garmentiva Billing LAT group and device selections were retained. Both Android
and Cloudflare CI passed at source commit `189e1d1`.

The Fire offered its acquired TEST app's normal Update action. Before update,
the exact retained code 6 APK, owner-only installation flags, both profile IDs
and all encrypted recovery readbacks passed. Amazon updated the app without an
uninstall, data reset or account switch. Actual code 7 readback is signed by the
pinned Amazon account certificate, installed by com.amazon.venezia, non-debuggable
and includes all 17 locale configurations plus the expected public evidence key.
See amazon-code7-delivery.json for the actual delivered APK identity.

The expected dashboard total, garment restrictions and confirmed-label history
are still accessible after update. Notifications remain off. This is a successful
normal update and UI preservation check, not a full exported-record equality
comparison. Both local profile installation flags remain as before the update;
all encrypted recovery copies remain intact.

The expired tester session required renewed sign-in. Amazon consent for
Garmentiva Commercial LAT is open on the Fire and awaits direct owner completion.
No new authenticated session, encrypted Fire evidence export, actual customer
binding, checkout purchase, owned restore or SDK fulfilment is claimed yet.
Code 7 still keeps checkout and unvalidated recognition disabled. All 17 launch
languages and human safety review remain required. Only free services were used.
