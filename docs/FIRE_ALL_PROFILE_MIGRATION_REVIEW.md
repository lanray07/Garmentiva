# Fire all-profile package migration review

Status: **approved shared-package removal executed; Amazon delivery verified;
owner record/photo import pending**. Final protected snapshot creation,
saved-file verification, independent readback and isolated original replay passed.
See [actual execution evidence](../deliverables/validation/final-fire-migration/README.md).
The owner profile is current and unlocked. This concerns only the existing
Garmentiva package on the owner's existing Fire. It does not remove a profile,
change account registration, alter parental controls or clear another app.

## Verified preservation basis

- The physical owner original 0.2.0/code 2 was restored. Every selected private
  file matched recovery; decoded records and referenced photo bytes matched
  before/after opening the original app and again after secondary-profile work.
- Original APK, private-file rollback archive, portable records/photos and signing
  recovery are protected outside Git. The three encrypted Fire copies pass exact
  readback. The owner holds the phrase; it is not stored in chat or source.
- The device has two local profiles. Real same-signer instrumentation confirmed
  the secondary application's actual profile UID and read both credential- and
  device-protected storage twice. Its permanent Garmentiva file inventory is
  empty. No file contents/names were exported and no target files were written
  or deleted by the probe. Original APK and profile installation flags match.
- The secondary profile and its other apps remain intact. Empty Garmentiva
  storage is not permission to delete a profile or its other data.

See [actual inventory evidence](../deliverables/validation/profile-inventory/README.md).
The earlier single-profile replacement approval did not authorize removal of
the shared package from both profiles. The owner has now separately approved
the exact reviewed all-profile replacement and original fallback. That approval
remains conditional on the fresh preservation checks; no additional approval is
needed for the same reviewed operation once they pass.

## Exact proposed operation

1. Verify the adult owner profile is current and unlocked. Recheck original APK,
   all affected profiles, owner records/photos and encrypted-copy readbacks.
   Refresh the secondary inventory while its storage remains unlocked. Changed
   or inaccessible data blocks replacement; do not reuse a stale empty result.
2. After explicit all-profile approval, remove **only `com.garmentiva.app`** from
   both profiles to release its original shared signing identity. Owner data is
   recoverable from validated encrypted files; the secondary permanent app
   storage is verified empty. Retain both profiles and every other application.
3. Install the already acquired free Amazon **TEST 1** LAT app through Appstore
   in the adult owner profile. Do not spoof installer identity or sideload the
   developer-signed console download as LAT delivery.
4. Before opening/importing, verify actual installed package, version/code,
   Amazon signing certificate and Appstore installer. Keep recognition and
   checkout disabled. Unexpected identity or installation state stops the flow.
5. Restore `records.garmvault` through the app's document picker into its empty
   database. The owner enters the existing phrase directly on the Fire. Validate
   records, history, restrictions, costs, photos and reminders. Keep every
   recovery file. Do not enable billing in the secondary/child profile.
6. Only after data/distribution checks pass, perform adult-owner LWA sign-in,
   independently reviewed customer binding and controlled free LAT billing
   validation. No retail charge or paid service is authorized by this plan.

## Original fallback

If the LAT install fails and the target is absent, the extended owner-operated
Original Recovery tool can reinstall the exact signed original APK from R,
reinstate the verified-empty secondary installation, then restore and compare
the owner files and decoded records/photos. It requires explicit all-profile
fallback approval recorded locally, the owner phrase, intact vault hashes,
exact device/profile scope and the verified-empty secondary result.

This path refuses any installed or kept-data target. It does not uninstall an
unexpected LAT installation, downgrade a package, bypass the verifier, root the
Fire or overwrite existing owner records. Such a state requires review before
further mutation. It does not transfer Android Keystore hardware keys.

The retained-original owner restore has actually passed on the physical Fire.
The new globally-absent fallback has host guard tests and a compiled Windows
window; it has not yet been exercised on that physical Fire. Earlier isolated
original APK/private-file replay passed. Do not equate these scopes.

All 17 launch languages and human safety-language review remain required.
Unvalidated recognition stays disabled. Full commercial release is still blocked;
this operation prepares private LAT setup only.
