# Garmentiva privacy policy

Last updated: 12 December 2026. Applies to the current Garmentiva 0.5.0 development build. The project is maintained at [lanray07/Garmentiva](https://github.com/lanray07/Garmentiva). Contact: [banksmi@mail.com](mailto:banksmi@mail.com).

## Your clothing records

Garmentiva stores garment names, care instructions, label photos you import or capture, purchase details, composition, recorded wear days, repairs and laundry plans in its private storage on your device. You choose what to enter. Missing information is not filled in automatically. There is no Garmentiva account or cloud synchronization in this build.

The app does not have Android network permission and does not upload these records to a Garmentiva server. We have not integrated advertising, analytics, crash-reporting services or a cloud AI service. Automatic care-label recognition is unavailable. This build does not take purchases or store payment details.

## Separate developer QA services

The separate developer-only **Garmentiva QA** application is not the store release described above. Its optional Premium check contacts Amazon's installed Appstore SDK/client to retrieve the current store customer, product details and purchase-update receipts. Customer/receipt identifiers stay in the QA process memory; they are not sent to a Garmentiva verification server, printed in public test results or used to unlock Premium. Amazon's services have their own privacy practices. App Tester checks use synthetic sandbox accounts and temporarily configured test catalogs. The ordinary debug, preview and release variants exclude this SDK. Production billing requires a further privacy review and updated disclosures before enabling purchases.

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

## Photos and camera

Importing a photo uses your chosen document provider. Taking a photo opens an available camera application. Garmentiva makes a bounded, re-encoded copy in private app storage without preserving the original photo’s EXIF metadata. The original file in your gallery or document provider remains under your control. The camera/document provider has its own privacy practices. Cancelled or replaced private photo copies can remain until local-data deletion or uninstall.

## Optional speech and spoken output

Voice navigation is optional. After an explanation in Garmentiva, it opens the device’s speech-recognition service. That provider may process audio online under its own terms and settings. Garmentiva receives recognized text to match a small set of navigation commands; it does not store an audio recording. You can use touch controls instead.

Optional spoken safety information uses an available device text-to-speech engine. Language and offline availability depend on that engine. You can stop spoken output. Garmentiva does not operate its own speech service. Review your device/provider settings before choosing these features.

## Optional laundry notifications

Background reminders are off by default. You can enable them in More and allow notifications in device settings. Garmentiva schedules reminders locally, using saved laundry deadlines and a private record of deadlines already notified. Notification text is generic and does not include garment names, photos or financial details. It sends no notification data to a server.

You can disable this feature in More or device settings. Pausing, cancelling or completing a reminder removes its notification; deleting all local records cancels their notifications and clears their notification receipts. Device settings and battery restrictions can delay delivery. Force-stopping the app prevents reminders until you reopen it. Reboot, app update and clock-change handling rebuild schedules from saved records when the operating system permits it. A notification does not monitor the appliance or confirm a completed cycle.

## Support and external links

Opening the support or privacy links launches your browser and visits GitHub. GitHub may process information under its own privacy policy. Public issue reports can be read by others. Do not post private garment photos, receipts, household details or other sensitive information in public issues.

Choosing email support opens your email application; it does not send a message automatically. If you send a support message, the information you choose to include is handled by email services and used to respond to your request. Please send only the details needed to describe the problem. You may contact banksmi@mail.com about support correspondence or privacy questions.

## Retention and deletion

Your clothing records remain on your device until you remove them, use **More → Delete all local data**, clear the app’s storage in device settings, or uninstall it. In-app deletion removes garment, care-history, wear, repair and laundry records and private label/camera copies. Preferences such as language can remain. Original gallery/document-provider files are not deleted by Garmentiva. Automatic Android app backup is disabled; persistence on a device is not a backup service.

We have no server copy from which we can recover or remotely delete your local clothing records. Public GitHub posts and messages sent through external email services are separate from local app-data deletion and are subject to those services’ controls.

## Device security and changes

Private storage relies on Android and your device’s security configuration. This build does not add a separate biometric lock or its own storage-encryption layer. Protect access to your device. We do not claim that a compromised or rooted device is secure.

We will update this document if app data practices change. The publisher’s final legal identity, jurisdiction-specific disclosures, support-correspondence retention process and store privacy questionnaire still require owner/legal review before a commercial release. This document describes implemented development behavior and does not certify legal compliance.
