# Actual secondary-profile inventory — 13 December 2026

CI now passes for commit `9c8d1ed`:
[run 49144326036](https://github.com/lanray07/Garmentiva/actions/runs/49144326036).
The inspected final snapshot folders have no vault or report files. Only the
earlier verified recovery report exists. The final window was closed, so it was
reopened at Ready and the exact completion message/folder requested. Approval
is retained, but no shared-package removal or LAT installation has occurred.

Latest follow-up: the owner approved the exact all-profile replacement and
original fallback. The owner profile is unlocked; final fresh protected snapshot
creation/verification and independent readback remain gates before removal.
The old Original Recovery window still displayed Working although its backend
had finished and no direct child remained. Both native helpers now consume one
JSON result line and require process exit/code/success, rather than waiting for
pipe EOF that descendant processes may retain. They compile, and Recovery
Setup's synthetic DPAPI check passes. End-to-end owner entry in the corrected
snapshot window remains pending. Earlier unapproved/locked statements below
describe the prior state.

The first fresh device check still showed owner profile 0 current and the
secondary profile stopped. The operator navigated the normal Fire profile
chooser and selected the existing secondary profile; Android then confirmed
that profile as `RUNNING_UNLOCKED`. No account deregistration, profile deletion
or parental-control change occurred.

`run-as` still reported a corrupt installation after its storage became
available. This message was not treated as data corruption or empty storage.
The [AOSP implementation](https://android.googlesource.com/platform/system/core/+/846fedb3664c9b2a43970c133071b68a8278014f/run-as/run-as.cpp)
can emit that error at its app data-directory validation. No filesystem
permissions, UID checks, SELinux policies or verifier settings were changed.

A separate, opt-in instrumentation helper was built using the existing signing
identity that matches the original prototype. It independently checked its
actual secondary-profile UID, the original 0.2.0/code 2 offline/debuggable
application, signer and original APK bytes before inspecting both credential-
and device-protected data roots. It inventoried permanent files twice and
required identical results; unknown roots/links/unstable files fail closed.

**Actual result: both storage areas are readable and permanent Garmentiva files
are absent.** No private file contents or names were exported; aggregate private
fingerprints and raw instrumentation output remain in protected local storage.
The original APK and all original profile installation flags were unchanged.
The inventory was successfully repeated from owner UI context while the explicit
secondary target remained unlocked; its actual UID was checked again in-process.

The first host `adb install` timed out without an observed package install
session. Separate normal APK transfer plus device `pm install` succeeded. The
same installed helper is subsequently reused only after exact APK comparison.
No verifier or parental-control bypass was used. The generated temporary helper
APK was removed; no target/profile files were cleared or uninstalled.

Local assembly/lint passed, with 0 lint errors and 4 warnings. Six recovery
guard tests, four inventory parser/context tests and native recovery-window
compilation pass. The new globally-absent original fallback has host guard
coverage, but has not been physically exercised; do not conflate that with the
already successful retained-original physical owner recovery.

The device has two local profiles. Owner records and referenced photo bytes
again match the post-recovery baseline, and all encrypted copies pass readback.
The normal profile switcher returned to the adult owner's lock screen, where
local owner unlock is pending. No all-profile package replacement is approved
or executed. See [the exact proposed operation](../../../docs/FIRE_ALL_PROFILE_MIGRATION_REVIEW.md).

LAT installation, Fire LWA/customer binding, purchase/restore/fulfilment remain
unverified. Checkout and unvalidated recognition stay disabled, all 17 languages
remain required, and no paid service or retail purchase was used.
