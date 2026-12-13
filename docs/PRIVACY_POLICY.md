# Garmentiva privacy policy

Last updated: 13 December 2026. Applies to the offline Garmentiva 0.5.0 development build and the separate 0.5.0-lat test candidate, as distinguished below. The project is maintained at [lanray07/Garmentiva](https://github.com/lanray07/Garmentiva). Contact: [banksmi@mail.com](mailto:banksmi@mail.com).

## Your clothing records

Garmentiva stores garment names, care instructions, label photos you import or capture, purchase details, composition, recorded wear days, repairs and laundry plans in its private storage on your device. You choose what to enter. Missing information is not filled in automatically. There is no Garmentiva account or cloud synchronization in this build.

The app does not have Android network permission and does not upload these records to a Garmentiva server. We have not integrated advertising, analytics, crash-reporting services or a cloud AI service. Automatic care-label recognition is unavailable. This build does not take purchases or store payment details.

## Separate developer QA services

The separate developer-only **Garmentiva QA** application is not the store release
described above. Its optional Premium check contacts Amazon's installed Appstore
SDK/client to retrieve the current store customer, product details and purchase
updates. Authenticated non-sandbox restoration can send receipt identifiers and
an opaque session credential to the configured Cloudflare verification service.
The server selects the trusted customer binding; the client cannot create one.
The server returns a hashed app-account handle and, when bound, that account's
store customer for matching. No garment photos or care records are uploaded.

Receipt retry work is encrypted in a separate Android Keystore-backed namespace
on this device. Foreground retries are bounded and stop when the activity leaves
the foreground. Local sign-out and local-data deletion clear this encrypted work;
Automatic credential expiry preserves encrypted pending receipt work for later
authenticated recovery; it is distinct from choosing local sign-out. Amazon restore
remains the source for recovering purchases after local deletion
or reinstalling. No receipt, token or account identifier is printed in public
results. App Tester uses synthetic catalogs and remains separate from the LAT
verification transport. Purchases, Premium benefit unlock and fulfilment remain
disabled. The ordinary debug, preview and release variants exclude this SDK and
transport. Amazon and Cloudflare have their own privacy practices. Production
billing requires a further privacy/retention/deletion review before activation.

The QA variant also contains optional Login with Amazon sign-in, disabled in the
default build until the public host and client ID are configured. It opens the
system browser, requests only the Amazon user ID and uses PKCE without a client
secret. Authorization state is stored encrypted with an Android Keystore key.
The app sends an opaque access token to the configured Cloudflare Worker; the
Worker validates it with Amazon and stores per-account request-limit records in
D1. This does not upload garment photos/care records or establish an IAP purchase.
Garmentiva code does not log tokens or token-info URLs. Provider/platform handling
and remote retention/deletion still need review before broader testing or release.

Local sign-out and the local-data deletion UI clear the app's credentials. Browser
sign-out, provider revocation and remote D1 record deletion are separate and are
not implemented by local deletion. The public-client flow receives no refresh
token; expiry requires explicit sign-in again. A dedicated free QA Worker endpoint
and Amazon client are now configured. Rejection/callback checks and desktop
cancellation were tested. Actual Fire consent, native token exchange, hosted
session verification, local sign-out/re-sign-in and restart were also tested. No customer bindings or real receipts have
been imported. Production billing/authentication require updated disclosures and
reviewed retention/deletion before release.

## Main-package LAT candidate

The separate `0.5.0-lat` test candidate uses the main app package and has network
permission for optional Amazon sign-in and authenticated receipt verification.
It shares the package-bound encrypted storage and provider disclosures above.
It is not the offline release described in the first section. The ordinary
release remains offline and excludes these integrations.

A freshly verified LAT receipt for an independently bound account can durably
record test access to CSV exports. Access is short-lived in memory and must be
reverified after restart, expiry or an account change. The candidate can report
FULFILLED only after committing that test benefit, then report the SDK call to
the verification service. That client report is not an acknowledgement from
Amazon. Raw receipts and stored delivery records alone cannot enable exports.
Local sign-out/data deletion also clears encrypted test delivery records.

This candidate has checkout disabled. Its separate commercial Amazon client is
registered; no trusted customer binding exists and no live LAT purchase or
fulfilment has been validated. It contains 17 draft interfaces for testing, not
human-approved safety translations. It is not offered as the full commercial
Premium product. Remote retention/deletion and provider handling still need
review before activation. Garment photos and care records stay on the device.

The updated QA/LAT revision adds **Delete test purchase records** after verified
sign-in. Following an explicit confirmation, it requests deletion of that
authenticated test account's verification grants, fulfilment outbox and store
customer link in the configured test environment. This is irreversible. It
does not delete or refund Amazon purchases, close an Amazon account, or remove
local clothing records. Successful confirmation clears this app's local session
and encrypted test billing work. Re-establishing test access needs a new ownership
review. A network failure can leave the result unconfirmed; signing in and
retrying is safe. This is not a production account-deletion or retention policy.

The service retains the account's minimal request-limit metadata (authenticated
identity namespace, time bucket and request count), and a shared provider throttle.
Deletion does not reset these limits. A reviewed retention/cleanup process for
that metadata and provider-operated logs/backups remains a release requirement.
This change does not erase Amazon or Cloudflare's separately controlled records.

