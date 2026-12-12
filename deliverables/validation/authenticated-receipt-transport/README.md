# Authenticated QA receipt transport — 12 December 2026

Not submission or LAT acceptance. The installed QA SDK controller now stages
restore work under a server-authenticated owner before calling the verifier.
A separate AES-GCM journal persists retries without unlocking Premium. Identity,
customer, receipt, SKU and environment checks remain mandatory. Unbound customers
are rejected. No SDK fulfilment or server acknowledgement is sent before actual
benefit delivery exists. Sandbox receipts cannot enter the LAT app transport.

Validation: 20 billing-module JVM tests, 38 backend cases, six Fire encryption/
transport/pump/expiry-recovery cases and three Fire purchase-gate cases passed. These scopes must
not be described as live purchase or fulfilment tests. The integrated pump case
uses clearly synthetic retry work in a separate encrypted billing_test namespace,
with real authenticated HTTPS preflight. It restores fixture bytes and never
submits that synthetic receipt to RVS. QA lint: zero errors, 129 warnings.
Both configured QA APKs and the unsigned ordinary release built successfully.

The owner approved Free-plan sign-in and RVS configuration. Amazon's existing key
was transferred directly between authorized browser fields into Cloudflare secret
storage. Secret mode/name, persistence after reload and CLI secret_text presence
were verified without printing the value or storing it in Git/chat/APKs. The
active deployment metadata here excludes author identity. No key was regenerated,
no paid/overage plan enabled, no binding created and no customer granted access.

QA privacy disclosure now describes receipt transport and encrypted retries in
all 17 QA languages. These 187 strings remain unreviewed; release languages are
not expanded. The 16 native EN/FR screenshots and two icons still pass validation.

See docs/AUTHENTICATED_RECEIPT_TRANSPORT.md. Remaining gates include trusted
customer ownership, real LAT/RVS receipts, real Premium benefits, durable benefit
delivery and verified fulfilment, account/expiry/quota tests, retention/deletion
review, independent safety-language review and approved recoverable signing.
Purchases and unvalidated recognition stay disabled. No application/IAP or LAT
submission occurred. Historical validation packets are preserved.


The initial five-case run is retained. A six-case follow-up adds the local expired-
credential recovery regression: ending authentication preserves encrypted pending
work; explicit sign-out/deletion clear it. Synthetic fixtures temporarily replace
normal QA encrypted state and restore the original ciphertext in finally; no
credential is exported and the personal product app is untouched. This is not an
actual provider-expiry/revocation test. Current and earlier APK hashes are recorded;
the three UI gate cases used the earlier APK and their original report is preserved.
