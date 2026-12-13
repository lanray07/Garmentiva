# Fire multi-profile migration interruption — 13 December 2026

Latest observation at 17:40 UTC: **actual owner recovery now passes**. The
protected physical recovery report confirms every selected private file matched
the verified original and records/photos validated. Android shows the original
0.2.0/code 2 installed in owner profile 0 again. The original app opened and
rendered its restored dashboard. Decoded records and all referenced photo bytes
were identical before and after launch; the installed APK matches recovery.
All three encrypted Fire copies passed another readback. See
[redacted actual outcomes](owner-restored-2026-12-13.json).

The outer TAR hash differs from the earlier archive; filesystem/container
metadata is not equivalent to individual file-byte or decoded-record equality.
The actual restoration comparison checked individual files, and the launch
follow-up compared every decoded record and photo byte. No mismatch was ignored
in those comparisons. Post-launch validation stopped the original for a
consistent read; reopen it to resume reminders.

Migration remains blocked for all-profile preservation: the secondary profile
is not started, and its `run-as` inspection reports a corrupt installation.
Neither condition proves empty data. Its private storage has not been backed up,
cleared, removed or bypassed. The owner was asked to open/unlock that existing
profile locally without launching Garmentiva, so its storage can be inspected
before preparing encrypted recovery. No global package uninstall is authorized
by the earlier owner-only replacement approval. Earlier pending-owner-recovery
statements below are historical.

Follow-up: corrected commit `4d62267` passed both Android/build and Cloudflare
jobs in [CI run 49134161678](https://github.com/lanray07/Garmentiva/actions/runs/49134161678).
The physical owner restore is still unverified: Android reports owner profile 0
as uninstalled, and no successful recovery report exists. The corrected owner
window has been reopened for local entry of the existing phrase. Do not confuse
CI or saved-vault verification with actual owner restoration.

The supplied invitation opened the TEST 1 listing on the existing Fire. The
listing was free. Its initial target was a different registered device; the
operator matched the actual Device Options name and selected the existing Fire.
The owner explicitly approved the zero-cost delivery and Terms of Use. Amazon
confirmed tester enrollment and automatic delivery, and the acquired TEST 1
entry appeared in the Fire Appstore library.

Before replacement, a fresh original APK/private-file capture exactly matched
the already owner-verified recovery hashes. The three encrypted independent
copies passed another readback. No phrase was needed for that comparison.

The Appstore update required uninstalling the old app. The owner explicitly
approved the reviewed replacement and encrypted restore, and both uninstall
prompts were confirmed. Android removed the original from owner profile 0 but
retained its 0.2.0 package in another existing Fire profile. The new LAT signer
cannot replace that retained installation. The other profile's private data
has not been accessed, cleared or removed. The LAT APK is not installed.

The operator should have checked all profiles before replacement. The new
`check_fire_migration_profiles.py` gate now conservatively blocks unknown or
secondary profile state before signing-key replacement, including inactive
secondary profile state. It correctly blocks this physical device.

`restore_original_fire.py` and the separate owner-operated Original Recovery
window provide a controlled return to the original owner installation. The
backend validates saved-vault hashes, decrypts the original/record copies from
stdin, compares records/photos, verifies the exact retained APK and certificate,
and reinstates only owner profile 0 using install-existing. It refuses nonempty
owner storage, writes only the validated original archive and compares every
selected private file plus decoded records/photos afterwards. No uninstall or
other-profile data operation exists in this recovery path.

Fire refused force-stop of its protected Appstore service. That attempted pause
had no effect; the recovery path was corrected to leave the protection intact.
The store's conflicting signer cannot replace the retained original package.

Validation: five host profile/identity/lookup guard cases pass; existing private-archive
validation (3) and decoded rollback comparison (3) also pass. The Windows helper
compiled. These are not proof that physical recovery has completed. The actual
owner phrase entry and physical restore are pending; the original owner app must
be reopened after successful recovery to inspect data and resume reminders.

The first owner-window attempt did not complete. A read-only reproduction found
that `pm path` defaults to the now-uninstalled owner profile and returns no APK;
an explicit retained-profile APK query finds the byte-identical verified original.
The backend now selects that still-installed profile for APK lookup only, with
a regression test. Its private failure outcome records fixed stage/type values
without secret or payload text. The actual phrase-entry retry remains pending.

CI run 49133931875 passed Cloudflare checks and host validation, then failed
resolving the unchanged KSP Gradle plugin before Android tasks could execute.
This is not a successful Android build; the correction needs a fresh CI run.

No live Fire sign-in, binding, purchase, restore-entitlement or fulfilment test
has passed. Checkout and recognition remain disabled, all 17 languages and human
safety review remain required. No paid service, overage or Premium purchase was
authorized or used. Private device/profile names, invitation token, serial,
subjects, payload hashes and vaults are excluded from public evidence.
