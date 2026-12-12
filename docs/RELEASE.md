# Release instructions

Do not submit version 0.5.0. Normal builds produce an unsigned development artifact; a separately verified current 0.5.0 local signing candidate exists, with documented incomplete features and release gates. Never submit the separate `com.garmentiva.app.qa` test application or `com.garmentiva.app.preview` screenshot application.

1. Resolve every item in `deliverables/reports/RELEASE_READINESS.md`, with actual verification evidence.
2. Clear the proposed Garmentiva name, relevant symbol use, datasets, models and content rights. Approve the final application ID, markets and language set.
3. Validate the current Amazon Fire device/API and submission matrix using authoritative documentation and real hardware. Amazon discontinued its general third-party Android Appstore distribution in August 2025; non-Amazon distribution needs a separate supported channel and compliant billing variant.
4. Configure an Amazon developer account and approved one-time Premium product. Implement Amazon IAP product retrieval, restore, callbacks, server-side verification where needed, duplicate handling and revocation. Test through the appropriate Amazon sandbox. Never treat a local settings flag as purchased entitlement.
5. Finish translations, voice tests, accessibility, offline tests, recognition validation, stain content review, backup integrity and all store assets. No unreviewed safety locale can be advertised as supported.
6. Create a signing configuration using an explicitly approved keystore and secure CI secrets. Do not reuse unrelated existing keystores. Keep key material outside version control.
7. Build release, verify signature/certificate, check manifest and artifact contents, retain hashes and test the exact signed artifact. Produce actual screenshots in each approved locale and device size.
8. Obtain explicit user approval for final production submission. Push authorization does not authorize store submission, signing-account changes or paid services.

Current build requires no external environment secrets. Debug APKs are installable development artifacts; unsigned release APKs are not store-ready deliverables.

The optional server-only authenticated billing reference and LAT preparation
packet are documented in `billing/README.md` and `LIVE_APP_TESTING.md`. They do
not enable production billing or constitute live RVS/LAT evidence. Automatic
scanner recognition stays disabled and the additional 15 locales remain QA-only.

On 12 December 2026 the owner selected Cloudflare instead of the earlier proposed
Supabase setup. `billing/cloudflare` contains the Workers API, D1 migration and
private Access pilot setup. The dedicated D1 database and private Worker are now
staged without public targets. QA sign-in source exists; live Access activation,
mobile/provider validation, verified customer linking and actual delivery remain
open. The owner now requires free-only hosting: the checkout was exited and
payment/overage authorization is declined. Free Login with Amazon source is now implemented; registration and live validation
remain required. See `FREE_AUTHENTICATION.md`. See `FREE_ONLY_HOSTING.md`. The current hosted state is in
`CLOUDFLARE_HOSTING.md`.

## Signing-candidate handoff

See `SIGNING.md` for the implemented optional signing workflow. The local candidate key is provisional and has not been adopted for an Amazon release. Owner review of the public fingerprint and secure recoverable backup are required before using that identity commercially. A signed APK and successful emulator smoke check do not bypass any product, content, translation, provider or export requirement above. No production keystore was uploaded to CI; its signing tests use a separate disposable identity.