## Photos and camera

Importing a photo uses your chosen document provider. Taking a photo opens an available camera application. Garmentiva makes a bounded, re-encoded copy in private app storage without preserving the original photoâ€™s EXIF metadata. The original file in your gallery or document provider remains under your control. The camera/document provider has its own privacy practices. Cancelled or replaced private photo copies can remain until local-data deletion or uninstall.

## Optional speech and spoken output

Voice navigation is optional. After an explanation in Garmentiva, it opens the deviceâ€™s speech-recognition service. That provider may process audio online under its own terms and settings. Garmentiva receives recognized text to match a small set of navigation commands; it does not store an audio recording. You can use touch controls instead.

Optional spoken safety information uses an available device text-to-speech engine. Language and offline availability depend on that engine. You can stop spoken output. Garmentiva does not operate its own speech service. Review your device/provider settings before choosing these features.

## Optional laundry notifications

Background reminders are off by default. You can enable them in More and allow notifications in device settings. Garmentiva schedules reminders locally, using saved laundry deadlines and a private record of deadlines already notified. Notification text is generic and does not include garment names, photos or financial details. It sends no notification data to a server.

You can disable this feature in More or device settings. Pausing, cancelling or completing a reminder removes its notification; deleting all local records cancels their notifications and clears their notification receipts. Device settings and battery restrictions can delay delivery. Force-stopping the app prevents reminders until you reopen it. Reboot, app update and clock-change handling rebuild schedules from saved records when the operating system permits it. A notification does not monitor the appliance or confirm a completed cycle.

## Reports you choose to export

The CSV report controls let you save garment profile, repair or wear-day records
through the system document picker. Reports contain personal records in plain
text and are not encrypted backups. They exclude label photos, care instructions,
private image paths, sign-in credentials and purchase receipts. Choose a storage
location you trust. Purchase prices, repair amounts and repair descriptions are
excluded unless you opt in. A confirmation precedes the save-location picker.
Your chosen document provider may store or synchronize the
file under its own settings and privacy practices; Garmentiva does not upload it
directly. No report is sent by email automatically.

Deleting app records, clearing storage or uninstalling Garmentiva does not delete
reports you exported. Manage those files through your chosen document provider.
Cancelled or interrupted writes may leave an incomplete file there.

## Encrypted backups you choose to save

The encrypted backup controls save clothing records, care history, profiles,
repairs, wear days, laundry records and referenced label images through the system
document picker. Images retain their original bytes, which can include embedded
image metadata. Backups exclude sign-in credentials, purchase receipts, Premium
grants, signing keys, device permissions and app preferences.

Garmentiva encrypts the selected records and images with your recovery phrase
before giving the file to your chosen document provider. Your phrase is not sent
to Garmentiva's hosted verifier or Amazon. The provider receives the encrypted
file and may store or synchronize it under its own settings and privacy practices.
Choose a location you trust and keep the phrase separately. We cannot recover a
lost phrase or recover your local clothing records from a server copy.

Restoration requires an empty destination database and disabled laundry
notifications. It does not restore account access or confer Premium ownership.
Deleting records, clearing app storage or uninstalling Garmentiva does not delete
saved backup files. Manage those copies through the document provider. Interrupted
writes can leave an incomplete file; verify a saved copy before relying on it.

## Support and external links

Opening the support or privacy links launches your browser and visits GitHub. GitHub may process information under its own privacy policy. Public issue reports can be read by others. Do not post private garment photos, receipts, household details or other sensitive information in public issues.

Choosing email support opens your email application; it does not send a message automatically. If you send a support message, the information you choose to include is handled by email services and used to respond to your request. Please send only the details needed to describe the problem. You may contact banksmi@mail.com about support correspondence or privacy questions.

## Retention and deletion

Your clothing records remain on your device until you remove them, use **More â†’ Delete all local data**, clear the appâ€™s storage in device settings, or uninstall it. In-app deletion removes garment, care-history, wear, repair and laundry records and private label/camera copies. Preferences such as language can remain. Original gallery/document-provider files are not deleted by Garmentiva. Automatic Android app backup is disabled; persistence on a device is not a backup service.

We have no server copy from which we can recover or remotely delete your local clothing records. Public GitHub posts and messages sent through external email services are separate from local app-data deletion and are subject to those servicesâ€™ controls.

## Device security and changes

Private storage relies on Android and your deviceâ€™s security configuration. This build does not add a separate biometric lock or its own storage-encryption layer. Protect access to your device. We do not claim that a compromised or rooted device is secure.

We will update this document if app data practices change. The publisherâ€™s final legal identity, jurisdiction-specific disclosures, support-correspondence retention process and store privacy questionnaire still require owner/legal review before a commercial release. This document describes implemented development behavior and does not certify legal compliance.
