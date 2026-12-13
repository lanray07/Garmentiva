# Main sign-in and tester-selection preparation

A full reload of the initial LAT form retained Garmentiva Billing LAT selected,
with other groups unchecked. This establishes draft persistence, not active
association, invitation delivery or test activation. The prior enrollment error
remains a historical failure of that separate screen. Premium was rechecked:
Ready to Submit; no test publication. No Submit IAP/Submit Test was clicked.

The signed main-package app opened Amazon's actual login form through its real
sign-in control on the owned AOSP emulator. The fresh emulator needs owner login
and consent. No real signed-in session, purchase, restore or fulfilment passed.
No credentials, account identifiers, receipts, provider bodies or signed download
links were exported into this evidence. The public documents are referenced from
docs/AMAZON_LAT_PREPARATION.md. No confidential console snapshot is included.

A new opt-in existing-session observer and anonymous cancellation fixture compiled
with the existing provisional key (latest build 1m27s). Package/target/signature
checks passed. The CLI rejected
--live-session without --configured with exit 2 before device I/O. The observer
has NOT RUN against a real authenticated session; compilation is not a pass.
The current test APK was installed on the owned emulator for cancellation checks
only. The product APK was not replaced by those runs.

An actual ANR occurred at 04:57:52 when returning after an expired authorization
request. The test process was closed through Android's dialog without clearing
data. See anr-observation.json for the sanitized symptom. No root cause or runtime
fix is claimed. An initial fixture sent too many Back actions and failed with an
absent Compose hierarchy; that was not a reproduction of the ANR. The corrected
single-Back fixture passed two actual runs of three cycles each. The first pass
is retained here; the second is in ../main-package-auth-cancel/. The last-ANR
timestamp remained unchanged after both runs. Six anonymous cancellations do not
establish authenticated-return stability or successful login.

Public health XML from the second run was projected after execution to keep only
structure and ANR resource IDs. Screen text/descriptions/input values are removed;
raw snapshots remain ignored locally. The runner now applies this projection on
write, and two local privacy tests passed. The mirror was left at the responsive
signed-out Sign in with Amazon control, ready to start a fresh five-minute request.

The runtime APK's only changed ZIP entry is Git provenance metadata. The prior
product/guard APKs were pulled from the owned emulator into dated local history,
without install, clear or stop. The new optional observer mode preserves the
installed product, installs only the signed test APK, and restarts the process
through instrumentation only AFTER the owner completes sign-in. Existing signed
setup checks remain separate from this observer. No real account is auto-linked.

The separate Node computer-use entry point failed to initialize. CUA native
window control and the existing free scrcpy installation worked; software video
rendering/decoding was used. Clipboard auto-sync/audio were disabled. No security
barrier, paid service or device-personal-app preservation rule was bypassed.
All 17 languages remain required; recognition/checkout remain disabled.
