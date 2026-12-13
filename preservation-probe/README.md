# Prototype profile preservation inventory

Developer-only, opt-in instrumentation for the existing offline, debuggable
Garmentiva 0.2.0/code 2 prototype. This module is never a product dependency and
has no activity, service, provider, permission or network capability. Build only
with `-PprofilePreservationProbe=true`.

Its APK must use the exact original prototype signing identity. The guarded
host runner checks that signer, the original APK hash and unlocked secondary
profile state. Only owner or intended-secondary UI contexts are accepted; actual
target profile identity is independently checked inside instrumentation. An
existing exact helper APK is reused after byte comparison; otherwise only the
separate helper package is installed through the normal device package verifier.
It never updates, clears or uninstalls the original application.

The platform invokes the instrumentation in the target profile's application
UID. The helper independently checks its actual UID/profile, target version,
debuggable/offline status, signing certificate, original APK bytes and exact
credential/device-protected data roots. It does not use root, change file
permissions or bypass the platform's `run-as` checks.

Both private storage areas are inventoried twice. Unknown roots, links, unstable
files or exceeded bounds reject the result. Permanent roots match the existing
preservation policy; Android cache/code-cache/lib roots are transient and excluded.
No file contents or names are exported. The aggregate fingerprint and file count
remain in a protected local outcome. The public result is only redacted booleans.

The probe code creates/deletes no target files. Android's normal instrumentation
startup may initialize its Application/providers; it is not a filesystem freeze
or an assertion that the Android runtime makes no cache changes.

From an existing ACL-protected recovery directory, after building locally:

```powershell
python scripts/run_profile_inventory.py --serial <existing-Fire> --user <secondary-id> --recovery-directory <protected-recovery-directory>
```

The runner requires verified owner recovery, verifies the unchanged original APK
and installed-profile flags afterwards, and saves raw instrumentation output only
inside that protected directory. An empty-file result is an inventory of app
storage, not evidence that the profile or its other apps may be deleted. A
nonempty result is not a backup and requires a separate encrypted export and
restore rehearsal. Neither result authorizes global package removal or migration.
