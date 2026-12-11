# Amazon draft preparation — 10 December 2026

Version 0.4.1 supplies a local editable HTML form and JSON containing owner-provided public support email banksmi@mail.com, GitHub Issues support and the repository privacy-policy URL. English/French descriptions cover enabled manual care review, conservative laundry planning, repairs and recorded cost-per-wear. Automatic recognition, recipes, background notifications and purchases are not advertised as implemented.

The preview instrumentation completed two capture cases successfully (40.049 seconds). Sixteen original native 1920×1200 PNG files were pulled from the isolated preview package and individually visually inspected. English/French translated UI, fictional records and locale-aware currency are visible. Four dialog types were recaptured after preview-only system-bar handling removed unrelated notification/navigation chrome. No image retouching, overlays, resizing or replacement interface was used. Two transparent icon PNGs were rendered directly from the original vector at 114 and 512 pixels.

`store/listings.json` is the canonical copy source. `scripts/prepare_submission.py --check` validates the eight-frame order per locale, PNG dimensions/type, icon alpha channel, provenance package/version, SHA-256 inventory and current field budgets. The packaged form includes editable pricing, privacy and reviewer notes, leaving legal identity, ratings, final markets, production signing and owner certifications undecided. Suggested SKU and free base price are proposals, not registered settings. No production binary is selected or included in the ZIP.

Both browser automation and native UI runtimes failed before initialization with “failed to write kernel assets … The system cannot find the path specified.” Consequently no Amazon account was observed, no live forms were saved and no assets were uploaded or submitted. A separate fresh-profile headless Chrome process rendered only the local draft for layout inspection. It did not use a signed-in browser or visit an account.

Two locale sets are draft assets pending independent semantic/safety translation and owner review. Fifteen requested language sets remain absent. Device, voice, recognition, billing and other release gates remain documented in `reports/RELEASE_READINESS.md`.

## Primary requirements consulted

- [Amazon listing fields and image requirements](https://developer.amazon.com/docs/app-submission/add-store-listing-information): native 1920×1200 is an accepted screenshot size, eight files fit the three-to-ten range; icons use 114/512 PNG sizes. Short copy is checked against 2000 UTF-8 bytes and 1200 characters, long copy against 4000 characters, with five feature lines.
- [Amazon ASO guidance](https://developer.amazon.com/apps-and-games/blogs/2024/06/app-store-optimization): title checked against 200 characters; keyword intent hypotheses are unvalidated.
- [General information and support fields](https://developer.amazon.com/docs/app-submission/add-general-information).
- [Privacy and rating questionnaire](https://developer.amazon.com/docs/app-submission/add-policy-and-compliance-details).
- [Release details](https://developer.amazon.com/docs/app-submission/add-release-details).
- [Listing policy](https://developer.amazon.com/docs/policy-center/listing-promo.html).

Requirements were checked on 10 December 2026. Console/account-specific fields and final policy eligibility must be verified when browser access is restored.

## Final local verification

The default 0.4.1 regression suite passed all 43 cases on both devices, with 64 fresh JVM cases (150 primary executions, 107 distinct). The two capture cases remain separate. The regenerated HTML was rendered in fresh-profile headless Chrome and visually inspected. Its scripts were executed in a Node VM with local DOM stubs to verify initialization, locale visibility and edited-JSON preservation of both five-line feature lists, supplied contact and reviewer instructions. A newline-escaping issue found during this check was corrected before packaging. This does not test the inaccessible live Amazon console.

## Current 0.5.0 regeneration

The retained Compose 1.8.3 APK generated two passing native capture cases and sixteen actual EN/FR frames. Current local copy, provenance, field budgets, edited-JSON behaviour and image dimensions/hashes pass checks. The existing Amazon app/release IDs and standing adults18+/Yes choices are retained without marking current copy/assets as remotely verified. Historical0.4.1 assets and actual console observations are preserved. The current signed local candidate is deliberately excluded from the review ZIP and has not been uploaded.

Current 0.5.0 draft state now matches verified Amazon descriptions and all sixteen replacement screenshots. The regenerated HTML, JSON and ZIP retain the actual app/release IDs, owner-approved audience/privacy and current asset IDs/hashes. No binary is included. The release form still requires a binary, device selection, reviewer instructions and verified export certification.
