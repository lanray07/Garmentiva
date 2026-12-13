# Private LAT setup review — 13 December 2026

The saved draft contains `com.garmentiva.app`, version 0.5.0-lat/code 6,
APK SHA-256 `c298f54e497295c974176cb00f5f99dd95d6cc4688868d85406648afac9ea4c1`.
Its exact signed artifact passed five emulator checks. Amazon accepted the
upload; the console download matches it byte-exactly. The Fire HD 10 (2021)
KFTRWI is selected as compatible. This is a draft, not an active LAT release.

## Setup scope

It can establish actual LAT installation, SDK customer discovery and main-package
sign-in before independently reviewed customer binding. Checkout remains disabled.
A later controlled purchase-test activation is required for new purchase testing.
Verified test delivery currently enables CSV exports only, not the full commercial
Premium offer. Recognition stays disabled. All 17 app locales remain required and
packaged, with human safety review pending. Preparing or activating this private
test does not authorize a commercial release.

The proposed submission goes only to **Garmentiva Billing LAT**, whose adult
tester consent was previously confirmed. Other groups remain unchecked. It does
not promote the app or IAP to Live. Amazon states that LAT testers are not charged
for purchases through LAT; actual tests must use active LAT distribution rather
than a retail purchase path.
[Amazon IAP testing overview](https://developer.amazon.com/docs/in-app-purchasing/iap-testing-overview).
The console warns that the first test can take up to 24 hours to publish.

## Required owner certification

Amazon's unchecked export field requires the publisher to certify import/export
compliance across its distribution countries, including encryption licensing.
This app uses HTTPS, Android Keystore and passphrase-encrypted AES backups.
No export classification or all-country legal assessment has been established
by these technical tests. The owner must review and personally be able to make
the certification before it is checked and **Submit Test** is selected.
[Amazon release-detail requirements](https://www.developer.amazon.com/docs/app-submission/add-release-details).

## Preservation and installation gates

Saved record/photo recovery, signing-key recovery without DPAPI and both encrypted
copy locations have been verified. An isolated original-APK/private-file rollback
rehearsal passed. This does not certify physical Fire rollback or hardware
Keystore restoration. The original app remains installed; it was stopped for
snapshot consistency and must be reopened to resume reminders.

Do not remove it until an actual LAT download is available, a fresh snapshot is
validated if its records changed, and the exact physical replacement/rollback
operation is explicitly approved. Keep the recovery phrase outside chat. Do not
deregister the personal Fire or change its Amazon account to bypass tester
eligibility. Resolve eligibility without removing device content.

The public Amazon signing pin is in `store/amazon-appstore-signing.json`. The
console Download returned the developer signature, so actual store-delivered
signature and install origin still need verification before customer binding.
LWA and IAP identities require independent review, not email matching or
first-claim enrollment. Only subsequent verified beta receipts, durable benefit
delivery and real SDK fulfilment can close the billing gates.

The upload identity remains provisional for commercial release. No paid service,
overage, retail purchase or physical app deletion is part of this proposal. The
previous separate main-app ANR and other commercial requirements remain open.
