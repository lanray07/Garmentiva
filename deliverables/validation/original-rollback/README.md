# Original rollback and exact LAT candidate checks — 13 December 2026

[Full follow-up CI passed](https://github.com/lanray07/Garmentiva/actions/runs/49113395256)
on implementation commit `53fd2d43b7eb097264601ad7818784279b89f267`.
See [recorded job outcomes](followup-ci.json). This is not live billing or human
translation approval.

The [original rollback rehearsal](rollback-results.json) passed in a new, named
AOSP API36 emulator. A fresh pinned offline Fire snapshot matched the verified
saved recovery's APK and private-archive hashes. The original APK was installed
into an empty target. All selected private-file contents restored byte-exactly,
the original app launched, and all decoded records and photo bytes matched after
launch. Private replay storage is ACL-restricted and outside Git. The physical
Fire was not cleared, uninstalled or replaced. This does not certify physical
Fire rollback or Android Keystore restoration.

The first replay compared ZIP container bytes, including creation timestamps.
[Actual diagnosis](comparison-diagnosis.json) showed all decoded record fields
and photo bytes already matched. The corrected comparison retains every payload
field, including dates and care restrictions. [Three regression tests](comparison-host-tests.txt)
pass. Only generated emulator copies were reset between attempts; the original
Fire and both encrypted recovery locations were retained.

The exact signed candidate then passed **5/5** identity, locale, checkout/report
and hosted negative-endpoint cases in 9.912 seconds. See [current results](candidate-results.json),
[raw instrumentation](candidate-instrumentation.txt) and sanitized
[before](candidate-health-before.xml)/[after](candidate-health-after.xml) checks.
The first current attempt stopped before installation on a System UI error
dialog. Selecting Wait recovered that interface and the retry was healthy.
[Initial attempt scope](candidate-preflight-first-attempt.json) excludes old
instrumentation. The earlier separate 04:57 main-app ANR remains unresolved.

The runner now writes an incomplete current result before device checks. Two
regression cases fail against its previous version and pass against the fix;
historical success cannot remain the apparent result of a rejected invocation.
Historical LAT evidence remains at its original paths.

Amazon retained this APK in the **unsubmitted** LAT draft. The existing Fire
model is selected as compatible. All offered corresponding language choices
were saved; all 17 packaged app locales remain required. This form offers no
Indonesian, Swedish or Turkish choice and has one Chinese choice.

The console download returned the original developer-signed APK byte-exactly.
The observed Amazon certificate is a public pin, not proof of LAT delivery.
Export compliance is unchecked; no Submit Test, invitation, customer binding or
actual purchase/restore/fulfilment occurred. Checkout and recognition remain off.
No paid service was enabled. Full commercial release remains blocked.
