# Main-package live sign-in validation

Status, 13 December 2026: **positive main-package sign-in and hosted verification
passed** on the owned emulator. The owner completed Amazon login/two-step
verification. The real HTTPS callback returned to the app, which displayed
"Tester session verified". The existing-session observer then passed one actual
test (2.174 seconds) after instrumentation restarted the target process.

The observer validated the saved encrypted credential, registered client,
`profile:user_id` scope, S256 request, and real authenticated session/entitlement
responses. The account remains independently unbound, with no active entitlement.
See `deliverables/validation/main-package-live-auth/`. Only the signed test APK
was installed; the existing main APK and personal Fire were preserved. Public
health snapshots omit screen text and input values. Tokens, authorization codes,
account handles and provider bodies are not part of the evidence.

No live LAT purchase, restore, fulfilment, customer binding, deletion, invitation
or app submission follows from this pass. One successful authenticated return
also does not establish that the earlier ANR is fixed.

The existing free scrcpy mirror targets only the owned `GarmentivaRelease_API36`
emulator (`emulator-5562`), with the visible title **Garmentiva-LAT-Sign-In**.
Audio and clipboard auto-sync are disabled. Software rendering/decoding restored
a usable mirror. The separate Node computer-use entry point failed to initialize;
the working CUA native-window interface was used instead. No Windows/browser
security barrier was bypassed.

The app's actual More → Tester sign-in → Sign in with Amazon control opened the
Amazon login form in the emulator's existing WebView Browser Tester. The fresh
emulator initially had no saved Amazon account. Enter credentials directly in that window;
never send them through chat or save them in the repository. The app's S256
request expires after five minutes. If the return is rejected because it expired,
return to the app and start a fresh sign-in; do not loosen state/expiry checks.

To repeat observation while the real session remains valid, run:

```powershell
$certificate = (Get-FileHash deliverables/android/lat-candidate/candidate-public-certificate.der -Algorithm SHA256).Hash
python scripts/run_lat_candidate_checks.py --sdk "$env:LOCALAPPDATA/Android/Sdk" --certificate $certificate --configured --live-session
```

This opt-in mode verifies the existing installed main APK and matching certificate,
does not replace the target app, installs only its signed instrumentation APK, and
selects **LatExistingSessionTest**. Instrumentation restarts the target process;
do not run while an authorization browser round trip is pending. No data is
cleared or uninstalled and no physical Fire is targeted. Its own output folder is
`deliverables/validation/main-package-live-auth/`; ordinary setup results remain
separate. Never run ordinary signed-out UI setup cases over a real session.

The observer requires the actual encrypted current credential, original minimal
scope and S256 request, and successful authenticated session/entitlement responses
from the real LAT Worker. The current pilot must remain independently unbound and
have no Premium entitlement. It emits only fixed booleans, with no tokens,
provider bodies, account handles, store customers or receipt IDs. It does not
create a session or bind a customer. A missing/expired session fails the test;
synthetic credentials cannot satisfy it. The one-test result adapter accepts the
Android runner's singular terminal result text.

## Anonymous cancellation and unresolved ANR

At 04:57:52 on 13 December, returning from an expired browser request produced an
Android input-dispatch ANR (MainActivity focus event, 5010 ms). Wait did not recover
the test process; Close app was used without clearing or uninstalling data. The
root cause is unknown and no product-code fix is claimed.

The opt-in `--configured --cancel-signin` mode now exercises three anonymous
browser-open/Back/signed-out-return cycles. It refuses saved owner access tokens
and restores temporary language/onboarding preferences. An initial fixture used
too many Back actions and failed because no Compose hierarchy was present; that
was not a reproduction of the ANR. With one Back and transition-aware assertions,
two actual runs passed all six cycles within the five-second response budget.
The last-ANR timestamp remained unchanged. These results do not establish that
the original failure is fixed, and do not test authenticated browser return.

Public health XML contains only structural attributes and ANR resource IDs;
screen text, descriptions and input values are removed. Raw diagnostics remain
under ignored app/build paths. This projection was applied to the recorded
cancellation snapshots after the runs; two privacy tests cover it. See
`deliverables/validation/main-package-auth-cancel/` and
`deliverables/validation/main-signin-preparation/` for exact scope.

The prior guard-tested product and guard-test APK are retained in dated local
history. Rebuilding for the new observer changed the product APK's Git provenance
metadata; an entry comparison found no other runtime-content change. This is not
a claim that the rebuilt byte-for-byte APK has itself completed new device tests.
The installed app was left untouched while owner sign-in was pending.

Positive sign-in does not prove IAP ownership. Amazon's entitlement was submitted
using **Submit to Test** and now shows **TEST — Approved**; it was not submitted
to Live. LAT app distribution, safe Fire-device/signing custody, reviewed customer
binding and genuine Premium delivery remain gates. Recognition and checkout remain disabled. All 17 launch
languages and human safety review remain required; no paid service is authorized.
