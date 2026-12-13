# Controlled LAT binding and checkout rollout

The existing physical Fire has the Amazon-signed code 6 test installation, restored
owner records and verified Amazon sign-in. Product discovery and a restore attempt
returned no verified entitlement. No trusted binding or purchase is established.

## Evidence update before checkout

Code 7 adds **Save encrypted test evidence** to the LAT Premium panel. Sign in and
load Premium options, then save through the normal Android document picker. The
export requests a new SDK customer response and waits at most ten seconds. It
rejects changed or stale observations. The export contains only the
server-authenticated account hash, the actual SDK customer,
SDK mode, package, observed certificate/origin and timestamp. It contains no bearer
token, password, receipt, garment, photo or signing private key. The new local-only
copy is explicitly described in all 17 draft interfaces.

The bounded `GARMBND1` envelope uses a random AES-256-GCM key/nonce, an authenticated
header, and RSA-3072 OAEP with SHA-256/MGF1-SHA-256. Only the public recipient DER
is packaged in `app/src/lat/assets`; the recipient private key remains in protected
operator storage outside Git. Export does not create a binding or grant. Encryption
is not device attestation: the operator must independently verify the actual APK,
Amazon signer/installer, active LAT and intended adult account control.

`scripts/binding_evidence.py` decrypts into an existing protected directory outside
the repository, rejects unknown fields/stale timestamps and prints no identifiers.
The exact separately read server-authenticated LWA subject must hash to the exported
account. Use the existing `trusted_binding_plan.py` only after independent account
review of that fresh observation; never equate LWA/IAP IDs or bind by email.

## Subsequent checkout update

The default LAT build still has checkout disabled. After reviewed immutable binding
and exact server post-read, prepare a private permit with scope
`REVIEWED_BOUND_LAT_CHECKOUT`, `account_sha256`, `sdk_customer_sha256`, integer
`expires_at` at most seven days ahead and `binding_postread_verified: true`.
The permit and identifiers stay outside Git. It creates no entitlement.

Pass it as `-LatPilotPermitFile` to `Build-SigningCandidate.ps1 -Target Lat` to build
the separately reviewed checkout artifact. Increase the LAT version code before
the second upload. Default no-checkout instrumentation is built separately. The
artifact verifier needs explicit `--lat --lat-checkout` for the permit build;
ordinary verification refuses enabled checkout or residual permit fields.

Runtime checkout also requires the pinned Amazon signer and Appstore installer,
exact SDK PRODUCTION mode, unexpired permit for the current account/customer,
fresh authenticated server binding and an active session. The purchase callback
repeats ownership checks immediately before SDK dispatch. Unknown mode, sideload,
expired/foreign/unbound identity or incomplete configuration fails closed.

Only update the existing Fire through its acquired Amazon LAT. Never sideload over
the Amazon signer, clear records, uninstall across profiles, switch accounts or
weaken security to make the update work. Inspect the actual delivered code/signature
and confirm it is the active private test before checkout. A non-test or chargeable
screen must stop the attempt. Amazon's [LAT IAP guidance](https://developer.amazon.com/docs/in-app-purchasing/iap-lat)
states that tester purchases are free; PRODUCTION SDK mode alone is not LAT proof.

## Acceptance still required

Collect a real LAT receipt, fresh exact RVS beta validation, durable CSV test benefit,
actual SDK FULFILLED dispatch and server CLIENT_REPORTED state. The latter records
the client report, not an Amazon acknowledgement. Test retry/restart and restore of
an owned entitlement; an empty restore is insufficient. Full commercial Premium,
production enrollment and 357 human safety-language decisions remain separate gates.
All 17 launch languages remain required, unvalidated recognition stays disabled,
and only existing free services are permitted.
