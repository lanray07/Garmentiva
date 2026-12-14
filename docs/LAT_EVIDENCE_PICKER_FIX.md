# Evidence export after document-picker return

Code 7 sign-in and product discovery passed on the actual Fire. Its first evidence
save attempt failed immediately and left a new zero-byte `.garmbinding` file. The
existing records, three encrypted recovery vaults and account registration were
unchanged. No usable customer evidence, binding or entitlement was created.

The controller rejected exports whenever its foreground flag was false. The flag
is reset in onStop and restored in onResume, while an Android activity result can
arrive before onResume. See the [Android activity reference](https://developer.android.com/reference/android/app/Activity.html).
This is a definite lifecycle defect consistent with the observed immediate
failure. It does not establish that every later encryption/write step works on
the Fire; those still require a successful actual export and local decryption.

Code 8 defers the returned URI until the Activity has resumed, bounded to ten
seconds. It then requests a new SDK customer observation and retains all existing
mode, signer, installer, session, identity-freshness and final-write checks. An
account change, closed/backgrounded Activity, timeout or stale identity fails
closed. A pending export does not create a customer binding or purchase permit.

The LAT UI prevents another save while export is pending and handles an unavailable
document picker. Failed exports expose only one fixed support code, with the
existing localized explanation; no exception text, URL, token, identifier or
provider response is displayed:

| Code | Check that did not complete |
| --- | --- |
| GVE-01 | Main-package export eligibility and content URI |
| GVE-02 | Bounded foreground resumption |
| GVE-03 | Fresh unchanged SDK customer observation |
| GVE-04 | SDK mode and Amazon installation origin |
| GVE-05 | Fresh authenticated verifier session |
| GVE-06 | Public recipient loading and encryption |
| GVE-07 | Final identity/session/foreground recheck |
| GVE-08 | Encrypted file write |

The new signed-emulator regression delivers an export request before resume,
requires its callback to wait, resumes the controller and confirms the sideloaded
test installation still cannot export trusted evidence or unlock benefits. Its
only injected customer is synthetic and confined to the instrumentation APK.
No valid provider token, origin or entitlement is fabricated.

Code 8 remains an evidence-only update, with checkout and recognition disabled.
All 17 locale drafts remain required. Physical export/decryption, independent
ownership review, binding, permitted checkout and live fulfilment are pending.

## Validation on 14 December 2026

The final code 8 candidate passed all seven signed-emulator cases, including the
new deferred-callback regression, plus 114 unit cases, QA assembly, full LAT lint
and signature/configuration verification. Both source CI jobs passed at `764da1b`.
An emulator System UI startup ANR was recovered using Wait before the successful
guarded run; no wipe, clear or uninstall was used. The physical Fire was unchanged.
The saved private Amazon draft retains code 8 and the intended tester group after
reload, awaiting export-declaration/submission approval. See
[redacted evidence](../deliverables/validation/lat-binding-evidence/code8-picker-fix.json).
These checks do not certify actual Fire export, customer binding or live billing.
