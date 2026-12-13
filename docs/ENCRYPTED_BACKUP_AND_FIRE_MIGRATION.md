# Encrypted backups and Fire migration

## Multi-profile interruption — 13 December 2026

The approved Appstore replacement removed the old app from owner profile 0 but
could not replace the old signer retained by another Fire profile. Other-profile
private data is untouched. Return to the original owner installation is now the
priority; actual owner phrase entry and restore verification remain pending.
See [the precise scope and evidence](../deliverables/validation/fire-profile-recovery/README.md).

Before any future signing-key migration, run the read-only
`scripts/check_fire_migration_profiles.py --serial <explicit-existing-device>`.
It conservatively refuses secondary-profile state, including inactive state.
Do not uninstall globally or remove another profile to bypass that gate.

For this interrupted attempt, build `scripts/Build-OriginalRecovery.ps1` with
the protected recovery directory and explicit `-DeviceSerial`. The separate
Garmentiva Original Recovery window asks the owner for the existing phrase in
both fields. It sends the phrase only to the local recovery backend's stdin.
The backend checks the original APK/signature and vaults, reinstates only owner
profile 0 and refuses to overwrite nonempty owner storage. It verifies original
file bytes and decoded records/photos before reporting success. The original
app must then be reopened for data review and reminders. This is not LAT
migration or a claim that other-profile recovery has been validated.

13 December follow-up: actual saved-vault verification and the encrypted Fire
copy now pass; see [observed recovery evidence](../deliverables/validation/private-recovery/README.md).
An [isolated original rollback](../deliverables/validation/original-rollback/README.md)
now also passes. Final physical migration approval remains a separate gate;
physical Fire rollback and hardware Keystore restoration are not certified.

The private QA bridge now uses ASCII armor, private decoding and exact readback.
A real synthetic transfer reproduced raw ADB stdin truncation before this fix.
No owner phrase is sent through that bridge; the temporary QA phrase is generated
only for the selected-record rehearsal and cleaned with its generated files.
Empty-inbox cleanup never recursively deletes unknown files.

If capture saved all three vaults but the private rehearsal failed, use
`scripts/Open-RecoverySetup.ps1 -RecoveryDirectory <protected-existing-folder>`
to resume saved-file verification with the SAME owner phrase. The native utility
validates the folder and required files and never replaces those vaults.

The personal Fire installation must remain in place until a fresh protected
snapshot, actual restoration rehearsal, independent recovery copy and final
migration review pass. Nothing in these tools uninstalls or clears that app.
Recognition and checkout remain disabled. All 17 commercial launch languages
and independent language review remain required.

## Application backup and restore

More → Encrypted backup uses Android's document picker and a separate recovery
passphrase. `RecordBackup` takes a Room transaction snapshot of all eight record
tables and every referenced label photograph, including care-history photos.
It preserves IDs, restrictions, confirmation timestamps, notes, costs, profile
composition, wear days, laundry membership and reminder state. It does not
reconstruct records from CSV or reinterpret care instructions.

Only structured record values and content-addressed photos are transported.
OAuth state, provider identifiers, purchase journals, Premium grants, keys,
notification preferences and app permissions are excluded. Backup portability is
available without a purchase. This does not complete every commercial Premium
benefit in the master brief.

The envelope is versioned `GARMVLT1`, with a purpose byte, random 16-byte salt,
random 12-byte nonce and AES-256-GCM ciphertext/tag. The complete header is
authenticated. PBKDF2-HMAC-SHA256 uses a fixed 600,000 iterations. Purpose D is
record transfer; S is signing recovery; R is original-installation rollback.
The app accepts only D. No Windows or Android device key is needed to decrypt a
portable copy. Use a strong unique 20–128-character passphrase, recorded securely
by its owner; it is not an Amazon password and cannot be recovered by the app.
Passphrases are not saved in Android instance state, files or logs.

Envelope bounds: 128 MiB plaintext, 32 MiB per archive entry, 10,000 rows per table
and 10,000 photos. The app additionally limits each transfer to one sixteenth of
its maximum heap, shows that device limit, reserves memory headroom and bounds
record JSON to a quarter of the transfer budget. Low available memory can reduce
capacity further. This initial implementation is bounded, not a streaming backup
for unlimited collections. Only stored ZIP entries are accepted. Duplicate/traversing names,
unknown entries, missing/changed photos, malformed UTF-8, duplicate JSON keys,
unsupported schemas/columns/types, overflowing care integers, unrecognized care
history provenance, foreign-key errors and invalid domain values
are rejected. Restore creates its staging database from shipped schema assets,
never backup-provided SQL. Known schema versions 1 and 2 use the actual Room
migrations; no original confirmation date is invented. New staging files use
exclusive names and label directories cannot redirect into other storage.

