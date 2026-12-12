# CI test isolation follow-up

Run 49031837988 passed the main LAT compile/lint but failed screenshot-test
compilation: PremiumDeliveryTest was in the shared androidTest source tree,
while offline store captures intentionally exclude billing dependencies.
The unchanged seven-test class now lives in qaBillingAndroidTest and is selected
only for QA (neither storeCapture nor commercialLatTesting).

Local screenshot-test assembly passed in 53 seconds with incremental compilation
disabled; QA instrumentation assembly passed in 48 seconds. These are compilation
checks, not repeated device executions. An initial local incremental compilation
attempt also failed with unresolved application symbols; the subsequent complete
compilation passed. Original failure logs are retained privately under app/build.

The earlier signed APK, device results and configured/unconfigured source identity
records describe the prior revision. This follow-up changes test-source selection
only and does not update or re-sign that candidate. No runtime implementation or
safety approval changes are included.
