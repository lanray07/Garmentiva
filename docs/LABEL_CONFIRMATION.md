# Confirmation belongs to the reviewed form

On 12 December 2026, manual label confirmation was bound to the exact current
garment name, fabric/colour/separate settings, six care fields, notes and photo
path. A changed value makes the prior attestation inapplicable; save requires
confirmation of the current values. The click handler checks the same condition
again. A successful image import or transformation changes the private photo path
and therefore invalidates prior confirmation. No inference result or confidence
score can check the box. Returning to the identical reviewed values retains the
same attestation; this is a value snapshot, not a history of every keystroke.

Previously the independent checkbox stayed true after editing those fields or
transforming a photo. The new guard prevents that stale confirmation from being
used to save different values. It remains a user attestation about the original
label, not manufacturer validation or proof that a cropped label is complete.
The full label still needs careful review; uncertain instructions remain unknown.
No recognition model, automatic care permission or safety wording was added.
All 17 launch languages and their pending human reviews remain required.

Two new real Compose cases passed on each of the physical Fire HD 10/API 28 and
owned AOSP API 36 emulator. They exercise changed temperature/notes/name and real
rotation/crop file writes, require renewed confirmation, then inspect the exact
saved callback values. They do not write Room records or open a real camera or
system document picker. Gallery/camera return flows are not newly certified.
Eight existing image, manual-entry/navigation and care-history/timer cases also
passed on each device. Ten focused cases per device is not a fresh execution of
the full default 73-case suite. The app APK is identical across those runs;
the runner hashes differ before/after the test-harness correction.

The initial two tests failed during setup on both devices because the test's
English context hid its ActivityResultRegistryOwner. Preserving the actual owner
fixed that harness error. The raw failing runs and APK hashes are retained apart
from the final passes. No app safety assertion passed in those setup failures.
QA/release builds and lint passed with zero errors and 130/123 warnings. The
ordinary release is unsigned, has no INTERNET permission and includes no Paddle
experiment files. It is not a commercial submission artifact. Evidence is under
`deliverables/validation/label-confirmation/`; local ignored APKs are retained
under `deliverables/android/qa/label-review/` and the corresponding release folder.

No purchase, entitlement, fulfilment, paid service or store submission was enabled.
Scanner rights/independent validation/Fire inference, actual LAT billing, complete
commercial features, reviewed signing and human safety reviews remain blockers.
