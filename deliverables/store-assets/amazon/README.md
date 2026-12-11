# Garmentiva — Amazon submission draft

Current app version: 0.4.1. On 11 December 2026, browser access recovered and the English/French listing copy, sixteen native screenshots, original icons, supplied support contact and GitHub policy URL were saved to an **unpublished Amazon draft**. Both locale descriptions and eight-image lists were verified after a full reload. No binary has been uploaded and no release submitted. See `store/amazon-console-state.json` and `deliverables/validation/AMAZON_DRAFT_SAVED.md` for the recorded result and remaining fields.

Open [the filled local form](submission/index.html) to review/copy the English/French listing fields, public support contact and GitHub URLs. You can edit the fields and download the edited JSON; that action stays local and does not update Amazon. [The original draft JSON](submission/amazon-draft.json) records which values are factual and which need owner or console decisions.

Support: banksmi@mail.com. Website: https://github.com/lanray07/Garmentiva/issues. Privacy policy: https://github.com/lanray07/Garmentiva/blob/main/docs/PRIVACY_POLICY.md. The owner supplied these contact choices. No legal publisher name, ASIN or approved app SKU was inferred. App/release IDs were read directly from the saved Amazon draft and recorded separately.

## Screenshot set

Eight native app scenes per implemented locale are captured on the physical Fire HD 10 at 1920×1200. The `.preview` application has its own UID/storage and the launcher name **Garmentiva Preview**. Its in-app branding matches the product; records are fictional. Only preview capture hides system bars. No screenshots are resized, retouched, overlaid with translated text, or replaced with mock UI. The preview runner refuses to seed any other package.

Ordering follows the actual journey: home; garments; manual care-label review; laundry planning; editing a planned load; recorded wear costs; repairs; confirmed-label history. Captions/headlines are translated in the manifest/review form, outside the native image files. Automatic scanning, stain recipes, household profiles, unsupported voice actions and unimplemented purchasing are not promoted. The full master brief’s corresponding scenes still require implementation and verification.

Icons are rendered directly from the original app vector at 114×114 and 512×512; they are not enlarged thumbnails. Check [the manifest](screenshots-manifest.json) for dimensions, hashes, device/API, version, locale and capture provenance.

## Remaining console and release work

The owner-approved audience/privacy fields are complete. The next page requires a production binary to select devices. Reviewer instructions were entered but did not survive reload, so their canonical local copy remains ready for the future release. Export certification is unchecked and publishing is unscheduled.

1. Open the correct app in the [Amazon Developer Console](https://developer.amazon.com/apps-and-games/console/apps/list.html). An app draft now exists; use its recorded ID and do not create a duplicate.
2. Review the proposed title/category/SKU and owner information. The app SKU is only a suggestion in the draft; the optional app SKU was left blank. The actual app/release IDs are recorded in the console state file.
3. The two locale descriptions, five feature lines, keywords and screenshot sets are already saved. Preserve their ordering and verify any subsequent edits in the live console.
4. Resolve the rating/privacy questionnaire using the factual implementation notes. Optional device speech and external GitHub/email services require careful review; the content questionnaire now shows Complete, adults 18+ is saved, and the detailed speech-audio privacy questionnaire shows Saved for review. No-account and local-data deletion information is saved. No IP/export certification or legal agreement was accepted.
5. Obtain owner decisions on countries, base pricing, future Premium configuration and publisher legal identity.
6. Resolve every production gate in `deliverables/reports/RELEASE_READINESS.md`. Configure and test the exact production-signed product artifact before choosing a binary or supported devices.
7. Keep the release unpublished until explicitly authorized. **Never upload QA, preview or unsigned APKs.**

## Verification and current limits

`python scripts/prepare_submission.py --check` verifies field budgets, 16 actual PNGs, native capture metadata, icon sizes and screenshot hashes. It performs no network request or submission. Independent safety/translation review, production signing, model/data rights and other implementation/release requirements remain open. These materials are a reviewable draft, not a claim of Amazon approval or production readiness.

Primary references checked 10 December 2026: [listing/assets](https://developer.amazon.com/docs/app-submission/add-store-listing-information), [general fields](https://developer.amazon.com/docs/app-submission/add-general-information), [privacy/rating](https://developer.amazon.com/docs/app-submission/add-policy-and-compliance-details), [release workflow](https://developer.amazon.com/docs/app-submission/add-release-details), [ASO guidance](https://developer.amazon.com/apps-and-games/blogs/2024/06/app-store-optimization). Search terms are intent hypotheses, not measured traffic or guaranteed rankings.
