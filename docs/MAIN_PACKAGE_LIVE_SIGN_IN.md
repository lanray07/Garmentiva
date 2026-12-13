# Main-package live sign-in validation

Status: real Amazon login page reached; owner login/consent and positive hosted
verification are still pending. No purchase, customer binding, fulfilment,
deletion, invitation or LAT submission follows from opening this page.

The mirror is currently back at the signed-out Tester sign-in control. Start a
fresh request there when ready; the earlier request expired without credentials.

The existing free scrcpy mirror targets only the owned `GarmentivaRelease_API36`
emulator (`emulator-5562`), with the visible title **Garmentiva-LAT-Sign-In**.
Audio and clipboard auto-sync are disabled. Software rendering/decoding restored
a usable mirror. The separate Node computer-use entry point failed to initialize;
the working CUA native-window interface was used instead. No Windows/browser
security barrier was bypassed.

The app's actual More → Tester sign-in → Sign in with Amazon control opened the
Amazon login form in the emulator's existing WebView Browser Tester. The fresh
emulator has no saved Amazon account. Enter credentials directly in that window;
never send them through chat or save them in the repository. The app's S256
request expires after five minutes. If the return is rejected because it expired,
return to the app and start a fresh sign-in; do not loosen state/expiry checks.

After the owner finishes real consent and the app shows a verified session, run:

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

Positive sign-in does not prove IAP ownership. Keep the reviewed binding rule,
unpublished test IAP/distribution, safe Fire-device/signing custody and genuine
Premium delivery gates. Recognition and checkout remain disabled. All 17 launch
languages and human safety review remain required; no paid service is authorized.