After decryption and validation, a preview shows garment/repair/load/photo
counts. Explicit confirmation restores only into a database whose eight tables
are all empty; the empty check and inserts share one transaction. Existing
records are never merged or overwritten. Photos go into a new private directory
and references are rebased. Failed inserts roll back and only that new directory
is removed. Laundry notifications must already be off; imported reminders are
preserved as records and require review before notifications are enabled.

The file provider can fail or leave an incomplete encrypted output. The app
reports failure; it does not claim atomic document-provider writes. Always verify
restoration and keep the original installation before relying on a new copy.
This feature encrypts portable files; it is not a claim that the existing Room
database is encrypted at rest or that deleted flash blocks are securely erased.

## Protected owner recovery workflow

With JDK 17, the existing Android SDK and the free dependency in
`scripts/requirements-preservation.txt`:

```powershell
./scripts/Open-RecoverySetup.ps1
```

The local window asks the owner to enter and confirm a new recovery passphrase.
Do not send it through chat. Files are created under a new
`%USERPROFILE%/.codex/garmentiva-recovery/` subdirectory restricted to the current
Windows user and SYSTEM, outside Git. No existing recovery file is replaced.

The signing copy reuses the existing candidate identity. Its PKCS12, alias and
keystore password are inside an authenticated S vault. A recovered private-key
sign/verify challenge checks the pinned certificate without needing DPAPI or the
original source paths. This proves portable recovery of that identity; it does
not adopt/register a release key or establish an independent storage copy.

The Fire capture accepts only the known offline debuggable main app
0.2.0/code 2 and its pinned original signer. It stops that process for snapshot
consistency, without install/uninstall/data clear. The original APK and private
storage (including the observed auxiliary `app_dxmaker_cache` directory) are
retained inside R; transient platform cache/code-cache/lib paths are excluded.
No hardware-backed Android Keystore key is exported. Unknown storage layouts
stop the workflow instead of silently discarding data. The owner must reopen
the original app afterwards; reminders can pause while it is stopped.

SQLite integrity, foreign keys and selected-data roundtrip are checked locally.
The actual app importer is then rehearsed in an exclusively new QA database on
the Fire. The exact installed QA and test APK bytes are checked before any
private copy is sent. Only selected record/photo data, encrypted with a temporary
test phrase, enters that QA inbox. No real owner passphrase, account credential
or signing key enters QA. The private test compares records/photos after actual
Room migration and export, emits fixed booleans, and deletes its generated copy.
The original main database is never the restore destination.

The owner then re-enters the recovery phrase to verify the saved files again,
without DPAPI, including another private rehearsal through the current QA build.
QA rebuilds/installs and private rehearsals share a lock so they cannot race.
`recovery-report.private.json` stays protected and outside Git.
Only redacted outcome/provenance reports belong in public deliverables.

After explicit owner authorization of this destination,
`scripts/copy_recovery_to_fire.py --recovery-directory <protected-directory>` can
copy **only the three encrypted vaults** to a new shared Downloads folder on the
existing Fire. Each copy is pulled back and its SHA-256 checked. No plaintext,
passphrase, raw keystore or DPAPI configuration is copied. This provides a copy
on a separate physical device using existing hardware; it is not cloud storage.
Keep the passphrase separately. Copying does not authorize app replacement.

## Final migration gates and rollback

1. Verify the real private-data QA rehearsal and fresh passphrase re-entry, plus
   at least one independent encrypted recovery copy. A synthetic test alone is
   insufficient. Keep the original signed APK, byte-preserving private archive
   and logical record/photo vault. Complete an isolated original-installation
   rollback rehearsal before relying on that path; archive-byte verification
   alone is not a physical-device rollback test.
2. Review signing custody and the exact tested LAT binary. Amazon re-signs store
   builds: its account certificate is distinct from the local upload certificate.
   Confirm the actual Appstore certificate on the downloaded installation.
3. Complete truthful LAT/export declarations and distribute through the selected
   tester group. Do not treat a saved draft group or TEST-approved IAP as an
   active LAT app or delivered invitation.
4. If the personal app was used after capture, take and validate a fresh snapshot
   before migration. Do not uninstall against stale backup evidence. Obtain
   explicit approval for the exact reviewed replacement/rollback operation only
   after the preservation gates pass. These scripts contain no automatic
   personal-app uninstall or data-clear path.
5. After an approved install, restore via the app document picker into the empty
   LAT database. Verify selected records, history, costs, images and reminders
   before deleting any recovery copy. Re-authenticate independently; a backup
   cannot grant Premium or transfer an account/store identity.
6. Establish the [independently reviewed LAT customer binding](TRUSTED_CUSTOMER_BINDING.md)
   before purchase/restore/RVS/actual benefit delivery and SDK fulfilment tests.
   Keep all commercial release gates, 17 languages and recognition restrictions.

References: [Amazon re-signing](https://developer.amazon.com/docs/app-submission/understanding-submission),
[OWASP PBKDF2 guidance](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html),
[cryptography AEAD API](https://cryptography.io/en/latest/hazmat/primitives/aead/).
These choices are not a claim of certification or independent security approval.
